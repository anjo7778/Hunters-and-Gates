package com.huntersandgates.transport.vehicle;

import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.VehicleOwnershipService;
import com.huntersandgates.transport.vehicle.mixin.*;
import java.util.UUID;
import mcinterface1211.BuilderEntityExisting;
import mcinterface1211.WrapperEntity;
import mcinterface1211.WrapperPlayer;
import mcinterface1211.WrapperWorld;
import minecrafttransportsimulator.entities.components.AEntityA_Base;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityInventoryContainer;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartInteractable;
import minecrafttransportsimulator.entities.instances.PartEngine;
import minecrafttransportsimulator.entities.instances.PartSeat;
import minecrafttransportsimulator.entities.instances.AEntityVehicleE_Powered;
import minecrafttransportsimulator.baseclasses.ComputedVariable;
import minecrafttransportsimulator.items.components.IItemEntityInteractable;
import minecrafttransportsimulator.items.components.AItemPart;
import minecrafttransportsimulator.items.instances.ItemPartInteractable;
import minecrafttransportsimulator.jsondefs.JSONPart;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import minecrafttransportsimulator.packets.components.APacketBase;
import minecrafttransportsimulator.packets.components.APacketEntity;
import minecrafttransportsimulator.packets.instances.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

/** Authenticates the actual connection sender before native MTS 24.0.0 dispatch.
 * Native packets otherwise retain only a world and client-supplied UUIDs. The
 * transport ledger, current seat and actual item stacks remain authoritative. */
public final class MtsPacketGuard {
    private MtsPacketGuard() {}

    public static boolean guards(APacketBase packet) {
        return packet instanceof APacketEntity<?> || packet instanceof PacketItemInteractable
                || packet instanceof MtsGunPacketAccess;
    }

    /** Called only from the authenticated payload's scheduled server work. */
    public static void handle(ServerPlayer sender,APacketBase packet) {
        if(!sender.server.isSameThread())throw new IllegalStateException("MTS packet authorization requires the server thread");
        if(!allowPacket(sender,packet)){
            if(packet instanceof PacketEntityInteract&&packet instanceof MtsEntityPacketAccess identity
                    &&WrapperPlayer.getWrapperFor(sender).getHeldStack().getItem() instanceof IItemEntityInteractable
                    &&bodyFor(sender.serverLevel(),entity(WrapperWorld.getWrapperFor(sender.serverLevel()),identity.hg$target()))!=null)
                sender.sendSystemMessage(Component.literal("This native tool or fuel transfer is unavailable for this registered vehicle. Use the authorized garage to store its original body."));
            return;
        }
        var world=WrapperWorld.getWrapperFor(sender.serverLevel());
        // Native packed originals retain their native lock. The existing
        // registration decides who may interact, but PartSeat and native
        // collision actions independently refuse every outside actor when
        // that lock is set, including the current registered owner. Bridge
        // only this already-authorized synchronous right click and restore
        // the native value before returning; never broadcast an unlock.
        // Packing/key tools can snapshot or change custody during handling,
        // so their native behavior must not run under this temporary state.
        if(packet instanceof PacketEntityInteract&&packet instanceof MtsEntityPacketAccess identity
                &&((MtsInteractionPacketAccess)packet).hg$rightClick()
                &&!((MtsInteractionPacketAccess)packet).hg$leftClick()
                &&!(WrapperPlayer.getWrapperFor(sender).getHeldStack().getItem() instanceof IItemEntityInteractable)){
            var body=bodyFor(sender.serverLevel(),entity(world,identity.hg$target()));
            var nativeBody=body==null?null:MtsRoadBackend.nativeVehicle(body);
            if(nativeBody!=null){
                var lock=nativeBody.lockedVar;double original=lock.currentValue;
                try{lock.setTo(0,false);packet.handle(world);}
                finally{lock.setTo(original,false);}
                return;
            }
        }
        packet.handle(world);
    }

    public static boolean allowPacket(ServerPlayer sender,APacketBase packet) {
        if(sender==null||packet==null||!sender.server.isSameThread())return false;
        var level=sender.serverLevel();var world=WrapperWorld.getWrapperFor(level);
        // Cross-object sync messages must not mutate a managed vehicle by
        // naming an unmanaged source, hose, loader, towing body or weapon.
        if(packet instanceof MtsGunPacketAccess gun&&bodyFor(level,entity(world,gun.hg$gun()))!=null)return false;
        if(packet instanceof MtsBulletExternalAccess bullet
                &&MtsRoadBackend.INSTANCE.rootVehicle(level.getEntity(bullet.hg$victim()))!=null)return false;
        if(packet instanceof MtsLinkedPacketAccess linked&&linked.hg$linked()!=null
                &&bodyFor(level,entity(world,linked.hg$linked()))!=null)return false;
        if(packet instanceof MtsTowingPacketAccess tow&&tow.hg$connection()!=null){
            var data=tow.hg$connection();
            if(bodyFor(level,entity(world,data.getUUID("hitchEntityUUID")))!=null
                    ||bodyFor(level,entity(world,data.getUUID("hookupEntityUUID")))!=null)return false;
        }
        if(!(packet instanceof MtsEntityPacketAccess identity))return true;
        var target=entity(world,identity.hg$target());
        var body=bodyFor(level,target);
        if(body==null)return true; // Unmanaged native vehicles keep their existing engine behavior.
        if(packet instanceof MtsActorPacketAccess actor&&!sender.getUUID().equals(actor.hg$actor()))return false;
        var backend=MtsRoadBackend.INSTANCE;
        // An actor always retains the ability to leave their own real seat,
        // including after a rental/key expires. A forged actor cannot evict it.
        if(packet instanceof PacketEntityRiderChange&&target instanceof PartSeat seat
                &&!((MtsRiderPacketAccess)packet).hg$mount())return rider(seat,sender);
        if(sender.isRemoved()||!sender.isAlive()||sender.isSpectator()||!backend.ready(body))return false;
        var state=TransportService.state(sender.server);
        var tags=body.getPersistentData();
        var registration=state==null||!tags.hasUUID(AutomobilityAdapter.VEHICLE_TAG)?null
                :state.vehicle(tags.getUUID(AutomobilityAdapter.VEHICLE_TAG));
        if(registration==null||!registration.entityId().equals(body.getUUID())
                ||!registration.model().equals(MtsRoadBackend.modelId(body))
                ||registration.status()==TransportState.VehicleStatus.STORED
                ||registration.status()==TransportState.VehicleStatus.WRECKED
                ||registration.status()==TransportState.VehicleStatus.RECOVERING)return false;
        boolean aboard=backend.hasOccupant(body,sender);
        if(!aboard&&(sender.distanceToSqr(body)>144||!sender.hasLineOfSight(body)))return false;
        boolean mayUse=VehicleOwnershipService.mayUse(sender,registration);
        boolean controller=mayUse&&registration.trip()==null&&MtsRoadBackend.nativeVehicle(body).allParts.stream()
                .anyMatch(part->part instanceof PartSeat seat&&seat.placementDefinition.isController&&rider(seat,sender));

        if(packet instanceof PacketEntityRiderChange){
            return target instanceof PartSeat seat&&canBoard(sender,registration,body,seat);
        }
        if(packet instanceof PacketEntityInteract){
            var interaction=(MtsInteractionPacketAccess)packet;
            // The same native packet handles boarding and left-click damage.
            // A driving key or public ticket never grants destructive authority.
            if(interaction.hg$leftClick()&&!VehicleOwnershipService.mayManage(sender,registration))return false;
            if(!mayUse&&(!interaction.hg$rightClick()||interaction.hg$leftClick()))return false;
            if(target instanceof PartSeat seat&&!canBoard(sender,registration,body,seat))return false;
            if(!(target instanceof PartSeat)&&!mayUse)return false;
            // Native tools include whole-body packing, key replacement and
            // variant customization. Those paths do not commit through this
            // registration's escrow, even when used by its owner. Real part
            // installation follows the native slot validation and consumes
            // its original held stack; only an owner/renter may perform it.
            var held=WrapperPlayer.getWrapperFor(sender).getHeldStack().getItem();
            if(held instanceof IItemEntityInteractable)return registration.trip()==null
                    &&VehicleOwnershipService.mayManage(sender,registration)&&jerrycanFill(sender,target,interaction);
            return !(held instanceof AItemPart)||VehicleOwnershipService.mayManage(sender,registration);
        }
        if(packet instanceof PacketEntityVariableSet||packet instanceof PacketEntityVariableIncrement||packet instanceof PacketEntityVariableToggle){
            if(!controller)return false;
            String key=((MtsVariablePacketAccess)packet).hg$key();
            var control=control(target,key);if(control==null)return false;
            if(packet instanceof MtsVariableSetAccess set)return control.contains(set.hg$value());
            if(packet instanceof MtsVariableIncrementAccess add){
                if(!Double.isFinite(add.hg$increment())||!control.contains(add.hg$minimum())
                        ||!control.contains(add.hg$maximum())||add.hg$minimum()>add.hg$maximum())return false;
                double next=control.variable.currentValue+add.hg$increment();
                if(add.hg$minimum()!=0||add.hg$maximum()!=0)next=Math.clamp(next,add.hg$minimum(),add.hg$maximum());
                return control.contains(next);
            }
            return control.toggle;
        }
        if(packet instanceof PacketPartEngine){
            if(!controller)return false;
            return switch(((MtsEnginePacketAccess)packet).hg$signal()){
                case HS_ON,AS_ON,SHIFT_UP,SHIFT_DOWN,SHIFT_NEUTRAL -> true;
                default -> false; // Native damage, hours, failure and link sync are server-owned.
            };
        }
        if(packet instanceof PacketVehicleControlNotification||packet instanceof PacketEntityCustomKeypress)return controller;
        if(packet instanceof PacketEntityCameraChange)return target instanceof PartSeat seat&&rider(seat,sender);
        if(packet instanceof PacketPartSeat)return controller&&target instanceof PartSeat seat&&rider(seat,sender);
        if(packet instanceof PacketPlayerItemTransfer&&target instanceof EntityInventoryContainer inventory){
            var transfer=(MtsInventoryTransferAccess)packet;
            int from=transfer.hg$inventorySlot(),to=transfer.hg$playerSlot();
            return mayUse&&registration.trip()==null&&!transfer.hg$saveToPlayer()
                    &&(from>=0&&from<inventory.getSize()&&to==-1
                        ||from==-1&&to>=0&&to<sender.getInventory().getContainerSize());
        }
        if(packet instanceof PacketEntityGUIRequest||packet instanceof PacketEntityInteractGUI)return mayUse;
        // Inventory/part replacement, key changes, fuel deltas, movement and
        // unknown mutating packets are synchronization, never client authority.
        return false;
    }

    /** The inspected native vehicle branch consumes a filled original can's
     * fluid tag after transferring exactly 1,000 units. Tank/crafter links,
     * packing tools, part-slot clicks and creative fuel are outside this path. */
    private static boolean jerrycanFill(ServerPlayer sender,AEntityA_Base target,MtsInteractionPacketAccess interaction){
        if(sender.isCreative()||!interaction.hg$rightClick()||interaction.hg$leftClick()
                ||!(target instanceof EntityVehicleF_Physics vehicle))return false;
        var stack=WrapperPlayer.getWrapperFor(sender).getHeldStack();var held=stack.getItem();
        if(stack.getSize()!=1||held==null||held.getClass()!=ItemPartInteractable.class
                ||((ItemPartInteractable)held).definition.interactable==null
                ||((ItemPartInteractable)held).definition.interactable.interactionType!=JSONPart.InteractableComponentType.JERRYCAN
                ||vehicle.partSlotBoxes.keySet().stream().anyMatch(box->box.localCenter.equals(interaction.hg$hitBoxLocalCenter()))
                ||vehicle.collisionBoxes.stream().noneMatch(box->box.localCenter.equals(interaction.hg$hitBoxLocalCenter())))return false;
        var data=stack.getData();if(data==null)return false;
        String fluid=data.getString("jerrycanFluid");double level=vehicle.fuelTank.getFluidLevel();
        return !fluid.isEmpty()&&InterfaceManager.coreInterface.isFluidValid(fluid)&&Double.isFinite(level)&&level>=0
                &&level+1000<=vehicle.fuelTank.getMaxLevel()
                &&vehicle.checkFuelTankCompatibility(fluid)==AEntityVehicleE_Powered.FuelTankResult.VALID;
    }

    private record Control(ComputedVariable variable,double low,double high,boolean toggle){
        boolean contains(double value){return Double.isFinite(value)&&value>=low&&value<=high;}
    }

    /** Exact native input variables read from the inspected ControlSystem and
     * engine controls. Simulation outputs, wear, power, lock/owner state and
     * arbitrary model variables are never writable via the control packet. */
    private static Control control(AEntityA_Base target,String key) {
        if(key==null)return null;
        if(target instanceof EntityVehicleF_Physics vehicle){
            for(var variable:new ComputedVariable[]{vehicle.throttleVar,vehicle.brakeVar})
                if(key.equals(variable.variableKey))return new Control(variable,0,1,false);
            if(key.equals(vehicle.rudderInputVar.variableKey))return new Control(vehicle.rudderInputVar,
                    -EntityVehicleF_Physics.MAX_RUDDER_ANGLE,EntityVehicleF_Physics.MAX_RUDDER_ANGLE,false);
            for(var variable:new ComputedVariable[]{vehicle.parkingBrakeVar,vehicle.runningLightVar,vehicle.headLightVar,
                    vehicle.leftTurnLightVar,vehicle.rightTurnLightVar,vehicle.hornVar})
                if(key.equals(variable.variableKey))return new Control(variable,0,1,true);
        }else if(target instanceof PartEngine engine){
            if(key.equals(engine.shiftSelectionVar.variableKey))return new Control(engine.shiftSelectionVar,
                    -engine.reverseGears,engine.forwardsGears,false);
            for(var variable:new ComputedVariable[]{engine.magnetoVar,engine.electricStarterVar,engine.handStarterVar,
                    engine.shiftUpVar,engine.shiftDownVar,engine.shiftNeutralVar})
                if(key.equals(variable.variableKey))return new Control(variable,0,1,true);
        }
        return null;
    }

    private static boolean canBoard(ServerPlayer sender,TransportState.Vehicle registration,
                                    BuilderEntityExisting body,PartSeat seat) {
        if(rider(seat,sender))return true;
        if(seat.rider!=null||sender.isPassenger()&&!MtsRoadBackend.INSTANCE.hasOccupant(body,sender))return false;
        if(seat.placementDefinition.isController&&(registration.trip()!=null
                ||registration.owner().kind()==TransportState.ActorKind.PUBLIC&&registration.renter()==null))return false;
        return RoadTrafficServer.mayInteract(sender,body);
    }

    private static boolean rider(PartSeat seat,ServerPlayer sender) {
        return seat.rider!=null&&sender.getUUID().equals(seat.rider.getID())
                &&sender.serverLevel().getEntity(seat.rider.getID())==sender
                &&WrapperEntity.getWrapperFor(sender).getEntityRiding()==seat;
    }

    private static AEntityA_Base entity(WrapperWorld world,UUID id) { return id==null?null:world.getEntity(id); }

    /** A pure loaded-body lookup; auxiliary inventories, fuel and radios use
     * native parent references, without a second persistent ownership map. */
    private static BuilderEntityExisting bodyFor(ServerLevel level,AEntityA_Base target) {
        if(target==null)return null;
        EntityVehicleF_Physics root=target instanceof EntityVehicleF_Physics vehicle?vehicle
                :target instanceof APart part?part.vehicleOn:null;
        if(root!=null)return MtsRoadBackend.bodyForNative(level,root);
        for(var entity:level.getAllEntities())if(entity instanceof BuilderEntityExisting body){
            var vehicle=MtsRoadBackend.nativeVehicle(body);if(vehicle==null)continue;
            if(target==vehicle.fuelTank||target==vehicle.radio)return body;
            for(var part:vehicle.allParts){
                if(target==part.radio)return body;
                if(part instanceof PartInteractable storage
                        &&(target==storage.inventory||target==storage.tank||target==storage.crafter))return body;
            }
        }
        return null;
    }
}

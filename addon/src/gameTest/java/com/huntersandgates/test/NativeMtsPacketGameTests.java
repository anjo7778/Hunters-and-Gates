package com.huntersandgates.test;

import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.MtsPacketGuard;
import com.huntersandgates.transport.vehicle.MtsRoadBackend;
import com.huntersandgates.transport.vehicle.MtsVehicleItems;
import java.util.Set;
import java.util.UUID;
import mcinterface1211.BuilderEntityExisting;
import mcinterface1211.WrapperPlayer;
import mcinterface1211.WrapperWorld;
import minecrafttransportsimulator.entities.components.AEntityE_Interactable;
import minecrafttransportsimulator.entities.instances.PartInteractable;
import minecrafttransportsimulator.entities.instances.PartSeat;
import minecrafttransportsimulator.items.instances.ItemVehicle;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import minecrafttransportsimulator.mcinterface.AWrapperWorld;
import minecrafttransportsimulator.mcinterface.IWrapperPlayer;
import minecrafttransportsimulator.packloading.PackParser;
import minecrafttransportsimulator.packets.instances.*;
import minecrafttransportsimulator.systems.ConfigSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real native packet objects, transformed accessors, ledger records and actor bodies. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMtsPacketGameTests {
    private static final MtsRoadBackend BACKEND=MtsRoadBackend.INSTANCE;
    private NativeMtsPacketGameTests() {}

    @GameTest(template="empty",batch="huntersgates_native_mts_packet_security",timeoutTicks=100)
    public static void actualSenderAndSeatGuardNativeControlsCargoAndRevokedKeys(GameTestHelper helper)throws Exception{
        var fixture=new Fixture(helper);boolean[] done={false};int[] waited={0};
        helper.onEachTick(()->{
            if(done[0])return;
            try{
                if(!fixture.ready()){
                    helper.assertTrue(++waited[0]<60,"Real native ticks must initialize active seats and body interaction boxes: "+fixture.readiness());
                    return;
                }
                exercise(helper,fixture);done[0]=true;fixture.close();helper.succeed();
            }catch(Exception|Error failure){
                done[0]=true;fixture.close();
                if(failure instanceof RuntimeException runtime)throw runtime;
                throw new RuntimeException(failure);
            }
        });
    }

    private static void exercise(GameTestHelper helper,Fixture fixture){
        var level=helper.getLevel();var state=TransportService.state(level.getServer());
        var owner=fixture.owner;var driver=fixture.driver;var stranger=fixture.stranger;
        var body=fixture.body;var cargoBody=fixture.cargoBody;var position=body.position();
        for(var actor:new TestHunters[]{owner,driver,stranger})actor.player.setPos(position.add(1,0,0));
        var ownerActor=new TransportState.Actor(TransportState.ActorKind.PLAYER,owner.player.getUUID());
        var registration=register(state,body,ownerActor,Set.of(driver.player.getUUID()));
        var vehicle=MtsRoadBackend.nativeVehicle(body);
        var seat=vehicle.allParts.stream().filter(PartSeat.class::isInstance).map(PartSeat.class::cast)
                .filter(p->p.placementDefinition.isController).findFirst().orElseThrow();
        // The native world's update and post-update phases have now
        // supplied both active state and actual interaction geometry.
        helper.assertTrue(seat.isActiveVar.isActive&&seat.collisionBoxes.contains(seat.boundingBox),
                "The actual native seat is active and has its real interaction box");
        vehicle.lockedVar.setTo(1,false);
        var ownerMount=new PacketEntityInteract(seat,WrapperPlayer.getWrapperFor(owner.player),seat.boundingBox,false,true);
        ownerMount.handle(WrapperWorld.getWrapperFor(level));
        helper.assertTrue(!BACKEND.hasOccupant(body,owner.player)&&vehicle.lockedVar.isActive,
                "The native locked original independently refuses even its registered owner before the authenticated bridge");
        MtsPacketGuard.handle(owner.player,ownerMount);
        helper.assertTrue(BACKEND.controllingOccupant(body)==owner.player&&vehicle.lockedVar.currentValue==1,
                "An authenticated owner boards the original native seat while its persisted native lock is restored");
        BACKEND.dismount(body,owner.player);owner.player.setPos(position.add(1,0,0));
        var deniedMount=new PacketEntityInteract(seat,WrapperPlayer.getWrapperFor(stranger.player),seat.boundingBox,false,true);
        MtsPacketGuard.handle(stranger.player,deniedMount);
        helper.assertTrue(!BACKEND.hasOccupant(body,stranger.player)&&vehicle.lockedVar.currentValue==1,
                "The scoped bridge never unlocks or boards for an unauthorized caller");
        var failedInteraction=new PacketEntityInteract(seat,WrapperPlayer.getWrapperFor(owner.player),seat.boundingBox,false,true){
            @Override public boolean handle(AWrapperWorld world,AEntityE_Interactable<?> target,IWrapperPlayer actor){
                helper.assertTrue(vehicle.lockedVar.currentValue==0,"Only the authorized native handler observes the temporary lock state");
                throw new IllegalStateException("fixture native interaction failure");
            }
        };
        for(double nativeLock:new double[]{0,1}){
            vehicle.lockedVar.setTo(nativeLock,false);boolean failed=false;
            try{MtsPacketGuard.handle(owner.player,failedInteraction);}
            catch(IllegalStateException expected){failed="fixture native interaction failure".equals(expected.getMessage());}
            helper.assertTrue(failed&&vehicle.lockedVar.currentValue==nativeLock&&!BACKEND.hasOccupant(body,owner.player),
                    "An exception restores either original native lock state and leaves seat custody unchanged");
        }
        var wrench=PackParser.getItem("mts","wrench","");
        helper.assertTrue(wrench!=null,"The exact native runtime supplies its real packing wrench");
        owner.player.setItemInHand(InteractionHand.MAIN_HAND,MtsVehicleItems.copyNativeStack(wrench.getNewStack(null)));
        owner.player.setShiftKeyDown(true);
        var beforeTool=BACKEND.capture(body);var originalRecord=state.vehicle(registration);
        var packAttempt=new PacketEntityInteract(seat,WrapperPlayer.getWrapperFor(owner.player),seat.boundingBox,true,false);
        helper.assertTrue(!MtsPacketGuard.allowPacket(owner.player,packAttempt),
                "Even an owner cannot invoke native wrench packing outside the authoritative garage escrow");
        MtsPacketGuard.handle(owner.player,packAttempt);
        helper.assertTrue(beforeTool.equals(BACKEND.capture(body))&&originalRecord.equals(state.vehicle(registration))
                        &&BACKEND.ready(body)&&vehicle.lockedVar.currentValue==1,
                "Rejected native packing preserves the original body, installed parts, fuel, lock and ledger record");
        owner.player.setShiftKeyDown(false);owner.player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        var spoofMount=new PacketEntityRiderChange(seat,WrapperPlayer.getWrapperFor(driver.player),true);
        helper.assertTrue(!MtsPacketGuard.allowPacket(stranger.player,spoofMount),
                "A packet naming the authorized driver still fails when another real connection submits it");
        MtsPacketGuard.handle(driver.player,new PacketEntityInteract(seat,WrapperPlayer.getWrapperFor(driver.player),seat.boundingBox,false,true));
        helper.assertTrue(BACKEND.controllingOccupant(body)==driver.player&&vehicle.lockedVar.currentValue==1,
                "The named ledger key holder actually boards the locked original controller seat without changing its native lock");
        helper.assertTrue(!MtsPacketGuard.allowPacket(driver.player,new PacketEntityInteract(
                        seat,WrapperPlayer.getWrapperFor(driver.player),seat.boundingBox,true,false)),
                "A named driving key cannot use its authorized seat packet to attack a managed vehicle");
        var throttle=new PacketEntityVariableSet(vehicle.throttleVar,.5);
        var steering=new PacketEntityVariableSet(vehicle.rudderInputVar,10);
        helper.assertTrue(MtsPacketGuard.allowPacket(driver.player,throttle)&&MtsPacketGuard.allowPacket(driver.player,steering)
                        &&!MtsPacketGuard.allowPacket(stranger.player,throttle)
                        &&!MtsPacketGuard.allowPacket(owner.player,throttle),
                "Only the currently seated and authorized driver can change real throttle and steering");
        MtsPacketGuard.handle(driver.player,throttle);MtsPacketGuard.handle(driver.player,steering);
        helper.assertTrue(vehicle.throttleVar.currentValue==.5&&vehicle.rudderInputVar.currentValue==10,
                "Admitted packets reach the original native input variables");
        helper.assertTrue(!MtsPacketGuard.allowPacket(driver.player,new PacketEntityVariableSet(vehicle.damageVar,0))
                        &&!MtsPacketGuard.allowPacket(driver.player,new PacketEntityVariableSet(vehicle.lockedVar,0))
                        &&!MtsPacketGuard.allowPacket(driver.player,new PacketEntityVariableSet(vehicle.throttleVar,Double.NaN))
                        &&!MtsPacketGuard.allowPacket(driver.player,new PacketEntityKeyChange(vehicle,UUID.randomUUID()))
                        &&!MtsPacketGuard.allowPacket(driver.player,new PacketFluidTankChange(vehicle.fuelTank,1000)),
                "Driving authority cannot forge repair, locks, native keys, invalid controls or fuel synchronization");
        var evict=new PacketEntityRiderChange(seat,WrapperPlayer.getWrapperFor(stranger.player));
        helper.assertTrue(!MtsPacketGuard.allowPacket(stranger.player,evict),"Another sender cannot evict the real rider");
        helper.assertTrue(state.setKeys(registration,ownerActor,true,Set.of()),"The authoritative owner revokes the named driving key");
        var leave=new PacketEntityRiderChange(seat,WrapperPlayer.getWrapperFor(driver.player));
        helper.assertTrue(!MtsPacketGuard.allowPacket(driver.player,throttle)&&MtsPacketGuard.allowPacket(driver.player,leave),
                "A revoked key immediately stops control without trapping its former driver in the seat");
        MtsPacketGuard.handle(driver.player,leave);
        helper.assertTrue(!driver.player.isPassenger()&&!BACKEND.hasOccupant(body,driver.player),
                "The accepted native dismount actually releases that actor");

        register(state,cargoBody,ownerActor,Set.of());
        owner.player.setPos(cargoBody.position().add(1,0,0));stranger.player.setPos(owner.player.position());
        var cargoVehicle=MtsRoadBackend.nativeVehicle(cargoBody);
        var storage=cargoVehicle.allParts.stream().filter(PartInteractable.class::isInstance).map(PartInteractable.class::cast)
                .filter(p->p.inventory!=null&&p.inventory.getSize()>0).findFirst().orElseThrow().inventory;
        var diamonds=InterfaceManager.coreInterface.getStackForProperties("minecraft:diamond",0,3);storage.setStack(diamonds,0);
        var transfer=new PacketPlayerItemTransfer(storage,WrapperPlayer.getWrapperFor(owner.player),0,-1,false);
        var clone=new PacketPlayerItemTransfer(storage,WrapperPlayer.getWrapperFor(owner.player),0,-1,true);
        helper.assertTrue(MtsPacketGuard.allowPacket(owner.player,transfer)&&!MtsPacketGuard.allowPacket(stranger.player,transfer)
                        &&!MtsPacketGuard.allowPacket(owner.player,clone)
                        &&!MtsPacketGuard.allowPacket(owner.player,new PacketInventoryContainerChange(storage,0,diamonds))
                        &&!MtsPacketGuard.allowPacket(owner.player,new PacketPlayerItemTransfer(storage,WrapperPlayer.getWrapperFor(owner.player),storage.getSize(),-1,false)),
                "Child inventory ownership authenticates the sender and rejects direct stack replacement, cargo copying and invalid slots");
        MtsPacketGuard.handle(stranger.player,transfer);
        helper.assertTrue(storage.getStack(0).getSize()==3&&stranger.player.getInventory().countItem(Items.DIAMOND)==0,
                "Rejected real cargo packets move no items");
        MtsPacketGuard.handle(owner.player,transfer);
        helper.assertTrue(storage.getStack(0).isEmpty()&&owner.player.getInventory().countItem(Items.DIAMOND)==3,
                "The authorized native transfer moves the three original diamonds exactly once");
        var fillBox=cargoVehicle.collisionBoxes.stream().filter(box->cargoVehicle.partSlotBoxes.keySet().stream()
                .noneMatch(slot->slot.localCenter.equals(box.localCenter))).findFirst().orElseThrow();
        String fluid=ConfigSystem.settings.fuel.fuels.get(cargoVehicle.engines.getFirst().definition.engine.fuelType)
                .keySet().stream().filter(InterfaceManager.coreInterface::isFluidValid)
                .filter(candidate->cargoVehicle.checkFuelTankCompatibility(candidate)
                        ==minecrafttransportsimulator.entities.instances.AEntityVehicleE_Powered.FuelTankResult.VALID)
                .findFirst().orElseThrow();
        // The fixture supplies one real filled native can as its
        // finite input. The production handler must consume that
        // same can's fluid tag; no direct tank-sync packet is used.
        cargoVehicle.fuelTank.clear();cargoVehicle.lockedVar.setTo(1,false);
        var canData=InterfaceManager.coreInterface.getNewNBTWrapper();canData.setString("jerrycanFluid",fluid);
        var can=PackParser.getItem("mts","jerrycan","");
        helper.assertTrue(can!=null,"The exact native runtime supplies its real jerrycan");
        owner.player.setItemInHand(InteractionHand.MAIN_HAND,MtsVehicleItems.copyNativeStack(can.getNewStack(canData)));
        var originalCan=owner.player.getMainHandItem().copy();
        var refuel=new PacketEntityInteract(cargoVehicle,WrapperPlayer.getWrapperFor(owner.player),fillBox,false,true);
        helper.assertTrue(MtsPacketGuard.allowPacket(owner.player,refuel)&&!MtsPacketGuard.allowPacket(stranger.player,refuel),
                "Only an authenticated owner can admit the exact real native vehicle-fill branch");
        MtsPacketGuard.handle(stranger.player,refuel);
        helper.assertTrue(cargoVehicle.fuelTank.getFluidLevel()==0&&ItemStack.matches(originalCan,owner.player.getMainHandItem()),
                "A rejected real fuel interaction changes neither tank nor the original filled can");
        MtsPacketGuard.handle(owner.player,refuel);
        helper.assertTrue(cargoVehicle.fuelTank.getFluidLevel()==1000&&cargoVehicle.fuelTank.getFluid().equals(fluid)
                        &&WrapperPlayer.getWrapperFor(owner.player).getHeldStack().getData().getString("jerrycanFluid").isEmpty()
                        &&owner.player.getMainHandItem().getCount()==1&&cargoVehicle.lockedVar.currentValue==1,
                "The native handler moves exactly one can of fuel, consumes its fluid tag and preserves the original native lock");
        helper.assertTrue(!MtsPacketGuard.allowPacket(owner.player,refuel),"The empty original can cannot replay its previous fuel transfer");
        MtsPacketGuard.handle(owner.player,refuel);
        helper.assertTrue(cargoVehicle.fuelTank.getFluidLevel()==1000,"Rejected refueling replay cannot manufacture extra fuel");
        owner.player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
    }

    /** Wait for the genuine native world lifecycle, including the separate
     * post-update collision phase; never fabricate a click box in the fixture. */
    private static final class Fixture implements AutoCloseable{
        NativeSocietyCityLifeGameTests.Fixture city;
        TestHunters owner,driver,stranger;
        BuilderEntityExisting body,cargoBody;
        boolean closed;
        Fixture(GameTestHelper helper)throws Exception{
            try{
                city=new NativeSocietyCityLifeGameTests.Fixture(helper,false);
                owner=TestHunters.unawakened(helper);driver=TestHunters.unawakened(helper);stranger=TestHunters.unawakened(helper);
                var level=helper.getLevel();var position=Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2,3,2)));
                body=create(level,position,"quad","_white");cargoBody=create(level,position.add(8,0,0),"merc230","_blue");
                for(var actor:new TestHunters[]{owner,driver,stranger}){
                    actor.player.setPos(position.add(1,0,0));level.addNewPlayer(actor.player);city.registerPlayer(actor.player);
                }
            }catch(Exception|Error failure){
                close();
                if(failure instanceof Exception exception)throw exception;
                throw new RuntimeException(failure);
            }
        }
        boolean ready(){
            if(!BACKEND.ready(body)||!BACKEND.ready(cargoBody))return false;
            var vehicle=MtsRoadBackend.nativeVehicle(body);var cargo=MtsRoadBackend.nativeVehicle(cargoBody);
            return vehicle.allParts.stream().anyMatch(part->part instanceof PartSeat seat&&seat.placementDefinition.isController
                    &&seat.ticksExisted>0&&seat.isActiveVar.isActive&&seat.collisionBoxes.contains(seat.boundingBox))
                    &&cargo.ticksExisted>0&&cargo.collisionBoxes.stream().anyMatch(box->cargo.partSlotBoxes.keySet().stream()
                    .noneMatch(slot->slot.localCenter.equals(box.localCenter)));
        }
        String readiness(){
            var vehicle=MtsRoadBackend.nativeVehicle(body);var cargo=MtsRoadBackend.nativeVehicle(cargoBody);
            return "vehicle="+(vehicle==null?"missing":vehicle.ticksExisted)
                    +", seats="+(vehicle==null?"missing":vehicle.allParts.stream().filter(PartSeat.class::isInstance)
                    .map(PartSeat.class::cast).map(seat->seat.ticksExisted+"/"+seat.isActiveVar.isActive+"/"+seat.collisionBoxes.size()).toList())
                    +", cargo="+(cargo==null?"missing":cargo.ticksExisted+"/"+cargo.collisionBoxes.size());
        }
        @Override public void close(){
            if(closed)return;closed=true;
            if(body!=null)BACKEND.discard(body);if(cargoBody!=null)BACKEND.discard(cargoBody);
            if(owner!=null)owner.close();if(driver!=null)driver.close();if(stranger!=null)stranger.close();
            if(city!=null)city.close();
        }
    }

    private static BuilderEntityExisting create(net.minecraft.server.level.ServerLevel level,Vec3 position,String model,String variant){
        minecrafttransportsimulator.items.components.AItemPack<?> resolved=PackParser.getItem("mtsofficialpack",model,variant);
        if(!(resolved instanceof ItemVehicle item))throw new IllegalStateException("Actual native packet fixture item is unavailable: "+model+variant);
        var body=BACKEND.create(level,UUID.randomUUID(),MtsRoadBackend.nativeKey(item),position,0,false);
        if(!BACKEND.publish(body))throw new IllegalStateException("Actual native packet fixture cannot publish");
        return body;
    }

    private static UUID register(TransportState state,BuilderEntityExisting body,TransportState.Actor owner,Set<UUID> keys){
        UUID id=UUID.randomUUID();body.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,id);
        state.registerVehicle(new TransportState.Vehicle(id,owner,MtsRoadBackend.modelId(body),"fixture/garage",TransportState.VehicleStatus.PARKED,
                body.getUUID(),null,null,-1,1000,true,keys,0,100,BACKEND.capture(body).toString()));
        return id;
    }
}

package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.NativeStationWorkPlan;
import com.huntersandgates.equipment.NativeWorkshopIsolation;
import com.huntersandgates.equipment.WorkshopSupplyCatalog;
import com.huntersandgates.society.SocietyServices;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Native Pylon absorption owns the energy result. No setMana, drain, direct
 * tick invocation, fake player or synthetic fuel. Unknown interruptions keep
 * their original custody and never replay insertion or manufacture a refund. */
final class WorkshopFuelTransfer {
    private static WorkshopGuardedInventory inventory(BlockEntity entity)throws ReflectiveOperationException{
        if(entity==null)return null;
        var raw=entity.getClass().getMethod("getItemHandler",Direction.class).invoke(entity,(Object)null);
        return raw instanceof WorkshopGuardedInventory guarded?guarded:null;
    }
    private static boolean empty(WorkshopGuardedInventory handler){
        if(handler==null)return false;
        for(int slot=0;slot<handler.getSlots();slot++)if(!handler.getStackInSlot(slot).isEmpty())return false;
        return true;
    }
    private static int mana(BlockEntity source)throws ReflectiveOperationException{
        return ((Number)source.getClass().getMethod("storedMana").invoke(source)).intValue();
    }
    private static boolean exactAbsorptionApi(BlockEntity source)throws ReflectiveOperationException{
        return source.getClass().getField("CAPACITY").getInt(null)==10000
            &&source.getClass().getField("ABSORB_TICKS").getInt(null)==20
            &&source.getClass().getField("INPUT_SLOT").getInt(null)==0;
    }
    private static CommerceState state(ServerLevel level){
        if(level==null||level!=level.getServer().overworld()||!level.getServer().isSameThread())return null;
        var services=SocietyServices.state(level.getServer());return services==null?null:services.commerce();
    }
    /** Require a fully supplied, qualified actual recipe even after removing
     * the one crystal earmarked for fuel. A crystal needed by the recipe is
     * not silently burned instead. */
    static boolean start(HunterEntity actor,NpcWorkshopAdmission.Bay bay,NativeStationWorkPlan.Stage stage){
        if(actor==null||bay==null||stage==null||!(actor.level() instanceof ServerLevel level))return false;
        var state=state(level);if(state==null)return false;
        var server=level.getServer();var data=SocietyServices.nativeData(server);
        var hunter=NpcWorkshopAdmission.eligibleWorker(actor).orElse(null);
        if(hunter==null||!NpcWorkshopAdmission.assignedBay(actor).filter(bay::equals).isPresent()
                ||WorkshopReservations.working(state,hunter)||NpcRefining.working(state,hunter)
                ||CommerceService.activeOrders(state,hunter)>0||!WorkshopCityFurnishing.installed(level,state,bay))return false;
        if(!com.huntersandgates.evolution.time.CalendarPreferencesServer.opening(server,bay.workplace().country(),
                com.huntersandgates.evolution.time.CalendarPreferences.Service.WORKSHOPS).open())return false;
        var worker=data.getHunterProfile(hunter);
        if(worker==null||!NpcWorkshopSupply.qualified(worker,stage)
                ||NativeStationWorkPlan.requirements(ResourceLocation.parse(stage.recipe())).filter(stage::equals).isEmpty()
                ||actor.distanceToSqr(bay.station().getX()+.5,bay.station().getY()+.5,bay.station().getZ()+.5)>36D
                ||actor.distanceToSqr(bay.pylon().getX()+.5,bay.pylon().getY()+.5,bay.pylon().getZ()+.5)>36D
                ||WorkshopAccess.denies(level,bay.station(),false)||WorkshopAccess.denies(level,bay.pylon(),false)
                ||!NativeWorkshopIsolation.isolated(level,bay.station(),bay.pylon(),0))return false;
        var source=WorkshopMachineCustody.pylon(level,bay.pylon());
        if(source==null)return false;
        try{
            int initial=mana(source);if(initial>=stage.mana()||!exactAbsorptionApi(source))return false;
            var owner=Owner.hunter(hunter);var stock=new ArrayList<ItemStack>();ItemStack pattern=ItemStack.EMPTY;
            Lot fuel=null;
            for(var lot:state.lots.values()){
                if(!NpcWorkshopAdmission.available(lot,owner,bay.workplace().country()))continue;
                var actual=ItemStack.parseOptional(level.registryAccess(),lot.stack);
                if(!WorkshopSupplyCatalog.plain(actual))continue;
                var id=WorkshopSupplyCatalog.id(actual);
                if(fuel==null&&WorkshopSupplyCatalog.FUEL.equals(id)){
                    fuel=lot;actual=actual.copy();actual.shrink(1);
                    if(actual.isEmpty())continue;
                }
                if(id.equals(stage.pattern())&&pattern.isEmpty())pattern=actual;
                else if(stage.inputs().contains(id)){
                    if(stock.size()>=NativeStationWorkPlan.MAX_STOCK_LOTS)return false;
                    stock.add(actual);
                }
            }
            if(fuel==null||NativeStationWorkPlan.plan(level,ResourceLocation.parse(stage.recipe()),stock,pattern).isEmpty())return false;
            var result=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(stage.output())));
            var quote=NativeIndustrialContext.quote(server,data,state,worker,ResourceLocation.parse(stage.recipe()),result);
            if(quote.key()==null||!state.canReserveProduction(quote.key()))return false;
            var charge=new WorkshopFuel.Charge(UUID.randomUUID(),hunter,fuel.id,bay.workplace().facility(),
                bay.workplace().infrastructure(),bay.workplace().country(),bay.station(),bay.pylon(),fuel.stack,
                initial,stage.mana(),level.getGameTime(),data.getSimulationCycle(),WorkshopFuel.Phase.INTENT,-1);
            return beginPhysical(level,state,charge);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){return false;}
    }
    /** Lower native boundary. Production callers must pass fresh city and recipe admission. */
    private static boolean beginPhysical(ServerLevel level,CommerceState state,WorkshopFuel.Charge f){
        if(state(level)!=state||f.phase()!=WorkshopFuel.Phase.INTENT||f.started()!=level.getGameTime()
                ||!WorkshopMachineCustody.fuelUnmarked(level,f)
                ||WorkshopAccess.denies(level,f.station(),false)||WorkshopAccess.denies(level,f.pylon(),false)
                ||!NativeWorkshopIsolation.isolated(level,f.station(),f.pylon(),0))return false;
        var station=WorkshopMachineCustody.anvil(level,f.station());var source=WorkshopMachineCustody.pylon(level,f.pylon());
        try{
            var handler=inventory(source);
            var unit=ItemStack.parseOptional(level.registryAccess(),f.unit());
            if(!empty(inventory(station))||!empty(handler)||handler.getSlots()!=1||!exactAbsorptionApi(source)
                    ||mana(source)!=f.initial()||!WorkshopSupplyCatalog.plain(unit)||unit.getCount()!=1
                    ||!handler.insertItem(0,unit.copy(),true).isEmpty()||!WorkshopFuel.begin(state,f))return false;
            if(!WorkshopSaveCheckpoint.society(level,state)||!WorkshopMachineCustody.markFuel(level,state,f)
                    ||!WorkshopSaveCheckpoint.machines(level,station,source))return quarantine(level,state,f);
            if(!handler.insertFuel(state,f,unit)||!WorkshopMachineCustody.recordFuel(level,state,f))
                return quarantine(level,state,f);
            // Save the actual occupied Pylon and its positive insertion
            // witness together before publishing the INSERTED journal phase.
            if(!WorkshopSaveCheckpoint.machines(level,station,source))return false;
            if(!WorkshopFuel.inserted(state,f))return false;
            return WorkshopSaveCheckpoint.society(level,state);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){
            var current=state.workshopFuel.get(f.id());
            if(current!=null&&current.phase()==WorkshopFuel.Phase.INTENT)return quarantine(level,state,current);
            return false;
        }
    }
    private static boolean quarantine(ServerLevel level,CommerceState state,WorkshopFuel.Charge f){
        WorkshopFuel.quarantine(state,f);SocietyServices.changed(level.getServer());return false;
    }
    /** Advance one saved transaction without requiring the original actor to
     * stay loaded. Only positive witnessed native state can recover INTENT. */
    static boolean advance(ServerLevel level,WorkshopFuel.Charge f){
        var state=state(level);if(state==null||!WorkshopFuel.current(state,f)||f.phase()==WorkshopFuel.Phase.QUARANTINED)return false;
        var station=WorkshopMachineCustody.anvil(level,f.station());var source=WorkshopMachineCustody.pylon(level,f.pylon());
        if(station==null||source==null||level.getGameTime()<f.started())return false;
        try{
            var handler=inventory(source);var unit=ItemStack.parseOptional(level.registryAccess(),f.unit());
            if(!empty(inventory(station))||handler==null||handler.getSlots()!=1||!exactAbsorptionApi(source)
                ||!WorkshopSupplyCatalog.plain(unit)||!NativeWorkshopIsolation.isolatedFuel(level,f.station(),f.pylon(),0,unit))return false;
            int actual=mana(source);
            if(actual<f.initial()||actual>10000)return false;
            if(f.phase()==WorkshopFuel.Phase.SETTLED){
                if(!empty(handler)||actual!=f.charged())return false;
                if(!WorkshopSaveCheckpoint.society(level,state)||!WorkshopSaveCheckpoint.machines(level,station,source)
                        ||!WorkshopMachineCustody.clearFuel(level,state,f)||!WorkshopSaveCheckpoint.machines(level,station,source)
                        ||!WorkshopFuel.release(state,f))return false;
                if(WorkshopSaveCheckpoint.society(level,state))return true;
                if(!WorkshopFuel.restore(state,f))throw new IllegalStateException("Cannot restore unconfirmed fuel remainder hold");
                SocietyServices.changed(level.getServer());return false;
            }
            if(!WorkshopMachineCustody.fuelWitness(level,f))return false;
            var present=handler.getStackInSlot(0);
            boolean pending=ItemStack.matches(present,unit)&&actual==f.initial();
            boolean absorbed=present.isEmpty()&&actual>f.initial()&&level.getGameTime()-f.started()>=19;
            if(!pending&&!absorbed)return false;
            if(f.phase()==WorkshopFuel.Phase.INTENT){
                if(!WorkshopSaveCheckpoint.machines(level,station,source)||!WorkshopFuel.inserted(state,f))return false;
                return WorkshopSaveCheckpoint.society(level,state);
            }
            if(f.phase()!=WorkshopFuel.Phase.INSERTED||!absorbed)return false;
            // No stock is deducted until the actual empty Pylon and observed
            // positive charge are durably read back with the insertion witness.
            if(!WorkshopSaveCheckpoint.machines(level,station,source)||!WorkshopSaveCheckpoint.society(level,state)
                    ||!WorkshopFuel.settle(state,f,actual,level.getGameTime()))return false;
            return WorkshopSaveCheckpoint.society(level,state);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){return false;}
    }
    /** Read-only observation for the physical fuel animation. The native
     * Pylon owns the energy change; a visual cue does not advance custody. */
    static WorkshopMotionPlan.Action presentation(ServerLevel level,WorkshopFuel.Charge f){
        var state=state(level);
        if(state==null||!WorkshopFuel.current(state,f)||f.phase()==WorkshopFuel.Phase.QUARANTINED
                ||!WorkshopMachineCustody.fuelWitness(level,f)||level.getGameTime()<f.started())return null;
        var station=WorkshopMachineCustody.anvil(level,f.station());var source=WorkshopMachineCustody.pylon(level,f.pylon());
        if(station==null||source==null)return null;
        try{
            var handler=inventory(source);var unit=ItemStack.parseOptional(level.registryAccess(),f.unit());
            if(!empty(inventory(station))||handler==null||handler.getSlots()!=1||!exactAbsorptionApi(source)
                ||!WorkshopSupplyCatalog.plain(unit)||!NativeWorkshopIsolation.isolatedFuel(level,f.station(),f.pylon(),0,unit))return null;
            int actual=mana(source);long elapsed=level.getGameTime()-f.started();
            if(f.phase()!=WorkshopFuel.Phase.SETTLED&&actual==f.initial()&&elapsed<=40
                &&ItemStack.matches(handler.getStackInSlot(0),unit))return WorkshopMotionPlan.Action.LOAD_CRYSTAL;
            if(empty(handler)&&elapsed>=19&&elapsed<=120&&actual>f.initial()&&actual<=10000
                &&(f.phase()!=WorkshopFuel.Phase.SETTLED||actual==f.charged()))return WorkshopMotionPlan.Action.CHARGED;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        return null;
    }
    private WorkshopFuelTransfer(){}
}

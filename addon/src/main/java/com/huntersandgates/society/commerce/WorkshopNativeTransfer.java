package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.NativeAnvilWorksite;
import com.huntersandgates.equipment.NativeStationWorkPlan;
import com.huntersandgates.equipment.NativeWorkshopIsolation;
import com.huntersandgates.society.SocietyServices;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.solocraft.entity.HunterEntity;

/**
 * Unscheduled native material staging and read-only recovery observation.
 * No direct recipe assembly, ticking, mana writes, output collection or
 * completion evidence. The native station owns actual processing.
 */
final class WorkshopNativeTransfer {
    enum Observation { UNAVAILABLE, UNCERTAIN, PROCESSING, READY, QUARANTINED }
    private static CompoundTag encode(ServerLevel level,ItemStack stack){
        return stack.isEmpty()?new CompoundTag():(CompoundTag)stack.save(level.registryAccess());
    }
    private static ItemStack decode(ServerLevel level,CompoundTag stack){
        return ItemStack.parseOptional(level.registryAccess(),stack);
    }
    private static WorkshopGuardedInventory inventory(BlockEntity station)throws ReflectiveOperationException{
        if(station==null)return null;
        var raw=station.getClass().getMethod("getItemHandler",Direction.class).invoke(station,(Object)null);
        return raw instanceof WorkshopGuardedInventory guarded?guarded:null;
    }
    private static int integer(Object object,String method)throws ReflectiveOperationException{
        return ((Number)object.getClass().getMethod(method).invoke(object)).intValue();
    }
    private static boolean layout(BlockEntity station,WorkshopGuardedInventory inventory,WorkshopTransfers.Transfer transfer)
            throws ReflectiveOperationException{
        return inventory!=null&&integer(station,"inputSlots")==2
            &&integer(station,"patternSlot")==transfer.patternSlot()&&integer(station,"outputSlot")==transfer.outputSlot()
            &&inventory.getSlots()<=16&&transfer.patternSlot()<inventory.getSlots()&&transfer.outputSlot()<inventory.getSlots()
            &&station.getClass().getMethod("mode").invoke(station) instanceof Enum<?> mode
            &&mode.name().equals(transfer.mode());
    }
    private static boolean exactInventory(ServerLevel level,WorkshopGuardedInventory inventory,
                                           WorkshopTransfers.Transfer transfer,boolean ready){
        for(int slot=0;slot<inventory.getSlots();slot++){
            CompoundTag expected=ready
                ?slot==transfer.outputSlot()?transfer.expectedOutput():slot==transfer.patternSlot()?transfer.pattern():new CompoundTag()
                :transfer.insertion(slot);
            if(!ItemStack.matches(inventory.getStackInSlot(slot),decode(level,expected)))return false;
        }
        return true;
    }
    /** Begin once; an interrupted intent never authorizes a retry or an original-stock refund. */
    static boolean stage(HunterEntity actor,WorkshopReservations.Job job){
        var plan=NpcWorkshopAdmission.revalidate(actor,job).orElse(null);
        if(plan==null||!(actor.level() instanceof ServerLevel level))return false;
        var server=level.getServer();var services=SocietyServices.state(server);
        if(services==null)return false;
        var state=services.commerce();var stage=plan.stage();
        var site=NativeAnvilWorksite.inspect(level,job.station(),plan).orElse(null);
        if(site==null||!job.pylon().equals(site.pylon()))return false;
        var station=WorkshopMachineCustody.anvil(level,job);
        try{
            var handler=inventory(station);if(handler==null)return false;
            var id=ResourceLocation.parse(stage.output());
            if(!BuiltInRegistries.ITEM.containsKey(id))return false;
            var transfer=new WorkshopTransfers.Transfer(job.id(),WorkshopTransfers.Phase.INTENT,level.getGameTime(),
                site.storedPylonMana(),stage.mana(),stage.time(),stage.mode(),site.patternSlot(),site.outputSlot(),
                plan.inputs().stream().map(stack->encode(level,stack)).toList(),encode(level,plan.pattern()),
                encode(level,new ItemStack(BuiltInRegistries.ITEM.get(id))));
            if(!layout(station,handler,transfer)||!WorkshopTransfers.begin(state,job,transfer))return false;
            // Dirty marking is a save request, not a cross-file atomic commit.
            // Both controller markers and the intent survive ordinary saves;
            // split-save mismatches remain denied and require reconciliation.
            SocietyServices.changed(server);
            if(!WorkshopMachineCustody.mark(level,state,job))return quarantine(level,state,job);
            for(int slot=0;slot<handler.getSlots();slot++){
                var expected=decode(level,transfer.insertion(slot));
                if(!expected.isEmpty()&&!handler.insertReserved(state,job,slot,expected))
                    return quarantine(level,state,job);
            }
            if(!exactInventory(level,handler,transfer,false)||!WorkshopTransfers.loaded(state,job.id()))
                return quarantine(level,state,job);
            SocietyServices.changed(server);return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){
            if(state.workshopTransfers.containsKey(job.id()))return quarantine(level,state,job);
            return false;
        }
    }
    private static boolean quarantine(ServerLevel level,CommerceState state,WorkshopReservations.Job job){
        WorkshopTransfers.quarantine(state,job.id());SocietyServices.changed(level.getServer());return false;
    }
    /**
     * Classify the actual machine after an ordinary tick or save/reload.
     * Unknown observations never grant output or replay staging. READY is
     * observation only, not a claim, and requires matching evidence on both
     * native controllers, exact recipe metadata, slots, clock and energy.
     */
    static Observation observe(ServerLevel level,WorkshopReservations.Job job){
        if(level==null||job==null||!level.getServer().isSameThread())return Observation.UNAVAILABLE;
        var services=SocietyServices.state(level.getServer());
        if(services==null)return Observation.UNAVAILABLE;
        var state=services.commerce();
        var transfer=state.workshopTransfers.get(job.id());
        if(transfer==null)return Observation.UNAVAILABLE;
        if(transfer.phase()==WorkshopTransfers.Phase.QUARANTINED)return Observation.QUARANTINED;
        if(transfer.phase()!=WorkshopTransfers.Phase.LOADED||!WorkshopReservations.currentOriginals(state,job))
            return Observation.UNCERTAIN;
        var station=WorkshopMachineCustody.anvil(level,job);var pylon=WorkshopMachineCustody.pylon(level,job);
        if(station==null||pylon==null)return Observation.UNAVAILABLE;
        if(!WorkshopMachineCustody.marked(level,job)||level.getGameTime()<transfer.started())return Observation.UNCERTAIN;
        var stage=NativeStationWorkPlan.requirements(ResourceLocation.parse(job.production().recipe())).orElse(null);
        if(stage==null||stage.mana()!=transfer.manaCost()||stage.time()!=transfer.duration()
                ||!stage.mode().equals(transfer.mode())||!stage.output().equals(job.production().item())
                ||!NativeWorkshopIsolation.isolated(level,job.station(),job.pylon(),0))return Observation.UNCERTAIN;
        try{
            var handler=inventory(station);
            if(!layout(station,handler,transfer))return Observation.UNCERTAIN;
            var spent=transfer.initialMana()-integer(pylon,"storedMana");
            if(spent<0||spent>transfer.manaCost())return Observation.UNCERTAIN;
            if(exactInventory(level,handler,transfer,true)){
                return spent==transfer.manaCost()&&level.getGameTime()-transfer.started()>=transfer.duration()-1L
                    ?Observation.READY:Observation.UNCERTAIN;
            }
            if(exactInventory(level,handler,transfer,false))return Observation.PROCESSING;
            return Observation.UNCERTAIN;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){return Observation.UNCERTAIN;}
    }
    private WorkshopNativeTransfer(){}
}

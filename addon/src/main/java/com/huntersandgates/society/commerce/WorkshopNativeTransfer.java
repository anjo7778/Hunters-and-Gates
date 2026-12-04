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
 * Unscheduled native material staging, recovery observation and collection.
 * No direct recipe assembly, forced ticking or mana writes. The native
 * station owns processing; settlement still requires durable reconciliation.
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
        return stageRevalidated(level,job,plan);
    }
    // Private lower boundary; production callers must pass fresh native admission.
    private static boolean stageRevalidated(ServerLevel level,WorkshopReservations.Job job,NativeStationWorkPlan.Plan plan){
        var server=level.getServer();var services=SocietyServices.state(server);
        if(services==null)return false;
        var state=services.commerce();var stage=plan.stage();
        if(!WorkshopReservations.currentOriginals(state,job)||state.workshopTransfers.containsKey(job.id())
                ||!stage.recipe().equals(job.production().recipe())||!stage.output().equals(job.production().item())
                ||!WorkshopMachineCustody.unmarkedLoaded(level,job)
                ||!NativeWorkshopIsolation.isolated(level,job.station(),job.pylon(),stage.mana()))return false;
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
            // Persist and read back the actual original locks before the first
            // physical write. A failed checkpoint never authorizes staging.
            if(!WorkshopSaveCheckpoint.society(level,state))return quarantine(level,state,job);
            if(!WorkshopMachineCustody.mark(level,state,job))return quarantine(level,state,job);
            var source=WorkshopMachineCustody.pylon(level,job);
            if(!WorkshopSaveCheckpoint.machines(level,station,source))return quarantine(level,state,job);
            for(int slot=0;slot<handler.getSlots();slot++){
                var expected=decode(level,transfer.insertion(slot));
                if(!expected.isEmpty()&&!handler.insertReserved(state,job,slot,expected))
                    return quarantine(level,state,job);
            }
            if(!exactInventory(level,handler,transfer,false)||!WorkshopMachineCustody.recordStaged(level,state,job)
                    ||!WorkshopSaveCheckpoint.machines(level,station,source)
                    ||!WorkshopTransfers.loaded(state,job.id()))return quarantine(level,state,job);
            return WorkshopSaveCheckpoint.society(level,state)||quarantine(level,state,job);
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
        return inspectPhysical(level,job,transfer);
    }
    private static Observation inspectPhysical(ServerLevel level,WorkshopReservations.Job job,WorkshopTransfers.Transfer transfer){
        var station=WorkshopMachineCustody.anvil(level,job);var pylon=WorkshopMachineCustody.pylon(level,job);
        if(station==null||pylon==null)return Observation.UNAVAILABLE;
        if(!WorkshopMachineCustody.staged(level,job)||WorkshopMachineCustody.hasCapture(level,job)
                ||level.getGameTime()<transfer.started())return Observation.UNCERTAIN;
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
    /** Recover a complete staged witness from an older society INTENT.
     * Never reinsert materials or infer staging from an empty machine. */
    static boolean recoverIntent(ServerLevel level,WorkshopReservations.Job job){
        if(level==null||job==null||!level.getServer().isSameThread())return false;
        var services=SocietyServices.state(level.getServer());if(services==null)return false;
        var state=services.commerce();var transfer=state.workshopTransfers.get(job.id());
        if(transfer==null||transfer.phase()!=WorkshopTransfers.Phase.INTENT
                ||!WorkshopReservations.currentOriginals(state,job))return false;
        var observation=inspectPhysical(level,job,transfer);
        if(observation!=Observation.PROCESSING&&observation!=Observation.READY)return false;
        if(!WorkshopSaveCheckpoint.machines(level,WorkshopMachineCustody.anvil(level,job),WorkshopMachineCustody.pylon(level,job))
                ||!WorkshopTransfers.loaded(state,job.id()))return false;
        return WorkshopSaveCheckpoint.society(level,state);
    }
    private static boolean empty(WorkshopGuardedInventory inventory){
        for(int slot=0;slot<inventory.getSlots();slot++)if(!inventory.getStackInSlot(slot).isEmpty())return false;
        return true;
    }
    /**
     * Unscheduled, one-shot collection of actual native output. A partial
     * extraction is quarantined, never replayed or refunded from previews.
     * The captured receipt is still unavailable to the market.
     */
    static boolean collect(ServerLevel level,WorkshopReservations.Job job){
        if(level==null||job==null||!level.getServer().isSameThread())return false;
        var server=level.getServer();var services=SocietyServices.state(server);
        if(services==null)return false;
        var state=services.commerce();var transfer=state.workshopTransfers.get(job.id());
        if(transfer==null||!WorkshopReservations.currentOriginals(state,job)
                ||(transfer.phase()!=WorkshopTransfers.Phase.LOADED&&transfer.phase()!=WorkshopTransfers.Phase.COLLECTING)
                ||inspectPhysical(level,job,transfer)!=Observation.READY)return false;
        var station=WorkshopMachineCustody.anvil(level,job);
        try{
            var handler=inventory(station);
            if(!layout(station,handler,transfer)||!exactInventory(level,handler,transfer,true)
                    ||!WorkshopCollection.capacity(state,job))return false;
            var expected=decode(level,transfer.expectedOutput());var pattern=decode(level,transfer.pattern());
            if(!ItemStack.matches(handler.extractItem(transfer.outputSlot(),expected.getCount(),true),expected)
                    ||!pattern.isEmpty()&&!ItemStack.matches(handler.extractItem(transfer.patternSlot(),pattern.getCount(),true),pattern))
                return false;
            if(transfer.phase()==WorkshopTransfers.Phase.LOADED&&!WorkshopCollection.begin(state,job))return false;
            // An interrupted COLLECTING phase may continue only with the
            // complete untouched native output and pattern still present,
            // no extraction receipt, and the same staged witness and mana.
            if(!WorkshopSaveCheckpoint.society(level,state))return quarantine(level,state,job);
            var actual=handler.extractReserved(state,job,transfer.outputSlot());
            if(!ItemStack.matches(actual,expected))return quarantine(level,state,job);
            var recovered=pattern.isEmpty()?ItemStack.EMPTY:handler.extractReserved(state,job,transfer.patternSlot());
            if(!ItemStack.matches(recovered,pattern)||!empty(handler))return quarantine(level,state,job);
            var receipt=new WorkshopCollection.Capture(job.id(),encode(level,actual),encode(level,recovered),level.getGameTime());
            if(!WorkshopMachineCustody.recordCapture(level,state,job,receipt))return quarantine(level,state,job);
            // First persist the actual extraction receipt and empty machine
            // together; an interrupted society capture can then be recovered
            // without recreating output from a recipe or unlocking originals.
            if(!WorkshopSaveCheckpoint.machines(level,station,WorkshopMachineCustody.pylon(level,job)))return false;
            if(!WorkshopCollection.capture(state,job,receipt))return false;
            return WorkshopSaveCheckpoint.society(level,state);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){
            var current=state.workshopTransfers.get(job.id());
            if(current!=null&&current.phase()==WorkshopTransfers.Phase.COLLECTING)return quarantine(level,state,job);
            return false;
        }
    }
    /**
     * Recover only a complete, actual machine-side extraction receipt.
     * A missing/partial/foreign receipt, occupied inventory, incorrect mana
     * or an unverified checkpoint never permits an extraction retry or refund.
     */
    static boolean recoverCapture(ServerLevel level,WorkshopReservations.Job job){
        if(level==null||job==null||!level.getServer().isSameThread())return false;
        var services=SocietyServices.state(level.getServer());if(services==null)return false;
        var state=services.commerce();var transfer=state.workshopTransfers.get(job.id());
        if(transfer==null||transfer.phase()!=WorkshopTransfers.Phase.COLLECTING
                ||!WorkshopReservations.currentOriginals(state,job)||!WorkshopMachineCustody.marked(level,job)
                ||!NativeWorkshopIsolation.isolated(level,job.station(),job.pylon(),0))return false;
        var receipt=WorkshopMachineCustody.captured(level,job);
        if(!WorkshopCollection.matches(transfer,receipt)||level.getGameTime()<receipt.collectedAt())return false;
        var station=WorkshopMachineCustody.anvil(level,job);var source=WorkshopMachineCustody.pylon(level,job);
        try{
            var handler=inventory(station);
            if(!layout(station,handler,transfer)||!empty(handler)
                    ||transfer.initialMana()-integer(source,"storedMana")!=transfer.manaCost()
                    ||!WorkshopSaveCheckpoint.machines(level,station,source)
                    ||!WorkshopCollection.capture(state,job,receipt))return false;
            return WorkshopSaveCheckpoint.society(level,state);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){return false;}
    }
    /**
     * Candidate settlement, deliberately not scheduled. Ordered checkpoints gate all physical writes.
     * The closed receipt and machine markers remain until checked reopening.
     */
    static boolean settleCaptured(ServerLevel level,WorkshopReservations.Job job,long cycle){
        if(level==null||job==null||!level.getServer().isSameThread())return false;
        var server=level.getServer();var services=SocietyServices.state(server);
        if(services==null)return false;
        var state=services.commerce();var transfer=state.workshopTransfers.get(job.id());
        var captured=state.workshopCaptures.get(job.id());
        if(transfer==null||transfer.phase()!=WorkshopTransfers.Phase.CAPTURED||captured==null
                ||level.getGameTime()<captured.collectedAt()||!captured.equals(WorkshopMachineCustody.captured(level,job))
                ||!WorkshopMachineCustody.marked(level,job)
                ||!WorkshopReservations.currentOriginals(state,job)
                ||!NativeWorkshopIsolation.isolated(level,job.station(),job.pylon(),0))return false;
        var station=WorkshopMachineCustody.anvil(level,job);var pylon=WorkshopMachineCustody.pylon(level,job);
        try{
            var handler=inventory(station);
            if(!layout(station,handler,transfer)||!empty(handler)
                    ||transfer.initialMana()-integer(pylon,"storedMana")!=transfer.manaCost())return false;
            if(!WorkshopSaveCheckpoint.machines(level,station,pylon)
                    ||!WorkshopSaveCheckpoint.society(level,state)
                    ||!WorkshopCollection.settle(state,job,cycle))return false;
            // Settled output and unused stock are still held, not tradeable.
            return WorkshopSaveCheckpoint.society(level,state);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){return false;}
    }
    /**
     * Repeatable cleanup of a previously settled, still-held site. An
     * interrupted marker removal is safe to recheck; a foreign marker,
     * nonempty machine, or failed persisted checkpoint denies release.
     */
    static boolean reopen(ServerLevel level,UUID jobId){
        if(level==null||jobId==null||!level.getServer().isSameThread())return false;
        var server=level.getServer();var services=SocietyServices.state(server);
        if(services==null)return false;
        var state=services.commerce();var receipt=state.workshopClosed.get(jobId);
        if(!WorkshopCollection.currentHeld(state,receipt))return false;
        var station=WorkshopMachineCustody.anvil(level,receipt.station());
        var pylon=WorkshopMachineCustody.pylon(level,receipt.pylon());
        if(!WorkshopMachineCustody.matchingOrAbsent(station,jobId)
                ||!WorkshopMachineCustody.matchingOrAbsent(pylon,jobId)
                ||!NativeWorkshopIsolation.isolated(level,receipt.station(),receipt.pylon(),0))return false;
        try{
            var handler=inventory(station);
            if(handler==null||!empty(handler)||integer(pylon,"storedMana")!=receipt.remainingMana())return false;
            if(!WorkshopSaveCheckpoint.society(level,state)
                    ||!WorkshopSaveCheckpoint.machines(level,station,pylon)
                    ||!WorkshopMachineCustody.clearSettled(level,state,receipt)
                    ||!WorkshopSaveCheckpoint.machines(level,station,pylon)
                    ||!WorkshopCollection.releaseSettled(state,receipt))return false;
            if(WorkshopSaveCheckpoint.society(level,state))return true;
            // Native server-thread call has not returned to market processing.
            // If final readback fails, re-hold exactly those unchanged lots.
            if(!WorkshopCollection.restoreHold(state,receipt))
                throw new IllegalStateException("Cannot restore unconfirmed workshop stock hold");
            SocietyServices.changed(server);return false;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){return false;}
    }
    /** Visual evidence only: actual occupied native inputs, exact finished
     * output, or completed extraction receipt. Elapsed time merely limits
     * repeated motion if a native machine stalls. */
    static WorkshopMotionPlan.Action presentation(ServerLevel level,WorkshopReservations.Job job){
        if(level==null||job==null||!level.getServer().isSameThread())return null;
        var services=SocietyServices.state(level.getServer());
        if(services==null)return null;
        var state=services.commerce();var transfer=state.workshopTransfers.get(job.id());
        if(transfer==null||!WorkshopReservations.currentOriginals(state,job))return null;
        if(transfer.phase()==WorkshopTransfers.Phase.LOADED){
            var observation=observe(level,job);
            if(observation==Observation.READY)return WorkshopMotionPlan.Action.INSPECT;
            if(observation==Observation.PROCESSING
                    &&WorkshopMotionPlan.processingWindow(transfer.started(),transfer.duration(),level.getGameTime()))
                return "SHAPING".equals(transfer.mode())?WorkshopMotionPlan.Action.SHAPE:WorkshopMotionPlan.Action.ASSEMBLE;
            return null;
        }
        if(transfer.phase()!=WorkshopTransfers.Phase.CAPTURED)return null;
        var receipt=state.workshopCaptures.get(job.id());
        if(receipt==null||!receipt.equals(WorkshopMachineCustody.captured(level,job))
                ||level.getGameTime()<receipt.collectedAt()
                ||level.getGameTime()-receipt.collectedAt()>100
                ||!NativeWorkshopIsolation.isolated(level,job.station(),job.pylon(),0))return null;
        try{
            var station=WorkshopMachineCustody.anvil(level,job);var pylon=WorkshopMachineCustody.pylon(level,job);
            var handler=inventory(station);
            return layout(station,handler,transfer)&&empty(handler)
                &&transfer.initialMana()-integer(pylon,"storedMana")==transfer.manaCost()
                ?WorkshopMotionPlan.Action.COLLECT:null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
    }
    private WorkshopNativeTransfer(){}
}

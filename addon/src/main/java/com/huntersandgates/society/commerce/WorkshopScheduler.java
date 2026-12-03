package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.NativeStationWorkPlan;
import com.huntersandgates.equipment.NativeWorkshopIsolation;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/**
 * Bounded experimental coordinator of the existing native transaction owners.
 * No forced chunk loads, fake players, synthetic fuel, direct assembly, or
 * repeat of an ambiguous transfer. Default-off until native qualification.
 */
public final class WorkshopScheduler {
    private static final int MAX_CANDIDATES=256, MAX_ACTIVE=4, MAX_RECIPE_PROBES=4;
    private static final long INTERVAL=100;
    private static final Map<MinecraftServer,Queue> QUEUES=new WeakHashMap<>();
    private static final class Queue {
        final LinkedHashSet<UUID> candidates=new LinkedHashSet<>();
        long next;
        int jobCursor,closedCursor,fuelCursor;
        boolean preferFuel=true;
        boolean preferExisting=true,preferClosed=true;
    }
    public static boolean enabled(){
        return Boolean.getBoolean("huntersgates.experimentalNativeWorkshops")
            &&ModList.get().isLoaded("hunter_society")&&ModList.get().isLoaded("slrforge");
    }
    /** Called from ordinary native entity ticks; keep IDs only, never load actors. */
    public static void offer(HunterEntity actor){
        if(!enabled()||!(actor.level() instanceof ServerLevel level)||level!=level.getServer().overworld()
                ||!level.getServer().isSameThread()||!actor.isAlive()||actor.isNoAi()||actor.getTarget()!=null)return;
        if(Math.floorMod(level.getGameTime()+actor.getUUID().hashCode(),40)!=0)return;
        if(NpcWorkshopAdmission.eligibleWorker(actor).isEmpty())return;
        var queue=QUEUES.computeIfAbsent(level.getServer(),ignored->new Queue());
        if(queue.candidates.size()<MAX_CANDIDATES)queue.candidates.add(actor.getUUID());
    }
    /** One bounded action per interval, in the native Society server tick. */
    public static void tick(MinecraftServer server,HunterSocietySavedData data,CommerceState state,long cycle){
        if(!enabled()||!server.isSameThread())return;
        var level=server.overworld();var queue=QUEUES.computeIfAbsent(server,ignored->new Queue());
        long now=level.getGameTime();
        if(now<queue.next)return;
        queue.next=now>Long.MAX_VALUE-INTERVAL?Long.MAX_VALUE:now+INTERVAL;
        boolean existing=!state.workshopJobs.isEmpty()||!state.workshopClosed.isEmpty()||!state.workshopFuel.isEmpty();
        boolean canStart=state.workshopJobs.size()+state.workshopClosed.size()+state.workshopFuel.size()<MAX_ACTIVE&&!queue.candidates.isEmpty();
        // Count attempts, not just successful actions. A false return can
        // still mean a checkpoint or a physical write was attempted.
        if(existing&&(queue.preferExisting||!canStart)){
            queue.preferExisting=false;
            advanceExisting(level,data,state,cycle,queue);
            return;
        }
        queue.preferExisting=true;
        if(canStart){
            var iterator=queue.candidates.iterator();var id=iterator.next();iterator.remove();
            if(level.getEntity(id) instanceof HunterEntity actor)start(level,state,actor);
        }
    }
    private static boolean advanceExisting(ServerLevel level,HunterSocietySavedData data,CommerceState state,long cycle,Queue queue){
        var closed=List.copyOf(state.workshopClosed.values());
        var jobs=List.copyOf(state.workshopJobs.values());
        var fuel=List.copyOf(state.workshopFuel.values());
        if(!fuel.isEmpty()&&(queue.preferFuel||closed.isEmpty()&&jobs.isEmpty())){
            queue.preferFuel=false;
            return WorkshopFuelTransfer.advance(level,fuel.get(Math.floorMod(queue.fuelCursor++,fuel.size())));
        }
        queue.preferFuel=true;
        // Rotate fairly between cleanup and active jobs; a failed cleanup
        // must not issue a second disk transaction in this same interval.
        if(!closed.isEmpty()&&(queue.preferClosed||jobs.isEmpty())){
            queue.preferClosed=false;
            var receipt=closed.get(Math.floorMod(queue.closedCursor++,closed.size()));
            return WorkshopNativeTransfer.reopen(level,receipt.job());
        }
        queue.preferClosed=true;
        if(jobs.isEmpty())return false;
        var job=jobs.get(Math.floorMod(queue.jobCursor++,jobs.size()));
        var transfer=state.workshopTransfers.get(job.id());
        if(transfer==null){
            var actor=level.getEntity(job.presence());
            if(actor instanceof HunterEntity hunter&&NpcWorkshopAdmission.revalidate(hunter,job).isPresent()){
                WorkshopNativeTransfer.stage(hunter,job);return true;
            }
            // No physical intent ever existed. Cancellation independently
            // checks that both real loaded controllers are unmarked.
            return NpcWorkshopAdmission.cancelBeforeTransfer(level.getServer(),job.id());
        }
        // Physical custody is no longer conditional on an NPC being loaded or
        // alive. Complete into that exact owner's estate, not a new recipient.
        return switch(transfer.phase()){
            case LOADED -> WorkshopNativeTransfer.observe(level,job)==WorkshopNativeTransfer.Observation.READY
                &&WorkshopNativeTransfer.collect(level,job);
            case COLLECTING -> WorkshopMachineCustody.hasCapture(level,job)
                ?WorkshopNativeTransfer.recoverCapture(level,job):WorkshopNativeTransfer.collect(level,job);
            case CAPTURED -> WorkshopNativeTransfer.settleCaptured(level,job,cycle);
            case INTENT -> WorkshopNativeTransfer.recoverIntent(level,job);
            case QUARANTINED -> false;
        };
    }
    private static boolean start(ServerLevel level,CommerceState state,HunterEntity actor){
        var identity=NpcWorkshopAdmission.eligibleWorker(actor).orElse(null);
        if(identity==null||WorkshopReservations.working(state,identity)||NpcRefining.working(state,identity)
                ||CommerceService.activeOrders(state,identity)>0)return false;
        var bay=NpcWorkshopAdmission.assignedBay(actor).orElse(null);if(bay==null)return false;
        var site=bay.station();var pylon=bay.pylon();
        if(actor.distanceToSqr(site.getX()+.5,site.getY()+.5,site.getZ()+.5)>25D
                ||actor.distanceToSqr(pylon.getX()+.5,pylon.getY()+.5,pylon.getZ()+.5)>25D){
            var target=bay.approach();
            if(actor.getNavigation().isDone()&&NpcWorkshopAdmission.CityAccess.proof(level,bay,target,false)
                    &&NpcWorkshopAdmission.CityAccess.proof(level,bay,target.above(),false)
                    &&level.getBlockState(target).isAir()&&level.getBlockState(target.above()).isAir()){
                actor.getNavigation().moveTo(target.getX()+.5,target.getY(),target.getZ()+.5,1D);
                return true;
            }
            return false;
        }
        if(!WorkshopCityFurnishing.installed(level,state,bay)){
            // Installation itself may write a durable intent even when it fails.
            // Do not start another physical transaction in this pass.
            return WorkshopCityFurnishing.readyOrInstall(level,state,bay);
        }
        if(WorkshopAccess.denies(level,site,false)||WorkshopAccess.denies(level,pylon,false))return false;
        var counts=new HashMap<String,Integer>();
        for(var lot:state.lots.values())if(NpcWorkshopAdmission.available(lot,Owner.hunter(identity),bay.workplace().country())){
            var item=ItemStack.parseOptional(level.registryAccess(),lot.stack);
            if(item.isEmpty()||item.getCount()>item.getMaxStackSize()
                    ||!ItemStack.matches(item.copyWithCount(1),new ItemStack(item.getItem())))continue;
            counts.merge(BuiltInRegistries.ITEM.getKey(item.getItem()).toString(),item.getCount(),Integer::sum);
        }
        var station=WorkshopMachineCustody.anvil(level,site);if(station==null)return false;
        try{
            var raw=station.getClass().getMethod("getItemHandler",Direction.class).invoke(station,(Object)null);
            if(!(raw instanceof WorkshopGuardedInventory handler))return false;
            for(int slot=0;slot<handler.getSlots();slot++)if(!handler.getStackInSlot(slot).isEmpty())return false;
            String mode=((Enum<?>)station.getClass().getMethod("mode").invoke(station)).name();
            var stages=WorkshopRecipeSelection.affordableStages(counts,mode);
            int probes=0;
            for(var stage:stages){
                if(probes++>=MAX_RECIPE_PROBES)break;
                if(!NativeWorkshopIsolation.isolated(level,site,pylon,stage.mana()))continue;
                if(!stage.mode().equals(mode)){
                    if(!Boolean.TRUE.equals(station.getClass().getMethod("canSwitchMode").invoke(station))
                        ||!Boolean.TRUE.equals(station.getClass().getMethod("cycleMode").invoke(station)))return false;
                    station.setChanged();
                    // Mode selection is a real native operation; re-enter
                    // the full admission on a later bounded scheduler pass.
                    return true;
                }
                var job=NpcWorkshopAdmission.reserveBeforeTransfer(actor,site,ResourceLocation.parse(stage.recipe())).orElse(null);
                if(job!=null)return true;
            }
            // Only after all probed currently-powered options fail, attempt
            // one fully supplied recipe's separate durable fuel transaction.
            if(NativeWorkshopIsolation.isolated(level,site,pylon,0)){
                var source=WorkshopMachineCustody.pylon(level,pylon);
                int available=((Number)source.getClass().getMethod("storedMana").invoke(source)).intValue();
                var profile=SocietyServices.nativeData(level.getServer()).getHunterProfile(identity);
                if(profile!=null)for(var stage:stages){
                    if(stage.mana()<=available||!NpcWorkshopSupply.qualified(profile,stage))continue;
                    int needed=WorkshopSupplySelection.needs(stage,true).getOrDefault(com.huntersandgates.equipment.WorkshopSupplyCatalog.FUEL,0);
                    if(counts.getOrDefault(com.huntersandgates.equipment.WorkshopSupplyCatalog.FUEL,0)<needed)continue;
                    return WorkshopFuelTransfer.start(actor,bay,stage);
                }
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){return false;}
        return false;
    }
    private WorkshopScheduler(){}
}

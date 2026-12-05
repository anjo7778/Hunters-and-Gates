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
 * Bounded coordinator of the existing native transaction owners.
 * No forced chunk loads, fake players, synthetic fuel, direct assembly, or
 * repeat of an ambiguous transfer. Both native owners are required; the legacy
 * JVM property remains an explicit operator opt-out.
 */
public final class WorkshopScheduler {
    private static final int MAX_CANDIDATES=256, MAX_ACTIVE=4, MAX_RECIPE_PROBES=4;
    private static final long INTERVAL=100;
    private static final Map<MinecraftServer,Queue> QUEUES=new WeakHashMap<>();
    private static final class Queue {
        final LinkedHashSet<UUID> candidates=new LinkedHashSet<>();
        final WorkshopProbeCursor.Pool recipes=new WorkshopProbeCursor.Pool(MAX_CANDIDATES);
        final WorkshopProbeCursor.Pool supplies=new WorkshopProbeCursor.Pool(MAX_CANDIDATES);
        long next;
        int jobCursor,closedCursor,fuelCursor;
        boolean preferFuel=true;
        boolean preferExisting=true,preferClosed=true;
    }
    public static boolean enabled(){
        return Boolean.parseBoolean(System.getProperty("huntersgates.experimentalNativeWorkshops", "true"))
            &&ModList.get().isLoaded("hunter_society")&&ModList.get().isLoaded("slrforge");
    }
    /** Called by the city deed owner immediately before a paid workshop sale.
     * Does not start manufacturing, move funds, or load chunks. */
    public static boolean mayTransferCityWorkshop(MinecraftServer server,String facility){
        if(server==null||facility==null||!server.isSameThread())return false;
        if(!ModList.get().isLoaded("hunter_society"))return false;
        var services=SocietyServices.state(server);
        return services!=null&&WorkshopCityFurnishing.canTransfer(server.overworld(),services.commerce(),facility);
    }
    static WorkshopProbeCursor supplyCursor(MinecraftServer server,UUID hunter){
        return QUEUES.computeIfAbsent(server,ignored->new Queue()).supplies.forWorker(hunter);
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
        boolean open=com.huntersandgates.evolution.time.CalendarPreferencesServer.opening(level.getServer(),bay.workplace().country(),
                com.huntersandgates.evolution.time.CalendarPreferences.Service.WORKSHOPS).open();
        var furnishing=state.workshopFurnishings.get(bay.workplace().facility());
        // An already authorized original installation may need its existing
        // marker/physical/save recovery. It creates no replacement machines.
        if(!open&&(furnishing==null||furnishing.complete()))return false;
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
        if(!open)return false;
        if(WorkshopAccess.denies(level,site,false)||WorkshopAccess.denies(level,pylon,false))return false;
        var counts=new HashMap<String,Integer>();
        var owned=new ArrayList<ItemStack>();
        for(var lot:state.lots.values())if(NpcWorkshopAdmission.available(lot,Owner.hunter(identity),bay.workplace().country())){
            var item=ItemStack.parseOptional(level.registryAccess(),lot.stack);
            if(!com.huntersandgates.equipment.WorkshopSupplyCatalog.plain(item))continue;
            owned.add(item);
            counts.merge(BuiltInRegistries.ITEM.getKey(item.getItem()).toString(),item.getCount(),Integer::sum);
        }
        var station=WorkshopMachineCustody.anvil(level,site);if(station==null)return false;
        try{
            var raw=station.getClass().getMethod("getItemHandler",Direction.class).invoke(station,(Object)null);
            if(!(raw instanceof WorkshopGuardedInventory handler))return false;
            for(int slot=0;slot<handler.getSlots();slot++)if(!handler.getStackInSlot(slot).isEmpty())return false;
            String mode=((Enum<?>)station.getClass().getMethod("mode").invoke(station)).name();
            if(!NativeWorkshopIsolation.isolated(level,site,pylon,0))return false;
            var source=WorkshopMachineCustody.pylon(level,pylon);
            if(source==null)return false;
            int available=((Number)source.getClass().getMethod("storedMana").invoke(source)).intValue();
            var data=SocietyServices.nativeData(level.getServer());
            var profile=data.getHunterProfile(identity);
            if(profile==null)return false;
            String fuel=com.huntersandgates.equipment.WorkshopSupplyCatalog.FUEL;
            // Qualification and an additional fuel unit are prerequisites,
            // not unsuccessful native probes. Prefer powered work initially,
            // then rotate through all feasible candidates across later passes.
            var stages=WorkshopRecipeSelection.affordableStages(counts,mode).stream()
                .filter(stage->NpcWorkshopSupply.qualified(profile,stage))
                .filter(stage->stage.mana()<=available||counts.getOrDefault(fuel,0)>=
                    WorkshopSupplySelection.needs(stage,true).getOrDefault(fuel,0))
                .sorted(Comparator.comparing(stage->stage.mana()>available)).toList();
            var cursor=QUEUES.computeIfAbsent(level.getServer(),ignored->new Queue()).recipes.forWorker(identity);
            for(var stage:cursor.window(stages,NativeStationWorkPlan.Stage::recipe,MAX_RECIPE_PROBES)){
                cursor.examined(stage.recipe());
                if(stage.mana()>available){
                    if(!NpcWorkshopSupply.validOwnedPlan(level,data,state,profile,stage,owned,true))continue;
                    // The transaction may have written a durable intent even
                    // on failure. Never fall through to another attempt.
                    return WorkshopFuelTransfer.start(actor,bay,stage);
                }
                if(!stage.mode().equals(mode)){
                    if(!NpcWorkshopSupply.validOwnedPlan(level,data,state,profile,stage,owned,false))continue;
                    if(!Boolean.TRUE.equals(station.getClass().getMethod("canSwitchMode").invoke(station))
                        ||!Boolean.TRUE.equals(station.getClass().getMethod("cycleMode").invoke(station)))return false;
                    station.setChanged();
                    cursor.modeChanged(stage.recipe());
                    // The next visit freshly validates this target before
                    // considering another mode change or a different recipe.
                    return true;
                }
                long before=state.changes();
                var job=NpcWorkshopAdmission.reserveBeforeTransfer(actor,site,ResourceLocation.parse(stage.recipe())).orElse(null);
                if(job!=null)return true;
                if(state.changes()!=before)return false;
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){return false;}
        return false;
    }
    private WorkshopScheduler(){}
}

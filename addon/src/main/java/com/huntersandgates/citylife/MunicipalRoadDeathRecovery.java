package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.citylife.MunicipalRoadRecoveryState.Stack;
import com.huntersandgates.citylife.MunicipalRoadRecoveryState.Drop;
import com.huntersandgates.citylife.MunicipalRoadRecoveryState.Kind;
import com.huntersandgates.society.SocietyServices;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** Actual native paid-road casualty custody, never a cold health heuristic.
 * The original repair job alone owns pending stacks and native drop receipts. */
public final class MunicipalRoadDeathRecovery {
    private record Pending(CityLifeState state,Civilian person,RepairJob job,Villager body,LivingDeathEvent event,long tick,RepairCargo conduit,RepairCargo cover){}
    private static final Map<ServerLevel,Map<UUID,Pending>> PENDING=new WeakHashMap<>();
    // A native inventory callback may finish an actual death while its
    // caller still owns the reconstruction transaction. Only the exact
    // admitted handoff may defer that already-observed die TAIL; no other
    // body, event, job or later tick gains death authority from this scope.
    private record Handoff(CityLifeState state,RepairJob job,Villager body,long tick){}
    private static final Map<ServerLevel,Handoff> HANDOFF=new WeakHashMap<>();
    private static final Map<ServerLevel,Pending> COMMITTED_HANDOFF=new WeakHashMap<>();
    private static final Map<ServerLevel,Long> LAST=new WeakHashMap<>();
    private static final Map<ServerLevel,Integer> NEXT=new WeakHashMap<>();
    private MunicipalRoadDeathRecovery(){}
    private static RepairJob original(ServerLevel level,CityLifeState state,Civilian person,Villager body){
        if(state==null||person==null||!level.getServer().isSameThread()
                ||!level.dimension().equals(Level.OVERWORLD)||level.getEntity(person.id)!=body
                ||!body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                ||!body.getPersistentData().hasUUID(CityLifeService.ROAD_WORK_BODY))return null;
        var job=state.repairs.get(body.getPersistentData().getUUID(CityLifeService.ROAD_WORK_BODY));var a=job==null?null:job.roadAccess;
        var handoff=HANDOFF.get(level);
        boolean exactHandoff=handoff!=null&&handoff.state==state&&handoff.job==job
                &&handoff.body==body&&handoff.tick==level.getGameTime();
        return a!=null&&(!(state.reconstructionCommit||job.writing)||exactHandoff)
                &&(a.recovery==null||person.id.equals(a.recovery.successor))&&!a.uncertain&&!job.complete()
                &&person.id.equals(a.carrier)&&person.id.equals(job.repairWorker)&&a.coverUnsettled==null
                &&(job.repairCargo==null||person.id.equals(job.repairCargo.carrier()))
                &&(a.coverCargo==null||person.id.equals(a.coverCargo.carrier()))
                &&MunicipalDistributionServer.matchesRoadWorksite(level,state,job.conduitSite)?job:null;
    }
    static boolean deferLethalDamage(LivingEntity entity){
        if(!(entity instanceof Villager body)||body.getHealth()>0||!(body.level() instanceof ServerLevel level))return false;
        var state=CityLifeService.state(level.getServer());var person=state==null?null:state.civilian(body.getUUID());
        return original(level,state,person,body)!=null;
    }
    static boolean observeDeath(LivingDeathEvent event){
        if(!(event.getEntity() instanceof Villager body)||!(body.level() instanceof ServerLevel level))return false;
        var state=CityLifeService.state(level.getServer());var person=state==null?null:state.civilian(body.getUUID());
        var job=original(level,state,person,body);if(job==null)return false;
        var pending=PENDING.computeIfAbsent(level,k->new LinkedHashMap<>());if(pending.size()>=256&&!pending.containsKey(person.id))return false;
        pending.put(person.id,new Pending(state,person,job,body,event,level.getGameTime(),job.repairCargo,job.roadAccess.coverCargo));return true;
    }
    private static boolean bound(ServerLevel level,Pending p){
        return p!=null&&CityLifeService.state(level.getServer())==p.state&&p.state.civilian(p.person.id)==p.person
                &&p.state.repairs.get(p.job.id)==p.job&&original(level,p.state,p.person,p.body)==p.job
                &&p.event.getEntity()==p.body&&!p.event.isCanceled()&&p.body.getHealth()<=0
                &&p.job.repairCargo==p.conduit&&p.job.roadAccess.coverCargo==p.cover;
    }
    /** Called only by the actual native equipment-drop query. Keep this
     * exact real lease equipped until its observed death reaches die TAIL. */
    public static boolean retainsLeasedTool(Mob mob,EquipmentSlot slot){
        if(slot!=EquipmentSlot.MAINHAND||!(mob instanceof Villager body)||!(body.level() instanceof ServerLevel level))return false;
        var all=PENDING.get(level);var p=all==null?null:all.get(body.getUUID());
        return bound(level,p)&&p.body==body&&p.job.roadAccess.tool!=null
                &&MunicipalRoadTool.ownership(body.getMainHandItem()).filter(p.job.roadAccess.tool::equals).isPresent();
    }
    /** Actual final native die return, never the canceled early return. */
    public static void nativeDeathCommitted(LivingEntity entity){
        if(!(entity instanceof Villager body)||!(body.level() instanceof ServerLevel level))return;
        var all=PENDING.get(level);var p=all==null?null:all.get(body.getUUID());
        if(!bound(level,p)||p.body!=body||body.getPose()!=Pose.DYING||level.getGameTime()!=p.tick)return;
        var handoff=HANDOFF.get(level);
        if(handoff!=null&&handoff.state==p.state&&handoff.job==p.job&&handoff.body==body
                &&handoff.tick==p.tick&&(p.state.reconstructionCommit||p.job.writing)){
            // Cancellation has already been resolved by the actual native
            // die TAIL. Mark the biography now; the unfinished outer native
            // inventory write remains the sole physical item owner.
            CityLifeService.injured(level,body);COMMITTED_HANDOFF.put(level,p);return;
        }
        var a=p.job.roadAccess;var owner=new MunicipalRoadMaterial.Owner(p.job.id,p.state.infrastructureFingerprint());
        var items=new ArrayList<Stack>();var slots=new ArrayList<Integer>();
        for(int i=0;i<body.getInventory().getContainerSize();i++){
            var actual=body.getInventory().getItem(i);
            if(MunicipalRoadMaterial.ownership(actual).filter(owner::equals).isEmpty())continue;
            String item=BuiltInRegistries.ITEM.getKey(actual.getItem()).toString();
            if(a.parts.stream().noneMatch(part->part.material()&&part.item().equals(item)))return;
            items.add(new Stack(Kind.MATERIAL,item,actual.getCount(),0));slots.add(i);
        }
        var hand=body.getMainHandItem();boolean tool=a.tool!=null&&MunicipalRoadTool.ownership(hand).filter(a.tool::equals).isPresent();
        if(tool)items.add(new Stack(Kind.TOOL,"minecraft:iron_pickaxe",1,hand.getDamageValue()));
        if(p.conduit!=null)items.add(new Stack(Kind.CONDUIT,p.conduit.item(),1,0));
        if(p.cover!=null)items.add(new Stack(Kind.COVER,p.cover.item(),1,0));
        if(items.size()>11)return;
        // A second actual death keeps every still-published native identity.
        // Pending older goods keep their original death pose, rather than
        // following the new carrier or becoming a new publication receipt.
        var older=a.recovery;var prior=new ArrayList<Stack>();var drops=new ArrayList<Drop>();
        if(older!=null){
            var origin=new MunicipalRoadRecoveryState.Origin(older.x,older.y,older.z);
            older.pending.forEach(saved->prior.add(saved.at(origin)));drops.addAll(older.drops);
        }
        var combined=new ArrayList<>(prior);combined.addAll(items);drops.forEach(drop->combined.add(drop.stack()));
        if(combined.size()>MunicipalRoadRecoveryState.MAX_STACKS
                ||combined.stream().filter(s->s.kind()==Kind.TOOL).count()>1
                ||combined.stream().filter(s->s.kind()==Kind.MATERIAL).mapToInt(Stack::count).sum()>MunicipalRoadRecoveryState.MAX_MATERIALS)return;
        var escrow=new MunicipalRoadRecoveryState(p.person.id,level.dimension().location().toString(),body.getX(),body.getY(),body.getZ(),prior,drops,null);
        escrow.unpaidConduit=p.conduit!=null?p.conduit:older==null?null:older.unpaidConduit;
        escrow.unpaidCover=p.cover!=null?p.cover:older==null?null:older.unpaidCover;
        p.state.reconstructionCommit=true;
        try{
            a.recovery=escrow;jobCargoToEscrow(p,escrow);
            for(int n=0;n<slots.size();n++){
                var actual=body.getInventory().removeItemNoUpdate(slots.get(n));
                escrow.pending.add(items.get(n));actual.setCount(0);
            }
            if(tool){
                // The real stack is consumed into its exact canonical escrow;
                // no equipment setter or native loot copy can publish it too.
                var actual=hand.split(1);escrow.pending.add(items.stream().filter(saved->saved.kind()==Kind.TOOL).findFirst().orElseThrow());actual.setCount(0);
                body.setDropChance(EquipmentSlot.MAINHAND,Float.intBitsToFloat(a.tool.dropChanceBits()));
            }
            CityLifeService.injured(level,body);CityRepairCrew.release(level,p.state,p.job);
            escrow.validate(p.state,p.job);changed(level,p.state);all.remove(p.person.id);
        }finally{p.state.reconstructionCommit=false;}
        // A real successor owns this recovery duty before any item spawn.
        // Its actual native view then survives an ordinary stop even while
        // original custody remains in pending escrow. This grants no item,
        // arrival, payment or work progress.
        if(a.recovery==escrow&&CityLifeService.state(level.getServer())==p.state)CityRepairCrew.reserveRoadRecovery(level,p.state,p.job);
    }
    /** Original advance finally calls this only after releasing its guard.
     * Admission still requires the exact event, same tick and current owners;
     * a late health scan never creates this committed-death token. */
    static void finishCommittedHandoff(ServerLevel level,CityLifeState state){
        var pending=COMMITTED_HANDOFF.get(level);
        if(pending==null||pending.state!=state||state.reconstructionCommit||pending.job.writing)return;
        COMMITTED_HANDOFF.remove(level);
        if(pending.tick==level.getGameTime()&&bound(level,pending))nativeDeathCommitted(pending.body);
        else if(CityLifeService.state(level.getServer())==state&&state.repairs.get(pending.job.id)==pending.job){
            pending.job.roadAccess.uncertain=true;changed(level,state);
        }
    }
    private static void jobCargoToEscrow(Pending p,MunicipalRoadRecoveryState escrow){
        if(p.conduit!=null){p.job.repairCargo=null;escrow.pending.add(new Stack(Kind.CONDUIT,p.conduit.item(),1,0));}
        if(p.cover!=null){p.job.roadAccess.coverCargo=null;escrow.pending.add(new Stack(Kind.COVER,p.cover.item(),1,0));}
    }
    static void flush(ServerLevel level,CityLifeState state){
        if(state==null||state.reconstructionCommit||!level.getServer().isSameThread()||CityLifeService.state(level.getServer())!=state
                ||LAST.getOrDefault(level,Long.MIN_VALUE)==level.getGameTime())return;
        LAST.put(level,level.getGameTime());
        var observed=PENDING.get(level);
        if(observed!=null)observed.entrySet().removeIf(e->level.getGameTime()>e.getValue().tick||e.getValue().state!=state);
        var jobs=state.repairs.values().stream().filter(job->job.roadAccess!=null&&job.roadAccess.recovery!=null).toList();
        if(jobs.isEmpty()){NEXT.remove(level);return;}
        int start=Math.floorMod(NEXT.getOrDefault(level,0),jobs.size()),count=Math.min(16,jobs.size());
        NEXT.put(level,(start+count)%jobs.size());
        for(int index=0;index<count;index++){
            if(CityLifeService.state(level.getServer())!=state)return;
            var job=jobs.get((start+index)%jobs.size());var recovery=job.roadAccess.recovery;
            if(recovery==null||state.repairs.get(job.id)!=job)continue;
            if(recovery.successor==null&&(!recovery.pending.isEmpty()||available(level,state,job)))CityRepairCrew.reserveRoadRecovery(level,state,job);
            if(!recovery.pending.isEmpty())publish(level,state,job);
        }
    }
    private static ItemStack stack(CityLifeState state,RepairJob job,Stack saved){
        var result=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(saved.item())),saved.count());
        if(saved.kind()==Kind.TOOL){result.setDamageValue(saved.damage());MunicipalRoadTool.mark(result,job.roadAccess.tool);}
        else MunicipalRoadMaterial.mark(result,new MunicipalRoadMaterial.Owner(job.id,state.infrastructureFingerprint()));
        return result;
    }
    private static void publish(ServerLevel level,CityLifeState state,RepairJob job){
        var recovery=job.roadAccess.recovery;if(recovery.pending.isEmpty())return;
        var saved=recovery.pending.getFirst();var origin=saved.origin()==null
                ?new MunicipalRoadRecoveryState.Origin(recovery.x,recovery.y,recovery.z):saved.origin();
        var position=BlockPos.containing(origin.x(),origin.y(),origin.z());
        if(!level.hasChunkAt(position)||!level.getWorldBorder().isWithinBounds(position))return;
        var drop=new ItemEntity(level,origin.x(),origin.y(),origin.z(),stack(state,job,saved));
        drop.setUnlimitedLifetime();drop.setDefaultPickUpDelay();
        var receipt=new Drop(drop.getUUID(),saved);state.reconstructionCommit=true;
        try{
            recovery.pending.removeFirst();recovery.drops.add(receipt);boolean added=false;
            try{added=level.addFreshEntity(drop);}
            finally{
                if(!added&&level.getEntity(drop.getUUID())!=drop){recovery.drops.remove(receipt);recovery.pending.addFirst(saved);}
                changed(level,state);
            }
        }finally{state.reconstructionCommit=false;}
    }
    private static boolean matches(CityLifeState state,RepairJob job,ItemStack actual,Stack expected){
        if(actual.isEmpty()||actual.getCount()!=expected.count()||actual.getDamageValue()!=expected.damage()
                ||!BuiltInRegistries.ITEM.getKey(actual.getItem()).toString().equals(expected.item()))return false;
        return expected.kind()==Kind.TOOL?job.roadAccess.tool!=null&&MunicipalRoadTool.ownership(actual).filter(job.roadAccess.tool::equals).isPresent()
                :MunicipalRoadMaterial.ownership(actual).filter(new MunicipalRoadMaterial.Owner(job.id,state.infrastructureFingerprint())::equals).isPresent();
    }
    private static boolean available(ServerLevel level,CityLifeState state,RepairJob job){
        var r=job.roadAccess.recovery;if(r==null||!r.pending.isEmpty())return false;
        for(var receipt:r.drops){
            if(!(level.getEntity(receipt.entity()) instanceof ItemEntity drop)||drop.isRemoved()
                    ||!level.hasChunkAt(drop.blockPosition())||!matches(state,job,drop.getItem(),receipt.stack()))return false;
        }
        return true;
    }
    static boolean duty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        var r=job.roadAccess.recovery;if(r==null)return false;
        if(!worker.id.equals(r.successor))return true;
        if(!r.pending.isEmpty())return true; // Publication grants no arrival or free itinerary.
        var body=CityLifeService.transitBody(level,worker.id);var drop=body==null?null:next(level,state,job,body);if(drop==null)return true;
        String destination=recoveryFacility(level,state,job,drop);
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(worker.trip==null&&worker.destination.isEmpty()&&worker.location.equals(destination))worker.routine=Routine.WORKING;
        else if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,destination);}
        return true;
    }
    private static ItemEntity next(ServerLevel level,CityLifeState state,RepairJob job,Villager body){
        var r=job.roadAccess.recovery;
        if(r==null||!body.getUUID().equals(r.successor)||!r.pending.isEmpty())return null;
        return r.drops.stream().map(receipt->level.getEntity(receipt.entity())).filter(e->e instanceof ItemEntity).map(e->(ItemEntity)e)
                .filter(e->!e.isRemoved()&&level.hasChunkAt(e.blockPosition()))
                .min(Comparator.comparingDouble(e->body.distanceToSqr(e))).orElse(null);
    }
    private static String recoveryFacility(ServerLevel level,CityLifeState state,RepairJob job,ItemEntity drop){
        var source=CityRepairProcurement.supplier(level,state,job.facility);
        return source!=null&&source.usableBounds().contains(drop.position())?source.id():job.facility;
    }
    static boolean navigate(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,Villager body){
        var drop=next(level,state,job,body);if(drop==null)return true;
        String destination=recoveryFacility(level,state,job,drop);
        if(worker.trip!=null||!worker.destination.isEmpty()||!worker.location.equals(destination))return true;
        if(!destination.equals(job.facility)){
            var source=CityRepairProcurement.supplier(level,state,job.facility);
            return source!=null&&CityRepairCrew.navigate(level,worker,body,source,drop.blockPosition());
        }
        return MunicipalRoadWork.navigateTarget(level,state,job,worker,body,drop.blockPosition());
    }
    static void collect(ServerLevel level,CityLifeState state,RepairJob job){
        var a=job.roadAccess;var r=a.recovery;if(r==null||r.successor==null||!r.pending.isEmpty()||!state.reconstructionCommit||job.writing||a.uncertain
                ||CityLifeService.state(level.getServer())!=state||state.repairs.get(job.id)!=job)return;
        var worker=state.civilian(r.successor);var body=CityLifeService.transitBody(level,r.successor);
        if(worker==null||body==null||!body.isAlive()||body.isPassenger()||!CityRepairCrew.ownsRoadIntent(level,state,job,worker)
                ||worker.trip!=null||!worker.destination.isEmpty()||worker.routine!=Routine.WORKING
                ||!body.getPersistentData().hasUUID(CityLifeService.ROAD_WORK_BODY)
                ||!job.id.equals(body.getPersistentData().getUUID(CityLifeService.ROAD_WORK_BODY)))return;
        if(r.empty()){a.recovery=null;changed(level,state);return;}
        var drop=next(level,state,job,body);if(drop==null||!worker.location.equals(recoveryFacility(level,state,job,drop)))return;
        var source=CityRepairProcurement.supplier(level,state,job.facility);
        boolean atSource=source!=null&&source.id().equals(recoveryFacility(level,state,job,drop));
        // The actual workshop belongs to the original building attendance
        // owner; it cannot possess a surveyed public road-surface proof.
        if(atSource?!CityRepairCrew.present(level,body,source,drop.blockPosition()):!MunicipalRoadWork.attended(level,body,drop.blockPosition()))return;
        var receipt=r.drops.stream().filter(d->d.entity().equals(drop.getUUID())).findFirst().orElse(null);
        if(receipt==null||!matches(state,job,drop.getItem(),receipt.stack()))return;
        var saved=receipt.stack();
        if(saved.kind()==Kind.CONDUIT||saved.kind()==Kind.COVER){collectUnpaid(level,state,job,r,receipt,drop,worker);return;}
        if(saved.kind()==Kind.TOOL&&!body.getMainHandItem().isEmpty())return;
        MunicipalRoadTool.Lease returning=null;
        if(saved.kind()==Kind.TOOL){
            var chances=body.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getList("HandDropChances",net.minecraft.nbt.Tag.TAG_FLOAT);
            if(chances.size()!=2||!Float.isFinite(chances.getFloat(0)))return;
            var previous=a.tool;
            returning=new MunicipalRoadTool.Lease(previous.infrastructure(),previous.supplier(),previous.propertyVersion(),previous.id(),Float.floatToRawIntBits(chances.getFloat(0)));
        }
        var owner=new MunicipalRoadMaterial.Owner(job.id,state.infrastructureFingerprint());var item=drop.getItem().getItem();
        int before=MunicipalRoadMaterial.count(body.getInventory(),owner,item);
        if(HANDOFF.containsKey(level)||COMMITTED_HANDOFF.containsKey(level))return;
        var handoff=new Handoff(state,job,body,level.getGameTime());
        HANDOFF.put(level,handoff);
        var actual=drop.getItem();job.writing=true;
        try{
            r.drops.remove(receipt);drop.setItem(ItemStack.EMPTY);boolean accepted=false;
            try{
                if(saved.kind()==Kind.TOOL){body.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,actual);body.setGuaranteedDrop(EquipmentSlot.MAINHAND);}
                else MunicipalRoadMaterial.put(body.getInventory(),actual,owner);
            }finally{
                if(saved.kind()==Kind.TOOL)accepted=body.getMainHandItem()==actual&&matches(state,job,actual,saved);
                else accepted=actual.isEmpty()&&MunicipalRoadMaterial.count(body.getInventory(),owner,item)==before+saved.count();
                if(accepted){
                    if(returning!=null&&!returning.equals(a.tool)){
                        // Same real tool, wear, supplier and lease ID. The
                        // successor's own original equipment setting must be
                        // restored when this physical stack returns to stock.
                        if(MunicipalRoadTool.release(actual,a.tool)){
                            MunicipalRoadTool.mark(actual,returning);a.tool=returning;
                        }else a.uncertain=true;
                    }
                    drop.discard();
                }
                else if(saved.kind()==Kind.TOOL&&body.getMainHandItem().isEmpty()&&matches(state,job,actual,saved)
                        &&level.getEntity(drop.getUUID())==drop&&!drop.isRemoved()&&drop.getItem().isEmpty()){
                    drop.setItem(actual);r.drops.add(receipt);
                }
                else if(!actual.isEmpty()&&level.getEntity(drop.getUUID())==drop&&!drop.isRemoved()&&drop.getItem().isEmpty()
                        &&saved.kind()==Kind.MATERIAL&&MunicipalRoadMaterial.count(body.getInventory(),owner,item)+actual.getCount()==before+saved.count()){
                    drop.setItem(actual);r.drops.add(new Drop(receipt.entity(),new Stack(saved.kind(),saved.item(),actual.getCount(),saved.damage(),saved.origin())));
                }else{a.uncertain=true;r.drops.add(receipt);}
                if(r.empty()&&!a.uncertain)a.recovery=null;
                changed(level,state);
            }
        }finally{job.writing=false;HANDOFF.remove(level,handoff);}
    }
    private static void collectUnpaid(ServerLevel level,CityLifeState state,RepairJob job,MunicipalRoadRecoveryState recovery,
                                     Drop receipt,ItemEntity drop,Civilian worker){
        boolean conduit=receipt.stack().kind()==Kind.CONDUIT;var a=job.roadAccess;
        var old=conduit?recovery.unpaidConduit:recovery.unpaidCover;
        if(old==null||!old.item().equals(receipt.stack().item())||(conduit?job.repairCargo!=null:a.coverCargo!=null))return;
        var actual=drop.getItem();job.writing=true;boolean transferred=false;
        try{
            recovery.drops.remove(receipt);drop.setItem(ItemStack.EMPTY);
            if(CityLifeService.state(level.getServer())!=state||state.repairs.get(job.id)!=job||a.recovery!=recovery)return;
            var carried=new RepairCargo(old.supplier(),worker.id,old.item(),old.cursor());
            if(conduit){job.repairCargo=carried;recovery.unpaidConduit=null;}
            else{a.coverCargo=carried;recovery.unpaidCover=null;}
            transferred=true;actual.setCount(0);drop.discard();if(recovery.empty())a.recovery=null;
        }finally{
            if(!transferred){
                // An unexpected callback or replaced owner cannot turn the
                // published identity into another pending publication grant.
                a.uncertain=true;if(!recovery.drops.contains(receipt))recovery.drops.add(receipt);
                if(level.getEntity(drop.getUUID())==drop&&!drop.isRemoved()&&drop.getItem().isEmpty()&&!actual.isEmpty())drop.setItem(actual);
            }
            job.writing=false;changed(level,state);
        }
    }
    static void stopped(ServerLevel level){PENDING.remove(level);HANDOFF.remove(level);COMMITTED_HANDOFF.remove(level);LAST.remove(level);NEXT.remove(level);}
    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
}

package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** Release only original work cargo after its actual uncancelled native death.
 * Confirmed metadata survives a normal Society save; the existing cargo is
 * still the sole item owner. No crash transaction across native save files. */
final class CityWorkCargoRecovery {
    private record Cargo(RepairJob repair,RepairCargo material,DevelopmentProject project,
                         String supplier,String item,int count,int cursor){
        boolean same(Cargo other){
            return other!=null&&repair==other.repair&&material==other.material&&project==other.project
                    &&supplier.equals(other.supplier)&&item.equals(other.item)&&count==other.count&&cursor==other.cursor;
        }
        boolean settled(Cargo remaining){
            if(repair!=null)return same(remaining);
            // Only the current guarded transaction may finish. Its one
            // reserved write can refund one input or advance one paid step;
            // native return notifications may settle less of the same lot.
            return remaining!=null&&project==remaining.project&&remaining.repair==null
                    &&supplier.equals(remaining.supplier)&&item.equals(remaining.item)
                    &&remaining.cursor>=cursor&&remaining.cursor<=cursor+1
                    &&remaining.count<=count+(remaining.cursor==cursor?1:0);
        }
    }
    private record DeathPose(String dimension,double x,double y,double z){
        ConfirmedWorkCargoDeath proof(Cargo cargo){
            return new ConfirmedWorkCargoDeath(cargo.repair!=null?WorkCargoKind.REPAIR:WorkCargoKind.DEVELOPMENT,
                    cargo.repair!=null?cargo.repair.id.toString():cargo.project.facility,cargo.supplier,cargo.item,cargo.count,cargo.cursor,
                    dimension,x,y,z);
        }
    }
    private record Pending(CityLifeState owner,Civilian person,Villager body,LivingDeathEvent event,
                           long observedTick,Cargo cargo,boolean duringCommit,DeathPose pose){}
    private static final WeakHashMap<ServerLevel,LinkedHashMap<UUID,Pending>> PENDING=new WeakHashMap<>();
    private static final WeakHashMap<ServerLevel,CityLifeState> OWNERS=new WeakHashMap<>();
    private static final WeakHashMap<ServerLevel,Long> LAST_FLUSH=new WeakHashMap<>();
    private static final WeakHashMap<ServerLevel,Integer> NEXT=new WeakHashMap<>();
    private CityWorkCargoRecovery(){}

    /** The existing native carrier is the authority, not a matching UUID in
     * a replacement state. Reading it here must not initialize another state. */
    private static boolean current(ServerLevel level,CityLifeState state){
        if(state==null||!level.getServer().isSameThread())return false;
        var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(level.getServer());
        var services=carrier.hg$getServices();
        return carrier.hg$getQuarantinedServices()==null&&services!=null&&services.cityLife()==state;
    }
    private static void bind(ServerLevel level,CityLifeState state){
        if(OWNERS.get(level)==state)return;
        OWNERS.put(level,state);PENDING.remove(level);NEXT.remove(level);
        // Retain this level's original same-tick publication limit even if a
        // state is replaced. It delays a new owner at most one native tick;
        // it never supplies death authority to that owner.
    }
    private static Cargo cargo(CityLifeState state,Civilian person){
        if(person==null||state.civilian(person.id)!=person)return null;
        Cargo found=null;
        for(var job:state.repairs.values()){
            var held=job.repairCargo;if(held==null||!person.id.equals(held.carrier()))continue;
            if(found!=null)return null;
            found=new Cargo(job,held,null,held.supplier(),held.item(),1,held.cursor());
        }
        for(var project:state.developments())if(person.id.equals(project.worker)&&project.cargoCount>0){
            if(found!=null)return null;
            // Prefix damage inspection may change repairIndex/cargoReturn
            // without changing this actual lot or its paid construction cursor.
            found=new Cargo(null,null,project,project.supplier,project.cargoItem,project.cargoCount,project.cursor);
        }
        return found;
    }
    private static boolean nativeBody(ServerLevel level,Civilian person,Villager body){
        return person!=null&&body.level()==level&&level.dimension().equals(Level.OVERWORLD)
                &&body.getUUID().equals(person.id)&&body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                &&level.getEntity(body.getUUID())==body&&!body.isRemoved();
    }
    /** A write reserves its input before native notification. If that was the
     * last carried item, a real failed-write rollback may still return it.
     * Retain only the original assigned project/material witness, not an item
     * count or an in-flight input that this coordinator could recreate. */
    private static Cargo observedCargo(ServerLevel level,CityLifeState state,Civilian person){
        var held=cargo(state,person);if(held!=null||!state.reconstructionCommit)return held;
        if(person==null||state.civilian(person.id)!=person)return null;
        Cargo reservedRepair=null;
        for(var job:state.repairs.values()){
            if(job.repairCargo!=null&&person.id.equals(job.repairCargo.carrier()))return null;
            var receipt=job.repairPayment;
            if(receipt!=null&&person.id.equals(receipt.carrier())){
                if(reservedRepair!=null||!job.writing||!person.id.equals(job.repairWorker)
                        ||!CityPropertyRepairFunding.managed(job)||job.complete()||receipt.cursor()!=job.cursor
                        ||!receipt.item().equals(CityPropertyRepairFunding.itemFor(job,job.blocks.get(job.cursor).block()))
                        ||job.repairEscrow<=0||job.repairEscrow!=CityPropertyRepairFunding.invoice(receipt.item()))return null;
                // The payment is not physical custody. Keep its original
                // immutable identity solely to recognize a proven rollback
                // restoring that very item after the native callback ends.
                reservedRepair=new Cargo(job,receipt,null,receipt.supplier(),receipt.item(),1,receipt.cursor());
            }else if(person.id.equals(job.repairWorker))return null;
        }
        DevelopmentProject assigned=null;
        for(var project:state.developments())if(person.id.equals(project.worker)){
            if(reservedRepair!=null||assigned!=null||project.cargoCount!=0||!project.cargoItem.isEmpty()||project.commissioned)return null;
            assigned=project;
        }
        if(reservedRepair==null&&assigned==null)return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||!plan.fingerprint().equals(state.infrastructureFingerprint()))return null;
        if(reservedRepair!=null)return reservedRepair;
        var target=plan.facility(assigned.facility).orElse(null);if(target==null)return null;
        var steps=DevelopmentBlueprint.steps(target);int index=assigned.repairIndex>=0?assigned.repairIndex:assigned.cursor;
        if(index<0||index>=steps.size())return null;
        String expected=BuiltInRegistries.ITEM.getKey(steps.get(index).item()).toString();
        if(DevelopmentPolicy.price(expected)<=0)return null;
        return new Cargo(null,null,assigned,assigned.supplier,expected,0,assigned.cursor);
    }
    private static Pending observation(ServerLevel level,CityLifeState state,Civilian person,Villager body,
                                       LivingDeathEvent event,Cargo cargo){
        return new Pending(state,person,body,event,level.getGameTime(),cargo,state.reconstructionCommit,
                new DeathPose(level.dimension().location().toString(),body.getX(),body.getY(),body.getZ()));
    }
    /** Native lethal damage precedes a cancelable death event. Preserve its
     * original logical worker until the complete event dispatch is observed. */
    static boolean deferLethalDamage(net.minecraft.world.entity.LivingEntity entity){
        if(!(entity instanceof Villager body)||body.getHealth()>0||!(body.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread())return false;
        var state=CityLifeService.state(level.getServer());var person=state==null?null:state.civilian(body.getUUID());
        if(!current(level,state)||!nativeBody(level,person,body))return false;
        var cargo=observedCargo(level,state,person);if(cargo==null)return false;
        bind(level,state);if(person.workCargoDeath!=null)return true;
        var pending=PENDING.computeIfAbsent(level,ignored->new LinkedHashMap<>());
        if(pending.size()>=256&&!pending.containsKey(person.id))return false;
        pending.putIfAbsent(person.id,observation(level,state,person,body,null,cargo));return true;
    }
    static boolean observeDeath(LivingDeathEvent event){
        if(!(event.getEntity() instanceof Villager body)||!(body.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread())return false;
        var state=CityLifeService.state(level.getServer());var person=state==null?null:state.civilian(body.getUUID());
        if(!current(level,state)||!nativeBody(level,person,body))return false;
        var cargo=observedCargo(level,state,person);if(cargo==null)return false;
        bind(level,state);if(person.workCargoDeath!=null)return true;
        var pending=PENDING.computeIfAbsent(level,ignored->new LinkedHashMap<>());
        if(pending.size()>=256&&!pending.containsKey(person.id))return false;
        pending.put(person.id,observation(level,state,person,body,event,cargo));return true;
    }
    private static boolean bound(ServerLevel level,CityLifeState state,Civilian person,Pending pending){
        return pending!=null&&pending.owner==state&&pending.person==person&&state.civilian(person.id)==person
                &&pending.body.level()==level&&pending.body.getUUID().equals(person.id)
                &&pending.body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                &&(pending.event==null||pending.event.getEntity()==pending.body);
    }
    /** Metadata confirmation is distinct from native item publication. Waiting
     * past the observed native tick prevents synchronous event subscribers
     * from confirming a death before a later subscriber can cancel it. */
    private static boolean confirm(ServerLevel level,CityLifeState state,Civilian person,Pending pending){
        if(state.reconstructionCommit||!current(level,state)||!bound(level,state,person,pending)
                ||pending.event==null||pending.event.isCanceled()||pending.body.getHealth()>0
                ||level.getGameTime()<=pending.observedTick)return false;
        if(person.workCargoDeath!=null)return state.matchesWorkCargo(person,person.workCargoDeath);
        state.reconstructionCommit=true;
        try{
            CityLifeService.injured(level,pending.body);
            var remaining=cargo(state,person);
            if(pending.duringCommit?pending.cargo.settled(remaining):pending.cargo.same(remaining)){
                try{person.workCargoDeath=pending.pose.proof(remaining);}
                catch(IllegalArgumentException outsideOriginalBounds){/* Hold original cargo; never invent or clamp a death pose. */}
            }
            // Fully handed-off cargo needs no retry. A replaced owner/material
            // fails closed, while the actual original person's death remains.
            changed(level,state);return true;
        }finally{state.reconstructionCommit=false;}
    }
    private static void examine(ServerLevel level,CityLifeState state,UUID id){
        var pending=PENDING.get(level);var observed=pending==null?null:pending.get(id);
        if(observed==null)return;
        var person=state.civilian(id);
        if(person==null||!bound(level,state,person,observed)){pending.remove(id);return;}
        if(person.workCargoDeath!=null){pending.remove(id);return;}
        if(level.getGameTime()<=observed.observedTick)return;
        if(observed.event==null||observed.event.isCanceled()||observed.body.getHealth()>0){
            pending.remove(id);
            if(observed.body.getHealth()>0&&person.health!=Math.clamp((int)Math.ceil(observed.body.getHealth()),1,20))
                CityLifeService.injured(level,observed.body);
            return;
        }
        if(confirm(level,state,person,observed))pending.remove(id);
    }
    /** One original tick, at most sixteen owner examinations/publications.
     * Reopen reconstructs candidates from the original cargo owners, without
     * retaining a body, requesting a chunk or creating another worker. */
    static void flush(ServerLevel level,CityLifeState state){
        if(state==null||state.reconstructionCommit||!current(level,state))return;
        bind(level,state);
        if(LAST_FLUSH.getOrDefault(level,Long.MIN_VALUE)==level.getGameTime())return;
        var ids=new LinkedHashSet<UUID>();var pending=PENDING.get(level);
        if(pending!=null)ids.addAll(pending.keySet());
        for(var job:state.repairs.values())if(job.repairCargo!=null){
            var person=state.civilian(job.repairCargo.carrier());if(person!=null&&person.workCargoDeath!=null)ids.add(person.id);
        }
        for(var project:state.developments())if(project.worker!=null&&project.cargoCount>0){
            var person=state.civilian(project.worker);if(person!=null&&person.workCargoDeath!=null)ids.add(person.id);
        }
        if(ids.isEmpty())return;
        LAST_FLUSH.put(level,level.getGameTime());
        var candidates=new ArrayList<>(ids);int start=Math.floorMod(NEXT.getOrDefault(level,0),candidates.size());
        int count=Math.min(16,candidates.size());NEXT.put(level,(start+count)%candidates.size());
        for(int i=0;i<count;i++){
            if(!current(level,state)||state.reconstructionCommit)break;
            UUID id=candidates.get((start+i)%candidates.size());examine(level,state,id);
            var person=state.civilian(id);
            if(person!=null&&person.workCargoDeath!=null)transferConfirmed(level,state,person);
        }
        pending=PENDING.get(level);if(pending!=null&&pending.isEmpty())PENDING.remove(level);
    }
    static void stopped(MinecraftServer server){
        PENDING.keySet().removeIf(level->level.getServer()==server);
        OWNERS.keySet().removeIf(level->level.getServer()==server);
        LAST_FLUSH.keySet().removeIf(level->level.getServer()==server);
        NEXT.keySet().removeIf(level->level.getServer()==server);
    }
    static boolean confirmedDeath(ServerLevel level,CityLifeState state,Civilian person,Villager body){
        if(body==null||person==null||body.getRemovalReason()!=Entity.RemovalReason.KILLED
                ||state==null||state.reconstructionCommit||!current(level,state))return false;
        bind(level,state);
        if(person.workCargoDeath==null){
            var pending=PENDING.get(level);var observed=pending==null?null:pending.get(person.id);
            // A same-UUID retirement from a replaced state/body is no witness.
            if(observed==null||observed.body!=body||!confirm(level,state,person,observed))return false;
            pending.remove(person.id);
        }
        boolean held=cargo(state,person)!=null;flush(level,state);
        return held&&cargo(state,person)==null;
    }
    private static boolean transferConfirmed(ServerLevel level,CityLifeState state,Civilian person){
        var proof=person.workCargoDeath;
        if(proof==null||state.reconstructionCommit||!current(level,state)||person.health!=0||person.routine!=Routine.DECEASED
                ||person.trip!=null||!state.matchesWorkCargo(person,proof)||!level.dimension().equals(Level.OVERWORLD)
                ||!proof.dimension().equals(level.dimension().location().toString()))return false;
        var pos=BlockPos.containing(proof.x(),proof.y(),proof.z());
        if(!level.hasChunkAt(pos)||!level.getWorldBorder().isWithinBounds(pos))return false;
        var cargo=cargo(state,person);if(cargo==null)return false;
        var type=BuiltInRegistries.ITEM.get(ResourceLocation.parse(cargo.item));
        if(type==Items.AIR||cargo.count<1||cargo.count>new ItemStack(type).getMaxStackSize())return false;
        var drop=new ItemEntity(level,proof.x(),proof.y(),proof.z(),new ItemStack(type,cargo.count));drop.setDefaultPickUpDelay();
        state.reconstructionCommit=true;
        try{
            person.workCargoDeath=null;
            if(cargo.repair!=null){
                var repair=cargo.repair;var original=cargo.material;
                boolean invoice=repair.repairEscrow>0;
                if(invoice)CityPropertyRepairFunding.committed(state,repair);else repair.repairCargo=null;
                return transfer(level,drop,accepted->{
                    if(accepted){
                        if(invoice)CityPropertyRepairFunding.settle(state,repair,false);
                        if(original.item().equals("minecraft:bucket"))repair.bucketReturn=false;
                        CityRepairCrew.release(level,state,repair);
                    }else{
                        if(invoice)CityPropertyRepairFunding.rollback(state,repair);else repair.repairCargo=original;
                        person.workCargoDeath=proof;
                    }
                });
            }
            var project=cargo.project;boolean originalReturn=project.cargoReturn;
            project.cargoItem="";project.cargoCount=0;project.cargoReturn=false;
            return transfer(level,drop,accepted->{
                if(accepted){project.worker=null;person.lastRoutineSlot=-1;}
                else{project.cargoItem=cargo.item;project.cargoCount=cargo.count;project.cargoReturn=originalReturn;person.workCargoDeath=proof;}
            });
        }finally{
            try{changed(level,state);}finally{state.reconstructionCommit=false;}
        }
    }
    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
    /** Reserve original cargo and confirmation before the synchronous native
     * event. A thrown callback may have installed this exact entity; only a
     * verified rejection restores both. No second item is retried here. */
    private static boolean transfer(ServerLevel level,ItemEntity drop,Consumer<Boolean> settle){
        boolean added=false;
        try{added=level.addFreshEntity(drop);return added;}
        finally{settle.accept(added||level.getEntity(drop.getUUID())==drop);}
    }
}

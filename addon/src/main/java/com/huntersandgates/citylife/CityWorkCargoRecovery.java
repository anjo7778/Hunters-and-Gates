package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.function.Consumer;
import java.util.LinkedHashMap;
import java.util.WeakHashMap;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Release existing work cargo at a confirmed native death. The original
 * item enters ordinary native world custody; no material, sale or labor is
 * credited. Visibility loss and a cancelable death notification are not death. */
final class CityWorkCargoRecovery {
    private record Pending(Villager body,LivingDeathEvent event){}
    private static final WeakHashMap<ServerLevel,LinkedHashMap<UUID,Pending>> PENDING=new WeakHashMap<>();
    private static final WeakHashMap<ServerLevel,Long> LAST_FLUSH=new WeakHashMap<>();
    private CityWorkCargoRecovery(){}

    /** Native lethal damage is reported before its cancelable death event.
     * Keep the original logical worker state until that dispatch has finished. */
    static boolean deferLethalDamage(net.minecraft.world.entity.LivingEntity entity){
        if(!(entity instanceof Villager body)||body.getHealth()>0||!(body.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()||!body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))return false;
        var state=CityLifeService.state(level.getServer());var person=state==null?null:state.civilian(body.getUUID());
        if(person==null||!carries(state,person))return false;
        var pending=PENDING.computeIfAbsent(level,ignored->new LinkedHashMap<>());
        if(pending.size()>=256&&!pending.containsKey(person.id))return false;
        pending.putIfAbsent(person.id,new Pending(body,null));return true;
    }
    static boolean observeDeath(LivingDeathEvent event){
        if(!(event.getEntity() instanceof Villager body)||!(body.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()||!body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))return false;
        var state=CityLifeService.state(level.getServer());var person=state==null?null:state.civilian(body.getUUID());
        if(person==null||!carries(state,person))return false;
        var pending=PENDING.computeIfAbsent(level,ignored->new LinkedHashMap<>());
        if(pending.size()>=256&&!pending.containsKey(person.id))return false;
        pending.put(person.id,new Pending(body,event));return true;
    }
    /** Called only after the synchronous native event has returned. A later
     * subscriber can cancel death; no material leaves custody in that case. */
    static void flush(ServerLevel level,CityLifeState state){
        var pending=PENDING.get(level);
        if(pending==null||state==null||state.reconstructionCommit||!level.getServer().isSameThread()
                ||LAST_FLUSH.getOrDefault(level,Long.MIN_VALUE)==level.getGameTime())return;
        LAST_FLUSH.put(level,level.getGameTime());
        for(int i=0,n=Math.min(16,pending.size());i<n;i++){
            var entry=pending.pollFirstEntry();var observed=entry.getValue();var event=observed.event();
            var body=observed.body();var person=state.civilian(entry.getKey());
            if(person==null||!carries(state,person))continue;
            if(event==null||event.isCanceled()||body.getHealth()>0){
                // A native rescue can leave a genuine nonlethal injury, but
                // an unchanged rescued worker keeps its original route/routine.
                if(body.getHealth()>0&&person.health!=Math.clamp((int)Math.ceil(body.getHealth()),1,20))
                    CityLifeService.injured(level,body);
                continue;
            }
            CityLifeService.injured(level,body);
            try{transferConfirmed(level,state,person,body);}
            finally{if(carries(state,person))pending.put(entry.getKey(),observed);}
        }
        if(pending.isEmpty())PENDING.remove(level);
    }
    static void stopped(MinecraftServer server){
        PENDING.keySet().removeIf(level->level.getServer()==server);
        LAST_FLUSH.keySet().removeIf(level->level.getServer()==server);
    }
    private static boolean carries(CityLifeState state,Civilian person){
        return CityRepairProcurement.carriedJob(state,person)!=null
                ||state.developments().stream().anyMatch(p->person.id.equals(p.worker)&&p.cargoCount>0);
    }
    static boolean confirmedDeath(ServerLevel level,CityLifeState state,Civilian person,Villager body){
        if(body==null||body.getRemovalReason()!=Entity.RemovalReason.KILLED)return false;
        return transferConfirmed(level,state,person,body);
    }
    private static boolean transferConfirmed(ServerLevel level,CityLifeState state,Civilian person,Villager body){
        if(state==null||person==null||body==null||state.reconstructionCommit
                ||!level.getServer().isSameThread()||level.dimension()!=Level.OVERWORLD
                ||body.level()!=level||body.getHealth()>0||!body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                ||!body.getUUID().equals(person.id)||state.civilian(person.id)!=person
                ||!level.hasChunkAt(body.blockPosition())||!level.getWorldBorder().isWithinBounds(body.blockPosition()))return false;
        var repair=CityRepairProcurement.carriedJob(state,person);
        var projects=state.developments().stream().filter(p->person.id.equals(p.worker)&&p.cargoCount>0).toList();
        // The same original worker may own at most one work cargo. Never
        // choose one project and hide a competing malformed receipt.
        if(projects.size()>1)return false;
        final var project=projects.isEmpty()?null:projects.getFirst();
        boolean construction=project!=null;
        // A valid Society save gives each worker at most one original cargo.
        // Refuse corrupt competing custody instead of choosing one to discard.
        if(repair!=null&&construction||repair==null&&!construction)return false;
        String item=repair!=null?repair.repairCargo.item():project.cargoItem;
        int count=repair!=null?1:project.cargoCount;
        var type=BuiltInRegistries.ITEM.get(ResourceLocation.parse(item));
        if(type==Items.AIR||count<1||count>new ItemStack(type).getMaxStackSize())return false;
        var drop=new ItemEntity(level,body.getX(),body.getY(),body.getZ(),new ItemStack(type,count));
        drop.setDefaultPickUpDelay();
        state.reconstructionCommit=true;
        try{
            if(repair!=null){
                var original=repair.repairCargo;
                repair.repairCargo=null;
                return transfer(level,drop,accepted->{
                    if(accepted){
                        if(original.item().equals("minecraft:bucket"))repair.bucketReturn=false;
                        CityRepairCrew.release(level,state,repair);
                    }else repair.repairCargo=original;
                });
            }
            String originalItem=project.cargoItem;int originalCount=project.cargoCount;
            boolean originalReturn=project.cargoReturn;
            project.cargoItem="";project.cargoCount=0;project.cargoReturn=false;
            return transfer(level,drop,accepted->{
                if(accepted){project.worker=null;person.lastRoutineSlot=-1;}
                else {project.cargoItem=originalItem;project.cargoCount=originalCount;project.cargoReturn=originalReturn;}
            });
        }finally{
            try{state.changed();SocietyServices.changed(level.getServer());}
            finally{state.reconstructionCommit=false;}
        }
    }

    /** Reserve before the synchronous native entity event. A thrown callback
     * may still have installed this exact entity; only a verified rejection
     * returns custody to the original job. No second entity is retried here. */
    private static boolean transfer(ServerLevel level,ItemEntity drop,Consumer<Boolean> settle){
        boolean added=false;
        try{
            added=level.addFreshEntity(drop);
            return added;
        }finally{
            settle.accept(added||level.getEntity(drop.getUUID())==drop);
        }
    }
}

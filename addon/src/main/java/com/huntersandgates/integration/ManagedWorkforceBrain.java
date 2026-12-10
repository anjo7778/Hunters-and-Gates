package com.huntersandgates.integration;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.entity.schedule.Schedule;

/** Original Food locomotion policy shared with CityLife's owned native
 * commuters. Each original ledger still owns its schedule, identity and pay;
 * Minecraft owns walking, doors, swimming and panic. No second scheduler,
 * position, inventory, account or durable workforce is created here. */
public final class ManagedWorkforceBrain {
    private static final Map<Villager,Brain<?>> MANAGED_BRAINS=new WeakHashMap<>();
    private ManagedWorkforceBrain(){}
    public static void configure(ServerLevel level,Villager actor) {
        if(level==null||actor==null||actor.level()!=level||!level.getServer().isSameThread()
                ||!actor.getPersistentData().getBoolean("huntersgates_food_actor")
                    &&!actor.getPersistentData().getBoolean("huntersgates:civilian"))
            throw new IllegalArgumentException("Only the original ledger-owned workforce may use its managed native brain");
        Brain<Villager> brain=actor.getBrain();
        if(MANAGED_BRAINS.get(actor)==brain)return;
        brain.stopAll(level,actor);
        actor.getNavigation().stop();
        releaseJobPoi(level,brain,MemoryModuleType.POTENTIAL_JOB_SITE);
        releaseJobPoi(level,brain,MemoryModuleType.JOB_SITE);
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        brain.eraseMemory(MemoryModuleType.PATH);
        brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
        brain.removeAllBehaviors();
        brain.setSchedule(Schedule.EMPTY);
        brain.addActivity(Activity.CORE,ImmutableList.of(
                Pair.of(0,new Swim(.8f)),
                Pair.of(0,InteractWithDoor.create()),
                Pair.of(0,new LookAtTargetSink(45,90)),
                Pair.of(0,new VillagerPanicTrigger()),
                Pair.of(0,WakeUp.create()),
                Pair.of(1,new MoveToTargetSink())));
        brain.addActivity(Activity.IDLE,ImmutableList.of(Pair.of(0,new DoNothing(20,40))));
        brain.addActivity(Activity.PANIC,VillagerGoalPackages.getPanicPackage(actor.getVillagerData().getProfession(),.65f));
        brain.setCoreActivities(Set.of(Activity.CORE));
        brain.setDefaultActivity(Activity.IDLE);
        brain.useDefaultActivity();
        actor.setCanPickUpLoot(false);
        MANAGED_BRAINS.put(actor,brain);
    }
    /** Read only the existing brain identity; no tag alone creates ownership. */
    public static boolean managed(net.minecraft.world.entity.Mob actor){
        return actor instanceof Villager villager&&actor.level() instanceof ServerLevel level&&level.getServer().isSameThread()
                &&(actor.getPersistentData().getBoolean("huntersgates_food_actor")||actor.getPersistentData().getBoolean("huntersgates:civilian"))
                &&MANAGED_BRAINS.get(villager)==villager.getBrain();
    }
    private static void releaseJobPoi(ServerLevel level,Brain<Villager> brain,MemoryModuleType<GlobalPos> key) {
        brain.getMemory(key).ifPresent(poi->{
            ServerLevel owner=level.getServer().getLevel(poi.dimension());
            if(owner!=null&&owner.hasChunkAt(poi.pos())&&owner.getPoiManager().exists(poi.pos(),ignored->true))
                owner.getPoiManager().release(poi.pos());
        });
        brain.eraseMemory(key);
    }

}

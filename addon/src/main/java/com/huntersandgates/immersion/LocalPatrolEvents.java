package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.solocraft.entity.HunterEntity;

/** Optional adapter only; no native Society types occur in subscriber signatures. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class LocalPatrolEvents {
    private LocalPatrolEvents() {}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void tick(EntityTickEvent.Post event) {
        if(ModList.get().isLoaded("hunter_society")
                &&event.getEntity() instanceof HunterEntity hunter
                &&hunter.level() instanceof ServerLevel level
                &&level.getServer().isSameThread()){
            long checkpoint=(long)hunter.tickCount+hunter.getId();
            if(Math.floorMod(checkpoint,LocalPatrolPolicy.CHECK_INTERVAL)==0)NativeLocalPatrol.tick(hunter,level);
            if(Math.floorMod(checkpoint,PorterRoutePolicy.CHECK_INTERVAL)==0)NativePorterNavigation.tick(hunter,level);
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        if(ModList.get().isLoaded("hunter_society")){
            NativeLocalPatrol.stopped(event.getServer());NativePorterNavigation.stopped(event.getServer());
        }
    }
}

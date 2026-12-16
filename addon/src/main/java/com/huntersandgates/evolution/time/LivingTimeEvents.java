package com.huntersandgates.evolution.time;

import com.huntersandgates.HuntersGates;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** The original clock's native level hooks, before autosave; no skip or progression owners. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class LivingTimeEvents {
    private LivingTimeEvents() {}

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void loaded(net.neoforged.neoforge.event.level.LevelEvent.Load event) {
        if(event.getLevel() instanceof ServerLevel level && level.dimension()==Level.OVERWORLD
                && level.getLevelData() instanceof net.minecraft.world.level.storage.ServerLevelData info)
            LivingTimeServer.newWorld(level,info.isInitialized());
    }

    @SubscribeEvent public static void before(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD)
            LivingTimeServer.beforeTick(level.getServer());
    }

    @SubscribeEvent public static void after(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD)
            LivingTimeServer.afterTick(level.getServer());
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        LivingTimeServer.stop(event.getServer());
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        LivingTimeCommands.register(event.getDispatcher());
    }
}

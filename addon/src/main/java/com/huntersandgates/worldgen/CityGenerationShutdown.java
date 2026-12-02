package com.huntersandgates.worldgen;

import com.huntersandgates.HuntersGates;
import com.mojang.logging.LogUtils;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Keeps native cache destruction after the owning server's successful chunk drain. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class CityGenerationShutdown {
    private static final Map<MinecraftServer, Runnable> PENDING_NATIVE_CLEANUP = new ConcurrentHashMap<>();

    private CityGenerationShutdown() {}

    /**
     * The pinned native stopping listener clears global planner caches before
     * Minecraft drains generation. Its City.class/cache-entry lock order can
     * deadlock an active native feature. Keep the whole original cleanup/reset
     * callback, scoped to the actual server with the new saved city policy.
     */
    public static boolean deferNativeCleanup(MinecraftServer server, Runnable original) {
        boolean coordinated = false;
        for (var level : server.getAllLevels()) {
            if (WorldCityServer.coordinatedDomainsFor(level).isPresent()) {
                coordinated = true;
                break;
            }
        }
        if (!coordinated) return false;
        PENDING_NATIVE_CLEANUP.putIfAbsent(server, original);
        return true;
    }

    /** Called only at native stopServer RETURN, after drain, save and level close. */
    public static void afterSuccessfulStop(MinecraftServer server) {
        Runnable original = PENDING_NATIVE_CLEANUP.remove(server);
        if (original != null) original.run();
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        // ServerStopped is fired from finally even if stopServer throws. It is
        // not proof that workers drained, so it must never execute native cleanup.
        if (PENDING_NATIVE_CLEANUP.remove(event.getServer()) != null) {
            LogUtils.getLogger().error("Native city cleanup was not run because the owning server did not complete its shutdown drain.");
        }
    }
}

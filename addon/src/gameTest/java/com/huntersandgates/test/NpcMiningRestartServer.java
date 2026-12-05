package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Optional ordinary dedicated-process fixture; no native optional type in its signatures. */
@EventBusSubscriber(modid = HuntersGatesTestMod.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class NpcMiningRestartServer {
    private static final String OWNER = "com.huntersandgates.test.NativeSocietyNpcMiningGameTests";
    private NpcMiningRestartServer() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent event) {
        if (!enabled()) return;
        try {
            if (!ModList.get().isLoaded("hunter_society") || !ModList.get().isLoaded("slrforge"))
                throw new IllegalStateException("The pinned original mining owners are required");
            Class.forName(OWNER).getMethod("start", MinecraftServer.class).invoke(null, event.getServer());
        } catch (Throwable failure) { fail(failure); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void joined(EntityJoinLevelEvent event) {
        if (!enabled() || !System.getProperty("huntersgates.npcMiningStage", "").equals("cold-missing")) return;
        try { Class.forName(OWNER).getMethod("missingGateControl", EntityJoinLevelEvent.class).invoke(null, event); }
        catch (Throwable failure) { fail(failure); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void stopped(ServerStoppedEvent event) {
        if (!enabled()) return;
        try { Class.forName(OWNER).getMethod("stopped", MinecraftServer.class).invoke(null, event.getServer()); }
        catch (Throwable failure) { fail(failure); }
    }

    private static boolean enabled() { return Boolean.getBoolean("huntersgates.npcMiningRestart"); }
    private static void fail(Throwable failure) {
        failure.printStackTrace();
        try {
            Files.writeString(FMLPaths.GAMEDIR.get().resolve("npc-mining-startup-failure.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("status", "failed",
                            "error", failure.toString(), "pid", ProcessHandle.current().pid())) + "\n");
        } catch (Exception error) { failure.addSuppressed(error); }
        Runtime.getRuntime().halt(74);
    }
}

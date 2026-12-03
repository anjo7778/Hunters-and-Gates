package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Ordinary dedicated startup preserves level.dat; GameTestServer does not. */
@EventBusSubscriber(modid = HuntersGatesTestMod.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class WorkshopRestartServer {
    private WorkshopRestartServer() {}
    @SubscribeEvent public static void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean("huntersgates.workshopRestart")) return;
        try {
            if (!ModList.get().isLoaded("hunter_society") || !ModList.get().isLoaded("slrforge"))
                throw new IllegalStateException("Restart qualification requires both pinned native owners");
            // This source remains compilable/discoverable without Society; its
            // native implementation uses the existing optional source exclusion.
            Class.forName("com.huntersandgates.test.NativeSocietyWorkshopRestartGameTests")
                    .getMethod("start", MinecraftServer.class).invoke(null, event.getServer());
        } catch (Throwable failure) {
            failure.printStackTrace();
            try {
                Files.writeString(FMLPaths.GAMEDIR.get().resolve("workshop-restart-startup-failure.json"),
                        new GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                                "status", "failed", "failure", failure.toString(),
                                "pid", ProcessHandle.current().pid())) + "\n");
            } catch (Exception ignored) { failure.addSuppressed(ignored); }
            Runtime.getRuntime().halt(74);
        }
    }
}

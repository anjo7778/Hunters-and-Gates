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
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in municipal observer on ordinary dedicated Main. It never changes the native clock or tick owner. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class MunicipalRestartServer {
    private static Runnable observer;
    private MunicipalRestartServer() {}
    static void observe(Runnable action) {
        if(observer!=null||action==null)throw new IllegalStateException("One municipal restart observer per JVM");
        observer=action;
    }
    @SubscribeEvent public static void started(ServerStartedEvent event) {
        if(!Boolean.getBoolean("huntersgates.municipalRestart"))return;
        try {
            if(Boolean.getBoolean("huntersgates.developmentRestart")||Boolean.getBoolean("huntersgates.workshopRestart")
                    ||Boolean.getBoolean("huntersgates.repairRestart")||!ModList.get().isLoaded("hunter_society")||!ModList.get().isLoaded("slrforge"))
                throw new IllegalStateException("Municipal restart requires its sole observer and the original Society/SLR owners");
            Class.forName("com.huntersandgates.test.NativeSocietyMunicipalRestartGameTests")
                    .getMethod("start",MinecraftServer.class).invoke(null,event.getServer());
        } catch(Throwable failure) {
            failure.printStackTrace();
            try {
                Files.writeString(FMLPaths.GAMEDIR.get().resolve("municipal-restart-startup-failure.json"),
                        new GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                                "status","failed","failure",failure.toString(),"pid",ProcessHandle.current().pid()))+"\n");
            } catch(Exception evidenceFailure) { failure.addSuppressed(evidenceFailure); }
            Runtime.getRuntime().halt(74);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void tick(ServerTickEvent.Post event) {
        if(observer!=null)observer.run();
    }
}

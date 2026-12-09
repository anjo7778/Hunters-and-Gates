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

/** Opt-in residence observation on ordinary dedicated Main, with the native tick/save owners. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class ResidenceRestartServer {
    private static Runnable observer;
    private ResidenceRestartServer(){}
    static void observe(Runnable action){
        if(observer!=null||action==null)throw new IllegalStateException("One residence restart observer per JVM");
        observer=action;
    }
    @SubscribeEvent public static void started(ServerStartedEvent event){
        if(!Boolean.getBoolean("huntersgates.residenceRestart"))return;
        try{
            if(Boolean.getBoolean("huntersgates.developmentRestart")||Boolean.getBoolean("huntersgates.workshopRestart")
                    ||Boolean.getBoolean("huntersgates.repairRestart")||Boolean.getBoolean("huntersgates.confirmedCargoRestart")
                    ||!ModList.get().isLoaded("hunter_society")||!ModList.get().isLoaded("slrforge"))
                throw new IllegalStateException("Residence restart requires its sole observer and original Society/SLR owners");
            Class.forName("com.huntersandgates.test.NativeSocietyResidenceRestartGameTests")
                    .getMethod("start",MinecraftServer.class).invoke(null,event.getServer());
        }catch(Throwable failure){
            failure.printStackTrace();
            try{Files.writeString(FMLPaths.GAMEDIR.get().resolve("residence-restart-startup-failure.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("status","failed","failure",failure.toString(),
                            "pid",ProcessHandle.current().pid()))+"\n");}
            catch(Exception evidenceFailure){failure.addSuppressed(evidenceFailure);}
            Runtime.getRuntime().halt(74);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void tick(ServerTickEvent.Post event){if(observer!=null)observer.run();}
}

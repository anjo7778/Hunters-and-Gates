package com.huntersandgates.worldgen.lostcities;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;
import net.neoforged.fml.loading.FMLLoader;

/**
 * Common-safe entry points. Optional Lost Cities classes are only reached after
 * the exact supported mod version has been checked.
 */
public final class LostCitiesIntegration {
    public static final String PROFILE = LostCitiesCompatibility.PROFILE;

    private LostCitiesIntegration() {}

    public static void init(IEventBus modBus) {
        if (!supportedRuntime()) return;
        modBus.addListener(LostCitiesIntegration::commonSetup);
        modBus.addListener(LostCitiesIntegration::enqueueImc);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        // The pinned mod initializes standard profiles in its constructor, before
        // its advertised PRE IMC callback is processed. Register after construction.
        event.enqueueWork(LostCitiesNativeBridge::registerProfile);
    }

    private static void enqueueImc(InterModEnqueueEvent event) {
        LostCitiesNativeBridge.requestApi();
    }

    public static boolean available() {
        return supportedRuntime() && LostCitiesNativeBridge.ready();
    }

    /** Readiness check only; the exact-world server handoff performs selection. */
    public static boolean selectForNewWorld() {
        return available() && FMLLoader.getDist().isClient();
    }

    /** Our creation UI creates no global native selection to clear. */
    public static void clearNewWorldSelection() {}

    /**
     * Called after the server has consumed an enabled handoff for this exact
     * world path and owner. Never changes an already initialized world.
     */
    public static boolean bindNewWorldProfile(ServerLevel level) {
        if (!available()) return false;
        if (!level.getServer().isSameThread()) throw new IllegalStateException("City profile binding requires the server thread");
        if (!Level.OVERWORLD.equals(level.dimension()) || ((ServerLevelData) level.getLevelData()).isInitialized()) return false;
        LostCitiesNativeBridge.bindNewWorldProfile(level);
        return true;
    }

    /**
     * Server-thread lookup that allows native profile persistence but never asks
     * for dimension information, building information, or generated chunks.
     */
    public static String selectedProfile(ServerLevel level) {
        if (!available()) return "";
        if (!level.getServer().isSameThread()) throw new IllegalStateException("City profile lookup requires the server thread");
        return LostCitiesNativeBridge.selectedProfile(level);
    }

    private static boolean supportedRuntime() {
        ModList mods = ModList.get();
        return mods != null && mods.getModContainerById(LostCitiesCompatibility.MOD_ID)
                .map(mod -> LostCitiesCompatibility.supports(mod.getModInfo().getVersion().toString()))
                .orElse(false);
    }
}

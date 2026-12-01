package com.huntersandgates.worldgen;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Publishes immutable geometry before spawn generation. Worldgen never accesses mutable society data. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class WorldCityServer {
    private static final Map<ServerLevel, CitySitePlan> PLANS = new ConcurrentHashMap<>();
    private WorldCityServer() {}

    public static Optional<CitySitePlan> planFor(ServerLevel level) { return Optional.ofNullable(PLANS.get(level)); }
    public static float cityFactor(ServerLevel level, int chunkX, int chunkZ) {
        CitySitePlan plan = PLANS.get(level); return plan == null ? 0.0f : plan.cityFactor(chunkX, chunkZ);
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void loaded(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Level.OVERWORLD)) return;
        var server = level.getServer(); CountryServer.requireThread(server); PLANS.remove(level);
        var root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        var owner = server.getSingleplayerProfile();
        Optional<Boolean> request = owner != null && owner.getId() != null
                ? NewWorldCityHandoff.consume(root, owner.getId()) : Optional.empty();
        if (owner == null) NewWorldCityHandoff.cancel();
        if (!LostCitiesIntegration.available()) return;
        var country = CountryServer.data(server);
        if (!country.healthy()) {
            LogUtils.getLogger().error("Physical city generation is paused because the saved country geography is unreadable.");
            return;
        }
        CitySitePlan plan;
        try { plan = CitySitePlan.of(level.getSeed(), country.state().countries()); }
        catch (IllegalArgumentException invalid) {
            LogUtils.getLogger().error("Physical city generation is paused because saved city footprints are invalid: {}", invalid.getMessage());
            return;
        }
        boolean fresh = !((ServerLevelData) level.getLevelData()).isInitialized();
        if (fresh && request.orElse(false) && !LostCitiesIntegration.bindNewWorldProfile(level)) {
            LogUtils.getLogger().error("The new world's physical city profile could not be initialized; no city geometry was activated.");
            return;
        }
        var storage = level.getDataStorage();
        var factory = new SavedData.Factory<WorldCitySavedData>(() -> WorldCitySavedData.create(false, plan), WorldCitySavedData::load, null);
        WorldCitySavedData saved = storage.get(factory, WorldCitySavedData.NAME);
        boolean selected = LostCitiesIntegration.selectedProfile(level).equals(LostCitiesIntegration.PROFILE);
        if (saved == null) {
            if (Files.exists(root.resolve("data").resolve(WorldCitySavedData.NAME + ".dat"))) {
                saved = WorldCitySavedData.unreadableFile();
            } else {
                saved = WorldCitySavedData.create(fresh && request.orElse(false) && selected, plan);
                storage.set(WorldCitySavedData.NAME, saved);
            }
        }
        if (!saved.healthy() || saved.enabled() && (!saved.matches(plan) || !selected)) {
            LogUtils.getLogger().error("Physical city generation is paused: saved profile or geography does not match; existing chunks are preserved.");
            return;
        }
        if (saved.matches(plan) && selected) {
            PLANS.put(level, plan);
            LogUtils.getLogger().info("Published {} physical city sites ({} complete chunks), geography {}.",
                    plan.siteCount(), plan.coveredChunkCount(), plan.fingerprint());
        }
    }
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) PLANS.remove(level);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        PLANS.keySet().removeIf(level -> level.getServer() == event.getServer());
        // A draft for the next world may already exist while an old server stops.
        // Only an exact-world consume or an explicit creation cancellation clears it.
    }
}

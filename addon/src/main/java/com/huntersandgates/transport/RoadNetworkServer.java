package com.huntersandgates.transport;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.huntersandgates.worldgen.lostcities.LostCitiesRoadCandidates;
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

/**
 * Publishes the frozen planning graph after city admission and before spawn.
 * The graph never loads chunks, writes blocks, moves entities, or changes city policy.
 */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class RoadNetworkServer {
    public record Diagnostics(boolean createdDuringLoad, int anchorSamples, boolean newCityWorld) {}
    private record Active(RoadNetworkPlan plan, RoadNetworkSavedData checkpoint, Diagnostics diagnostics) {}
    private static final Map<ServerLevel, Active> ACTIVE = new ConcurrentHashMap<>();
    private static final Map<ServerLevel, String> NOTICES = new ConcurrentHashMap<>();
    private static final String INACTIVE = "Road planning is inactive because physical city generation is not active in this world.";

    private RoadNetworkServer() {}

    /** Queries only inspect the existing publication; a command cannot create or repair a plan. */
    public static Optional<RoadNetworkPlan> planFor(ServerLevel level) {
        return Optional.ofNullable(ACTIVE.get(level)).map(Active::plan);
    }
    public static Optional<RoadNetworkSavedData> checkpointFor(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        return Optional.ofNullable(ACTIVE.get(level)).map(Active::checkpoint);
    }
    public static Optional<Diagnostics> diagnosticsFor(ServerLevel level) {
        return Optional.ofNullable(ACTIVE.get(level)).map(Active::diagnostics);
    }
    public static String statusNotice(ServerLevel level) {
        Active active = ACTIVE.get(level);
        if (active == null) return NOTICES.getOrDefault(level, INACTIVE);
        var snapshot = active.plan().snapshot();
        long admitted = snapshot.nodes().stream()
                .filter(node -> node.kind() == RoadNetworkPlan.NodeKind.CITY_JUNCTION)
                .filter(node -> node.admission() == RoadNetworkPlan.Admission.READY
                        || node.admission() == RoadNetworkPlan.Admission.RELOCATED).count();
        return "Road plan " + snapshot.fingerprint().substring(0, 12) + ": " + snapshot.anchors().size()
                + " city sites; " + admitted + " approved for buildings.";
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void loaded(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())) return;
        CountryServer.requireThread(level.getServer());
        ACTIVE.remove(level);
        NOTICES.remove(level);
        var geometry = WorldCityServer.planFor(level);
        // Avoid even resolving optional native classes when that runtime is absent.
        var nativePlanning=WorldCityServer.usesNativeProvider(level)
                ? com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).flatMap(p->p.planning(level))
                : Optional.<com.huntersandgates.worldgen.provider.CityPlanningIntegration>empty();
        if(WorldCityServer.usesNativeProvider(level)&&nativePlanning.filter(p->p.fullInfrastructure(level)).isEmpty())return;
        if (geometry.isEmpty() || nativePlanning.isEmpty() && !LostCitiesIntegration.available()) return;
        var countries = CountryServer.data(level.getServer());
        if (!countries.healthy()) {
            pause(level, "Saved country data could not be read. Road planning is paused.");
            return;
        }
        var storage = level.getDataStorage();
        var factory = new SavedData.Factory<RoadNetworkSavedData>(
                RoadNetworkSavedData::unreadableFile, RoadNetworkSavedData::load, null);
        RoadNetworkSavedData saved = storage.get(factory, RoadNetworkSavedData.NAME);
        var root = level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        boolean fileExists = Files.exists(root.resolve("data").resolve(RoadNetworkSavedData.NAME + ".dat"));
        if (saved == null && fileExists) saved = RoadNetworkSavedData.unreadableFile();
        if (saved != null && !saved.healthy()) {
            pause(level, "Saved road data could not be read. It is preserved and road planning is paused.");
            return;
        }
        try {
            String dimension = level.dimension().location().toString();
            String profile = nativePlanning.isPresent()?nativePlanning.orElseThrow().policy():LostCitiesIntegration.selectedProfile(level);
            var terrain = WorldCityServer.terrainFor(level).orElse(null);
            String nativeFingerprint = nativePlanning.isPresent()
                    ? com.huntersandgates.transport.roads.ProviderStreetLayout.fingerprint(profile,geometry.orElseThrow(),terrain)
                    : LostCitiesRoadCandidates.policyFingerprint(dimension, profile);
            RoadNetworkPlan plan;
            Diagnostics diagnostics;
            if (saved == null) {
                int nativeSamples;
                if(nativePlanning.isPresent()){
                    plan=RoadNetworkPlan.create(level.getSeed(),countries.state().countries(),geometry.orElseThrow(),terrain,
                            com.huntersandgates.transport.roads.ProviderStreetLayout.anchors(geometry.orElseThrow(),terrain));
                    nativeSamples=0; // Requested HG streets are not fabricated observations of native lots.
                }else{
                    var hints = LostCitiesRoadCandidates.candidates(level.getSeed(), dimension, profile, geometry.get(), terrain);
                    if (!nativeFingerprint.equals(hints.nativeStreetFingerprint()))
                        throw new IllegalStateException("Native street policy changed during road initialization");
                    plan = RoadNetworkPlan.create(level.getSeed(), countries.state().countries(), geometry.get(), terrain, hints.anchors());
                    nativeSamples=hints.samples();
                }
                // The actual fresh-city survey is one-shot provenance. An unset
                // initialized flag alone cannot authorize a legacy world's future construction.
                boolean freshCity = !((ServerLevelData) level.getLevelData()).isInitialized()
                        && WorldCityServer.terrainDiagnosticsFor(level).isPresent();
                var origin = freshCity ? RoadNetworkSavedData.Origin.NEW_CITY_WORLD
                        : RoadNetworkSavedData.Origin.EXISTING_WORLD_PLAN_ONLY;
                saved = RoadNetworkSavedData.create(plan, nativeFingerprint, origin);
                storage.set(RoadNetworkSavedData.NAME, saved);
                diagnostics = new Diagnostics(true, nativeSamples, freshCity);
            } else {
                plan = saved.restore(countries.state().countries(), geometry.get(), terrain, nativeFingerprint);
                diagnostics = new Diagnostics(false, 0, saved.origin() == RoadNetworkSavedData.Origin.NEW_CITY_WORLD);
            }
            ACTIVE.put(level, new Active(plan, saved, diagnostics));
            LogUtils.getLogger().info("{} road planning graph {}: {} city sites, {} nodes, {} corridors, {} native anchor queries. No physical road construction.",
                    diagnostics.createdDuringLoad() ? "Created" : "Restored", plan.snapshot().fingerprint(),
                    plan.snapshot().anchors().size(), plan.snapshot().nodes().size(), plan.snapshot().edges().size(), diagnostics.anchorSamples());
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            pause(level, "Saved road geometry or street policy does not match. The original data is preserved and road planning is paused.");
            LogUtils.getLogger().error("Road planning initialization refused: {}", invalid.getMessage());
        }
    }

    private static void pause(ServerLevel level, String message) {
        ACTIVE.remove(level);
        NOTICES.put(level, message);
    }
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ACTIVE.remove(level); NOTICES.remove(level);
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        ACTIVE.keySet().removeIf(level -> level.getServer() == event.getServer());
        NOTICES.keySet().removeIf(level -> level.getServer() == event.getServer());
    }
}

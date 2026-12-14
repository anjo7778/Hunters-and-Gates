package com.huntersandgates.worldgen;

import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.mojang.logging.LogUtils;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.util.List;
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

/** Publishes immutable geometry/admission before spawn. Worldgen never reads mutable country records. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class WorldCityServer {
    private record ActivePlan(CitySitePlan geometry, CityTerrainSurvey.Result terrain,
                              CityTerrainSampler.Diagnostics diagnostics, List<CityGenerationDomains.Domain> domains, String providerPolicy) {
        private ActivePlan(CitySitePlan geometry,CityTerrainSurvey.Result terrain,CityTerrainSampler.Diagnostics diagnostics,List<CityGenerationDomains.Domain> domains){
            this(geometry,terrain,diagnostics,domains,"");
        }
        // Legacy fixtures and legacy checkpoints deliberately have no generation coordinator.
        private ActivePlan(CitySitePlan geometry, CityTerrainSurvey.Result terrain, CityTerrainSampler.Diagnostics diagnostics) {
            this(geometry, terrain, diagnostics, null, "");
        }
    }
    private static final Map<ServerLevel, ActivePlan> PLANS = new ConcurrentHashMap<>();
    private static final Map<ServerLevel, String> NOTICES = new ConcurrentHashMap<>();
    private static final String DISABLED = "Country records include planned city sites. Physical city generation is off in this world.";
    private WorldCityServer() {}

    public static boolean usesNativeProvider(ServerLevel level){
        var active=PLANS.get(level);return active!=null&&!active.providerPolicy().isEmpty();
    }
    /** All logical sites, including any site that the saved terrain survey did not admit. */
    public static Optional<CitySitePlan> planFor(ServerLevel level) {
        return Optional.ofNullable(PLANS.get(level)).map(ActivePlan::geometry);
    }
    public static Optional<CityTerrainSurvey.Result> terrainFor(ServerLevel level) {
        return Optional.ofNullable(PLANS.get(level)).map(ActivePlan::terrain);
    }
    /** Present only for a saved, explicitly selected coordinated generation policy. */
    public static Optional<List<CityGenerationDomains.Domain>> coordinatedDomainsFor(ServerLevel level) {
        return Optional.ofNullable(PLANS.get(level)).map(ActivePlan::domains);
    }
    /** Native CityWorld writes at FEATURES; it must not inherit Lost Cities' earlier atomic CARVERS writers. */
    public static Optional<List<CityGenerationDomains.Domain>> featureDomainsFor(ServerLevel level){
        return usesNativeProvider(level)?Optional.of(List.of()):coordinatedDomainsFor(level);
    }
    /** Present only in the creation session that actually sampled terrain; rejoin never resamples. */
    public static Optional<CityTerrainSampler.Diagnostics> terrainDiagnosticsFor(ServerLevel level) {
        return Optional.ofNullable(PLANS.get(level)).map(ActivePlan::diagnostics);
    }
    public static float cityFactor(ServerLevel level, int chunkX, int chunkZ) {
        ActivePlan active = PLANS.get(level);
        if (active == null) return 0;
        if (active.terrain() == null) return active.geometry().cityFactor(chunkX, chunkZ);
        return active.geometry().cityAtChunk(chunkX, chunkZ)
                .filter(site -> active.terrain().admitted(site.countryId(), site.cityId())).isPresent() ? 1 : 0;
    }
    public static String statusNotice(ServerLevel level) {
        ActivePlan active = PLANS.get(level);
        if (active == null) return NOTICES.getOrDefault(level, DISABLED);
        if (active.terrain() == null) return "City generation uses this world's saved city locations. Buildings appear as new areas generate.";
        var terrain = active.terrain();
        int total = terrain.decisions().size(), admitted = terrain.admittedSiteCount();
        long moved = terrain.decisions().stream().filter(d -> d.outcome() == CityTerrainSurvey.Outcome.RELOCATED).count();
        boolean unsupported = terrain.decisions().stream().anyMatch(d -> d.outcome() == CityTerrainSurvey.Outcome.UNSUPPORTED);
        return "Physical cities: " + admitted + " of " + total + " sites approved" + (moved > 0 ? ", " + moved + " moved to nearby land" : "") + ". "
                + (unsupported ? "This terrain generator is not supported for physical city placement."
                : admitted < total ? "Remaining sites keep their country records but have no suitable nearby location for buildings."
                : "Buildings appear as new areas generate.");
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void loaded(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Level.OVERWORLD)) return;
        var server = level.getServer(); CountryServer.requireThread(server);
        PLANS.remove(level); NOTICES.remove(level);
        boolean newGeography = CountryServer.consumeNewGeography(server);
        var root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        var owner = server.getSingleplayerProfile();
        Optional<Boolean> request = owner != null && owner.getId() != null
                ? NewWorldCityHandoff.consume(root, owner.getId()) : Optional.empty();
        if (owner == null) NewWorldCityHandoff.cancel();
        if (CityProviderServer.usesReplacementGenerator(level)
                &&CityProviderServer.publishedProvider(level).flatMap(selected->selected.planning(level)).isEmpty()) {
            NOTICES.put(level,"Native replacement generator owns this world. Legacy physical city construction is inactive.");
            return;
        }
        var storage = level.getDataStorage();
        // get() only reads an existing checkpoint. Its supplier is never used to
        // initialize one; all intentional first-world writes remain below.
        var factory = new SavedData.Factory<WorldCitySavedData>(
                WorldCitySavedData::unreadableFile, WorldCitySavedData::load, null);
        WorldCitySavedData saved = storage.get(factory, WorldCitySavedData.NAME);
        boolean checkpointFileExists = SaveCheckpointGuard.mayHaveCheckpoint(root.resolve("data"),WorldCitySavedData.NAME);
        if (saved == null && checkpointFileExists) saved = WorldCitySavedData.unreadableFile();
        // A failed writer may have changed CARVERS blocks. Refuse this schema-3
        // world before any fallback, including a missing optional native runtime.
        if (saved != null && saved.usesCoordinatedGeneration()) CityGenerationQuarantineSavedData.requireUsable(level);
        var nativePlanning=CityProviderServer.publishedProvider(level).flatMap(provider->provider.planning(level));
        if(nativePlanning.isPresent() || saved!=null && saved.usesNativeProvider()){
            loadNativeProvider(level,nativePlanning.orElseThrow(()->new IllegalStateException("This world requires its saved native city planning adapter")),
                    saved,newGeography,checkpointFileExists,request);
            return;
        }
        if (!LostCitiesIntegration.available()) return;
        var country = CountryServer.data(server);
        if (!country.healthy()) {
            pause(level, "Saved country geography could not be read. Physical city generation is paused.");
            return;
        }
        CitySitePlan geometry;
        try { geometry = CitySitePlan.of(level.getSeed(), country.state().countries()); }
        catch (IllegalArgumentException invalid) {
            pause(level, "Saved city footprints are invalid. Physical city generation is paused."); return;
        }
        boolean fresh = !((ServerLevelData) level.getLevelData()).isInitialized();

        // A saved/corrupt checkpoint or an imported country ledger must never be
        // treated as fresh just because a world-init flag or revision is zero.
        if (fresh && request.orElse(false) && newGeography && saved == null && !checkpointFileExists) {
            // Reject before the pause/fallback catch: a failed writer may have
            // left changed blocks at CARVERS, which ordinary FEATURES must not retry.
            CityGenerationQuarantineSavedData.requireUsable(level);
            try {
                var sampler = CityTerrainSampler.create(level);
                var terrain = sampler.supported()
                        ? CityTerrainSurvey.survey(level.getSeed(), country.state().countries(), sampler)
                        : CityTerrainSurvey.unsupported(level.getSeed(), country.state().countries());
                var proposed = country.state().validateInitialCitySites(terrain.countries());
                geometry = CitySitePlan.of(level.getSeed(), proposed);
                WorldCitySavedData checkpoint = WorldCitySavedData.createCoordinatedSurvey(geometry, terrain);
                var domains = checkpoint.restoreGenerationDomains(geometry, terrain);
                // Validate optional structure metadata before changing either country
                // geography or its activation checkpoint. This load event precedes
                // spawn generation; initialize performs no chunk requests.
                PLANS.put(level, new ActivePlan(geometry, terrain, sampler.diagnostics(), domains));
                CityStructureReferenceOracle.initialize(level, domains);
                if (!LostCitiesIntegration.bindNewWorldProfile(level)
                        || !LostCitiesIntegration.PROFILE.equals(LostCitiesIntegration.selectedProfile(level))) {
                    pause(level, "The new world's city profile could not be initialized. Physical city generation is paused."); return;
                }
                // Both results have been validated before either first-party
                // ledger is changed. Normal Minecraft saves still span two files.
                if (country.state().applyInitialCitySites(proposed)) country.setDirty();
                storage.set(WorldCitySavedData.NAME, checkpoint);
                LogUtils.getLogger().info("Surveyed {} city sites: {} admitted, {} paired samples, {} native height calls, geography {}, survey {}.",
                        terrain.decisions().size(), terrain.admittedSiteCount(), sampler.diagnostics().sampledCoordinates(),
                        sampler.diagnostics().baseHeightCalls(), geometry.fingerprint(), terrain.fingerprint());
                return;
            } catch (IllegalArgumentException | IllegalStateException invalid) {
                pause(level, "The initial city placement could not be validated. Physical city generation is paused.");
                LogUtils.getLogger().error("City terrain initialization failed: {}", invalid.getMessage());
                return;
            }
        }
        if (saved == null) {
            storage.set(WorldCitySavedData.NAME, WorldCitySavedData.create(false, geometry));
            if (request.orElse(false)) pause(level, "Existing country geography was preserved. New physical city placement was not enabled.");
            return;
        }
        if (!saved.healthy()) {
            pause(level, "Saved physical city data could not be read. It is preserved and city generation is paused."); return;
        }
        if (!saved.enabled()) return;
        if (!saved.matches(geometry) || !LostCitiesIntegration.PROFILE.equals(LostCitiesIntegration.selectedProfile(level))) {
            pause(level, "Saved city profile or geography does not match. Existing buildings are preserved and new city generation is paused."); return;
        }
        try {
            var terrain = saved.hasTerrainSurvey() ? saved.restoreSurvey(level.getSeed(), country.state().countries()) : null;
            var domains = saved.usesCoordinatedGeneration() ? saved.restoreGenerationDomains(geometry, terrain) : null;
            PLANS.put(level, new ActivePlan(geometry, terrain, null, domains));
            if (domains != null) CityStructureReferenceOracle.initialize(level, domains);
            LogUtils.getLogger().info("Restored physical city plan without resampling terrain: geography {}, checkpoint schema {}.",
                    geometry.fingerprint(), saved.schema());
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            pause(level, "Saved terrain decisions do not match the country records. City generation is paused.");
        }
    }
    /** Same country and physical-city owners; no native random placement or adoption of an existing world. */
    private static void loadNativeProvider(ServerLevel level,com.huntersandgates.worldgen.provider.CityPlanningIntegration adapter,
                                          WorldCitySavedData saved,boolean newGeography,boolean exists,Optional<Boolean> request){
        var country=CountryServer.data(level.getServer());
        HybridStartupProfile.phase("site_geometry");
        if(!country.healthy())throw new IllegalStateException("Native city generation requires readable saved country geography");
        var geometry=CitySitePlan.of(level.getSeed(),country.state().countries());
        CityTerrainSurvey.Result terrain;CityTerrainSampler.Diagnostics diagnostics=null;
        if(saved==null){
            if(exists||!newGeography||((ServerLevelData)level.getLevelData()).isInitialized())
                throw new IllegalStateException("Existing worlds cannot acquire a missing native physical-city checkpoint");
            if(request.isPresent()&&!request.orElseThrow())
                throw new IllegalStateException("The civilization generator conflicts with the selected cities-off setting; choose a terrain-only world instead");
            var sampler=CityTerrainSampler.create(level);
            if(!sampler.supported())throw new IllegalStateException("Selected native provider has no reviewed detached terrain sampler");
            HybridStartupProfile.phase("city_admission");
            terrain=CityTerrainSurvey.survey(level.getSeed(),country.state().countries(),sampler);
            HybridStartupProfile.phase("bind_new_sites");
            var proposed=country.state().validateInitialCitySites(terrain.countries());
            geometry=CitySitePlan.of(level.getSeed(),proposed);
            saved=WorldCitySavedData.createProviderSurvey(geometry,terrain,adapter.policy());
            // Native binding can veto before either existing first-party ledger is edited.
            adapter.bind(level,geometry,terrain);
            if(country.state().applyInitialCitySites(proposed))country.setDirty();
            level.getDataStorage().set(WorldCitySavedData.NAME,saved);diagnostics=sampler.diagnostics();
        }else{
            if(!saved.healthy()||!saved.usesNativeProvider()||!saved.matches(geometry)||!saved.providerPolicy().equals(adapter.policy()))
                throw new IllegalStateException("Saved native physical-city policy or geometry changed; original data is preserved");
            HybridStartupProfile.phase("restore_sites");
            terrain=saved.restoreSurvey(level.getSeed(),country.state().countries());
            adapter.bind(level,geometry,terrain);
        }
        PLANS.put(level,new ActivePlan(geometry,terrain,diagnostics,null,adapter.policy()));
        if(HybridStartupProfile.installed())HybridStartupProfile.phase("road_network", java.util.Map.of(
                "planned",terrain.decisions().size(),"admitted",terrain.admittedSiteCount(),"restored",diagnostics==null));
        LogUtils.getLogger().info("Native provider city policy {}: {} of {} HG sites admitted, geometry {}, survey {}, sampled this session {}",
                adapter.policy(),terrain.admittedSiteCount(),terrain.decisions().size(),geometry.fingerprint(),terrain.fingerprint(),diagnostics!=null);
    }
    private static void pause(ServerLevel level, String notice) {
        PLANS.remove(level); CityStructureReferenceOracle.unload(level);
        NOTICES.put(level, notice); LogUtils.getLogger().error(notice);
    }
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            PLANS.remove(level); NOTICES.remove(level); CityStructureReferenceOracle.unload(level);
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        for (ServerLevel level : PLANS.keySet()) if (level.getServer() == event.getServer()) CityStructureReferenceOracle.unload(level);
        PLANS.keySet().removeIf(level -> level.getServer() == event.getServer());
        NOTICES.keySet().removeIf(level -> level.getServer() == event.getServer());
        // A next-world draft may already exist while an old server stops.
    }
}

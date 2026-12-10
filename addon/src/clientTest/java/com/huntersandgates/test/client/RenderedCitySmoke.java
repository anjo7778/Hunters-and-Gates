package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.client.settings.CountryClient;
import com.huntersandgates.client.settings.CountryScreen;
import com.huntersandgates.client.settings.PowerSettingsClient;
import com.huntersandgates.client.settings.PowerSettingsScreen;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityGenerationDomains;
import com.huntersandgates.worldgen.CityStructureReferenceOracle;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import mcjty.lostcities.LostCities;
import mcjty.lostcities.api.ILostChunkInfo;
import mcjty.lostcities.api.ILostCityInformation;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.slf4j.Logger;

/**
 * Real normal-noise creation, generated city blocks, and same-world save/rejoin.
 * This class is selected only by the isolated cityClientSmoke entrypoint. Native
 * Lost Cities types are deliberately absent from the ordinary client fixture.
 * Observation uses a spectator and synthetic native widgets; it is not a human
 * playtest, an intercity road test, or a second-world generation-order proof.
 */
public final class RenderedCitySmoke {
    private static final Logger LOG = LogUtils.getLogger();
    private static final long SEED = 9L;
    private static final String WORLD = "hunters-gates-city-smoke";
    private static final CountryConfig COUNTRIES = new CountryConfig(1, 1024, 1);
    private static final int MAX_SITE_CANDIDATES = 49;
    // Two 7x7 searches, one outside chunk, and five same-world rereads.
    private static final int MAX_CHUNK_REQUESTS = MAX_SITE_CANDIDATES * 2 + 6;
    private static final long TOTAL_DEADLINE_NANOS = 1_080_000_000_000L;
    private static final long STEP_DEADLINE_NANOS = 180_000_000_000L;
    private static final String HASH_SCOPE = "all block registry IDs in the recorded 16x16 chunk/Y slab, ordered y/z/x; mutable state properties excluded";
    private final Minecraft mc = Minecraft.getInstance();
    private final Path output;
    private final Queue<Step> steps = new ArrayDeque<>();
    private final List<String> passed = new ArrayList<>();
    private final Map<String, Object> screenshots = new LinkedHashMap<>();
    private final long totalStart = System.nanoTime();
    private final CityFixtureWatchdog watchdog;
    private final NativeRoadNetworkClientProbe roads = new NativeRoadNetworkClientProbe();
    private Step current;
    private long watchdogStep;
    private int tick;
    private int worldFrames;
    private int renderedFrames;
    private int lastGuiStepFrame = -1;
    private boolean inTick;
    private boolean finished;
    private boolean creating;
    private boolean reloading;
    private UUID playerId;
    private String savedWorldFolder = WORLD;
    private String captureName;
    private boolean captureGui;
    private int captureAfterFrame;
    private volatile int chunkRequests;
    private volatile CitySitePlan cityPlan;
    private volatile CityTerrainSurvey.Result initialTerrain;
    private volatile Map<String, Object> terrainEvidence = Map.of();
    private volatile Map<String, Object> generationEvidence = Map.of();
    private List<CityGenerationDomains.Domain> initialDomains = List.of();
    private volatile CityPhysicalAudit physicalAudit;
    private volatile Throwable asynchronousFailure;
    private boolean initialPhysicalComplete;
    private volatile String profile = "";
    private volatile Observer observer;
    // Immutable publications prevent report writes racing the server probes.
    private volatile Map<String, Object> siteEvidence = Map.of();
    private volatile Map<String, Object> outsideEvidence = Map.of();
    private volatile Map<String, Object> rejoinEvidence = Map.of();
    // The following collections are owned only by the integrated-server thread.
    private final Map<String, SiteProbe> probes = new LinkedHashMap<>();
    private final List<BlockSample> savedSamples = new ArrayList<>();
    private final Map<String, String> reopenedHashes = new LinkedHashMap<>();
    private int rejoinSampleIndex;

    public RenderedCitySmoke() {
        if (!Boolean.getBoolean("huntersgates.citySmoke"))
            throw new IllegalStateException("City verification requires the isolated cityClientSmoke profile.");
        output = mc.gameDirectory.toPath().resolve("city-evidence");
        watchdog = new CityFixtureWatchdog(CityFixtureWatchdog.Fixture.SMOKE, output, totalStart,
                TOTAL_DEADLINE_NANOS, STEP_DEADLINE_NANOS);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::loaded);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) -> {
            if (mc.screen == null) mc.mouseHandler.releaseMouse();
        });
        NeoForge.EVENT_BUS.addListener(this::worldRendered);
        NeoForge.EVENT_BUS.addListener(this::frameRendered);
        plan();
        report("running", null);
    }

    private void plan() {
        waitFor("title screen ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
        action("open actual normal world creation", () -> {
            check(ModList.get().isLoaded("lostcities") && LostCitiesIntegration.available(),
                    "The pinned optional Lost Cities runtime is unavailable");
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(30);
            mc.options.enableVsync().set(false);
            mc.options.guiScale().set(2);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            CreateWorldScreen.openFresh(mc, new TitleScreen());
        });
        waitFor("native creation screen ready", () -> mc.screen instanceof CreateWorldScreen);
        action("set fixed normal-noise seed and disposable observation rules", () -> {
            var state = ((CreateWorldScreen) mc.screen).getUiState();
            state.setName(WORLD);
            savedWorldFolder = state.getTargetFolder();
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
            state.setDifficulty(Difficulty.NORMAL);
            state.setAllowCommands(true);
            state.setSeed(Long.toString(SEED));
            state.setGenerateStructures(true);
            state.setBonusChest(false);
            state.setWorldType(state.getNormalPresetList().stream()
                    .filter(type -> type.preset() != null && type.preset().is(WorldPresets.NORMAL))
                    .findFirst().orElseThrow());
            state.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(0, null);
        });
        action("open Hunters and Gates creation tab", () -> clickWidget("Hunters & Gates"));
        action("open native creation settings", () -> clickWidget(PowerSettingsClient.ENTRY_LABEL));
        waitFor("creation settings ready", () -> mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen screen && screen.isCreationDraft());
        action("open country creation editor", () -> clickWidget(CountryClient.ENTRY_LABEL));
        waitFor("country creation editor ready", () -> mc.screen instanceof CountryScreen screen && screen.isCreationDraft());
        action("edit country and regional-site counts", () -> {
            check(countryScreen().physicalCitiesAvailable(), "The new-world city toggle must be available");
            check(!countryScreen().physicalCitiesDraft(), "Physical cities must default to Off");
            editWidget("Countries").setValue("1");
            editWidget("Country size in blocks").setValue("1024");
            editWidget("Regional city sites per country").setValue("1");
            countryList().setScrollAmount(180);
        });
        action("enable physical cities through real toggle", () -> clickWidget("Physical cities: Off"));
        action("apply country and physical-city choices", () -> {
            clickWidget("Use for this world");
            check(countryScreen().resultStatus().equals("draft_applied")
                            && countryScreen().configDraft().equals(COUNTRIES)
                            && countryScreen().physicalCitiesDraft(),
                    "The creation editor did not apply both country geometry and physical cities");
        });
        capture("cities_creation", true);
        action("return to parent creation settings", () -> clickWidget("Done"));
        action("return to native creation screen", () -> clickWidget("Done"));
        action("create actual configured world", () -> {
            creating = true;
            clickWidget(Component.translatable("selectWorld.create").getString());
        });
        waitFor("actual singleplayer world joined", this::joined);
        action("retain actual client identity", () -> {
            playerId = mc.player.getUUID();
            creating = false;
            mc.getWindow().setTitle("Hunters & Gates city verification - disposable");
        });
        serverAction("verify active country plan and native profile", this::beginWorld);
        for (String name : List.of("capital", "regional")) {
            serverAwait(name + " actual building and street blocks verified", player -> probeSite(player, name));
            serverAction("position observer at " + name, player -> positionObserver(player, name));
            waitFor(name + " city chunks and observer synchronized", this::observerReady);
            waitTicks(name + " generated scene settles", 80);
            capture(name + "_skyline", false);
        }
        serverAction("outside footprint denies native city generation", this::probeOutside);
        serverAction("verify every actual city foundation and adjoining terrain column", player -> {
            check(physicalAudit != null, "Fresh city physical capture did not bind before spawn generation");
            physicalAudit.finish();
            initialPhysicalComplete = true;
        });
        serverAction("checkpoint actual generated blocks before save", player -> {
            check(savedSamples.size() == 5, "Expected capital/regional buildings and streets plus outside sample");
            // Retain hashes from the actual block scans. No uncounted chunk
            // request or world mutation is performed while publishing them.
            publishSites();
            outsideEvidence = outsideMap(savedSamples.getLast());
        });
        action("prepare connected client road feedback", roads::prepareClientStatus);
        serverAction("inspect automatic road topology with real permission-zero commands", roads::beforeSave);
        waitFor("actual road status and planned route feedback received", roads::clientStatusVisible);
        capture("roads_status", false);
        action("restore city observer chat options", roads::restoreClientStatus);
        action("save and close actual city world", () -> {
            reloading = true;
            disconnectTestWorld();
        });
        waitFor("city server fully closed", () -> mc.player == null && mc.level == null && mc.getSingleplayerServer() == null);
        action("reopen exact saved city world", () -> mc.createWorldOpenFlows().openWorld(savedWorldFolder,
                () -> fail(new IllegalStateException("The actual saved city world could not be reopened"))));
        waitFor("saved city world joined", this::joined);
        serverAction("rejoin preserves native profile and country geometry", this::beginRejoin);
        serverAction("rejoin preserves automatic road graph and planned route", roads::afterReconnect);
        serverAwait("rejoin preserves all generated block hashes", this::probeRejoin);
        serverAction("position rejoined capital observer", player -> positionObserver(player, "capital"));
        waitFor("rejoined city chunks and observer synchronized", this::observerReady);
        waitTicks("rejoined scene settles", 60);
        capture("city_rejoined", false);
        action("city evidence complete", () -> {
            check(screenshots.keySet().containsAll(List.of("cities_creation", "capital_skyline", "regional_skyline", "roads_status", "city_rejoined")),
                    "A required native UI or city screenshot is absent");
            check(Boolean.TRUE.equals(rejoinEvidence.get("hashes_unchanged")), "Save/rejoin did not verify actual generated blocks");
            check(chunkRequests <= MAX_CHUNK_REQUESTS, "Explicit chunk request bound exceeded");
        });
        action("clean city client shutdown", this::disconnectTestWorld);
        waitFor("final city server fully closed", () -> mc.player == null && mc.level == null && mc.getSingleplayerServer() == null);
    }

    private void loaded(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !Level.OVERWORLD.equals(level.dimension())) return;
        if (!level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize()
                .getFileName().toString().equals(savedWorldFolder)) return;
        try {
            check(level.getSeed() == SEED, "Physical capture attached to the wrong actual seed");
            roads.loaded(level, reloading);
            if (reloading || physicalAudit != null) return;
            var plan = WorldCityServer.planFor(level).orElseThrow();
            physicalAudit = CityPhysicalAudit.bind(level, CityPhysicalAudit.protectedChunksForSites(level, plan.sites()));
        } catch (Throwable error) { asynchronousFailure = error; }
    }

    private void beginWorld(ServerPlayer player) {
        var level = player.serverLevel();
        check(level.getSeed() == SEED, "The actual world did not use the requested seed");
        check(level.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator,
                "City evidence must use normal noise terrain, not a flat world");
        check(CountryServer.data(player.server).state().config().equals(COUNTRIES), "Country creation settings were not persisted");
        cityPlan = WorldCityServer.planFor(level).orElseThrow(() -> new IllegalStateException("Physical city generation is not active"));
        check(cityPlan.siteCount() == 2, "Expected one capital and one regional city site");
        initialTerrain = WorldCityServer.terrainFor(level).orElseThrow(() -> new IllegalStateException("Fresh city world has no saved terrain survey"));
        initialDomains = WorldCityServer.coordinatedDomainsFor(level)
                .orElseThrow(() -> new IllegalStateException("Fresh city world did not select the coordinated native policy"));
        generationEvidence = Map.of("schema", 3, "policy", CityGenerationDomains.POLICY,
                "fingerprint", CityGenerationDomains.fingerprint(initialDomains),
                "rejoin_unchanged", false, "retained_structure_domains", 0);
        check(initialTerrain.admittedSiteCount() == 2, "Both fixed smoke sites must be admitted naturally by the terrain survey");
        var diagnostics = WorldCityServer.terrainDiagnosticsFor(level).orElseThrow(() -> new IllegalStateException("Fresh city creation did not sample terrain"));
        terrainEvidence = Map.of("policy_version", CityTerrainSurvey.POLICY_VERSION, "seed", initialTerrain.seed(),
                "fingerprint", initialTerrain.fingerprint(), "decisions", initialTerrain.decisions(),
                "countries", initialTerrain.countries(), "sampled_coordinates", initialTerrain.sampledCoordinates(),
                "sampler_diagnostics", diagnostics);
        profile = LostCitiesIntegration.selectedProfile(level);
        check(LostCitiesIntegration.PROFILE.equals(profile), "The actual native Lost Cities profile is not selected: " + profile);
        for (var site : cityPlan.sites()) {
            String name = site.capital() ? "capital" : "regional";
            check(!probes.containsKey(name), "Duplicate fixture city category");
            probes.put(name, new SiteProbe(site));
        }
        check(probes.size() == 2, "Capital and regional sites must both be present");
        player.setGameMode(GameType.SPECTATOR);
        level.setDayTime(6000);
        level.setWeatherParameters(1_000_000, 0, false, false);
    }

    private boolean probeSite(ServerPlayer player, String name) {
        var level = player.serverLevel();
        SiteProbe probe = probes.get(name);
        check(probe != null, "No planned " + name + " site");
        if (probe.building != null && probe.street != null) return true;
        check(probe.next < probe.candidates.size(), "No verified building and paved street within bounded " + name
                + " search; generated candidates=" + probe.next + ", building=" + (probe.building != null)
                + ", street=" + (probe.street != null));
        ChunkPoint point = probe.candidates.get(probe.next++);
        ChunkAccess chunk = fullChunk(level, point.x(), point.z());
        check(WorldCityServer.cityFactor(level, point.x(), point.z()) == 1,
                "The city probe escaped its admitted footprint");
        ILostCityInformation information = information(level);
        // Native API explicitly forbids getChunkInfo during world generation.
        // fullChunk returned FULL before this read-only metadata query.
        ILostChunkInfo nativeChunk = information.getChunkInfo(point.x(), point.z());
        if (!nativeChunk.isCity()) {
            // An eligible chunk may still be excluded by native generation.
            // Keep it inside the same search budget without guessing a reason.
            probe.nativeNoncityCandidates++;
            publishSites();
            return false;
        }
        check(nativeChunk.getRuinLevel() == -1 && nativeChunk.getExplosions().isEmpty(),
                "The modern city profile unexpectedly includes native decay");
        int ground = information.getRealHeight(nativeChunk.getCityLevel());
        if (nativeChunk.getBuildingType() != null && probe.building == null) {
            BlockSample sample = scan(chunk, name + "_building", nativeChunk, ground,
                    ground + 1, Math.min(level.getMaxBuildHeight() - 1, ground + Math.min(96, Math.max(24, nativeChunk.getNumFloors() * 6 + 12))));
            if (sample.manufactured() >= 128 && sample.glass() >= 8 && sample.heightSpan() >= 8) {
                probe.building = sample;
                savedSamples.add(sample);
            }
        } else if (nativeChunk.getBuildingType() == null && probe.street == null) {
            BlockSample sample = scan(chunk, name + "_street", nativeChunk, ground, ground - 2, ground + 10);
            if (sample.pavedColumns() >= 128 && sample.clearPavedColumns() >= 96 && sample.throughPavedLines() >= 1) {
                probe.street = sample;
                savedSamples.add(sample);
            }
        }
        publishSites();
        return probe.building != null && probe.street != null;
    }

    private void probeOutside(ServerPlayer player) {
        var level = player.serverLevel();
        int x = cityPlan.sites().stream().mapToInt(CitySitePlan.Site::maxChunkX).max().orElseThrow() + 4;
        int z = cityPlan.sites().stream().mapToInt(CitySitePlan.Site::maxChunkZ).max().orElseThrow() + 4;
        check(cityPlan.cityAtChunk(x, z).isEmpty(), "Outside fixture lies inside a city footprint");
        ChunkAccess chunk = fullChunk(level, x, z);
        var nativeChunk = information(level).getChunkInfo(x, z);
        check(WorldCityServer.cityFactor(level, x, z) == 0 && !nativeChunk.isCity() && nativeChunk.getBuildingType() == null,
                "An outside-footprint chunk was admitted by the native city generator");
        int ground = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 8, 8);
        BlockSample sample = scan(chunk, "outside", nativeChunk, ground, Math.max(level.getMinBuildHeight(), ground - 2),
                Math.min(level.getMaxBuildHeight() - 1, ground + 32));
        savedSamples.add(sample);
        outsideEvidence = outsideMap(sample);
    }

    private void beginRejoin(ServerPlayer player) {
        var level = player.serverLevel();
        CitySitePlan reopened = WorldCityServer.planFor(level).orElseThrow(() -> new IllegalStateException("Physical city plan vanished after rejoin"));
        check(level.getSeed() == SEED && CountryServer.data(player.server).state().config().equals(COUNTRIES),
                "The reopened world lost its seed or country configuration");
        check(profile.equals(LostCitiesIntegration.selectedProfile(level)), "The saved native city profile changed after rejoin");
        check(cityPlan.fingerprint().equals(reopened.fingerprint()) && cityPlan.sites().equals(reopened.sites()),
                "City geometry changed after rejoin");
        var restoredTerrain = WorldCityServer.terrainFor(level).orElseThrow(() -> new IllegalStateException("Saved terrain decisions vanished after rejoin"));
        check(initialTerrain.fingerprint().equals(restoredTerrain.fingerprint())
                        && initialTerrain.decisions().equals(restoredTerrain.decisions())
                        && WorldCityServer.terrainDiagnosticsFor(level).isEmpty(),
                "Saved terrain decisions changed or terrain was resampled on rejoin");
        var restoredDomains = WorldCityServer.coordinatedDomainsFor(level)
                .orElseThrow(() -> new IllegalStateException("Saved native generation policy vanished after rejoin"));
        check(initialDomains.equals(restoredDomains) && restoredDomains.stream()
                        .allMatch(domain -> CityStructureReferenceOracle.hasPreparedFacts(level, domain)),
                "Rejoin changed dependency geometry or lost complete structure facts before city reads");
        generationEvidence = Map.of("schema", 3, "policy", CityGenerationDomains.POLICY,
                "fingerprint", CityGenerationDomains.fingerprint(restoredDomains),
                "rejoin_unchanged", true, "retained_structure_domains", restoredDomains.size());
        player.setGameMode(GameType.SPECTATOR);
        level.setDayTime(6000);
        rejoinEvidence = Map.of("profile_unchanged", true, "geometry_unchanged", true, "hashes_unchanged", false,
                "profile", LostCitiesIntegration.selectedProfile(level), "plan_fingerprint", reopened.fingerprint(),
                "hashes", Map.of(), "world_folder", savedWorldFolder,
                "terrain_unchanged", true, "terrain_fingerprint", restoredTerrain.fingerprint(), "terrain_resampled", false);
        reloading = false;
    }

    private boolean probeRejoin(ServerPlayer player) {
        check(rejoinSampleIndex < savedSamples.size(), "Rejoin probe ran after completion");
        BlockSample sample = savedSamples.get(rejoinSampleIndex++);
        var level = player.serverLevel();
        ChunkAccess chunk = fullChunk(level, sample.chunkX(), sample.chunkZ());
        var nativeChunk = information(level).getChunkInfo(sample.chunkX(), sample.chunkZ());
        check(nativeChunk.isCity() == sample.nativeCity()
                        && java.util.Objects.equals(nativeChunk.getBuildingType(), sample.buildingType()),
                "Native city metadata changed after rejoin for " + sample.name());
        String hash = blockHash(chunk, sample);
        check(sample.sha256().equals(hash), "Generated block IDs changed after save/rejoin for " + sample.name()
                + "; before=" + sample.sha256() + ", after=" + hash);
        reopenedHashes.put(sample.name(), hash);
        boolean complete = rejoinSampleIndex == savedSamples.size();
        rejoinEvidence = Map.of("profile_unchanged", true, "geometry_unchanged", true, "hashes_unchanged", complete,
                "profile", LostCitiesIntegration.selectedProfile(level),
                "plan_fingerprint", WorldCityServer.planFor(level).orElseThrow().fingerprint(),
                "hashes", Map.copyOf(reopenedHashes), "world_folder", savedWorldFolder,
                "terrain_unchanged", true, "terrain_fingerprint", initialTerrain.fingerprint(), "terrain_resampled", false);
        return complete;
    }

    private void positionObserver(ServerPlayer player, String name) {
        SiteProbe probe = probes.get(name);
        check(probe != null && probe.building != null && probe.street != null, "Cannot show an unverified city");
        var site = probe.site;
        double x = site.centerX() - site.radius() * .60;
        double z = site.centerZ() + site.radius() * .90;
        double y = probe.building.groundY() + Math.max(64, Math.min(100, probe.building.floors() * 6 + 20));
        double targetY = probe.building.groundY() + 20;
        float yaw = (float) Math.toDegrees(Math.atan2(-(site.centerX() - x), site.centerZ() - z));
        float pitch = (float) -Math.toDegrees(Math.atan2(targetY - y, Math.hypot(site.centerX() - x, site.centerZ() - z)));
        player.setGameMode(GameType.SPECTATOR);
        player.connection.teleport(x, y, z, yaw, pitch);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        observer = new Observer(name, x, y, z, yaw, pitch,
                probe.building.chunkX(), probe.building.chunkZ(), probe.street.chunkX(), probe.street.chunkZ());
    }

    private boolean observerReady() {
        Observer view = observer;
        return view != null && joined() && mc.player.distanceToSqr(view.x(), view.y(), view.z()) < 4
                && mc.level.getChunkSource().hasChunk(view.buildingX(), view.buildingZ())
                && mc.level.getChunkSource().hasChunk(view.streetX(), view.streetZ());
    }

    private ChunkAccess fullChunk(ServerLevel level, int x, int z) {
        check(++chunkRequests <= MAX_CHUNK_REQUESTS, "Explicit FULL chunk request limit exceeded");
        ChunkAccess chunk = level.getChunk(x, z, ChunkStatus.FULL, true);
        check(chunk != null && chunk.getPersistedStatus().isOrAfter(ChunkStatus.FULL), "Requested chunk is not fully generated");
        check(physicalAudit != null, "Physical capture is unavailable for the actual FULL result");
        if (initialPhysicalComplete) physicalAudit.verifyReopened(chunk);
        else physicalAudit.observeFull(chunk);
        return chunk;
    }

    private static ILostCityInformation information(ServerLevel level) {
        var information = LostCities.lostCitiesImp.getLostInfo(level);
        check(information != null, "Native Lost Cities information is unavailable for the actual level");
        return information;
    }

    private static BlockSample scan(ChunkAccess chunk, String name, ILostChunkInfo nativeChunk,
                                    int ground, int minY, int maxY) {
        check(maxY >= minY && maxY - minY < 128, "Block scan height is not bounded");
        Map<String, Integer> counts = new TreeMap<>();
        int manufactured = 0, glass = 0, lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
        var pos = new BlockPos.MutableBlockPos();
        for (int y = minY; y <= maxY; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            String id = blockId(chunk, pos.set(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z));
            counts.merge(id, 1, Integer::sum);
            if (manufactured(id)) { manufactured++; lowest = Math.min(lowest, y); highest = Math.max(highest, y); }
            if (id.contains("glass")) glass++;
        }
        boolean[][] clear = new boolean[16][16];
        int paved = 0, clearPaved = 0, throughLines = 0;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            boolean any = false;
            for (int y = ground - 2; y <= ground + 7; y++) {
                int blockX = chunk.getPos().getMinBlockX() + x, blockZ = chunk.getPos().getMinBlockZ() + z;
                if (!paving(blockId(chunk, pos.set(blockX, y, blockZ)))) continue;
                any = true;
                if (chunk.getBlockState(pos.set(blockX, y + 1, blockZ)).isAir()
                        && chunk.getBlockState(pos.set(blockX, y + 2, blockZ)).isAir()
                        && chunk.getBlockState(pos.set(blockX, y + 3, blockZ)).isAir()) clear[x][z] = true;
            }
            if (any) paved++;
            if (clear[x][z]) clearPaved++;
        }
        for (int line = 0; line < 16; line++) {
            boolean acrossX = true, acrossZ = true;
            for (int offset = 0; offset < 16; offset++) {
                acrossX &= clear[offset][line]; acrossZ &= clear[line][offset];
            }
            if (acrossX) throughLines++;
            if (acrossZ) throughLines++;
        }
        BlockSample sample = new BlockSample(name, chunk.getPos().x, chunk.getPos().z, minY, maxY, ground,
                nativeChunk.isCity(), nativeChunk.getBuildingType(), nativeChunk.getNumFloors(),
                nativeChunk.getRuinLevel(), nativeChunk.getExplosions().size(), Map.copyOf(counts),
                manufactured, glass, manufactured == 0 ? 0 : highest - lowest + 1, paved, clearPaved, throughLines, "");
        return sample.withHash(blockHash(chunk, sample));
    }

    private static boolean manufactured(String id) {
        return paving(id) || id.contains("glass") || id.contains("_planks") || id.contains("iron_bars")
                || id.contains("_stairs") || id.contains("_bricks") || id.equals("minecraft:bricks") || id.contains("quartz");
    }

    private static boolean paving(String id) {
        return id.endsWith("_concrete") || id.endsWith("_terracotta") || id.contains("smooth_stone")
                || id.contains("smooth_quartz") || id.equals("minecraft:bricks")
                || id.equals("minecraft:stone_bricks") || id.equals("minecraft:quartz_block");
    }

    private static String blockId(ChunkAccess chunk, BlockPos position) {
        return BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(position).getBlock()).toString();
    }

    private static String blockHash(ChunkAccess chunk, BlockSample sample) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update((sample.chunkX() + ":" + sample.chunkZ() + ":" + sample.minY() + ":" + sample.maxY() + "\n")
                    .getBytes(StandardCharsets.UTF_8));
            var pos = new BlockPos.MutableBlockPos();
            for (int y = sample.minY(); y <= sample.maxY(); y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                String id = blockId(chunk, pos.set(sample.chunkX() * 16 + x, y, sample.chunkZ() * 16 + z));
                digest.update(id.getBytes(StandardCharsets.UTF_8));
                digest.update((byte) '\n');
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private void publishSites() {
        Map<String, Object> published = new LinkedHashMap<>();
        for (var entry : probes.entrySet()) {
            var probe = entry.getValue();
            Map<String, Object> site = new LinkedHashMap<>();
            site.put("geometry", siteMap(probe.site));
            site.put("candidate_requests", probe.next);
            site.put("native_noncity_candidates", probe.nativeNoncityCandidates);
            if (probe.building != null) site.put("building", sampleMap(latestSample(probe.building)));
            if (probe.street != null) site.put("street", sampleMap(latestSample(probe.street)));
            published.put(entry.getKey(), Map.copyOf(site));
        }
        siteEvidence = Map.copyOf(published);
    }

    private BlockSample latestSample(BlockSample original) {
        return savedSamples.stream().filter(sample -> sample.name().equals(original.name())).findFirst().orElse(original);
    }

    private static Map<String, Object> siteMap(CitySitePlan.Site site) {
        return Map.of("country_id", site.countryId(), "city_id", site.cityId(), "center_x", site.centerX(),
                "center_z", site.centerZ(), "radius", site.radius(), "capital", site.capital(),
                "chunk_bounds", List.of(site.minChunkX(), site.minChunkZ(), site.maxChunkX(), site.maxChunkZ()));
    }

    private static Map<String, Object> sampleMap(BlockSample sample) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("chunk_x", sample.chunkX()); result.put("chunk_z", sample.chunkZ());
        result.put("min_y", sample.minY()); result.put("max_y", sample.maxY()); result.put("ground_y", sample.groundY());
        result.put("native_city", sample.nativeCity()); result.put("native_building", sample.buildingType());
        result.put("floors", sample.floors()); result.put("ruin_level", sample.ruinLevel()); result.put("explosions", sample.explosions());
        result.put("block_counts", sample.counts()); result.put("manufactured_blocks", sample.manufactured());
        result.put("block_count", (sample.maxY() - sample.minY() + 1) * 256);
        result.put("glass_blocks", sample.glass()); result.put("height_span", sample.heightSpan());
        result.put("paved_columns", sample.pavedColumns()); result.put("clear_paved_columns", sample.clearPavedColumns());
        result.put("clearance_blocks", 3);
        result.put("through_paved_lines", sample.throughPavedLines()); result.put("sha256", sample.sha256());
        result.put("hash_scope", HASH_SCOPE);
        return java.util.Collections.unmodifiableMap(result);
    }

    private static Map<String, Object> outsideMap(BlockSample sample) {
        Map<String, Object> result = new LinkedHashMap<>(sampleMap(sample));
        result.put("city_factor", 0);
        result.put("scope", "one generated chunk outside every admitted city footprint; independent non-city structures are allowed");
        return java.util.Collections.unmodifiableMap(result);
    }

    private CountryScreen countryScreen() {
        check(mc.screen instanceof CountryScreen, "Country creation screen is not open");
        return (CountryScreen) mc.screen;
    }

    private AbstractSelectionList<?> countryList() {
        return countryScreen().children().stream().filter(AbstractSelectionList.class::isInstance)
                .map(child -> (AbstractSelectionList<?>) child).findFirst().orElseThrow();
    }

    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children) {
        var result = new ArrayList<AbstractWidget>();
        for (var child : children) {
            if (child instanceof AbstractWidget widget) result.add(widget);
            if (child instanceof ContainerEventHandler container) result.addAll(widgets(container.children()));
        }
        return result;
    }

    private EditBox editWidget(String label) {
        return widgets(countryScreen().children()).stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                .filter(field -> field.active && field.getMessage().getString().equals(label)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing active native field: " + label));
    }

    private void clickWidget(String label) {
        var screen = mc.screen;
        check(screen != null, "No native screen for " + label);
        var widget = widgets(screen.children()).stream()
                .filter(item -> item.active && item.visible && item.getMessage().getString().equals(label)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing active native widget: " + label));
        check(widget.getX() >= 0 && widget.getY() >= 0 && widget.getRight() <= screen.width && widget.getBottom() <= screen.height,
                "Native widget has no visible layout: " + label);
        double x = widget.getX() + widget.getWidth() / 2.0, y = widget.getY() + widget.getHeight() / 2.0;
        check(screen.mouseClicked(x, y, 0), "Native screen rejected its widget click: " + label);
        screen.mouseReleased(x, y, 0);
        if (widget instanceof TabButton tab) check(tab.isSelected(), "Native creation tab did not become selected");
    }

    private boolean joined() { return mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null; }

    private void disconnectTestWorld() {
        if (physicalAudit != null) physicalAudit.stop();
        if (mc.level != null) mc.level.disconnect();
        mc.disconnect(new TitleScreen());
    }

    private void action(String name, Runnable begin) { steps.add(new Step(name, begin, () -> true)); }
    private void waitFor(String name, BooleanSupplier done) { steps.add(new Step(name, () -> {}, done)); }
    private void waitTicks(String name, int count) {
        int[] until = new int[1];
        steps.add(new Step(name, () -> until[0] = tick + count, () -> tick >= until[0]));
    }
    private void serverAction(String name, Consumer<ServerPlayer> action) {
        serverAwait(name, player -> { action.accept(player); return true; });
    }
    private void serverAwait(String name, Function<ServerPlayer, Boolean> condition) {
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            @Override public boolean getAsBoolean() {
                if (pending == null) {
                    var server = mc.getSingleplayerServer();
                    check(server != null, "Integrated server absent: " + name);
                    pending = server.submit(() -> {
                        var player = server.getPlayerList().getPlayer(playerId);
                        check(player != null, "Actual server player absent: " + name);
                        return condition.apply(player);
                    });
                    return false;
                }
                if (!pending.isDone()) return false;
                boolean done = pending.join();
                pending = null;
                return done;
            }
        }
        steps.add(new Step(name, () -> {}, new Poll()));
    }

    private void capture(String name, boolean gui) {
        action("request " + name + " screenshot", () -> {
            captureName = name; captureGui = gui;
            captureAfterFrame = (gui ? renderedFrames : worldFrames) + (gui ? 3 : 30);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            // Keep native quest/chat HUDs from obscuring the generated city.
            // This changes only the disposable observer's presentation.
            mc.options.hideGui = !gui && !name.equals("roads_status");
        });
        waitFor(name + " screenshot saved", () -> screenshots.containsKey(name));
    }

    private void worldRendered(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) worldFrames++;
    }

    private void frameRendered(RenderFrameEvent.Post event) {
        renderedFrames++;
        if (finished || !watchdog.active() || captureName == null) return;
        if (captureGui) {
            if (renderedFrames < captureAfterFrame || !(mc.screen instanceof CountryScreen screen)
                    || !screen.isCreationDraft() || !screen.physicalCitiesDraft()
                    || !screen.resultStatus().equals("draft_applied")) return;
        } else if (worldFrames < captureAfterFrame || !observerReady()
                || captureName.equals("roads_status") && !roads.clientStatusVisible()) return;
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            check(image.getWidth() >= 640 && image.getHeight() >= 360, "City framebuffer is too small");
            var colors = new HashSet<Integer>();
            for (int y = 0; y < image.getHeight(); y += 11) for (int x = 0; x < image.getWidth(); x += 11)
                colors.add(image.getPixelRGBA(x, y));
            Files.createDirectories(output);
            String name = captureName;
            Path path = output.resolve(name + ".png");
            // Retain failing screenshots for diagnostics as well as successful frames.
            image.writeToFile(path);
            check(captureGui ? CityFramebufferDetail.hasDashboardDetail(image) : colors.size() > 32,
                    "City framebuffer lacks rendered scene detail" + ": " + name + ", sampled colors=" + colors.size());
            Map<String, Object> captured = new LinkedHashMap<>();
            captured.put("filename", name + ".png"); captured.put("width", image.getWidth()); captured.put("height", image.getHeight());
            captured.put("sampled_colors", colors.size()); captured.put("world_frame", worldFrames);
            captured.put("sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))));
            captured.put("viewpoint", captureGui ? "actual applied CountryScreen" : "test-only spectator observing unmodified generated city");
            if (captureGui) {
                captured.put("screen", "huntersgates_countries"); captured.put("creation", true);
                captured.put("page", "CREATION");
                captured.put("physical_cities", true); captured.put("result_status", countryScreen().resultStatus());
            } else {
                captured.put("site", observer.site()); captured.put("camera_type", mc.options.getCameraType().name());
                captured.put("observer_position", List.of(observer.x(), observer.y(), observer.z()));
                captured.put("observer_aim", List.of(observer.yaw(), observer.pitch()));
                var observed = cityPlan.sites().stream().filter(site -> site.capital() == observer.site().equals("capital"))
                        .findFirst().orElseThrow();
                captured.put("country_id", observed.countryId()); captured.put("city_id", observed.cityId());
                captured.put("plan_fingerprint", cityPlan.fingerprint());
                @SuppressWarnings("unchecked")
                Map<String, Object> site = (Map<String, Object>) siteEvidence.get(observer.site());
                @SuppressWarnings("unchecked")
                Map<String, Object> building = (Map<String, Object>) site.get("building");
                @SuppressWarnings("unchecked")
                Map<String, Object> street = (Map<String, Object>) site.get("street");
                captured.put("building_sample", Map.of("chunk_x", observer.buildingX(), "chunk_z", observer.buildingZ(),
                        "sha256", building.get("sha256")));
                captured.put("street_sample", Map.of("chunk_x", observer.streetX(), "chunk_z", observer.streetZ(),
                        "sha256", street.get("sha256")));
                if (name.equals("roads_status")) {
                    captured.put("road_graph_fingerprint", roads.fingerprint());
                    captured.put("road_command_count", roads.commandCount());
                    captured.put("road_feedback_received", true);
                }
            }
            screenshots.put(name, Map.copyOf(captured));
            captureName = null;
        } catch (Throwable error) { fail(error); }
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished || !watchdog.active() || inTick) return;
        inTick = true;
        try {
            if (asynchronousFailure != null) throw new IllegalStateException("City or road capture failed before native spawn generation", asynchronousFailure);
            tick++;
            if (creating && mc.screen instanceof ConfirmScreen screen
                    && (screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))
                    || screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))) {
                clickWidget(Component.translatable("gui.yes").getString());
                passed.add("confirmed native creation warning for disposable city world");
                return;
            }
            if (dismissKnownTutorial()) return;
            if (reloading && mc.screen instanceof BackupConfirmScreen screen) {
                screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                        .filter(button -> button.getMessage().equals(Component.translatable("selectWorld.backupJoinSkipButton")))
                        .findFirst().orElseThrow().onPress();
                return;
            }
            if (current == null) {
                if (mc.screen != null && renderedFrames == lastGuiStepFrame) return;
                current = steps.poll();
                if (current == null) {
                    if (!watchdog.finish()) return;
                    finished = true;
                    report("passed", null);
                    LOG.info("HUNTERS_GATES_CITY_SMOKE_PASSED: {} checks, {} screenshots, {} explicit chunk requests",
                            passed.size(), screenshots.size(), chunkRequests);
                    mc.stop();
                    return;
                }
                LOG.info("City verification: {}", current.name());
                watchdogStep = watchdog.beginStep(current.name(), System.nanoTime());
                if (watchdogStep < 0) return;
                report("running", null);
                current.begin().run();
            }
            if (current.done().getAsBoolean()) {
                if (!watchdog.completeStep(watchdogStep)) return;
                passed.add(current.name()); current = null;
                if (mc.screen != null) lastGuiStepFrame = renderedFrames;
            }
        } catch (Throwable error) { fail(error); }
        finally { inTick = false; }
    }

    private boolean dismissKnownTutorial() {
        String type = mc.screen == null ? "" : mc.screen.getClass().getName();
        boolean society = type.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
        boolean system = type.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen");
        if (!society && !system) return false;
        var screen = mc.screen;
        int width = Math.min(society ? 560 : 590, screen.width - 36);
        int height = Math.min(society ? 300 : 318, screen.height - 36);
        int left = (screen.width - width) / 2, top = (screen.height - height) / 2;
        int buttonWidth = (width - 44 - 16) / 3;
        check(screen.mouseClicked(left + 14 + buttonWidth + 8 + buttonWidth / 2.0, top + height - 42 + 13, 0)
                        && mc.screen != screen, "Known native tutorial LATER handler did not close " + type);
        passed.add("postponed known " + (society ? "Hunter Society" : "System") + " tutorial in disposable city session");
        return true;
    }

    private void fail(Throwable error) {
        if (finished) return;
        if (!watchdog.finish()) return;
        finished = true;
        if (physicalAudit != null) physicalAudit.stop();
        LOG.error("HUNTERS_GATES_CITY_SMOKE_FAILED at {}", current == null ? "startup" : current.name(), error);
        report("failed", error.toString());
        mc.stop();
    }

    private void report(String status, String error) {
        try {
            Files.createDirectories(output);
            Map<String, Object> evidence = new LinkedHashMap<>();
            evidence.put("schema", 1); evidence.put("status", status);
            evidence.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", System.getProperty("huntersgates.sourceCommit", "local")));
            evidence.put("recorded_at", Instant.now().toString());
            evidence.put("input", "synthetic real native-screen clicks and field edits; actual integrated-server world creation and reopening");
            evidence.put("fixture", "one fixed-seed normal-noise survival world; spectator observer and no-random-tick/daylight/weather rules are test-only; no geometry is placed or replaced by the fixture");
            evidence.put("human_visual_acceptance", "not_claimed");
            evidence.put("generation_order_comparison", "not_run");
            evidence.put("generation_order_limit", "one world plus same-world save/rejoin; capital can generate during native spawn preparation");
            evidence.put("vehicle_driveability", "not_tested"); evidence.put("intercity_connectivity", "not_tested");
            evidence.put("lostcities_version", ModList.get().getModContainerById("lostcities")
                    .map(container -> container.getModInfo().getVersion().toString()).orElse("absent"));
            evidence.put("world", Map.of("seed", SEED, "preset", "minecraft:normal", "folder", savedWorldFolder,
                    "country_count", 1, "country_size", 1024, "regional_cities", 1));
            evidence.put("world_frames", worldFrames);
            evidence.put("explicit_chunk_requests", chunkRequests); evidence.put("explicit_chunk_request_limit", MAX_CHUNK_REQUESTS);
            evidence.put("chunk_request_scope", "only fixture FULL requests; ordinary spawn preparation and client render-distance loading are separate");
            Map<String, Object> cities = new LinkedHashMap<>();
            cities.put("profile", profile); cities.put("plan_fingerprint", cityPlan == null ? "" : cityPlan.fingerprint());
            cities.put("sites", siteEvidence); cities.put("outside", outsideEvidence); cities.put("rejoin", rejoinEvidence);
            cities.put("terrain", terrainEvidence);
            cities.put("generation_policy", generationEvidence);
            cities.put("physical_city_output", physicalAudit == null ? Map.of() : physicalAudit.evidence());
            evidence.put("road_topology", roads.evidence());
            evidence.put("cities", cities); evidence.put("checks", List.copyOf(passed)); evidence.put("screenshots", Map.copyOf(screenshots));
            if (current != null) evidence.put("current_step", current.name());
            if (error != null) evidence.put("error", error);
            watchdog.publishReport(new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(evidence));
        } catch (Exception errorWriting) { LOG.error("Cannot write city-client evidence", errorWriting); }
    }

    private static void check(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }

    private record Step(String name, Runnable begin, BooleanSupplier done) {}
    private record ChunkPoint(int x, int z) {}
    private record Observer(String site, double x, double y, double z, float yaw, float pitch,
                            int buildingX, int buildingZ, int streetX, int streetZ) {}

    private static final class SiteProbe {
        final CitySitePlan.Site site;
        final List<ChunkPoint> candidates;
        int next;
        int nativeNoncityCandidates;
        BlockSample building;
        BlockSample street;
        SiteProbe(CitySitePlan.Site site) {
            this.site = site;
            int centerX = Math.floorDiv(site.centerX(), 16), centerZ = Math.floorDiv(site.centerZ(), 16);
            var points = new ArrayList<ChunkPoint>();
            for (int z = centerZ - 3; z <= centerZ + 3; z++) for (int x = centerX - 3; x <= centerX + 3; x++)
                if (site.containsChunk(x, z)) points.add(new ChunkPoint(x, z));
            points.sort(Comparator.comparingInt((ChunkPoint point) -> Math.max(Math.abs(point.x() - centerX), Math.abs(point.z() - centerZ)))
                    .thenComparingInt(ChunkPoint::z).thenComparingInt(ChunkPoint::x));
            check(!points.isEmpty() && points.size() <= MAX_SITE_CANDIDATES, "City candidate search is not bounded");
            candidates = List.copyOf(points);
        }
    }

    private record BlockSample(String name, int chunkX, int chunkZ, int minY, int maxY, int groundY,
                               boolean nativeCity, String buildingType, int floors, int ruinLevel, int explosions,
                               Map<String, Integer> counts, int manufactured, int glass, int heightSpan,
                               int pavedColumns, int clearPavedColumns, int throughPavedLines, String sha256) {
        BlockSample withHash(String hash) {
            return new BlockSample(name, chunkX, chunkZ, minY, maxY, groundY, nativeCity, buildingType, floors, ruinLevel,
                    explosions, counts, manufactured, glass, heightSpan, pavedColumns, clearPavedColumns, throughPavedLines, hash);
        }
    }
}

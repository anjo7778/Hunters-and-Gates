package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.client.settings.*;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.init.SololevelingModGameRules;

/**
 * One genuinely created original world per isolated run; CI runs all four eras.
 * Only observer relocation/exploration is a fixture action. No era, native
 * roster, history, institutions, resources or population outcomes are seeded.
 */
public final class RenderedEraFoundingSmoke {
    private static final org.slf4j.Logger LOG = LogUtils.getLogger();
    private static final CountryConfig COUNTRIES = new CountryConfig(2, 1024, 1);
    private static final long WORLD_SEED = 24, SOCIETY_SEED = 718;
    private static final Map<SectionRenderDispatcher.CompiledSection, MeshCompletion> MESH_COMPLETIONS = new WeakHashMap<>();
    private static volatile Field nativeRebuildTask;
    private static long meshCompletionSequence;
    private final Minecraft mc = Minecraft.getInstance();
    private final SocietyGenerationPlan.Era era = SocietyGenerationPlan.Era.valueOf(
            System.getProperty("huntersgates.eraSmokeEra", "FIRST_AWAKENING"));
    private final Path output = mc.gameDirectory.toPath().resolve("era-evidence");
    private final long started = System.nanoTime();
    private final EraFixtureWatchdog watchdog;
    private final EraNativeWorldProbe probe = new EraNativeWorldProbe(era, COUNTRIES);
    private final Queue<Step> steps = new ArrayDeque<>();
    private final List<String> passed = new ArrayList<>();
    private final List<Map<String, Object>> clicks = new ArrayList<>();
    private final Map<String, Object> screenshots = new LinkedHashMap<>();
    private Map<String, Object> captureDiagnostic = Map.of();
    private final Map<FacilityKind, InfrastructurePlan.Facility> facilities = new EnumMap<>(FacilityKind.class);
    private final Queue<ChunkPos> exploration = new ArrayDeque<>();
    private final Map<String, Map<String, Object>> scans = new LinkedHashMap<>();
    private volatile Map<String, Object> physical = Map.of();
    private final Map<String, Object> terminals = new LinkedHashMap<>();
    private Step current;
    private long stepToken, betaWarningSeen;
    private int tick, frames, worldFrames, lastGuiFrame = -1, captureAfter, chunkRequests;
    private boolean inTick, finished, creating, reloading, needsStart;
    private String folder, captureName;
    private BooleanSupplier captureReady;
    private UUID playerId;
    private volatile Vec3 viewpoint;
    private volatile FacilityView facilityView;
    private volatile List<ViewCandidate> viewCandidates = List.of();
    private volatile Map<String, Object> serverViewDiagnostic = Map.of();
    private Map<String, Object> drawnView = Map.of(), viewDiagnostic = Map.of();
    private int drawnFrame = -1;
    private int meshPassFrame = -1;
    private Map<BlockPos, Long> meshPassCompletions = Map.of();
    private Field visibleSections;
    private volatile InfrastructurePlan.Facility observed;

    public RenderedEraFoundingSmoke() {
        if (!Boolean.getBoolean("huntersgates.eraSmoke"))
            throw new IllegalStateException("Select the isolated era acceptance profile");
        watchdog = new EraFixtureWatchdog(output, started);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::frame);
        NeoForge.EVENT_BUS.addListener(this::rendered);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, probe::loaded);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW, probe::afterNativeTick);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e) -> { if (mc.screen == null) mc.mouseHandler.releaseMouse(); });
        plan(); report("running", null);
    }

    private void plan() {
        var terminal = new RenderedModernRoadJourneys(new RenderedModernRoadJourneys.Harness() {
            public Minecraft mc() { return mc; }
            public void action(String n, Runnable r) { RenderedEraFoundingSmoke.this.action(n, r); }
            public void waitFor(String n, BooleanSupplier c) { RenderedEraFoundingSmoke.this.waitFor(n, c); }
            public void nativeWaitFor(String n, BooleanSupplier c) { throw new IllegalStateException("No travel simulation in era fixture"); }
            public boolean nativeWaitProgress(String n, long a, long b, long c, long d) { throw new IllegalStateException("No travel clock in era fixture"); }
            public void nativeWaitEvidence(String n, Map<String, Object> v) { throw new IllegalStateException("No native travel wait in era fixture"); }
            public void serverAction(String n, Consumer<ServerPlayer> c) { RenderedEraFoundingSmoke.this.serverAction(n, c); }
            public void serverAwait(String n, Function<ServerPlayer, Boolean> c) { RenderedEraFoundingSmoke.this.serverAwait(n, c); }
            public void waitTicks(String n, int amount) { RenderedEraFoundingSmoke.this.waitTicks(n, amount); }
            public void capture(String n, boolean gui, BooleanSupplier c) { RenderedEraFoundingSmoke.this.capture(n, c); }
            public void click(String label) { RenderedEraFoundingSmoke.this.click(label); }
            public void clickAction(String verb) { throw new IllegalStateException("No purchases or rewards in era fixture"); }
            public void receipt(String n, Map<String, Object> v) { terminals.put(n, Map.copyOf(v)); }
            public void ticketTransaction(String n, Map<String, Object> v) { throw new IllegalStateException("No travel transactions in era fixture"); }
        });
        waitFor("title screen ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
        action("open the actual new-world screen", () -> {
            check(ModernWorldServer.available(), "Pinned civilian city/transport runtimes are unavailable");
            mc.options.pauseOnLostFocus = false; mc.options.renderDistance().set(5); mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(30); mc.options.enableVsync().set(false); mc.options.guiScale().set(2);
            mc.options.setCameraType(CameraType.FIRST_PERSON); CreateWorldScreen.openFresh(mc, new TitleScreen());
        });
        waitFor("native creation settings ready", () -> mc.screen instanceof CreateWorldScreen);
        action("configure actual disposable normal world", () -> {
            var state = ((CreateWorldScreen) mc.screen).getUiState();
            state.setName("hunters-gates-era-" + era.name().toLowerCase(Locale.ROOT)); folder = state.getTargetFolder();
            check(!Files.exists(mc.gameDirectory.toPath().resolve("saves").resolve(folder)), "Era fixture must create a new world");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL); state.setAllowCommands(false);
            state.setDifficulty(Difficulty.NORMAL); state.setSeed(Long.toString(WORLD_SEED));
            state.setGenerateStructures(true); state.setBonusChest(false);
            state.setWorldType(state.getNormalPresetList().stream().filter(t -> t.preset() != null
                    && t.preset().is(WorldPresets.NORMAL)).findFirst().orElseThrow());
            var rules = state.getGameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_MOBGRIEFING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(GameRules.RULE_RANDOMTICKING).set(0, null);
            rules.getRule(SololevelingModGameRules.SOLO_LEVELING_STORY_MODE).set(false, null);
        });
        action("open actual Hunters and Gates creation tab", () -> click("Hunters & Gates"));
        action("open country creation owner", () -> click(PowerSettingsClient.ENTRY_LABEL));
        waitFor("actual power creation editor ready", () -> mc.screen instanceof PowerSettingsScreen s && s.isCreationDraft());
        action("open actual country editor", () -> click(CountryClient.ENTRY_LABEL));
        waitFor("country creation editor ready", () -> mc.screen instanceof CountryScreen s && s.isCreationDraft());
        action("select civilian countries and generated cities", () -> {
            var screen = country();
            check(screen.physicalCitiesAvailable() && !screen.physicalCitiesDraft(), "Physical cities must be available and default off");
            field("Countries").setValue("2"); field("Country size in blocks").setValue("1024");
            field("Regional city sites per country").setValue("1");
            screen.children().stream().filter(AbstractSelectionList.class::isInstance).map(AbstractSelectionList.class::cast)
                    .findFirst().orElseThrow().setScrollAmount(180);
        });
        action("enable actual civilian physical-city generation", () -> click("Physical cities: Off"));
        action("apply the actual civilian creation draft", () -> {
            click("Use for this world");
            check(country().configDraft().equals(COUNTRIES) && country().physicalCitiesDraft()
                    && country().resultStatus().equals("draft_applied"), "Civilian draft did not apply");
        });
        capture("country_draft", () -> mc.screen instanceof CountryScreen s && s.resultStatus().equals("draft_applied"));
        action("return from country editor", () -> click("Done"));
        action("return to ordinary creation tab", () -> click("Done"));
        action("open actual original-society editor", () -> click("Society and era settings"));
        waitFor("original society editor ready", this::societyScreen);
        action("confirm original mode and enter explicit society seed", () -> {
            check(buttonLabel("Mode: ").equals("Mode: ORIGINAL")
                    && buttonLabel("Population: ").equals("Population: 1000"),
                    "Fresh society draft must use the supported original default");
            field("Optional signed society seed").setValue(Long.toString(SOCIETY_SEED));
        });
        for (int n = 0; n < 3; n++) action("select native supported population pass " + n, () -> {
            if (!buttonLabel("Population: ").equals("Population: 1000")) click(buttonLabel("Population: "));
        });
        action("open starting-era picker", () -> {
            check(buttonLabel("Population: ").equals("Population: 1000"), "Population picker did not retain 1000");
            click("Era and progression");
            check(buttonLabel("Starting era: ").equals("Starting era: First Awakening"),
                    "Fresh society draft must begin in First Awakening");
        });
        for (int n = 0; n < 4; n++) action("select actual starting era pass " + n, () -> {
            if (!buttonLabel("Starting era: ").equals(eraButton())) click(buttonLabel("Starting era: "));
        });
        action("verify selected era and visible controls", () -> {
            check(buttonLabel("Starting era: ").equals(eraButton()), "Actual era picker did not select the requested enum");
            visibleControls();
        });
        capture("era_draft", () -> societyScreen() && buttonLabel("Starting era: ").equals(eraButton()));
        action("rebuild founding page without losing selected era", () -> click("Founding settings"));
        action("verify other creation settings survived", () -> {
            check(buttonLabel("Population: ").equals("Population: 1000")
                    && field("Optional signed society seed").getValue().equals(Long.toString(SOCIETY_SEED)), "Era picker changed population or seed");
        });
        capture("founding_draft", this::societyScreen);
        action("return to selected era page", () -> click("Era and progression"));
        action("apply the actual selected founding draft", () -> {
            check(buttonLabel("Starting era: ").equals(eraButton()), "Rebuild lost selected era");
            click("Use society settings");
        });
        action("reopen the same owner draft", () -> click("Society and era settings"));
        waitFor("original editor reconstructed from accepted draft", this::societyScreen);
        action("verify reconstructed seed and population", () -> {
            check(buttonLabel("Population: ").equals("Population: 1000")
                    && field("Optional signed society seed").getValue().equals(Long.toString(SOCIETY_SEED)), "Apply/reopen lost founding settings");
            click("Era and progression");
        });
        action("verify reconstructed selected enum", () -> check(buttonLabel("Starting era: ").equals(eraButton()), "Apply/reopen reverted the selected era"));
        capture("era_reopened", () -> societyScreen() && buttonLabel("Starting era: ").equals(eraButton()));
        action("retain the actual accepted creation selection", () -> click("Use society settings"));
        action("create the real original modern world", () -> { creating = true; click(Component.translatable("selectWorld.create").getString()); });
        waitFor("fresh original world joined", this::joined);
        action("retain actual native player identity", () -> { creating = false; playerId = mc.player.getUUID(); });
        serverAction("confirm no command-authority fixture or Player grant", p -> {
            check(!p.hasPermissions(2), "Fresh creation unexpectedly enabled commands");
            p.setGameMode(GameType.SPECTATOR); // Observation only; no native powers/resources/rosters are changed.
        });
        serverAwait("actual native bootstrap Life ages and original history ready", probe::ready);
        serverAction("select two ordinary civilian facilities", p -> {
            var plan = InfrastructureServer.planFor(p.serverLevel()).orElseThrow();
            for (var kind : List.of(FacilityKind.HOSPITAL, FacilityKind.SUPERMARKET)) {
                var chosen = plan.facilities().stream().filter(f -> f.kind() == kind)
                        .min(Comparator.comparing(InfrastructurePlan.Facility::id)).orElseThrow();
                facilities.put(kind, chosen);
            }
        });
        for (var kind : List.of(FacilityKind.HOSPITAL, FacilityKind.SUPERMARKET)) {
            String name = kind.name().toLowerCase(Locale.ROOT);
            serverAction("select actual " + name + " footprint", p -> select(kind));
            serverAwait("explore only selected " + name + " chunks", this::explore);
            serverAwait("verify native generated " + name + " blocks", p -> verifyFacility(p, kind));
            prepareFacilityView(kind, name);
            capture(name + "_world", this::viewReady);
            terminal.openTerminal(() -> facilities.get(kind), "era " + name);
            action("retain actual " + name + " private terminal response", () -> {
                var view = ((CityTerminalScreen) mc.screen).snapshot();
                check(view.facility().equals(facilities.get(kind).id()) && !view.rows().isEmpty(), "Generated civilian service did not return its native menu");
                terminals.put(name, Map.of("facility", view.facility(), "title", view.title(), "section", view.section().name(),
                        "revision", view.revision(), "rows", view.rows().size(), "actual_use_item_packet", true));
            });
            capture(name + "_terminal", () -> mc.screen instanceof CityTerminalScreen);
            action("close actual " + name + " terminal", () -> click("Close"));
        }
        serverAction("retain native ownership before ordinary save", p -> {
            probe.checkFailure();
            check(!com.huntersandgates.story.NativeStoryBridge.observe(p).systemPlayer(), "Era fixture cannot award Player status");
        });
        action("save and close the real original world", () -> { if (mc.level != null) mc.level.disconnect(); mc.disconnect(new TitleScreen()); });
        waitFor("native original world completely closed", () -> mc.getSingleplayerServer() == null && mc.level == null && mc.screen instanceof TitleScreen);
        action("inspect the actual closed world's native save files", () -> {
            try { probe.readDisk(mc.gameDirectory.toPath().resolve("saves").resolve(folder)); }
            catch (Exception failure) { throw new IllegalStateException("Native disk save proof failed", failure); }
        });
        action("reopen the exact saved original world", () -> {
            probe.reopening = true; reloading = true;
            mc.createWorldOpenFlows().openWorld(folder, () -> { throw new IllegalStateException("Actual era world reopen failed"); });
        });
        waitFor("same actual original world rejoined", this::joined);
        action("verify same native player after rejoin", () -> { check(mc.player.getUUID().equals(playerId), "Rejoin changed the actual player"); reloading = false; });
        serverAction("verify real pre-tick loaded state and live civilian policy", probe::verifyLiveReload);
        serverAction("select saved civilian hospital", p -> select(FacilityKind.HOSPITAL));
        serverAwait("reload only saved hospital footprint", this::explore);
        serverAwait("verify identical saved hospital blocks", p -> verifyFacility(p, FacilityKind.HOSPITAL));
        prepareFacilityView(FacilityKind.HOSPITAL, "rejoined hospital");
        capture("hospital_rejoined", this::viewReady);
        action("finish with ordinary native world shutdown", () -> { if (mc.level != null) mc.level.disconnect(); mc.disconnect(new TitleScreen()); });
        waitFor("final native original server shutdown completed", () -> mc.getSingleplayerServer() == null && mc.level == null);
    }

    private void select(FacilityKind kind) {
        observed = facilities.get(kind); check(observed != null, "Selected generated civilian facility is absent");
        exploration.clear(); var b = observed.footprint();
        for (int z = Math.floorDiv(b.minZ(), 16); z <= Math.floorDiv(b.maxZ(), 16); z++)
            for (int x = Math.floorDiv(b.minX(), 16); x <= Math.floorDiv(b.maxX(), 16); x++) exploration.add(new ChunkPos(x, z));
    }

    private boolean explore(ServerPlayer player) {
        var next = exploration.poll(); if (next == null) return true;
        check(++chunkRequests <= 128, "Era fixture exceeded its fixed facility-observation exploration budget");
        player.serverLevel().getChunk(next.x, next.z); return exploration.isEmpty();
    }

    private boolean verifyFacility(ServerPlayer player, FacilityKind kind) {
        var facility = facilities.get(kind); var level = player.serverLevel();
        if (!InfrastructureServer.isReady(level, facility.id())) return false;
        check(level.getBlockState(facility.terminal()).is(Blocks.LECTERN), "Actual generated civilian counter is missing");
        check(level.getBlockState(facility.entrance()).getCollisionShape(level, facility.entrance()).isEmpty()
                && !level.getBlockState(facility.entrance().below()).getCollisionShape(level, facility.entrance().below()).isEmpty(),
                "Generated civilian entrance is not usable");
        var bounds = facility.footprint();
        long volume = (long) bounds.width() * bounds.depth() * (facility.maximumY() - facility.minimumY() + 1);
        check(volume > 0 && volume <= 262144, "Civilian verification footprint exceeds the fixed block budget");
        var palette = new TreeMap<String, Integer>(); var pos = new BlockPos.MutableBlockPos();
        var digest = new StringBuilder((int) volume * 4);
        for (int y = facility.minimumY(); y <= facility.maximumY(); y++)
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                pos.set(x, y, z); var state = level.getBlockState(pos);
                if (!state.isAir()) palette.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), 1, Integer::sum);
                digest.append(state).append('\n');
            }
        check(palette.size() >= 4, "Civilian facility lacks real generated building content");
        String hash = EraNativeWorldProbe.sha(digest.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var prior = scans.get(facility.id());
        if (prior != null) check(hash.equals(prior.get("sha256")), "Civilian facility blocks changed across native save/reopen");
        scans.put(facility.id(), Map.of("kind", kind.name(), "sha256", hash, "blocks", volume, "palette", Map.copyOf(palette),
                "terminal", List.of(facility.terminal().getX(), facility.terminal().getY(), facility.terminal().getZ()),
                "generated", true, "reopened_verified", prior != null,
                "view_geometry", Map.of("footprint", List.of(bounds.minX(), bounds.minZ(), bounds.maxX(), bounds.maxZ()),
                        "ground_y", facility.groundY(), "facing", facility.facing().name(), "floors", kind.floors())));
        physical = Map.copyOf(scans); return true;
    }

    private void prepareFacilityView(FacilityKind kind, String name) {
        // The first lookup is bounded to this facility and a short entrance-side view corridor.
        // Native generation, block contents, directors and rendering queues are never changed.
        serverAction("plan bounded " + name + " facade observation", p -> planView(p, kind));
        serverAwait("load bounded " + name + " observation corridor", this::explore);
        waitFor(name + " native cinematic naturally released camera", () -> !StorySceneDirector.otherDirectorBusy());
        serverAction("observe unmodified " + name + " exterior", p -> observe(p, kind));
        waitFor(name + " actual client building and camera synchronized", this::clientViewReady);
        action("aim actual observer toward " + name + " facade", this::aimObserver);
        waitFor(name + " actual target facade sections drawn", this::viewReady);
    }

    private void planView(ServerPlayer player, FacilityKind kind) {
        observed = facilities.get(kind); var b = observed.footprint(); var face = observed.facing();
        int span = face.getAxis() == net.minecraft.core.Direction.Axis.Z ? b.width() : b.depth();
        double distance = Math.max(24, span * .9); int height = kind.floors() * 5;
        Vec3 entrance = Vec3.atCenterOf(observed.entrance());
        var candidates = new ArrayList<ViewCandidate>();
        // Retain the six elevated views, then try six street-height/lateral views.
        // All twelve remain inside the same already bounded footprint/view corridor.
        for (int rise : List.of(6, 14, 22)) for (double offset : List.of(distance, distance - 8)) {
            Vec3 feet = new Vec3(entrance.x + face.getStepX() * offset,
                    observed.groundY() + height + rise, entrance.z + face.getStepZ() * offset);
            candidates.add(new ViewCandidate(feet, feet.add(0, player.getEyeHeight(), 0)));
        }
        for (double lateral : List.of(-span / 4.0, 0.0, span / 4.0)) for (double offset : List.of(distance, distance - 8)) {
            Vec3 feet = new Vec3(entrance.x + face.getStepX() * offset + (face.getAxis() == Direction.Axis.Z ? lateral : 0),
                    observed.groundY() + Math.max(2, height / 2),
                    entrance.z + face.getStepZ() * offset + (face.getAxis() == Direction.Axis.X ? lateral : 0));
            candidates.add(new ViewCandidate(feet, feet.add(0, player.getEyeHeight(), 0)));
        }
        viewCandidates = List.copyOf(candidates); exploration.clear();
        var required = new TreeSet<ChunkPos>(Comparator.comparingInt((ChunkPos p) -> p.x).thenComparingInt(p -> p.z));
        for (var candidate : candidates) addChunks(required, observationBounds(observed, candidate.feet()));
        check(required.size() <= 32, "Facade observer corridor exceeds its fixed per-view chunk bound");
        exploration.addAll(required);
    }

    private void observe(ServerPlayer player, FacilityKind kind) {
        var f = facilities.get(kind); var b = f.footprint(); var face = f.facing();
        int height = kind.floors() * 5, middleX = b.minX() + b.width() / 2, middleZ = b.minZ() + b.depth() / 2;
        int frontX = face.getStepX() < 0 ? b.minX() + 2 : face.getStepX() > 0 ? b.maxX() - 2 : middleX;
        int frontZ = face.getStepZ() < 0 ? b.minZ() + 2 : face.getStepZ() > 0 ? b.maxZ() - 2 : middleZ;
        BlockPos targetBlock = new BlockPos(frontX, f.groundY() + (height > 5 ? height / 2 + 2 : 4), frontZ);
        Vec3 target = Vec3.atCenterOf(targetBlock);
        var samples = new ArrayList<ViewBlock>();
        for (int fraction : List.of(1, 3)) for (int h : List.of(height == 5 ? 1 : 4, height - 1)) {
            BlockPos pos = new BlockPos(face.getAxis() == net.minecraft.core.Direction.Axis.Z ? b.minX() + b.width() * fraction / 4 : frontX,
                    f.groundY() + h, face.getAxis() == net.minecraft.core.Direction.Axis.X ? b.minZ() + b.depth() * fraction / 4 : frontZ);
            var state = player.serverLevel().getBlockState(pos);
            check(state.is(Blocks.WHITE_CONCRETE), "Actual facade witness differs from the generated civilian wall: " + pos);
            samples.add(new ViewBlock(pos, state));
        }
        ViewCandidate candidate = null;
        var candidateChecks = new ArrayList<Map<String, Object>>();
        for (var proposed : viewCandidates) {
            var inspection = inspectView(player, proposed, face, targetBlock, samples);
            candidateChecks.add(inspection.diagnostic());
            if (inspection.clear()) { candidate = proposed; break; }
        }
        serverViewDiagnostic = Map.of("facility", f.id(), "dimension", player.serverLevel().dimension().location().toString(),
                "facing", face.name(), "candidate_checks", List.copyOf(candidateChecks), "selected", candidate != null);
        check(candidate != null, "No safe unmodified entrance-side view of " + f.id());
        var facade = new AABB(face.getAxis() == net.minecraft.core.Direction.Axis.X ? frontX : b.minX() + 2,
                f.groundY() + 1, face.getAxis() == net.minecraft.core.Direction.Axis.Z ? frontZ : b.minZ() + 2,
                face.getAxis() == net.minecraft.core.Direction.Axis.X ? frontX + 1 : b.maxX() - 1,
                f.groundY() + height + 1, face.getAxis() == net.minecraft.core.Direction.Axis.Z ? frontZ + 1 : b.maxZ() - 1);
        var sections = new ArrayList<BlockPos>();
        for (int y = Math.floorDiv((int)facade.minY, 16); y <= Math.floorDiv((int)facade.maxY - 1, 16); y++)
            for (int z = Math.floorDiv((int)facade.minZ, 16); z <= Math.floorDiv((int)facade.maxZ - 1, 16); z++)
                for (int x = Math.floorDiv((int)facade.minX, 16); x <= Math.floorDiv((int)facade.maxX - 1, 16); x++)
                    sections.add(new BlockPos(x * 16, y * 16, z * 16));
        check(!sections.isEmpty() && sections.size() <= 16, "Facade render-section bound exceeded");
        var chunks = new TreeSet<ChunkPos>(Comparator.comparingInt((ChunkPos p) -> p.x).thenComparingInt(p -> p.z));
        addChunks(chunks, observationBounds(f, candidate.feet()));
        Vec3 look = target.subtract(candidate.eye());
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
        facilityView = new FacilityView(f.id(), candidate.feet(), candidate.eye(), face, targetBlock, yaw, pitch,
                List.copyOf(samples), List.copyOf(sections), List.copyOf(chunks), facade);
        observed = f; viewpoint = candidate.feet();
        player.setGameMode(GameType.SPECTATOR);
        player.teleportTo(player.serverLevel(), viewpoint.x, viewpoint.y, viewpoint.z, yaw, pitch);
    }

    private static AABB observationBounds(InfrastructurePlan.Facility f, Vec3 feet) {
        var b = f.footprint();
        return new AABB(Math.min(feet.x - .4, b.minX()), f.minimumY(), Math.min(feet.z - .4, b.minZ()),
                Math.max(feet.x + .4, b.maxX() + 1), Math.max(feet.y + 2, f.maximumY() + 1), Math.max(feet.z + .4, b.maxZ() + 1));
    }

    private static void addChunks(Set<ChunkPos> result, AABB box) {
        for (int z = Math.floorDiv((int)Math.floor(box.minZ), 16); z <= Math.floorDiv((int)Math.ceil(box.maxZ) - 1, 16); z++)
            for (int x = Math.floorDiv((int)Math.floor(box.minX), 16); x <= Math.floorDiv((int)Math.ceil(box.maxX) - 1, 16); x++)
                result.add(new ChunkPos(x, z));
    }

    private static ViewInspection inspectView(ServerPlayer player, ViewCandidate candidate, Direction facing,
                                              BlockPos target, List<ViewBlock> samples) {
        var level = player.serverLevel(); var feet = candidate.feet();
        var body = new AABB(feet.x - .3, feet.y, feet.z - .3, feet.x + .3, feet.y + 1.8, feet.z + .3);
        boolean bodyClear = level.noCollision(body), dryEye = level.getFluidState(BlockPos.containing(candidate.eye())).isEmpty();
        var diagnostic = new LinkedHashMap<String, Object>();
        diagnostic.put("feet", coordinates(feet)); diagnostic.put("eye", coordinates(candidate.eye()));
        diagnostic.put("body_clear", bodyClear); diagnostic.put("dry_eye", dryEye);
        if (!bodyClear) {
            var blocks = new ArrayList<List<Double>>();
            for (var shape : level.getBlockCollisions(null, body)) {
                if (!shape.isEmpty()) blocks.add(coordinates(shape.bounds()));
                if (blocks.size() == 8) break;
            }
            diagnostic.put("block_collision_bounds", List.copyOf(blocks));
            diagnostic.put("entity_collision_bounds", level.getEntityCollisions(null, body).stream()
                    .filter(shape -> !shape.isEmpty()).limit(8).map(shape -> coordinates(shape.bounds())).toList());
        }
        boolean clear = bodyClear && dryEye;
        var rays = new ArrayList<Map<String, Object>>();
        for (BlockPos pos : java.util.stream.Stream.concat(java.util.stream.Stream.of(target), samples.stream().map(ViewBlock::pos)).toList()) {
            var endpoint = facadePoint(pos, facing);
            var hit = level.clip(new ClipContext(candidate.eye(), endpoint, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            boolean reached = hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) && hit.getDirection() == facing;
            rays.add(Map.of("witness", coordinates(pos), "endpoint", coordinates(endpoint), "hit_type", hit.getType().name(),
                    "hit_block", coordinates(hit.getBlockPos()), "hit_state", level.getBlockState(hit.getBlockPos()).toString(),
                    "hit_point", coordinates(hit.getLocation()), "hit_face", hit.getDirection().name(), "reached", reached));
            clear &= reached;
        }
        diagnostic.put("rays", List.copyOf(rays)); diagnostic.put("clear", clear);
        return new ViewInspection(clear, Map.copyOf(diagnostic));
    }

    private static Vec3 facadePoint(BlockPos pos, Direction facing) {
        // Observe the exposed face, not a point buried halfway inside a continuous wall.
        // A tiny inward inset lets the ordinary native collision ray hit that exact block.
        return Vec3.atCenterOf(pos).add(facing.getStepX() * .499, 0, facing.getStepZ() * .499);
    }

    private boolean clientViewReady() {
        var view = facilityView;
        if (!joined() || view == null || StorySceneDirector.otherDirectorBusy() || mc.player.position().distanceToSqr(view.feet()) > .04) return false;
        // ClientLevel.hasChunk always returns true in the pinned runtime. Query its actual cache.
        for (var chunk : view.chunks()) if (mc.level.getChunkSource().getChunk(chunk.x, chunk.z, ChunkStatus.FULL, false) == null) return false;
        if (!mc.level.getBlockState(observed.terminal()).is(Blocks.LECTERN)
                || !mc.level.getBlockState(view.target()).is(Blocks.WHITE_CONCRETE)) return false;
        for (var sample : view.samples()) if (!mc.level.getBlockState(sample.pos()).equals(sample.state())) return false;
        return true;
    }

    private void aimObserver() {
        check(clientViewReady(), "The actual client facade or native camera is not ready");
        var view = facilityView; drawnFrame = -1; drawnView = Map.of();
        meshPassFrame = -1; meshPassCompletions = Map.of();
        mc.player.setYRot(view.yaw()); mc.player.yRotO = view.yaw();
        mc.player.setXRot(view.pitch()); mc.player.xRotO = view.pitch();
    }

    private boolean viewReady() { return clientViewReady() && drawnFrame == frames && !drawnView.isEmpty(); }

    /** Read-only callback carrying the actual task that invoked the successful native commit. */
    public static void meshCommitted(SectionRenderDispatcher.RenderSection section, SectionRenderDispatcher.CompiledSection compiled, Object task) {
        if (!Boolean.getBoolean("huntersgates.eraSmoke")) return;
        if (task == null || compiled == SectionRenderDispatcher.CompiledSection.UNCOMPILED || compiled.isEmpty(RenderType.solid())) return;
        synchronized (MESH_COMPLETIONS) {
            check(MESH_COMPLETIONS.size() < 8192 || MESH_COMPLETIONS.containsKey(compiled), "Bounded native mesh-completion observation exceeded");
            // Separate mesh keys prevent a late older task from replacing the receipt for a
            // newer successful task. Weak keys/values retain neither task nor renderer section.
            MESH_COMPLETIONS.put(compiled, new MeshCompletion(new WeakReference<>(task), new WeakReference<>(compiled),
                    section.getOrigin().immutable(), ++meshCompletionSequence));
        }
    }

    private static Object currentRebuildTask(SectionRenderDispatcher.RenderSection section) {
        try {
            Field field = nativeRebuildTask;
            if (field == null) { field = SectionRenderDispatcher.RenderSection.class.getDeclaredField("lastRebuildTask");
                field.setAccessible(true); nativeRebuildTask = field; }
            return field.get(section);
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException("Pinned native section task is unavailable", failure); }
    }

    private static MeshCompletion currentMeshCompletion(SectionRenderDispatcher.RenderSection section) {
        Object task = currentRebuildTask(section);
        synchronized (MESH_COMPLETIONS) {
            var receipt = MESH_COMPLETIONS.get(section.getCompiled());
            // A newer queued or in-flight task immediately invalidates the older completed mesh,
            // even while vanilla has cleared dirty and continues drawing the previous buffers.
            return task != null && receipt != null && receipt.task().get() == task
                    && receipt.mesh().get() == section.getCompiled() && receipt.origin().equals(section.getOrigin()) ? receipt : null;
        }
    }

    private record MeshCompletion(WeakReference<Object> task, WeakReference<SectionRenderDispatcher.CompiledSection> mesh,
                                  BlockPos origin, long sequence) {}
    private record ViewCandidate(Vec3 feet, Vec3 eye) {}
    private record ViewInspection(boolean clear, Map<String, Object> diagnostic) {}
    private record ViewBlock(BlockPos pos, BlockState state) {}
    private record FacilityView(String facility, Vec3 feet, Vec3 eye, Direction facing, BlockPos target, float yaw, float pitch,
                               List<ViewBlock> samples, List<BlockPos> sections, List<ChunkPos> chunks, AABB facade) {}
    private static List<Integer> coordinates(BlockPos p) { return List.of(p.getX(), p.getY(), p.getZ()); }
    private static List<Double> coordinates(Vec3 p) { return List.of(p.x, p.y, p.z); }
    private static List<Double> coordinates(AABB b) { return List.of(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ); }
    private boolean joined() { return mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null; }
    private boolean societyScreen() { return mc.screen != null && mc.screen.getClass().getName().equals("com.huntersandgates.client.settings.SocietyCreationScreen"); }
    private String eraButton() { return "Starting era: " + switch (era) {
        case FIRST_AWAKENING -> "First Awakening"; case DEVELOPING -> "Developing";
        case ESTABLISHED -> "Established"; case VETERAN -> "Veteran"; }; }
    private CountryScreen country() { return (CountryScreen) mc.screen; }
    private EditBox field(String label) { return widgets(mc.screen.children()).stream().filter(EditBox.class::isInstance)
            .map(EditBox.class::cast).filter(w -> w.active && w.getMessage().getString().equals(label)).findFirst().orElseThrow(); }
    private String buttonLabel(String prefix) { return widgets(mc.screen.children()).stream().filter(w -> w.active && w.visible)
            .map(w -> w.getMessage().getString()).filter(label -> label.startsWith(prefix)).findFirst().orElseThrow(); }

    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children) {
        var result = new ArrayList<AbstractWidget>();
        for (var child : children) { if (child instanceof AbstractWidget widget) result.add(widget);
            if (child instanceof ContainerEventHandler container) result.addAll(widgets(container.children())); }
        return result;
    }

    private void visibleControls() {
        var all = widgets(mc.screen.children()).stream().filter(w -> w.visible && w.active).toList();
        for (var widget : all) check(widget.getX() >= 0 && widget.getY() >= 0 && widget.getRight() <= mc.screen.width
                && widget.getBottom() <= mc.screen.height, "Era creation control is outside the viewport");
    }

    private void click(String label) {
        var screen = mc.screen; check(screen != null, "No actual screen for " + label);
        var widget = widgets(screen.children()).stream().filter(w -> w.active && w.visible && w.getMessage().getString().equals(label))
                .findFirst().orElseThrow(() -> new IllegalStateException("Missing actual visible control: " + label));
        check(widget.getX() >= 0 && widget.getY() >= 0 && widget.getRight() <= screen.width && widget.getBottom() <= screen.height,
                "Actual control is outside the viewport: " + label);
        double x = widget.getX() + widget.getWidth() / 2.0, y = widget.getY() + widget.getHeight() / 2.0;
        check(screen.mouseClicked(x, y, 0), "Actual mouse click rejected: " + label); screen.mouseReleased(x, y, 0);
        clicks.add(Map.of("label", label, "screen", screen.getClass().getSimpleName(), "frame", frames,
                "x", x, "y", y, "width", screen.width, "height", screen.height));
    }

    private void action(String name, Runnable start) { steps.add(new Step(name, start, () -> true)); }
    private void waitFor(String name, BooleanSupplier done) { steps.add(new Step(name, () -> {}, done)); }
    private void waitTicks(String name, int amount) { int[] end = {0}; steps.add(new Step(name, () -> end[0] = tick + amount, () -> tick >= end[0])); }
    private void serverAction(String name, Consumer<ServerPlayer> action) { serverAwait(name, player -> { action.accept(player); return true; }); }
    private void serverAwait(String name, Function<ServerPlayer, Boolean> condition) {
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            public boolean getAsBoolean() {
                if (pending == null) { var server = mc.getSingleplayerServer(); check(server != null, "Actual integrated server absent: " + name);
                    pending = server.submit(() -> { var player = server.getPlayerList().getPlayer(playerId);
                        check(player != null, "Actual era observer absent"); return condition.apply(player); }); return false; }
                if (!pending.isDone()) return false; boolean done = pending.join(); pending = null; return done;
            }
        }
        steps.add(new Step(name, () -> {}, new Poll()));
    }

    private void capture(String name, BooleanSupplier ready) {
        action("request actual " + name + " framebuffer", () -> { captureName = name; captureReady = ready; captureAfter = frames + 4; });
        waitFor("actual " + name + " framebuffer captured", () -> screenshots.containsKey(name));
    }

    private void rendered(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) worldFrames++;
        if (finished || !watchdog.active() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) return;
        try {
            drawnFrame = -1; drawnView = Map.of();
            int previousMeshFrame = meshPassFrame;
            var previousMeshes = meshPassCompletions;
            meshPassFrame = -1; meshPassCompletions = Map.of();
            if (!clientViewReady()) { viewDiagnostic = Map.of("reason", "actual_client_chunks_camera_or_facade_pending", "frame", frames + 1); return; }
            var view = facilityView; var camera = event.getCamera(); var position = camera.getPosition();
            var target = Vec3.atCenterOf(view.target()); var look = new Vec3(camera.getLookVector());
            if (camera.getEntity() != mc.player || mc.options.getCameraType() != CameraType.FIRST_PERSON
                    || position.distanceToSqr(view.eye()) > .04 || look.dot(target.subtract(position).normalize()) < .999
                    || !mc.level.noCollision(mc.player.getBoundingBox())
                    || !mc.level.getFluidState(BlockPos.containing(position)).isEmpty()
                    || !event.getFrustum().isVisible(view.facade())) {
                viewDiagnostic = Map.of("reason", "actual_camera_does_not_frame_facade", "frame", frames + 1,
                        "position", coordinates(position), "expected_eye", coordinates(view.eye()), "target", coordinates(target)); return;
            }
            var sampleRows = new ArrayList<Map<String, Object>>();
            for (var sample : view.samples()) {
                var endpoint = facadePoint(sample.pos(), view.facing());
                var hit = mc.level.clip(new ClipContext(position, endpoint, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
                if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(sample.pos())
                        || hit.getDirection() != view.facing()
                        || !event.getFrustum().isVisible(new AABB(sample.pos()))) {
                    viewDiagnostic = Map.of("reason", "actual_client_facade_witness_obstructed", "frame", frames + 1,
                            "sample", coordinates(sample.pos()), "endpoint", coordinates(endpoint),
                            "hit_block", coordinates(hit.getBlockPos()), "hit_point", coordinates(hit.getLocation()),
                            "hit_state", mc.level.getBlockState(hit.getBlockPos()).toString(), "hit_face", hit.getDirection().name()); return;
                }
                sampleRows.add(Map.of("position", coordinates(sample.pos()), "block", BuiltInRegistries.BLOCK.getKey(sample.state().getBlock()).toString(),
                        "client_matches", true, "unobstructed", true, "in_frustum", true,
                        "ray_target", coordinates(endpoint), "hit_point", coordinates(hit.getLocation()), "hit_face", hit.getDirection().name()));
            }
            // Read-only access to the pinned vanilla render list. AFTER_SOLID_BLOCKS is fired
            // immediately after this list's nonempty solid buffers have been drawn. Each mesh
            // must also match its exact native successful commit and current rebuild task;
            // dirtiness and global queue sizes cannot establish rebuild completion.
            if (visibleSections == null) { visibleSections = LevelRenderer.class.getDeclaredField("visibleSections"); visibleSections.setAccessible(true); }
            var targetSections = new HashMap<BlockPos, SectionRenderDispatcher.RenderSection>();
            for (Object value : (List<?>)visibleSections.get(event.getLevelRenderer())) {
                var section = (SectionRenderDispatcher.RenderSection)value;
                if (view.sections().contains(section.getOrigin())) targetSections.put(section.getOrigin().immutable(), section);
            }
            var sectionRows = new ArrayList<Map<String, Object>>();
            var currentCompletions = new HashMap<BlockPos, Long>();
            for (var origin : view.sections()) {
                var section = targetSections.get(origin);
                var completion = section == null ? null : currentMeshCompletion(section);
                if (section == null || completion == null || section.isDirty() || section.getCompiled() == SectionRenderDispatcher.CompiledSection.UNCOMPILED
                        || section.getCompiled().isEmpty(RenderType.solid())) {
                    viewDiagnostic = Map.of("reason", "target_solid_section_not_drawn", "frame", frames + 1,
                            "section", coordinates(origin), "visible_target_sections", targetSections.size(),
                            "required_target_sections", view.sections().size()); return;
                }
                sectionRows.add(Map.of("origin", coordinates(origin), "compiled", true, "solid", true, "visible", true, "dirty", false,
                        "current_task_complete", true, "completion_id", completion.sequence()));
                currentCompletions.put(origin, completion.sequence());
            }
            meshPassFrame = frames + 1; meshPassCompletions = Map.copyOf(currentCompletions);
            // A completed future's callback may run on the worker that attaches it. The same
            // exact task/mesh must therefore span two actual solid passes: a commit just after
            // the previous draw cannot be reported as having been used by that earlier draw.
            if (previousMeshFrame != frames || !previousMeshes.equals(meshPassCompletions)) {
                viewDiagnostic = Map.of("reason", "current_completed_meshes_need_next_solid_pass", "frame", frames + 1,
                        "required_target_sections", view.sections().size()); return;
            }
            var proof = new LinkedHashMap<String, Object>();
            proof.put("source", "actual_client_facade_after_solid_blocks"); proof.put("facility", view.facility());
            proof.put("camera_position", coordinates(position)); proof.put("camera_look", coordinates(look));
            proof.put("camera_yaw", camera.getYRot()); proof.put("camera_pitch", camera.getXRot());
            proof.put("expected_eye", coordinates(view.eye())); proof.put("observer_feet", coordinates(view.feet()));
            proof.put("target", coordinates(target)); proof.put("camera_clear", true);
            proof.put("player_camera", true); proof.put("first_person", true); proof.put("native_director_idle", true);
            proof.put("facade_in_frustum", true); proof.put("client_chunks", view.chunks().stream().map(p -> List.of(p.x, p.z)).toList());
            proof.put("facade_samples", List.copyOf(sampleRows)); proof.put("target_sections", List.copyOf(sectionRows));
            proof.put("solid_render_frame", frames + 1); proof.put("solid_world_frame", worldFrames + 1);
            proof.put("previous_completed_solid_frame", previousMeshFrame);
            drawnView = Map.copyOf(proof); drawnFrame = frames + 1; viewDiagnostic = drawnView;
        } catch (Throwable failure) { fail(failure); }
    }

    private void frame(RenderFrameEvent.Post event) {
        frames++;
        if (finished || !watchdog.active() || captureName == null || frames < captureAfter || !captureReady.getAsBoolean()) return;
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var colors = new HashSet<Integer>();
            for (int y = 0; y < image.getHeight(); y += 11) for (int x = 0; x < image.getWidth(); x += 11) colors.add(image.getPixelRGBA(x, y));
            // Preserve the original framebuffer even when its dimensions or content fail acceptance.
            Files.createDirectories(output); var file = output.resolve(captureName + ".png"); image.writeToFile(file);
            var shot = new LinkedHashMap<String, Object>();
            shot.put("filename", captureName + ".png"); shot.put("sha256", EraNativeWorldProbe.sha(Files.readAllBytes(file)));
            shot.put("width", image.getWidth()); shot.put("height", image.getHeight()); shot.put("sampled_colors", colors.size());
            shot.put("frame", frames); shot.put("world_frame", worldFrames); shot.put("gui_scale", mc.options.guiScale().get());
            shot.put("screen", mc.screen == null ? "world" : mc.screen.getClass().getSimpleName());
            shot.put("dimension", mc.level == null ? "creation" : mc.level.dimension().location().toString()); shot.put("era", era.name());
            if (mc.screen instanceof CityTerminalScreen terminal) {
                shot.put("facility", terminal.snapshot().facility()); shot.put("rows", terminal.snapshot().rows().size());
            } else if (mc.screen == null && observed != null) {
                shot.put("facility", observed.id());
                check(drawnFrame == frames && !drawnView.isEmpty(), "No same-frame drawn civilian facade receipt");
                shot.put("world_view", drawnView);
            }
            if (societyScreen()) shot.put("visible_controls", widgets(mc.screen.children()).stream().filter(w -> w.active && w.visible)
                    .map(w -> w.getMessage().getString()).toList());
            boolean countryDraft = captureName.equals("country_draft");
            if (countryDraft && mc.screen instanceof CountryScreen country) {
                shot.put("creation_draft", country.isCreationDraft()); shot.put("physical_cities", country.physicalCitiesDraft());
                shot.put("result_status", country.resultStatus());
                shot.put("dashboard_contrast", CityFramebufferDetail.hasDashboardDetail(image));
            }
            captureDiagnostic = Map.copyOf(shot);
            check(image.getWidth() == 1280 && image.getHeight() == 720, "Unexpected era acceptance framebuffer dimensions");
            check(!countryDraft || mc.level == null && mc.screen instanceof CountryScreen country
                    && country.isCreationDraft() && country.physicalCitiesDraft() && country.resultStatus().equals("draft_applied"),
                    "Country capture is not the actual applied creation draft");
            check(countryDraft ? CityFramebufferDetail.hasDashboardDetail(image) : colors.size() > 32,
                    "Actual era framebuffer contains insufficient rendered content: " + captureName + ", sampled colors=" + colors.size());
            screenshots.put(captureName, Map.copyOf(shot)); captureName = null; captureDiagnostic = Map.of();
        } catch (Throwable failure) { fail(failure); }
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished || !watchdog.active() || inTick) return; inTick = true;
        try {
            probe.checkFailure(); tick++;
            if (tick % 100 == 0) report("running", null);
            if (mc.screen != null && mc.screen.getClass().getName().equals("org.mtr.screen.BetaWarningScreen")) {
                if (betaWarningSeen == 0) betaWarningSeen = System.nanoTime();
                if (System.nanoTime() - betaWarningSeen >= 21_000_000_000L) mc.screen.keyPressed(256, 0, 0);
                return;
            }
            if (creating && mc.screen instanceof ConfirmScreen s
                    && (s.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))
                    || s.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))) {
                click(Component.translatable("gui.yes").getString()); return;
            }
            if (dismissTutorial()) return;
            if (reloading && mc.screen instanceof BackupConfirmScreen) {
                click(Component.translatable("selectWorld.backupJoinSkipButton").getString()); return;
            }
            if (current == null && !next()) return;
            if (needsStart) {
                if (mc.screen != null && frames == lastGuiFrame) return;
                needsStart = false; current.start().run();
            }
            if (current.done().getAsBoolean()) {
                if (!watchdog.complete(stepToken)) return;
                passed.add(current.name()); current = null; if (mc.screen != null) lastGuiFrame = frames; next();
            }
        } catch (Throwable failure) { fail(failure); } finally { inTick = false; }
    }

    private boolean next() {
        current = steps.poll();
        if (current == null) {
            if (!watchdog.finish()) return false;
            finished = true; report("passed", null); LOG.info("HUNTERS_GATES_ERA_SMOKE_PASSED: {}", era); mc.stop(); return false;
        }
        stepToken = watchdog.begin(current.name()); if (stepToken < 0) return false;
        needsStart = true; LOG.info("Era acceptance {}: {}", era, current.name()); report("running", null); return true;
    }

    private boolean dismissTutorial() {
        String name = mc.screen == null ? "" : mc.screen.getClass().getName();
        boolean society = name.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
        if (!society && !name.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen")) return false;
        var screen = mc.screen; int width = Math.min(society ? 560 : 590, screen.width - 36);
        int height = Math.min(society ? 300 : 318, screen.height - 36), left = (screen.width - width) / 2;
        int top = (screen.height - height) / 2, button = (width - 60) / 3;
        check(screen.mouseClicked(left + 14 + button + 8 + button / 2.0, top + height - 29, 0)
                && mc.screen != screen, "Actual native tutorial Later action failed");
        return true;
    }

    private void fail(Throwable failure) {
        if (finished || !watchdog.finish()) return;
        finished = true; LOG.error("HUNTERS_GATES_ERA_SMOKE_FAILED: " + era, failure);
        report("failed", failure.toString()); mc.stop();
    }

    private void report(String status, String error) {
        try {
            var result = new LinkedHashMap<String, Object>();
            result.put("schema", 1); result.put("status", status); result.put("error", error);
            result.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", "local"));
            result.put("recorded_at", Instant.now().toString()); result.put("elapsed_ms", (System.nanoTime() - started) / 1_000_000);
            result.put("watchdog_limit_ms", EraFixtureWatchdog.TOTAL_NANOS / 1_000_000);
            result.put("era", era.name()); result.put("world_seed", WORLD_SEED); result.put("society_seed", SOCIETY_SEED);
            result.put("world_folder", folder); result.put("current_step", current == null ? "complete" : current.name());
            result.put("scope", "Actual UI-selected original world, native1000 population, real civilian generated facilities and packet menus, ordinary disk save/reopen. Production creation path and observer relocation/exploration; no synthetic era/history/roster/resources.");
            result.put("checks", List.copyOf(passed)); result.put("clicks", List.copyOf(clicks)); result.put("screenshots", Map.copyOf(screenshots));
            result.put("capture_diagnostic", captureDiagnostic);
            result.put("view_diagnostic", viewDiagnostic);
            result.put("server_view_diagnostic", serverViewDiagnostic);
            result.put("fresh_load", probe.freshLoad); result.put("initial_native", probe.initial); result.put("ready_native", probe.ready);
            result.put("native_institutions", probe.institutions);
            result.put("actual_disk", probe.disk); result.put("loaded_before_ticks", probe.reloaded); result.put("live_reload", probe.liveReload);
            result.put("civilian_facilities", physical); result.put("civilian_terminal_replies", Map.copyOf(terminals));
            result.put("explicit_chunk_requests", chunkRequests);
            watchdog.publish(new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(result));
        } catch (Exception failure) { LOG.error("Could not publish actual era acceptance receipt", failure); }
    }

    private static void check(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    private record Step(String name, Runnable start, BooleanSupplier done) {}
}

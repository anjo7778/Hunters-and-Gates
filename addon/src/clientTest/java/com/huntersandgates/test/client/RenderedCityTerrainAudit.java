package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.client.settings.CountryClient;
import com.huntersandgates.client.settings.CountryScreen;
import com.huntersandgates.client.settings.PowerSettingsClient;
import com.huntersandgates.client.settings.PowerSettingsScreen;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import mcjty.lostcities.api.LostCityEvent;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.slf4j.Logger;

/**
 * Two real fresh normal worlds per seed, with opposite regional discovery orders.
 * Kept separate from the original single-world city and powers regression fixtures.
 * Native widgets and a test-only spectator are synthetic input, not a human playtest.
 */
public final class RenderedCityTerrainAudit {
    private static final Logger LOG = LogUtils.getLogger();
    private static final long TOTAL_DEADLINE_NANOS = 1_440_000_000_000L;
    private static final long STEP_DEADLINE_NANOS = 180_000_000_000L;
    private final Minecraft mc = Minecraft.getInstance();
    private final long seed = Long.parseLong(System.getProperty("huntersgates.cityAuditSeed", "3"));
    private final Path output;
    private final Queue<Step> steps = new ArrayDeque<>();
    private final List<String> passed = new ArrayList<>();
    private final Map<String, Object> screenshots = new LinkedHashMap<>();
    private final CityGenerationOrderProbe[] worlds = new CityGenerationOrderProbe[2];
    private final long totalStart = System.nanoTime();
    private final CityFixtureWatchdog watchdog;
    private volatile CityGenerationOrderProbe activeProbe;
    private volatile CityGenerationOrderProbe.View observer;
    private volatile Throwable asynchronousFailure;
    private volatile Map<String, Object> comparison = Map.of();
    private Step current;
    private long watchdogStep;
    private UUID playerId;
    private int tick;
    private int renderedFrames;
    private int worldFrames;
    private int lastGuiStepFrame = -1;
    private boolean inTick;
    private boolean finished;
    private boolean creating;
    private String captureName;
    private boolean captureGui;
    private int captureAfterFrame;

    public RenderedCityTerrainAudit() {
        if (!Boolean.getBoolean("huntersgates.cityAudit"))
            throw new IllegalStateException("Terrain audit requires its isolated cityAudit client profile.");
        output = mc.gameDirectory.toPath().resolve("city-audit-evidence");
        watchdog = new CityFixtureWatchdog(CityFixtureWatchdog.Fixture.AUDIT, output, totalStart,
                TOTAL_DEADLINE_NANOS, STEP_DEADLINE_NANOS);
        NeoForge.EVENT_BUS.register(this);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) -> {
            if (mc.screen == null) mc.mouseHandler.releaseMouse();
        });
        NeoForge.EVENT_BUS.addListener(this::worldRendered);
        NeoForge.EVENT_BUS.addListener(this::frameRendered);
        planWorld(0, "forward");
        planWorld(1, "reverse");
        action("terrain order evidence complete", () -> {
            check(worlds[0].requestCount() + worlds[1].requestCount() == 196, "The two-world request budget was not exact");
            check(Boolean.TRUE.equals(comparison.get("all_block_hashes_equal")), "Independent world comparison did not pass");
            check(screenshots.keySet().containsAll(List.of("forward_creation", "forward_regional_1", "forward_regional_2",
                    "reverse_creation", "reverse_regional_1", "reverse_regional_2")), "A required real UI or regional-city capture is missing");
        });
        report("running", null);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void loaded(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())) return;
        CityGenerationOrderProbe probe = activeProbe;
        if (probe == null || !probe.belongsTo(level)) return;
        try { probe.bind(level); }
        catch (Throwable error) { asynchronousFailure = error; }
    }

    @SubscribeEvent
    public void cityGenerated(LostCityEvent.PostGenCityChunkEvent event) {
        CityGenerationOrderProbe probe = activeProbe;
        if (probe != null) probe.observe(event, "city");
    }

    @SubscribeEvent
    public void outsideGenerated(LostCityEvent.PostGenOutsideChunkEvent event) {
        CityGenerationOrderProbe probe = activeProbe;
        if (probe != null) probe.observe(event, "outside");
    }

    private void planWorld(int index, String label) {
        waitFor(label + " title screen ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
        action(label + " open actual normal world creation", () -> {
            check(LostCitiesIntegration.available(), "Pinned optional city runtime unavailable");
            mc.options.pauseOnLostFocus = false;
            mc.options.hideGui = false;
            mc.options.renderDistance().set(8);
            mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(30);
            mc.options.enableVsync().set(false);
            mc.options.guiScale().set(2);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            observer = null;
            CreateWorldScreen.openFresh(mc, new TitleScreen());
        });
        waitFor(label + " native creation screen ready", () -> mc.screen instanceof CreateWorldScreen);
        action(label + " configure actual fresh normal-noise world", () -> {
            var state = ((CreateWorldScreen) mc.screen).getUiState();
            state.setName("hunters-gates-city-audit-" + seed + "-" + label);
            String folder = state.getTargetFolder();
            check(!Files.exists(mc.gameDirectory.toPath().resolve("saves").resolve(folder)), "Audit cannot reuse an existing save folder");
            check(index == 0 || !worlds[0].folder.equals(folder), "The second world must have an independent save folder");
            worlds[index] = new CityGenerationOrderProbe(label, seed, folder);
            activeProbe = worlds[index];
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
            state.setDifficulty(Difficulty.NORMAL);
            state.setAllowCommands(true);
            state.setSeed(Long.toString(seed));
            state.setGenerateStructures(true);
            state.setBonusChest(false);
            state.setWorldType(state.getNormalPresetList().stream()
                    .filter(type -> type.preset() != null && type.preset().is(WorldPresets.NORMAL)).findFirst().orElseThrow());
            state.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(0, null);
        });
        action(label + " open Hunters and Gates creation tab", () -> clickWidget("Hunters & Gates"));
        action(label + " open native creation settings", () -> clickWidget(PowerSettingsClient.ENTRY_LABEL));
        waitFor(label + " creation settings ready", () -> mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen screen && screen.isCreationDraft());
        action(label + " open country creation editor", () -> clickWidget(CountryClient.ENTRY_LABEL));
        waitFor(label + " country creation editor ready", () -> mc.screen instanceof CountryScreen screen && screen.isCreationDraft());
        action(label + " set one large country and eight regional sites", () -> {
            check(countryScreen().physicalCitiesAvailable() && !countryScreen().physicalCitiesDraft(), "Each fresh creation must start with an available Off city toggle");
            editWidget("Countries").setValue("1");
            editWidget("Country size in blocks").setValue("8192");
            editWidget("Regional city sites per country").setValue("8");
            countryList().setScrollAmount(180);
        });
        action(label + " enable physical cities through actual toggle", () -> clickWidget("Physical cities: Off"));
        action(label + " Apply country and city creation choices", () -> {
            clickWidget("Use for this world");
            check(countryScreen().resultStatus().equals("draft_applied") && countryScreen().physicalCitiesDraft()
                            && countryScreen().configDraft().equals(CityGenerationOrderProbe.COUNTRIES), "Native creation Apply did not retain the requested choices");
        });
        capture(label + "_creation", true);
        action(label + " leave country creation editor", () -> clickWidget("Done"));
        action(label + " return to native world creation", () -> clickWidget("Done"));
        action(label + " create actual independent world", () -> {
            creating = true;
            clickWidget(Component.translatable("selectWorld.create").getString());
        });
        waitFor(label + " actual singleplayer joined", this::joined);
        action(label + " retain client identity", () -> {
            playerId = mc.player.getUUID(); creating = false;
            mc.getWindow().setTitle("Hunters & Gates terrain order audit - disposable");
        });
        serverAction(label + " verify fresh lifecycle and cold regional targets", player -> worlds[index].begin(player, index == 0 ? null : worlds[0]));
        for (int request = 1; request <= CityGenerationOrderProbe.MANIFEST_SIZE; request++)
            serverAction(label + " ordered FULL request " + request + " of 98", player -> worlds[index].generateNext(player));
        for (int scan = 1; scan <= CityGenerationOrderProbe.MANIFEST_SIZE; scan++)
            serverAction(label + " retained full-height scan " + scan + " of 98", player -> worlds[index].scanNext(player));
        serverAction(label + " verify exact native generation set and physical cities", player -> worlds[index].finish(player));
        if (index == 1) serverAction("compare both independent world generation orders", player -> comparison = CityGenerationOrderProbe.compare(worlds[0], worlds[1]));
        for (int cityId : List.of(1, 2)) {
            serverAction(label + " position completed regional " + cityId + " observer", player -> {
                var view = worlds[index].viewOrdinal(cityId);
                player.connection.teleport(view.x(), view.y(), view.z(), view.yaw(), view.pitch());
                player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
                observer = view;
            });
            waitFor(label + " regional " + cityId + " scene synchronized", this::observerReady);
            waitTicks(label + " regional " + cityId + " scene settles", 60);
            capture(label + "_regional_" + cityId, false);
        }
        serverAction(label + " release all fixture retention tickets", player -> worlds[index].releaseTickets());
        action(label + " save and close the actual world", this::disconnect);
        waitFor(label + " integrated server completely stopped", () -> mc.player == null && mc.level == null && mc.getSingleplayerServer() == null);
        action(label + " verify old production plan removed", () -> {
            worlds[index].confirmStopped();
            activeProbe = null;
            observer = null;
            mc.options.hideGui = false;
        });
    }

    private boolean joined() { return mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null; }
    private boolean observerReady() {
        var view = observer;
        return view != null && joined() && mc.player.distanceToSqr(view.x(), view.y(), view.z()) < 4
                && mc.level.getChunkSource().hasChunk(view.building().x(), view.building().z())
                && mc.level.getChunkSource().hasChunk(view.street().x(), view.street().z());
    }
    private void disconnect() {
        if (mc.level != null) mc.level.disconnect();
        mc.disconnect(new TitleScreen());
    }

    private CountryScreen countryScreen() {
        check(mc.screen instanceof CountryScreen, "Actual country creation screen is absent");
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
        check(screen != null, "No actual screen for " + label);
        var widget = widgets(screen.children()).stream().filter(item -> item.active && item.visible && item.getMessage().getString().equals(label))
                .findFirst().orElseThrow(() -> new IllegalStateException("Missing active native widget: " + label));
        check(widget.getX() >= 0 && widget.getY() >= 0 && widget.getRight() <= screen.width && widget.getBottom() <= screen.height,
                "Native widget has no visible layout: " + label);
        double x = widget.getX() + widget.getWidth() / 2.0, y = widget.getY() + widget.getHeight() / 2.0;
        check(screen.mouseClicked(x, y, 0), "Native screen rejected click: " + label);
        screen.mouseReleased(x, y, 0);
        if (widget instanceof TabButton tab) check(tab.isSelected(), "The actual native creation tab did not become selected");
    }

    private void action(String name, Runnable begin) { steps.add(new Step(name, begin, () -> true)); }
    private void waitFor(String name, BooleanSupplier done) { steps.add(new Step(name, () -> {}, done)); }
    private void waitTicks(String name, int count) {
        int[] until = new int[1];
        steps.add(new Step(name, () -> until[0] = tick + count, () -> tick >= until[0]));
    }
    private void serverAction(String name, Consumer<ServerPlayer> action) {
        class Poll implements BooleanSupplier {
            CompletableFuture<Void> pending;
            @Override public boolean getAsBoolean() {
                if (pending == null) {
                    var server = mc.getSingleplayerServer();
                    check(server != null, "Integrated server absent: " + name);
                    pending = server.submit(() -> {
                        var player = server.getPlayerList().getPlayer(playerId);
                        check(player != null, "Actual server player absent: " + name);
                        action.accept(player);
                    });
                    return false;
                }
                if (!pending.isDone()) return false;
                pending.join();
                return true;
            }
        }
        steps.add(new Step(name, () -> {}, new Poll()));
    }

    private void capture(String name, boolean gui) {
        action("request " + name + " screenshot", () -> {
            captureName = name; captureGui = gui;
            captureAfterFrame = (gui ? renderedFrames : worldFrames) + (gui ? 3 : 30);
            mc.options.hideGui = !gui;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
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
                    || !screen.isCreationDraft() || !screen.physicalCitiesDraft() || !screen.resultStatus().equals("draft_applied")) return;
        } else if (worldFrames < captureAfterFrame || !observerReady()) return;
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            check(image.getWidth() >= 640 && image.getHeight() >= 360, "Audit framebuffer is too small");
            var colors = new HashSet<Integer>();
            for (int y = 0; y < image.getHeight(); y += 11) for (int x = 0; x < image.getWidth(); x += 11) colors.add(image.getPixelRGBA(x, y));
            Files.createDirectories(output);
            String name = captureName;
            Path file = output.resolve(name + ".png");
            // Retain failing screenshots for diagnostics as well as successful frames.
            image.writeToFile(file);
            check(captureGui ? CityFramebufferDetail.hasDashboardDetail(image) : colors.size() > 32,
                    "Audit framebuffer lacks rendered detail" + ": " + name + ", sampled colors=" + colors.size());
            Map<String, Object> captured = new LinkedHashMap<>();
            captured.put("filename", name + ".png"); captured.put("width", image.getWidth()); captured.put("height", image.getHeight());
            captured.put("sampled_colors", colors.size()); captured.put("world_frame", worldFrames);
            captured.put("sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            captured.put("world_label", activeProbe.label); captured.put("world_folder", activeProbe.folder); captured.put("seed", seed);
            if (captureGui) {
                captured.put("screen", "huntersgates_countries"); captured.put("page", "CREATION"); captured.put("creation", true);
                captured.put("physical_cities", true); captured.put("result_status", countryScreen().resultStatus());
                captured.put("configuration", configuration());
                captured.put("viewpoint", "actual applied country creation screen");
            } else {
                var view = observer;
                captured.put("country_id", view.countryId()); captured.put("city_id", view.cityId());
                captured.put("geometry_fingerprint", view.geometryFingerprint()); captured.put("survey_fingerprint", view.surveyFingerprint());
                captured.put("camera_type", mc.options.getCameraType().name()); captured.put("hud_hidden", mc.options.hideGui);
                captured.put("observer_position", List.of(view.x(), view.y(), view.z()));
                captured.put("observer_aim", List.of(view.yaw(), view.pitch()));
                captured.put("building_sample", Map.of("chunk_x", view.building().x(), "chunk_z", view.building().z(), "sha256", view.buildingHash()));
                captured.put("street_sample", Map.of("chunk_x", view.street().x(), "chunk_z", view.street().z(), "sha256", view.streetHash()));
                captured.put("viewpoint", "test-only spectator after the complete ordered generation and full-height scan phase");
            }
            screenshots.put(name, Map.copyOf(captured));
            captureName = null;
        } catch (Throwable error) { fail(error); }
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished || !watchdog.active() || inTick) return;
        inTick = true;
        try {
            tick++;
            if (asynchronousFailure != null) throw new IllegalStateException("Terrain audit world-load observation failed", asynchronousFailure);
            if (creating && mc.screen instanceof ConfirmScreen screen
                    && (screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))
                    || screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))) {
                clickWidget(Component.translatable("gui.yes").getString());
                passed.add("confirmed known native warning for the disposable audit world");
                return;
            }
            if (dismissKnownTutorial()) return;
            if (current == null) {
                if (mc.screen != null && renderedFrames == lastGuiStepFrame) return;
                current = steps.poll();
                if (current == null) {
                    if (!watchdog.finish()) return;
                    finished = true;
                    report("passed", null);
                    LOG.info("HUNTERS_GATES_CITY_AUDIT_PASSED: seed {}, {} checks, {} screenshots, 196 ordered FULL requests", seed, passed.size(), screenshots.size());
                    mc.stop(); return;
                }
                LOG.info("City terrain audit: {}", current.name());
                watchdogStep = watchdog.beginStep(current.name(), System.nanoTime());
                if (watchdogStep < 0) return;
                report("running", null); current.begin().run();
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
        int width = Math.min(society ? 560 : 590, screen.width - 36), height = Math.min(society ? 300 : 318, screen.height - 36);
        int left = (screen.width - width) / 2, top = (screen.height - height) / 2, buttonWidth = (width - 44 - 16) / 3;
        check(screen.mouseClicked(left + 14 + buttonWidth + 8 + buttonWidth / 2.0, top + height - 42 + 13, 0) && mc.screen != screen,
                "Known native tutorial LATER handler did not close " + type);
        passed.add("postponed known " + (society ? "Hunter Society" : "System") + " tutorial in disposable audit session");
        return true;
    }

    private void fail(Throwable error) {
        if (finished) return;
        if (!watchdog.finish()) return;
        finished = true;
        LOG.error("HUNTERS_GATES_CITY_AUDIT_FAILED at {}", current == null ? "startup" : current.name(), error);
        report("failed", error.toString());
        mc.options.hideGui = false;
        var server = mc.getSingleplayerServer();
        CityGenerationOrderProbe probe = activeProbe;
        if (server == null || probe == null) { mc.stop(); return; }
        probe.abort();
        server.submit(probe::releaseTickets).whenComplete((unused, cleanupError) -> {
            if (cleanupError != null) LOG.error("Could not release audit retention tickets during failure shutdown", cleanupError);
            mc.execute(() -> { report("failed", error.toString()); mc.stop(); });
        });
    }

    private static Map<String, Object> configuration() {
        return Map.of("country_count", 1, "country_size", 8192, "regional_cities", 8);
    }
    private void report(String status, String error) {
        try {
            Files.createDirectories(output);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("schema", 1); result.put("status", status); result.put("seed", seed); result.put("preset", "minecraft:normal");
            result.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", System.getProperty("huntersgates.sourceCommit", "local")));
            result.put("recorded_at", Instant.now().toString()); result.put("configuration", configuration());
            result.put("lostcities_version", ModList.get().getModContainerById("lostcities").map(mod -> mod.getModInfo().getVersion().toString()).orElse("absent"));
            result.put("fixture", "two independent fresh normal-noise worlds; actual creation/Apply; spectator stays at spawn until ordered generation and all comparison scans finish; no fixture block writes");
            result.put("input", "synthetic real native-screen clicks/edits and test-only spectator positioning");
            result.put("generation_order_comparison", "reversed_regional_discovery_and_full_requests");
            result.put("site_selection", "lowest two naturally admitted regional IDs from the full nine-site survey; no production reroll or admission override");
            result.put("generation_order_limit", "not every internal scheduler order; native dependency chunks and spawn/client loading are separate from explicit request counts");
            result.put("hash_scope", CityGenerationOrderProbe.HASH_SCOPE);
            result.put("human_visual_acceptance", "not_claimed"); result.put("transport_acceptance", "not_tested");
            result.put("terrain_limit", "admission survey plus actual sampled blocks; no matched city-disabled control, complete foundation/shoreline acceptance or outside-rim smoothing proof");
            result.put("world_frames", worldFrames); result.put("explicit_full_request_limit", 196); result.put("retained_ticket_limit_per_world", 98);
            var reports = new ArrayList<Map<String, Object>>();
            int requests = 0;
            for (var world : worlds) if (world != null) { reports.add(world.evidence()); requests += world.requestCount(); }
            result.put("explicit_full_requests", requests); result.put("worlds", List.copyOf(reports));
            result.put("comparison", comparison); result.put("screenshots", Map.copyOf(screenshots)); result.put("checks", List.copyOf(passed));
            if (current != null) result.put("current_step", current.name());
            if (error != null) result.put("error", error);
            watchdog.publishReport(new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(result));
        } catch (Exception writeError) { LOG.error("Cannot write city terrain audit evidence", writeError); }
    }
    private static void check(boolean value, String message) { CityGenerationOrderProbe.check(value, message); }
    private record Step(String name, Runnable begin, BooleanSupplier done) {}
}

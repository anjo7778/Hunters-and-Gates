package com.huntersandgates.test.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.huntersandgates.client.settings.CountryClient;
import com.huntersandgates.client.settings.CountryScreen;
import com.huntersandgates.client.settings.PowerSettingsClient;
import com.huntersandgates.client.settings.PowerSettingsScreen;
import com.huntersandgates.client.settings.SocietyScreen;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.network.SocietyView;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/** Focused real-client controls, automatic greeting, bounded crowd measurement, and a second-process reopen. */
public final class RenderedRecognitionSmoke {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson JSON = new GsonBuilder().serializeNulls().setPrettyPrinting().create();
    private static final String WORLD = "hunters-gates-recognition-smoke";
    private static final String SCOPE = "public Hunter recognition integrated-client acceptance";
    private static final String GREETING = "message.huntersgates.recognition.raids";
    private static final long STEP_LIMIT = 180_000_000_000L;
    private final Minecraft mc = Minecraft.getInstance();
    private final String stage = System.getProperty("huntersgates.recognitionClientStage", "");
    private final String source = System.getenv().getOrDefault("GITHUB_SHA", System.getProperty("huntersgates.sourceCommit", "local"));
    private final Path output = mc.gameDirectory.toPath().resolve("recognition-evidence");
    private final NativeRecognitionClientProbe probe = new NativeRecognitionClientProbe();
    private final RecognitionPerformanceProbe performance = new RecognitionPerformanceProbe(probe);
    private final Queue<Step> steps = new ArrayDeque<>();
    private final List<String> passed = new ArrayList<>();
    private final Map<String, Object> screenshots = new LinkedHashMap<>();
    private final long started = System.nanoTime();
    private final CityFixtureWatchdog watchdog;
    private final List<String> commands = new ArrayList<>();
    private Step current;
    private long watchdogStep;
    private int tick, worldFrames, renderedFrames, lastGuiStepFrame = -1;
    private int captureAfter;
    private boolean finished, inTick, creating, reopening;
    private String captureName, savedWorldFolder = WORLD, checkpointHash = "", resolvedGreeting = "";
    private Boolean capturePolicy;
    private UUID playerId;
    private volatile long previousRevision, reopenedTick;
    private volatile Map<String, Object> checkpoint = Map.of();
    private long firstProcessId;

    public RenderedRecognitionSmoke() {
        require(Boolean.getBoolean("huntersgates.recognitionClientSmoke") && Set.of("initial", "reopen").contains(stage),
                "Select the isolated recognition client profile and an exact stage");
        require(source.matches("[0-9a-f]{40}"), "Recognition evidence requires an exact source commit");
        watchdog = new CityFixtureWatchdog(stage.equals("initial")
                ? CityFixtureWatchdog.Fixture.RECOGNITION_INITIAL : CityFixtureWatchdog.Fixture.RECOGNITION_REOPEN,
                output, started, stage.equals("initial") ? 660_000_000_000L : 420_000_000_000L, STEP_LIMIT);
        if (stage.equals("reopen")) loadCheckpoint();
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::frameRendered);
        NeoForge.EVENT_BUS.addListener(this::worldRendered);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) -> {
            if (mc.screen == null) mc.mouseHandler.releaseMouse();
        });
        if (stage.equals("initial")) initialPlan(); else reopenPlan();
        report("running", null);
    }

    private void initialPlan() {
        waitFor("title screen ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
        action("open actual world creation", () -> {
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(2);
            CreateWorldScreen.openFresh(mc, new TitleScreen());
        });
        waitFor("native creation screen ready", () -> mc.screen instanceof CreateWorldScreen);
        action("configure disposable flat survival world", () -> {
            var state = ((CreateWorldScreen) mc.screen).getUiState();
            state.setName(WORLD); savedWorldFolder = state.getTargetFolder();
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
            state.setDifficulty(Difficulty.NORMAL); state.setAllowCommands(true);
            state.setSeed("7"); state.setGenerateStructures(false); state.setBonusChest(false);
            state.setWorldType(state.getNormalPresetList().stream()
                    .filter(type -> type.preset() != null && type.preset().is(WorldPresets.FLAT)).findFirst().orElseThrow());
            state.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(0, null);
        });
        action("open Hunters and Gates creation tab", () -> clickWidget("Hunters & Gates"));
        action("open creation settings", () -> clickWidget(PowerSettingsClient.ENTRY_LABEL));
        waitFor("creation settings ready", () -> mc.screen instanceof PowerSettingsScreen screen && screen.isCreationDraft());
        action("open country creation editor", () -> clickWidget(CountryClient.ENTRY_LABEL));
        waitFor("country creation editor ready", () -> mc.screen instanceof CountryScreen screen && screen.isCreationDraft());
        action("bound disposable world country geometry", () -> {
            editWidget("Countries").setValue("1");
            editWidget("Country size in blocks").setValue("1024");
            editWidget("Regional city sites per country").setValue("1");
        });
        action("apply country creation choices", () -> clickWidget("Use for this world"));
        action("return to creation settings", () -> clickWidget("Done"));
        action("return to native creation screen", () -> clickWidget("Done"));
        action("create actual recognition test world", () -> {
            creating = true; clickWidget(Component.translatable("selectWorld.create").getString());
        });
        waitFor("actual singleplayer owner joined", this::joined);
        action("retain connected client identity", () -> { playerId = mc.player.getUUID(); creating = false; });
        serverAwait("native society ready", NativeRecognitionClientProbe::ready);
        serverAction("prepare disposable recognition site", probe::prepareSite);
        serverAwait("recognition site entity sections ready", probe::siteReady);
        serverAction("prepare native public achievement and canonical witness", probe::prepare);
        commandChange("enable", true);
        commandChange("disable", false);
        openPolicy("initial");
        capturePolicy("recognition_policy_off", false);
        guiChange("first enable", true);
        capturePolicy("recognition_policy_on", true);
        guiChange("disable", false);
        guiChange("second enable", true);
        action("close policy before live crowd measurement", () -> mc.setScreen(null));
        serverAction("begin continuously loaded crowd measurement", performance::begin);
        serverAwait("bounded recognition measurements complete", performance::poll);
        action("clear prior command feedback before greeting", () -> mc.gui.getChat().clearMessages(false));
        serverAction("arm real canonical witness for automatic recognition", probe::armGreeting);
        waitFor("automatic translated greeting delivered to connected client", () -> {
            var greetings = chatMessages().stream().filter(message -> hasKey(message.content(), GREETING)).toList();
            if (greetings.isEmpty()) return false;
            require(greetings.size() == 1, "Automatic encounter delivered duplicate recognition chat");
            resolvedGreeting = greetings.getFirst().content().getString();
            require(!resolvedGreeting.contains("message.huntersgates.") && resolvedGreeting.contains("Your Gate clear record is impressive."),
                    "The received recognition message did not resolve through the real language resources");
            return true;
        });
        serverAction("one automatic greeting preserves rewards and records memory", probe::assertRecognized);
        action("open actual chat to render recognition", () -> mc.setScreen(new ChatScreen("")));
        capture("recognition_greeting", null);
        action("close rendered chat", () -> mc.setScreen(null));
        serverAction("capture native state before actual process shutdown", player -> {
            probe.beforeSave(player); checkpoint = probe.checkpoint();
        });
        disconnectPlan();
        action("save cross-process checkpoint after native world shutdown", this::writeCheckpoint);
    }

    private void reopenPlan() {
        waitFor("second process title screen ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
        action("open exact saved world in second process", () -> {
            reopening = true;
            mc.createWorldOpenFlows().openWorld(savedWorldFolder, () -> fail(new IllegalStateException("The saved recognition world did not reopen")));
        });
        waitFor("saved singleplayer owner rejoins", this::joined);
        action("retain reopened client identity", () -> { playerId = mc.player.getUUID(); reopening = false; });
        serverAwait("restored native society ready", NativeRecognitionClientProbe::ready);
        serverAwait("saved witness canonical body loaded", probe::restoredBodyLoaded);
        serverAction("verify persisted recognition in newly loaded native state", player -> {
            probe.afterReconnect(player); reopenedTick = player.server.overworld().getGameTime();
        });
        serverAwait("observe live reopened world without replay", player -> player.server.overworld().getGameTime() - reopenedTick >= 60);
        serverAction("persisted observer cooldown prevents duplicate recognition", probe::assertNoReplay);
        action("reopened client receives no duplicate greeting", () -> require(chatMessages().stream()
                .noneMatch(message -> hasKey(message.content(), GREETING)), "Reopening replayed a recognition message"));
        serverAction("checkpoint revision before read-only status", player -> previousRevision = SocietyServices.state(player.server).policyRevision());
        action("send actual status command after process restart", () -> {
            mc.gui.getChat().clearMessages(false);
            mc.getConnection().sendCommand("hunterrecognition status"); commands.add("status");
        });
        waitFor("restored status feedback received", () -> chatHas("message.huntersgates.recognition.enabled"));
        serverAction("status command preserves restored policy", player -> require(
                SocietyServices.state(player.server).policyRevision() == previousRevision
                        && SocietyServices.state(player.server).life().publicRecognitionEnabled(),
                "Read-only status changed the restored recognition policy"));
        openPolicy("reopened");
        capturePolicy("recognition_policy_reopened", true);
        action("close restored policy", () -> mc.setScreen(null));
        serverAction("clean disposable recognition fixture after persistence verification", probe::cleanup);
        disconnectPlan();
    }

    private void commandChange(String verb, boolean enabled) {
        serverAction("checkpoint revision before command " + verb,
                player -> previousRevision = SocietyServices.state(player.server).policyRevision());
        action("send actual recognition command " + verb, () -> {
            mc.gui.getChat().clearMessages(false);
            mc.getConnection().sendCommand("hunterrecognition " + verb); commands.add(verb);
        });
        waitFor("command " + verb + " feedback received", () -> chatHas("message.huntersgates.recognition." + (enabled ? "enabled" : "disabled")));
        serverAction("command " + verb + " changes actual owner policy", player -> probe.assertSetting(player, enabled, previousRevision));
    }

    private void openPolicy(String label) {
        action("open pause menu for " + label + " policy", () -> mc.setScreen(new PauseScreen(true)));
        action("open shared settings for " + label + " policy", () -> clickWidget(PowerSettingsClient.ENTRY_LABEL));
        waitFor(label + " shared settings loaded", () -> mc.screen instanceof PowerSettingsScreen screen && !screen.pending());
        action("open native society for " + label + " policy", () -> clickWidget("Hunter society"));
        waitFor(label + " society overview loaded", () -> societyReady(SocietyView.Page.OVERVIEW));
        action("open " + label + " policy page", () -> clickWidget(SocietyView.Page.SETTINGS.label()));
        waitFor(label + " policy page loaded", () -> societyReady(SocietyView.Page.SETTINGS) && societyScreen().snapshot().canEdit());
        action("scroll to " + label + " recognition row", this::scrollRecognitionRow);
        waitTicks(label + " policy layout settles", 3);
    }

    private void guiChange(String label, boolean enabled) {
        serverAction("checkpoint revision before GUI " + label,
                player -> previousRevision = SocietyServices.state(player.server).policyRevision());
        action("scroll recognition before GUI " + label, this::scrollRecognitionRow);
        waitTicks("layout recognition before GUI " + label, 2);
        action("owner clicks native recognition toggle " + label, () -> clickWidget("Toggle recognition"));
        waitFor("GUI " + label + " authoritative reply", () -> {
            if (!societyReady(SocietyView.Page.SETTINGS)) return false;
            String status = societyScreen().snapshot().status();
            require(!Set.of("denied", "invalid", "conflict", "unavailable").contains(status), "Native owner GUI action failed: " + status);
            return status.equals("applied") && recognitionEnabled() == enabled;
        });
        serverAction("GUI " + label + " changes actual owner policy", player -> probe.assertSetting(player, enabled, previousRevision));
    }

    private boolean societyReady(SocietyView.Page page) {
        return mc.screen instanceof SocietyScreen screen && screen.page() == page && !screen.pending()
                && screen.snapshot() != null && screen.snapshot().healthy();
    }

    private SocietyScreen societyScreen() {
        require(mc.screen instanceof SocietyScreen, "Actual Society screen is not open");
        return (SocietyScreen) mc.screen;
    }

    private SocietyView.Row recognitionRow() {
        return societyScreen().snapshot().rows().stream().filter(row -> row.id().equals("public_recognition")).findFirst().orElseThrow();
    }

    private boolean recognitionEnabled() {
        var row = recognitionRow();
        require(row.title().equals("Public Hunter recognition"), "Wrong policy row");
        require(row.lines().contains("Nearby greetings: On") || row.lines().contains("Nearby greetings: Off"), "Policy row has no authoritative enabled state");
        return row.lines().contains("Nearby greetings: On");
    }

    private void scrollRecognitionRow() {
        var screen = societyScreen();
        var list = widgets(screen.children()).stream().filter(AbstractSelectionList.class::isInstance)
                .map(widget -> (AbstractSelectionList<?>) widget).findFirst().orElseThrow();
        int index = screen.snapshot().rows().indexOf(recognitionRow());
        require(index >= 0, "The recognition row is absent");
        list.setScrollAmount(index * screen.rowItemHeight());
    }

    private void capturePolicy(String name, boolean enabled) {
        action("scroll visible policy for " + name, this::scrollRecognitionRow);
        capture(name, enabled);
    }

    private void capture(String name, Boolean enabled) {
        action("request " + name + " screenshot", () -> { captureName = name; capturePolicy = enabled; captureAfter = renderedFrames + 4; });
        waitFor(name + " screenshot saved", () -> screenshots.containsKey(name));
    }

    private void worldRendered(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) worldFrames++;
    }

    private void frameRendered(RenderFrameEvent.Post event) {
        renderedFrames++;
        if (finished || !watchdog.active() || captureName == null || renderedFrames < captureAfter || worldFrames == 0) return;
        try {
            if (capturePolicy != null) {
                require(societyReady(SocietyView.Page.SETTINGS) && recognitionEnabled() == capturePolicy,
                        "Captured policy does not match the authoritative state");
                var widget = activeWidget("Toggle recognition");
                require(widget.getY() >= 0 && widget.getBottom() <= mc.screen.height, "Recognition control is clipped");
            } else require(mc.screen instanceof ChatScreen && chatHas(GREETING), "Capture must show the real received greeting in actual chat");
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                require(image.getWidth() >= 640 && image.getHeight() >= 360, "Recognition framebuffer is too small");
                var colors = new HashSet<Integer>();
                for (int y = 0; y < image.getHeight(); y += 9) for (int x = 0; x < image.getWidth(); x += 9) colors.add(image.getPixelRGBA(x, y));
                Files.createDirectories(output);
                Path target = output.resolve(captureName + ".png"); image.writeToFile(target);
                require(colors.size() > 32, "Recognition screenshot lacks actual rendered detail");
                var receipt = new LinkedHashMap<String, Object>();
                receipt.put("filename", target.getFileName().toString()); receipt.put("sha256", sha256(Files.readAllBytes(target)));
                receipt.put("width", image.getWidth()); receipt.put("height", image.getHeight()); receipt.put("sampled_colors", colors.size());
                receipt.put("render_frame", renderedFrames); receipt.put("world_frame", worldFrames);
                if (capturePolicy != null) {
                    receipt.put("page", "SETTINGS"); receipt.put("recognition_enabled", capturePolicy);
                    receipt.put("owner_control_visible", true); receipt.put("gui_scale", mc.options.guiScale().get());
                    receipt.put("policy_row", recognitionRow().title()); receipt.put("policy_lines", recognitionRow().lines());
                } else {
                    receipt.put("rendered_chat", true); receipt.put("translation_key", GREETING); receipt.put("resolved_text", resolvedGreeting);
                }
                screenshots.put(captureName, Map.copyOf(receipt)); captureName = null;
            }
        } catch (Throwable error) { fail(error); }
    }

    private static boolean hasKey(Component component, String key) {
        return component.getContents() instanceof TranslatableContents translated && translated.getKey().equals(key)
                || component.getSiblings().stream().anyMatch(sibling -> hasKey(sibling, key));
    }

    private boolean chatHas(String key) { return chatMessages().stream().anyMatch(message -> hasKey(message.content(), key)); }

    private List<GuiMessage> chatMessages() {
        try {
            Field field = ChatComponent.class.getDeclaredField("allMessages"); field.setAccessible(true);
            @SuppressWarnings("unchecked") var messages = (List<GuiMessage>) field.get(mc.gui.getChat());
            return List.copyOf(messages);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot observe delivered native chat", error); }
    }

    private void disconnectPlan() {
        action("save and disconnect actual recognition world", () -> {
            if (mc.level != null) mc.level.disconnect();
            mc.disconnect(new TitleScreen());
        });
        waitFor("integrated server fully stopped", () -> mc.player == null && mc.level == null && mc.getSingleplayerServer() == null);
    }

    private void writeCheckpoint() {
        try {
            require(!checkpoint.isEmpty() && Files.isRegularFile(mc.gameDirectory.toPath().resolve("saves").resolve(savedWorldFolder).resolve("level.dat")),
                    "The native world must be saved before recording the process handoff");
            var saved = new LinkedHashMap<String, Object>();
            saved.put("schema", 1); saved.put("source_commit", source); saved.put("world_folder", savedWorldFolder);
            saved.put("process_id", ProcessHandle.current().pid()); saved.put("server", checkpoint);
            byte[] bytes = JSON.toJson(saved).getBytes(StandardCharsets.UTF_8);
            Files.write(output.resolve("checkpoint.json"), bytes); checkpointHash = sha256(bytes);
        } catch (Exception error) { throw new IllegalStateException("Cannot record native saved-world handoff", error); }
    }

    private void loadCheckpoint() {
        try {
            Path path = output.resolve("checkpoint.json");
            require(Files.size(path) > 0 && Files.size(path) <= 131072, "Missing or oversized cross-process checkpoint");
            byte[] bytes = Files.readAllBytes(path); checkpointHash = sha256(bytes);
            Map<String, Object> saved = new Gson().fromJson(new String(bytes, StandardCharsets.UTF_8), new TypeToken<Map<String, Object>>() {}.getType());
            require(source.equals(saved.get("source_commit")) && WORLD.equals(saved.get("world_folder")), "Cross-process checkpoint belongs to another source or world");
            savedWorldFolder = (String) saved.get("world_folder"); firstProcessId = ((Number) saved.get("process_id")).longValue();
            require(firstProcessId > 0 && firstProcessId != ProcessHandle.current().pid(), "Reopen must execute in a new Minecraft JVM");
            @SuppressWarnings("unchecked") var nativeCheckpoint = (Map<String, Object>) saved.get("server");
            checkpoint = Map.copyOf(nativeCheckpoint); probe.restoreCheckpoint(checkpoint);
        } catch (Exception error) { throw new IllegalStateException("Cannot read the exact saved recognition handoff", error); }
    }

    private static String sha256(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (Exception error) { throw new IllegalStateException(error); }
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished || !watchdog.active() || inTick) return;
        inTick = true;
        try {
            tick++;
            if (creating && mc.screen instanceof ConfirmScreen screen
                    && (screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))
                    || screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))) {
                clickWidget(Component.translatable("gui.yes").getString()); return;
            }
            if (dismissKnownTutorial()) return;
            if (reopening && mc.screen instanceof BackupConfirmScreen screen) {
                screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                        .filter(button -> button.getMessage().equals(Component.translatable("selectWorld.backupJoinSkipButton")))
                        .findFirst().orElseThrow().onPress(); return;
            }
            if (current == null) {
                if (mc.screen != null && renderedFrames == lastGuiStepFrame) return;
                current = steps.poll();
                if (current == null) {
                    if (!watchdog.finish()) return;
                    finished = true; report("passed", null);
                    LOG.info("HUNTERS_GATES_RECOGNITION_CLIENT_PASSED {}: {} checks", stage, passed.size()); mc.stop(); return;
                }
                watchdogStep = watchdog.beginStep(current.name(), System.nanoTime());
                if (watchdogStep < 0) return;
                LOG.info("Recognition client {}: {}", stage, current.name()); report("running", null); current.begin().run();
            }
            if (current.done().getAsBoolean()) {
                if (!watchdog.completeStep(watchdogStep)) return;
                require(!passed.contains(current.name()), "Duplicate acceptance check name: " + current.name());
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
        require(screen.mouseClicked(left + 14 + buttonWidth + 8 + buttonWidth / 2.0, top + height - 42 + 13, 0) && mc.screen != screen,
                "The actual native tutorial LATER control did not close");
        return true;
    }

    private void fail(Throwable error) {
        if (finished || !watchdog.active()) return;
        finished = true; LOG.error("HUNTERS_GATES_RECOGNITION_CLIENT_FAILED {} at {}", stage, current == null ? "startup" : current.name(), error);
        report("failed", error.toString());
        // Keep the independent deadline alive while native chunk work drains. A
        // blocked disconnect cannot be bounded by this render-thread callback.
        if (watchdog.beginStep("failed recognition fixture shutdown", System.nanoTime()) < 0) return;
        try {
            if (mc.level != null) mc.level.disconnect();
            mc.disconnect(new TitleScreen());
        } catch (Throwable shutdown) {
            LOG.error("Recognition failure cleanup also failed", shutdown);
        } finally {
            if (mc.getSingleplayerServer() == null) watchdog.finish();
            mc.stop();
        }
    }

    private void report(String status, String error) {
        try {
            Files.createDirectories(output);
            var result = new LinkedHashMap<String, Object>();
            result.put("schema", 1); result.put("status", status); result.put("source_commit", source); result.put("scope", SCOPE);
            result.put("stage", stage); result.put("process_id", ProcessHandle.current().pid()); result.put("world_folder", savedWorldFolder);
            result.put("run_id", System.getenv().getOrDefault("GITHUB_RUN_ID", "")); result.put("run_attempt", System.getenv().getOrDefault("GITHUB_RUN_ATTEMPT", ""));
            result.put("recorded_at", Instant.now().toString()); result.put("checkpoint_sha256", checkpointHash);
            result.put("input", "actual native-screen mouse clicks and client command packets in a disposable integrated world");
            result.put("world_frames", worldFrames); result.put("rendered_frames", renderedFrames); result.put("checks", List.copyOf(passed));
            result.put("commands", List.copyOf(commands)); result.put("screenshots", Map.copyOf(screenshots)); result.put("server", probe.evidence());
            result.put("performance", stage.equals("initial") ? performance.evidence() : Map.of());
            result.put("first_process_id", firstProcessId); result.put("error", error);
            if (current != null) result.put("current_step", current.name());
            watchdog.publishReport(JSON.toJson(result));
        } catch (Exception writing) { LOG.error("Cannot write recognition evidence", writing); }
    }

    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children) {
        var result = new ArrayList<AbstractWidget>();
        for (var child : children) {
            if (child instanceof AbstractWidget widget) result.add(widget);
            if (child instanceof ContainerEventHandler container) result.addAll(widgets(container.children()));
        }
        return result;
    }

    private AbstractWidget activeWidget(String label) {
        require(mc.screen != null, "No actual screen for " + label);
        return widgets(mc.screen.children()).stream().filter(widget -> widget.active && widget.visible && widget.getMessage().getString().equals(label))
                .findFirst().orElseThrow(() -> new IllegalStateException("Missing active native widget: " + label));
    }

    private EditBox editWidget(String label) { return (EditBox) activeWidget(label); }

    private void clickWidget(String label) {
        var screen = mc.screen; var widget = activeWidget(label);
        require(widget.getX() >= 0 && widget.getY() >= 0 && widget.getRight() <= screen.width && widget.getBottom() <= screen.height,
                "Native control is outside its visible screen: " + label);
        double x = widget.getX() + widget.getWidth() / 2.0, y = widget.getY() + widget.getHeight() / 2.0;
        require(screen.mouseClicked(x, y, 0), "Native screen rejected control click: " + label); screen.mouseReleased(x, y, 0);
        if (widget instanceof TabButton tab) require(tab.isSelected(), "Native tab did not become selected");
    }

    private boolean joined() { return mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null; }
    private void action(String name, Runnable begin) { steps.add(new Step(name, begin, () -> true)); }
    private void waitFor(String name, BooleanSupplier done) { steps.add(new Step(name, () -> {}, done)); }
    private void waitTicks(String name, int count) {
        int[] until = new int[1]; steps.add(new Step(name, () -> until[0] = tick + count, () -> tick >= until[0]));
    }
    private void serverAction(String name, Consumer<ServerPlayer> action) { serverAwait(name, player -> { action.accept(player); return true; }); }
    private void serverAwait(String name, Function<ServerPlayer, Boolean> condition) {
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            public boolean getAsBoolean() {
                if (pending == null) {
                    var server = mc.getSingleplayerServer(); require(server != null, "Integrated server absent: " + name);
                    pending = server.submit(() -> { var player = server.getPlayerList().getPlayer(playerId);
                        require(player != null, "Actual connected player absent: " + name); return condition.apply(player); });
                    return false;
                }
                if (!pending.isDone()) return false;
                boolean done = pending.join(); pending = null; return done;
            }
        }
        steps.add(new Step(name, () -> {}, new Poll()));
    }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    private record Step(String name, Runnable begin, BooleanSupplier done) {}
}

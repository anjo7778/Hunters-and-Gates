package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.ManualWaitServer;
import com.huntersandgates.evolution.time.ManualWaitState;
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
import java.util.function.Function;
import net.minecraft.client.CameraType;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.init.SololevelingModGameRules;
import org.slf4j.Logger;

/** Actual connected integrated-world command, native sprint, interruption, save/rejoin and framebuffer proof. */
final class RenderedCalendarClient {
    private static final Logger LOG = LogUtils.getLogger();
    private final Minecraft mc = Minecraft.getInstance();
    private final Path output;
    private final Queue<Step> steps = new ArrayDeque<>();
    private final List<String> passed = new ArrayList<>();
    private final Map<String, Object> receipts = new LinkedHashMap<>();
    private final Map<String, Object> screenshots = new LinkedHashMap<>();
    private final Map<String, Object> restScreenshots = new LinkedHashMap<>();
    private final NativeWaitClientProbe probe = new NativeWaitClientProbe();
    private final NativeRestClientAcceptance rest;
    private final CityFixtureWatchdog watchdog;
    private Step current;
    private long stepToken;
    private int tick, frames;
    private boolean creating, finished, inTick;
    private String folder, captureName;
    private int captureAfter;
    private UUID playerId, shutdownId;
    private ManualWaitState afterRejoin;
    private long rejoinedGameTime, observedAfterRejoin;

    RenderedCalendarClient() {
        check(Boolean.getBoolean("huntersgates.calendarClient"), "Explicit isolated calendar client required");
        output = mc.gameDirectory.toPath().resolve("calendar-client-evidence");
        rest = new NativeRestClientAcceptance(this, probe, output);
        watchdog = new CityFixtureWatchdog(CityFixtureWatchdog.Fixture.CALENDAR, output, System.nanoTime(),
                1_200_000_000_000L, 180_000_000_000L);
        NeoForge.EVENT_BUS.register(probe);
        NeoForge.EVENT_BUS.register(rest);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::frame);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) -> { if (mc.screen == null) mc.mouseHandler.releaseMouse(); });
        plan(); report("running", null);
    }

    private void plan() {
        waitFor("native title ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
        action("open native fresh world creation", () -> {
            mc.options.pauseOnLostFocus = false; mc.options.hideGui = false;
            mc.options.renderDistance().set(4); mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(30); mc.options.enableVsync().set(false); mc.options.guiScale().set(2);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            CreateWorldScreen.openFresh(mc, new TitleScreen());
        });
        waitFor("native creation ready", () -> mc.screen instanceof CreateWorldScreen);
        action("configure disposable quiet survival world through original rules", () -> {
            var state = ((CreateWorldScreen) mc.screen).getUiState();
            state.setName("hg-calendar-native-" + UUID.randomUUID()); folder = state.getTargetFolder();
            check(!Files.exists(mc.gameDirectory.toPath().resolve("saves").resolve(folder)), "World must be fresh");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL); state.setDifficulty(Difficulty.NORMAL);
            state.setAllowCommands(true); state.setSeed("4781901"); state.setGenerateStructures(false); state.setBonusChest(false);
            state.setWorldType(state.getNormalPresetList().stream().filter(type -> type.preset() != null
                    && type.preset().is(WorldPresets.FLAT)).findFirst().orElseThrow());
            GameRules rules = state.getGameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(true, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(SololevelingModGameRules.SOLO_GATE_SPAWNING).set(false, null);
            rules.getRule(SololevelingModGameRules.SOLO_DUNGEON_BREAK).set(false, null);
            rules.getRule(SololevelingModGameRules.SOLO_DAILY_QUEST).set(false, null);
            rules.getRule(SololevelingModGameRules.SOLO_PUNISHMENT).set(false, null);
        });
        action("create actual integrated world", () -> { creating = true; click(Component.translatable("selectWorld.create").getString()); });
        waitFor("actual owner connected", () -> joined());
        action("retain actual connected identity", () -> { playerId = mc.player.getUUID(); creating = false; });
        serverAwait("normal native bootstrap and safe ground complete", NativeWaitClientProbe::initializeOriginalOwners);
        serverAction("default clock and wait leave fresh files absent", probe::untouched);
        command("enable selected Living Time through connected command", "hunterclock enable");
        serverAwait("original enabled clock and all native wait safety checks", p -> {
            var clock = LivingTimeServer.status(p.server);
            return clock.enabled() && !clock.paused() && probe.safe(p);
        });
        command("display original calendar", "hunterclock calendar");
        capture("calendar_before_wait");
        action("close chat for ordinary gameplay", () -> mc.setScreen(null));
        start("completed", 1);
        serverAwait("one-minute wait reaches actual native terminal", p -> probe.ended(p, "completed"));
        serverAction("retain completed original receipt and disk", p -> receipts.put("completed", probe.collect(p, "completed", ManualWaitState.Status.COMPLETED, output)));
        command("display completed native receipt", "hunterclock waitstatus");
        capture("wait_completed");
        action("close completed receipt chat", () -> mc.setScreen(null));
        start("cancelled", 105);
        serverAwait("cancellable native request is progressing", p -> probe.running(p, "cancelled"));
        command("owner cancels through original client connection", "hunterclock cancel");
        serverAwait("owner cancellation closes original request", p -> probe.ended(p, "cancelled"));
        serverAction("retain cancelled original receipt and disk", p -> receipts.put("cancelled", probe.collect(p, "cancelled", ManualWaitState.Status.CANCELLED, output)));
        start("movement", 105);
        serverAwait("movement-sensitive native request is progressing", p -> probe.running(p, "movement"));
        action("move real owner through native movement input", () -> mc.options.keyUp.setDown(true));
        serverAwait("actual owner movement interrupts original wait", p -> probe.ended(p, "movement"));
        action("release native movement input", () -> mc.options.keyUp.setDown(false));
        serverAction("retain movement interruption and disk", p -> receipts.put("movement", probe.collect(p, "movement", ManualWaitState.Status.INTERRUPTED, output)));
        waitTicks("settle actual connected movement", 20);
        start("shutdown", 105);
        serverAwait("disconnect-sensitive request is progressing", p -> probe.running(p, "shutdown"));
        serverAction("remember running request before native disconnect", p -> shutdownId = ManualWaitServer.status(p.server).state().id());
        action("save and disconnect original integrated world", this::disconnect);
        waitFor("native world fully stopped", () -> mc.player == null && mc.level == null && mc.getSingleplayerServer() == null);
        action("reopen original saved world", () -> mc.createWorldOpenFlows().openWorld(folder,
                () -> fail(new IllegalStateException("Original integrated world could not reopen"))));
        waitFor("same owner rejoins saved world", this::joined);
        serverAction("saved request returns interrupted without replay", p -> {
            check(p.getUUID().equals(playerId), "Rejoin changed native player identity");
            afterRejoin = ManualWaitServer.status(p.server).state();
            rejoinedGameTime = p.server.overworld().getGameTime();
            check(afterRejoin.id().equals(shutdownId) && afterRejoin.status() == ManualWaitState.Status.INTERRUPTED,
                    "Saved native wait replayed or changed identity");
            receipts.put("shutdown", probe.collect(p, "shutdown", ManualWaitState.Status.INTERRUPTED, output));
        });
        waitTicks("ordinary play after rejoin does not replay interrupted request", 60);
        serverAction("interrupted receipt remains exact during ordinary native play", p -> {
            check(afterRejoin.equals(ManualWaitServer.status(p.server).state()), "Interrupted request resumed automatically");
            observedAfterRejoin = p.server.overworld().getGameTime();
            check(observedAfterRejoin > rejoinedGameTime, "The rejoin observation did not execute ordinary native world ticks");
            check(p.server.tickRateManager().tickrate() == 20 && !p.server.tickRateManager().isSprinting(), "Native control was not released");
            receipts.put("rejoined_files", NativeWaitClientProbe.saveAndCopy(p, output.resolve("rejoined")));
        });
        command("display saved native calendar and receipt", "hunterclock calendar");
        command("display persisted interruption", "hunterclock waitstatus");
        capture("calendar_rejoined");
        action("close final native chat", () -> mc.setScreen(null));
        rest.plan();
        action("normal final integrated shutdown", this::disconnect);
        waitFor("final native save completed", () -> mc.getSingleplayerServer() == null && mc.level == null);
    }

    private void start(String label, int minutes) {
        serverAwait(label + " native safety clear", probe::safe);
        serverAction(label + " observe next original request", p -> probe.arm(p, label));
        command(label + " actual connected wait command", "hunterclock wait " + minutes);
    }
    boolean joined() { return mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null; }
    void disconnect() { if (mc.level != null) mc.level.disconnect(); mc.disconnect(new TitleScreen()); }
    void reopen() { mc.createWorldOpenFlows().openWorld(folder, () -> fail(new IllegalStateException("Original integrated world could not reopen"))); }
    void command(String name, String text) { action(name, () -> { check(mc.getConnection() != null, "Original client connection absent"); mc.getConnection().sendCommand(text); }); }
    void action(String name, Runnable begin) { steps.add(new Step(name, begin, () -> true)); }
    void waitFor(String name, BooleanSupplier done) { steps.add(new Step(name, () -> {}, done)); }
    void waitTicks(String name, int count) { int[] end = new int[1]; steps.add(new Step(name, () -> end[0] = tick + count, () -> tick >= end[0])); }
    void serverAction(String name, Consumer<ServerPlayer> begin) { serverAwait(name, p -> { begin.accept(p); return true; }); }
    void serverAwait(String name, Function<ServerPlayer, Boolean> condition) {
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            public boolean getAsBoolean() {
                if (pending == null) {
                    var server = mc.getSingleplayerServer(); check(server != null, "Actual integrated server absent: " + name);
                    pending = server.submit(() -> { var p = server.getPlayerList().getPlayer(playerId); check(p != null, "Connected owner absent"); return condition.apply(p); });
                    return false;
                }
                if (!pending.isDone()) return false;
                boolean ready = pending.join(); pending = null; return ready;
            }
        }
        waitFor(name, new Poll());
    }

    void capture(String name) {
        waitTicks("deliver actual command feedback for " + name, 4);
        action("open actual chat framebuffer for " + name, () -> { mc.setScreen(new ChatScreen("")); captureName = name; captureAfter = frames + 4; });
        waitFor(name + " actual framebuffer saved", () -> shotMap(name).containsKey(name));
    }
    private Map<String, Object> shotMap(String name) { return name.startsWith("sleep_") || name.startsWith("rest_") ? restScreenshots : screenshots; }
    private void frame(RenderFrameEvent.Post event) {
        frames++;
        if (finished || captureName == null || frames < captureAfter || !(mc.screen instanceof ChatScreen) || mc.level == null) return;
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            check(image.getWidth() >= 640 && image.getHeight() >= 360, "Calendar framebuffer too small");
            var colors = new HashSet<Integer>();
            for (int y = 0; y < image.getHeight(); y += 11) for (int x = 0; x < image.getWidth(); x += 11) colors.add(image.getPixelRGBA(x, y));
            Files.createDirectories(output); String filename = captureName + ".png"; Path file = output.resolve(filename); image.writeToFile(file);
            check(colors.size() > 32, "Calendar framebuffer lacks rendered world and chat detail");
            shotMap(captureName).put(captureName, Map.of("filename", filename, "sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))),
                    "width", image.getWidth(), "height", image.getHeight(), "sampled_colors", colors.size(), "frame", frames,
                    "screen", "native_chat", "visible_chat_lines", visibleChatLines()));
            captureName = null;
        } catch (Throwable error) { fail(error); }
    }
    private void tick(ClientTickEvent.Post event) {
        if (finished || !watchdog.active() || inTick) return;
        inTick = true;
        try {
            tick++; probe.rethrow();
            if (creating && mc.screen instanceof ConfirmScreen screen &&
                    (screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))
                            || screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))) {
                click(Component.translatable("gui.yes").getString()); return;
            }
            if (dismissTutorial()) return;
            if (current == null) {
                current = steps.poll();
                if (current == null) { check(receipts.keySet().containsAll(List.of("completed", "cancelled", "movement", "shutdown", "rejoined_files")), "Missing native evidence");
                    if (!watchdog.finish()) return; finished = true; report("passed", null);
                    LOG.info("HUNTERS_GATES_CALENDAR_CLIENT_PASSED: {} native checks", passed.size()); mc.stop(); return; }
                stepToken = watchdog.beginStep(current.name(), System.nanoTime()); if (stepToken < 0) return;
                LOG.info("Calendar integrated acceptance: {}", current.name()); report("running", null); current.begin().run();
            }
            if (current.done().getAsBoolean()) { if (!watchdog.completeStep(stepToken)) return; passed.add(current.name()); current = null; }
        } catch (Throwable error) { fail(error); }
        finally { inTick = false; }
    }
    private boolean dismissTutorial() {
        String type = mc.screen == null ? "" : mc.screen.getClass().getName();
        boolean society = type.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
        if (!society && !type.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen")) return false;
        var screen = mc.screen; int width = Math.min(society ? 560 : 590, screen.width - 36), height = Math.min(society ? 300 : 318, screen.height - 36);
        int left = (screen.width - width) / 2, top = (screen.height - height) / 2, buttonWidth = (width - 60) / 3;
        check(screen.mouseClicked(left + 22 + buttonWidth * 1.5, top + height - 29, 0) && mc.screen != screen, "Native tutorial Later handler failed"); return true;
    }
    @SuppressWarnings("unchecked")
    private List<String> visibleChatLines() throws ReflectiveOperationException {
        // Observe the pinned renderer's actual line list and scroll window;
        // no source strings or server summaries stand in for received UI text.
        var chat = mc.gui.getChat();
        var linesField = ChatComponent.class.getDeclaredField("trimmedMessages"); linesField.setAccessible(true);
        var scrollField = ChatComponent.class.getDeclaredField("chatScrollbarPos"); scrollField.setAccessible(true);
        var lines = (List<GuiMessage.Line>) linesField.get(chat); int scroll = scrollField.getInt(chat);
        var result = new ArrayList<String>();
        for (int i = scroll; i < Math.min(lines.size(), scroll + chat.getLinesPerPage()); i++) {
            var text = new StringBuilder(); lines.get(i).content().accept((index, style, codePoint) -> { text.appendCodePoint(codePoint); return true; });
            result.add(text.toString());
        }
        return List.copyOf(result);
    }
    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children) {
        var result = new ArrayList<AbstractWidget>(); for (var child : children) { if (child instanceof AbstractWidget widget) result.add(widget);
            if (child instanceof ContainerEventHandler container) result.addAll(widgets(container.children())); } return result;
    }
    void click(String label) {
        var screen = mc.screen; var widget = widgets(screen.children()).stream().filter(w -> w.active && w.visible && w.getMessage().getString().equals(label)).findFirst().orElseThrow();
        double x = widget.getX() + widget.getWidth() / 2.0, y = widget.getY() + widget.getHeight() / 2.0;
        check(screen.mouseClicked(x, y, 0), "Native widget rejected input: " + label); screen.mouseReleased(x, y, 0);
    }
    private void fail(Throwable error) {
        if (finished || !watchdog.finish()) return; finished = true; mc.options.keyUp.setDown(false);
        LOG.error("HUNTERS_GATES_CALENDAR_CLIENT_FAILED at {}", current == null ? "startup" : current.name(), error);
        report("failed", error.toString()); mc.stop();
    }
    private void report(String status, String error) {
        try {
            var value = new LinkedHashMap<String, Object>(); value.put("schema", 1); value.put("status", status);
            value.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", System.getProperty("huntersgates.sourceCommit", "local")));
            value.put("recorded_at", Instant.now().toString()); value.put("world_folder", folder); value.put("player", playerId);
            value.put("fixture", "fresh actual integrated survival flat world; original quiet-world gamerules; normal native bootstrap; actual client commands and movement; original save and reopen");
            value.put("gamerules", Map.of("doMobSpawning", false, "doDaylightCycle", true, "doWeatherCycle", false,
                    "soloGateSpawning", false, "soloDungeonBreak", false, "soloDailyQuest", false, "soloPunishment", false));
            value.put("receipt_evidence", Map.copyOf(receipts)); value.put("screenshots", Map.copyOf(screenshots)); value.put("checks", List.copyOf(passed));
            value.put("rest_evidence", rest.evidence()); value.put("rest_screenshots", Map.copyOf(restScreenshots));
            value.put("rest_observation", rest.observation());
            value.put("rejoin_observation", Map.of("before_game_time", rejoinedGameTime, "after_game_time", observedAfterRejoin));
            value.put("human_visual_acceptance", "not_claimed"); value.put("current_step", current == null ? null : current.name());
            if (error != null) value.put("error", error);
            watchdog.publishReport(new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(value));
        } catch (Exception errorWriting) { LOG.error("Cannot retain calendar client evidence", errorWriting); }
    }
    private static void check(boolean value, String message) { if (!value) throw new IllegalStateException(message); }
    private record Step(String name, Runnable begin, BooleanSupplier done) {}
}

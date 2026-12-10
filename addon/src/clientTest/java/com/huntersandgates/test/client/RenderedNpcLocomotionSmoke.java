package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/** Small real rendered route fixture; deliberately separate from all-family acceptance. */
public final class RenderedNpcLocomotionSmoke {
    private static final Logger LOG = LogUtils.getLogger();
    private final Minecraft mc = Minecraft.getInstance();
    private final Queue<Step> steps = new ArrayDeque<>();
    private final List<String> checks = new ArrayList<>();
    private final Path output = mc.gameDirectory.toPath().resolve("npc-locomotion-evidence");
    private final long started = System.nanoTime();
    private Step current;
    private long stepStarted;
    private UUID playerId;
    private boolean creating, finished, ticking, captureRequested;
    private int worldFrames, renderedFrames, lastGuiFrame = -1;

    public RenderedNpcLocomotionSmoke() {
        require(Boolean.getBoolean("huntersgates.npcLocomotionSmoke"), "Explicit isolated locomotion profile is required");
        require(ModList.get().isLoaded("epicfight") && ModList.get().isLoaded("hunter_society"),
                "The focused rendered profile requires its pinned full-pack dependencies");
        NativeNpcLocomotionClientProbe.install();
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre event) -> {
            if (finished) return;
            try { NativeNpcLocomotionClientProbe.beginFrame(); NativeNpcLocomotionClientProbe.aimCamera(); }
            catch (Throwable failure) { fail(failure); }
        });
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
            if (finished) return;
            try {
                if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES && mc.level != null) worldFrames++;
                NativeNpcLocomotionClientProbe.rendered(event);
            } catch (Throwable failure) { fail(failure); }
        });
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post event) -> {
            renderedFrames++;
            if (finished || !captureRequested) return;
            try {
                if (mc.screen == null && NativeNpcLocomotionClientProbe.captureReady()) {
                    NativeNpcLocomotionClientProbe.capture(output); captureRequested = false;
                }
            } catch (Throwable failure) { fail(failure); }
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre event) -> {
            if (finished || playerId == null) return;
            var player = event.getServer().getPlayerList().getPlayer(playerId);
            if (player != null) NativeNpcLocomotionClientProbe.serverTick(player);
        });
        plan(); report("running", null);
    }

    private void plan() {
        waitFor("title screen ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
        action("open native disposable world creation", () -> {
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(4); mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(30); mc.options.enableVsync().set(false); mc.options.guiScale().set(2);
            CreateWorldScreen.openFresh(mc, new TitleScreen());
        });
        waitFor("native world creation screen ready", () -> mc.screen instanceof CreateWorldScreen);
        action("configure actual isolated flat world", () -> {
            var state = ((CreateWorldScreen) mc.screen).getUiState();
            state.setName("hunters-gates-npc-locomotion");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
            state.setDifficulty(Difficulty.NORMAL); state.setAllowCommands(true); state.setSeed("4781901");
            state.setGenerateStructures(false); state.setBonusChest(false);
            state.setWorldType(state.getNormalPresetList().stream()
                    .filter(type -> type.preset() != null && type.preset().is(WorldPresets.FLAT)).findFirst().orElseThrow());
            state.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        });
        action("create actual native world", () -> {
            creating = true; click(Component.translatable("selectWorld.create").getString());
        });
        waitFor("player joins real integrated server", () -> mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null);
        action("record connected observer identity", () -> { playerId = mc.player.getUUID(); creating = false; mc.mouseHandler.releaseMouse(); });
        serverAwait("native Society history and skin owner ready", NativeSocietyClientProbe::ready);
        serverAction("prepare native Hunter Secretary and ordinary layered Hunter", NativeNpcLocomotionClientProbe::prepare);
        serverAwait("normal native ticks settle actors with original AI", NativeNpcLocomotionClientProbe::settled);
        waitFor("actual NPC identities skins and equipment synchronize", NativeNpcLocomotionClientProbe::clientReady);
        for (var stage : NativeNpcLocomotionClientProbe.Stage.values()) {
            serverAction("request native route " + stage.name(), player -> NativeNpcLocomotionClientProbe.beginServer(player, stage));
            action("observe actual animation " + stage.name(), () -> NativeNpcLocomotionClientProbe.beginClient(stage));
            serverAwait("native physical outcome " + stage.name(), NativeNpcLocomotionClientProbe::serverReady);
            action("arm actual framebuffer " + stage.name(), () -> captureRequested = true);
            waitFor("completed native draw captured " + stage.name(), () -> NativeNpcLocomotionClientProbe.captured(stage));
            serverAction("record unchanged owners and stop route " + stage.name(), NativeNpcLocomotionClientProbe::finishServer);
            action("finish actual stage " + stage.name(), NativeNpcLocomotionClientProbe::stopClientStage);
        }
        serverAction("remove disposable NPC bodies and profile", NativeNpcLocomotionClientProbe::cleanup);
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished || ticking) return;
        ticking = true;
        try {
            require(System.nanoTime() - started < 600_000_000_000L, "Focused NPC locomotion verification exceeded ten minutes");
            if (creating && mc.screen instanceof ConfirmScreen screen &&
                    (screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))
                            || screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))) {
                click(Component.translatable("gui.yes").getString()); return;
            }
            if (dismissNativeWelcome()) return;
            if (current == null) {
                if (mc.screen != null && renderedFrames == lastGuiFrame) return;
                current = steps.poll();
                if (current == null) { finish(0, null); return; }
                stepStarted = System.nanoTime();
                LOG.info("Native NPC locomotion verification: {}", current.name());
                report("running", null); current.begin().run();
            }
            if (current.done().getAsBoolean()) {
                checks.add(current.name()); current = null;
                if (mc.screen != null) lastGuiFrame = renderedFrames;
            } else require(System.nanoTime() - stepStarted < 120_000_000_000L,
                    "Timed out: " + current.name() + "; screen=" + (mc.screen == null ? "none" : mc.screen.getClass().getName()));
        } catch (Throwable failure) { fail(failure); }
        finally { ticking = false; }
    }

    private boolean dismissNativeWelcome() {
        String type = mc.screen == null ? "" : mc.screen.getClass().getName();
        boolean society = type.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
        if (!society && !type.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen")) return false;
        var screen = mc.screen;
        int width = Math.min(society ? 560 : 590, screen.width - 36);
        int height = Math.min(society ? 300 : 318, screen.height - 36);
        int left = (screen.width - width) / 2, top = (screen.height - height) / 2;
        int buttonWidth = (width - 44 - 16) / 3;
        double x = left + 14 + buttonWidth + 8 + buttonWidth / 2.0, y = top + height - 42 + 13;
        require(screen.mouseClicked(x, y, 0) && mc.screen != screen, "Native welcome LATER handler did not close its known screen");
        checks.add("postponed native welcome in disposable session"); return true;
    }

    private void action(String name, Runnable action) { steps.add(new Step(name, action, () -> true)); }
    private void waitFor(String name, BooleanSupplier predicate) { steps.add(new Step(name, () -> {}, predicate)); }
    private void serverAction(String name, Consumer<ServerPlayer> action) { serverAwait(name, player -> { action.accept(player); return true; }); }
    private void serverAwait(String name, Function<ServerPlayer, Boolean> predicate) {
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            public boolean getAsBoolean() {
                if (pending == null) {
                    var server = mc.getSingleplayerServer(); require(server != null, "Integrated server missing: " + name);
                    pending = server.submit(() -> {
                        var player = server.getPlayerList().getPlayer(playerId);
                        require(player != null, "Connected observer missing: " + name);
                        return predicate.apply(player);
                    });
                    return false;
                }
                if (!pending.isDone()) return false;
                boolean result = pending.join(); pending = null; return result;
            }
        }
        steps.add(new Step(name, () -> {}, new Poll()));
    }

    private void click(String label) {
        require(mc.screen != null, "No actual screen for " + label);
        var widget = widgets(mc.screen.children()).stream()
                .filter(candidate -> candidate.active && candidate.visible && candidate.getMessage().getString().equals(label))
                .findFirst().orElseThrow(() -> new IllegalStateException("Missing actual native button: " + label));
        var screen = mc.screen;
        double x = widget.getX() + widget.getWidth() / 2.0, y = widget.getY() + widget.getHeight() / 2.0;
        require(screen.mouseClicked(x, y, 0), "Actual native screen rejected " + label); screen.mouseReleased(x, y, 0);
    }
    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children) {
        var result = new ArrayList<AbstractWidget>();
        for (var child : children) {
            if (child instanceof AbstractWidget widget) result.add(widget);
            if (child instanceof ContainerEventHandler parent) result.addAll(widgets(parent.children()));
        }
        return result;
    }

    private void fail(Throwable failure) {
        if (finished) return;
        LOG.error("HUNTERS_GATES_NPC_LOCOMOTION_FAILED", failure);
        finish(1, failure);
    }

    private void finish(int exit, Throwable failure) {
        if (finished) return;
        finished = true;
        report(exit == 0 ? "passed" : "failed", failure);
        LOG.info("HUNTERS_GATES_NPC_LOCOMOTION_{}: {} checks, {} real world frames", exit == 0 ? "PASSED" : "FAILED", checks.size(), worldFrames);
        mc.stop();
        // This isolated test JVM must report failures to CI even when the game
        // normally treats an orderly client close as process success.
        System.exit(exit);
    }

    private void report(String status, Throwable failure) {
        try {
            Files.createDirectories(output);
            var result = new LinkedHashMap<String, Object>();
            result.put("schema", 1); result.put("status", status);
            result.put("source_commit", System.getProperty("huntersgates.npcLocomotionSource", System.getenv().getOrDefault("GITHUB_SHA", "local")));
            result.put("profile", "native-npc-locomotion"); result.put("recorded_at", Instant.now().toString());
            result.put("current_step", current == null ? "" : current.name()); result.put("checks", List.copyOf(checks));
            result.put("world_frames", worldFrames); result.put("rendered_frames", renderedFrames);
            result.put("elapsed_ms", (System.nanoTime() - started) / 1_000_000);
            var proof = NativeNpcLocomotionClientProbe.evidence(); result.put("npc_locomotion", proof);
            result.put("screenshots", proof.getOrDefault("screenshots", Map.of()));
            result.put("mods", Map.of("epicfight", ModList.get().isLoaded("epicfight"), "hunter_society", ModList.get().isLoaded("hunter_society")));
            result.put("scope", "Actual native NPC paths, animation poses and framebuffers in a scripted disposable route; not a human keyboard test or a full combat-moveset conversion");
            if (failure != null) {
                result.put("error", failure.toString());
                var stack = new StringWriter(); failure.printStackTrace(new PrintWriter(stack));
                result.put("stacktrace", stack.toString().substring(0, Math.min(16_384, stack.toString().length())));
            }
            Path temporary = output.resolve("result.json.tmp");
            Files.writeString(temporary, new GsonBuilder().setPrettyPrinting().create().toJson(result));
            Files.move(temporary, output.resolve("result.json"), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception error) {
            LOG.error("Unable to write native NPC locomotion evidence", error);
            if (finished) System.exit(1);
            throw new IllegalStateException("Unable to write native NPC locomotion evidence", error);
        }
    }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    private record Step(String name, Runnable begin, BooleanSupplier done) {}
}

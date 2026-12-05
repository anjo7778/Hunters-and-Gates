package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.appearance.CombatFeedbackSettings;
import com.huntersandgates.appearance.CombatFeedbackStore;
import com.huntersandgates.client.appearance.ClientCombatFeedback;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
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
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.ClientCommandHandler;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.init.SololevelingModGameRules;
import org.slf4j.Logger;

/** Actual paid casts, negotiated transport, render callbacks, framebuffer, interruption and native rejoin. */
final class RenderedClashFeedbackClient {
    private static final Logger LOG = LogUtils.getLogger();
    private final Minecraft mc = Minecraft.getInstance();
    private final Path output = mc.gameDirectory.toPath().resolve("clash-feedback-client-evidence");
    private final Queue<Step> steps = new ArrayDeque<>();
    private final List<String> passed = new ArrayList<>();
    private final Map<String, List<Map<String, Object>>> attackInputs = new LinkedHashMap<>();
    private final NativeClashFeedbackProbe probe = new NativeClashFeedbackProbe();
    private final CityFixtureWatchdog watchdog;
    private Step current;
    private long token;
    private int tick;
    private boolean creating, finished, inTick;
    private String folder;
    private UUID playerId;
    private long beforeRejoin, afterRejoin;
    private boolean defaultAbsent, rejoinedPreferences;

    RenderedClashFeedbackClient() {
        check(Boolean.getBoolean("huntersgates.clashFeedbackClient"), "Explicit isolated rendered clash profile required");
        watchdog = new CityFixtureWatchdog(CityFixtureWatchdog.Fixture.CLASH, output, System.nanoTime(),
                1_200_000_000_000L, 180_000_000_000L);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) -> { if (mc.screen == null) mc.mouseHandler.releaseMouse(); });
        plan(); report("running", null);
    }
    private void plan() {
        waitFor("native title ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
        action("unconfigured local preferences remain absent and disabled", () -> {
            check(!Files.exists(NativeClashFeedbackProbe.preferenceFile()), "Fresh isolated client profile requires an absent feedback preference file");
            check(ClientCombatFeedback.settings().equals(CombatFeedbackSettings.OFF)
                    && !Files.exists(NativeClashFeedbackProbe.preferenceFile()), "Reading fresh preferences enabled feedback or created a file");
            defaultAbsent = true;
        });
        action("open original fresh-world creation", () -> {
            mc.options.pauseOnLostFocus = false; mc.options.hideGui = false;
            mc.options.renderDistance().set(4); mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(30); mc.options.enableVsync().set(false); mc.options.guiScale().set(2);
            mc.options.setCameraType(CameraType.FIRST_PERSON); CreateWorldScreen.openFresh(mc, new TitleScreen());
        });
        waitFor("native creation ready", () -> mc.screen instanceof CreateWorldScreen);
        action("configure disclosed quiet survival fixture", () -> {
            var state = ((CreateWorldScreen) mc.screen).getUiState();
            state.setName("hg-clash-feedback-" + UUID.randomUUID()); folder = state.getTargetFolder();
            check(!Files.exists(mc.gameDirectory.toPath().resolve("saves").resolve(folder)), "The controlled rendered fixture must be fresh");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL); state.setDifficulty(Difficulty.NORMAL);
            state.setAllowCommands(true); state.setSeed("4781901"); state.setGenerateStructures(false); state.setBonusChest(false);
            state.setWorldType(state.getNormalPresetList().stream().filter(type -> type.preset() != null && type.preset().is(WorldPresets.FLAT)).findFirst().orElseThrow());
            var rules = state.getGameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null); rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(SololevelingModGameRules.SOLO_GATE_SPAWNING).set(false, null);
            rules.getRule(SololevelingModGameRules.SOLO_DUNGEON_BREAK).set(false, null);
            rules.getRule(SololevelingModGameRules.SOLO_DAILY_QUEST).set(false, null);
            rules.getRule(SololevelingModGameRules.SOLO_PUNISHMENT).set(false, null);
            var emergency = new ArrayList<GameRules.Key<GameRules.BooleanValue>>();
            GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
                @Override public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) {
                    if (key.getId().equals("slrEmergencyQuests")) emergency.add(key);
                }
            });
            check(emergency.size() == 1, "Pinned native emergency-quest control absent"); rules.getRule(emergency.getFirst()).set(false, null);
        });
        action("create actual integrated world", () -> { creating = true; click(Component.translatable("selectWorld.create").getString()); });
        waitFor("actual player connection ready", this::joined);
        action("retain actual connected identity", () -> { playerId = mc.player.getUUID(); creating = false; });
        serverAwait("normal native Society bootstrap completes", NativeSocietyClientProbe::ready);
        serverAction("prepare explicit original player and paid-clash owners", p -> { p.serverLevel().setDayTime(6000); probe.prepareWorld(p); });
        waitFor("actual connection acknowledges grounded arena teleport", () -> at(.5, .5));
        round("default_off", 0, 0, "none");
        round("shake_only", 100, 0, "none");
        round("impact_only", 0, 100, "none");
        round("combined", 100, 100, "none");
        round("menu_cancel", 100, 100, "menu");
        round("pause_cancel", 100, 100, "pause");
        round("native_death", 100, 100, "death");
        clientCommand("persist independent local preference before native rejoin", "huntervisuals shake 25");
        clientCommand("persist independent impact preference before native rejoin", "huntervisuals impact 40");
        action("inspect exact original local preference file", () -> check(CombatFeedbackStore.load(NativeClashFeedbackProbe.preferenceFile())
                .equals(new CombatFeedbackSettings(25, 40)), "Explicit registered commands did not persist their exact independent values"));
        serverAction("record original native clock before save", p -> beforeRejoin = p.serverLevel().getGameTime());
        action("save and disconnect the actual integrated world", this::disconnect);
        waitFor("original integrated save and stop finish", () -> mc.level == null && mc.player == null && mc.getSingleplayerServer() == null);
        action("reopen the original saved world", () -> mc.createWorldOpenFlows().openWorld(folder,
                () -> fail(new IllegalStateException("Original world could not reopen"))));
        waitFor("same real owner rejoins", this::joined);
        action("rejoin retains exact local choices and original player", () -> {
            check(mc.player.getUUID().equals(playerId), "Rejoin changed the original player identity");
            check(ClientCombatFeedback.settings().equals(new CombatFeedbackSettings(25, 40))
                    && CombatFeedbackStore.load(NativeClashFeedbackProbe.preferenceFile()).equals(new CombatFeedbackSettings(25, 40)),
                    "Native reconnect lost independent local preferences"); rejoinedPreferences = true;
        });
        waitTicks("normal native play after rejoin", 30);
        serverAction("rejoined original clock genuinely advances", p -> {
            afterRejoin = p.serverLevel().getGameTime(); check(afterRejoin > beforeRejoin, "Rejoin proof did not run normal native ticks");
        });
        clientCommand("original local off command is immediately effective", "huntervisuals feedback off");
        action("off command persists both independent zeroes", () -> check(ClientCombatFeedback.settings().equals(CombatFeedbackSettings.OFF)
                && CombatFeedbackStore.load(NativeClashFeedbackProbe.preferenceFile()).equals(CombatFeedbackSettings.OFF), "Original off command failed"));
        action("normal final native shutdown", this::disconnect);
        waitFor("final original save completes", () -> mc.level == null && mc.getSingleplayerServer() == null);
    }
    private void round(String label, int shake, int impact, String interruption) {
        var expected = new CombatFeedbackSettings(shake, impact); boolean lethal = interruption.equals("death");
        if (!label.equals("default_off")) {
            clientCommand(label + " actual local camera command", "huntervisuals shake " + shake);
            clientCommand(label + " actual local perimeter command", "huntervisuals impact " + impact);
        }
        serverAction(label + " prepare original native opponent", p -> probe.prepareRound(p, label, lethal));
        waitFor(label + " actual opponent and attack position synchronize", () -> clientHunter() != null && at(.5, 6.5));
        serverAwait(label + " original server acknowledges attack position and readiness", probe::readyForAggression);
        connectedAggression(label);
        serverAwait(label + " native uncancelled aggression observed", probe::aggression);
        serverAction(label + " prepare original opposing launch positions", probe::lineup);
        waitFor(label + " actual native teleport acknowledgement", () -> at(.5, lethal ? 3.5 : .5));
        waitTicks(label + " settle ordinary hurt animation and camera", 20);
        action(label + " arm observation without a packet or Timeline call", () -> probe.arm(label, expected, interruption));
        if (lethal) serverAwait(label + " actual native retreat then both original paid cast admissions", probe::castDuringNativeRetreat);
        else serverAction(label + " execute both original paid cast admissions", probe::cast);
        if (interruption.equals("menu") || interruption.equals("pause")) {
            waitFor(label + " actual native effect reaches the rendered camera", probe::firstEffect);
            action(label + " open actual native screen during pending effect", () -> {
                probe.cancelNow(); mc.setScreen(interruption.equals("pause") ? new PauseScreen(true) : new ChatScreen(""));
            });
        } else if (lethal) {
            waitFor(label + " actual hostile residue completes native player death", () -> probe.nativeDeath() && mc.screen instanceof DeathScreen);
            action(label + " observe original death lifecycle cancellation", probe::cancelNow);
        }
        waitFor(label + " real source packet camera and bounded framebuffer proof complete", probe::observed);
        action(label + " retain source-bound native framebuffer evidence", () -> probe.collect(output));
        if (interruption.equals("menu") || interruption.equals("pause")) action(label + " close native screen", () -> mc.setScreen(null));
        serverAction(label + " retire only controlled original sources", probe::cleanRound);
        if (lethal) {
            waitFor(label + " original respawn button becomes available", () -> mc.screen instanceof DeathScreen
                    && widgets(mc.screen.children()).stream().anyMatch(w -> w.active && w.visible
                            && w.getMessage().equals(Component.translatable("deathScreen.respawn"))));
            action(label + " original native respawn action", () -> click(Component.translatable("deathScreen.respawn").getString()));
            waitFor(label + " actual owner respawns", () -> joined() && mc.player.isAlive());
        }
    }
    private Entity clientHunter() {
        UUID id = probe.hunterId(); if (id == null || mc.level == null) return null;
        for (Entity entity : mc.level.entitiesForRendering()) if (entity.getUUID().equals(id)) return entity;
        return null;
    }
    /** Bounded ordinary client input; neither a damage producer nor a substitute for the native aggression proof. */
    private void connectedAggression(String label) {
        class Input implements BooleanSupplier {
            private static final int MAX_INPUTS = 12;
            private static final long NATIVE_SPACING = 20;
            final List<Map<String, Object>> history = new ArrayList<>();
            CompletableFuture<AggressionReadiness> pending;
            UUID original;
            long earliest = -1;
            boolean sent;

            @Override public boolean getAsBoolean() {
                if (pending == null) {
                    var server = mc.getSingleplayerServer(); check(server != null, "Original integrated server is required for bounded attack input");
                    pending = server.submit(() -> {
                        var player = server.getPlayerList().getPlayer(playerId);
                        check(player != null, "Original connected attack owner is absent");
                        boolean complete = probe.aggression(player);
                        boolean ready = !complete && probe.readyForAggression(player);
                        return new AggressionReadiness(probe.hunterId(), player.serverLevel().getGameTime(),
                                probe.lastNativeAttackTick(player), complete, ready);
                    });
                    return false;
                }
                if (!pending.isDone()) return false;
                var observed = pending.join(); pending = null;
                if (original == null) original = observed.hunter();
                check(original != null && original.equals(observed.hunter()), "A bounded input sequence cannot replace the original native opponent");
                if (sent) {
                    var prior = new LinkedHashMap<>(history.getLast());
                    prior.put("observed_after_input_native_tick", observed.tick());
                    prior.put("last_native_attack_tick", observed.lastAttackTick());
                    prior.put("aggression_complete", observed.complete());
                    history.set(history.size() - 1, Map.copyOf(prior));
                    attackInputs.put(label, List.copyOf(history));
                    // Begin the minimum interval after a fresh server observation of the sent input.
                    earliest = Math.addExact(observed.tick(), NATIVE_SPACING); sent = false;
                    report("running", null);
                }
                if (observed.complete()) return true;
                if (observed.lastAttackTick() >= 0)
                    earliest = Math.max(earliest, Math.addExact(observed.lastAttackTick(), NATIVE_SPACING));
                if (observed.tick() < earliest) return false;
                check(history.size() < MAX_INPUTS, "No original uncancelled aggression after twelve bounded connected attacks: " + label);
                if (!observed.ready()) return false;
                var target = clientHunter();
                check(joined() && mc.gameMode != null && mc.player.getUUID().equals(playerId)
                                && target != null && target.getUUID().equals(original),
                        "Actual attack input requires the same synchronized original player and opponent");
                var entry = new LinkedHashMap<String, Object>();
                entry.put("attempt", history.size() + 1); entry.put("ready_native_tick", observed.tick());
                entry.put("previous_native_attack_tick", observed.lastAttackTick()); entry.put("hunter", original.toString());
                entry.put("minimum_native_spacing", NATIVE_SPACING); entry.put("server_readiness", true);
                history.add(Map.copyOf(entry)); attackInputs.put(label, List.copyOf(history));
                mc.gameMode.attack(mc.player, target); mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                sent = true;
                LOG.info("HG_CLASH_CONNECTED_ATTACK round={} attempt={} nativeReadyTick={} priorNativeAttackTick={}",
                        label, history.size(), observed.tick(), observed.lastAttackTick());
                report("running", null);
                return false;
            }
        }
        waitFor(label + " bounded ordinary connected player attacks establish native hostility", new Input());
    }
    private boolean at(double x, double z) {
        return joined() && mc.player.onGround() && mc.player.position().distanceToSqr(new net.minecraft.world.phys.Vec3(x, 81, z)) < .04
                && mc.gameRenderer.getMainCamera().getEntity() == mc.player;
    }
    private boolean joined() { return mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null; }
    private void disconnect() { if (mc.level != null) mc.level.disconnect(); mc.disconnect(new TitleScreen()); }
    private void clientCommand(String name, String command) {
        action(name, () -> check(ClientCommandHandler.runCommand(command), "Original registered client dispatcher rejected " + command));
    }
    private void action(String name, Runnable begin) { steps.add(new Step(name, begin, () -> true)); }
    private void waitFor(String name, BooleanSupplier done) { steps.add(new Step(name, () -> {}, done)); }
    private void waitTicks(String name, int count) { int[] until = new int[1]; steps.add(new Step(name, () -> until[0] = tick + count, () -> tick >= until[0])); }
    private void serverAction(String name, Consumer<ServerPlayer> action) {
        serverAwait(name, p -> { action.accept(p); return true; });
    }
    private void serverAwait(String name, Function<ServerPlayer, Boolean> condition) {
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            public boolean getAsBoolean() {
                if (pending == null) {
                    var server = mc.getSingleplayerServer(); check(server != null, "Actual integrated server absent: " + name);
                    pending = server.submit(() -> { var player = server.getPlayerList().getPlayer(playerId); check(player != null, "Original native player absent"); return condition.apply(player); });
                    return false;
                }
                if (!pending.isDone()) return false;
                boolean done = pending.join(); pending = null; return done;
            }
        }
        waitFor(name, new Poll());
    }
    private void tick(ClientTickEvent.Post event) {
        if (finished || !watchdog.active() || inTick) return; inTick = true;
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
                if (current == null) {
                    check(probe.evidence().size() == 7 && defaultAbsent && rejoinedPreferences, "Native rendered proof incomplete");
                    if (!watchdog.finish()) return; finished = true; report("passed", null); probe.close();
                    LOG.info("HUNTERS_GATES_CLASH_FEEDBACK_CLIENT_PASSED: {} checks", passed.size()); mc.stop(); return;
                }
                token = watchdog.beginStep(current.name(), System.nanoTime()); if (token < 0) return;
                LOG.info("Clash rendered acceptance: {}", current.name()); report("running", null); current.begin().run();
            }
            if (current.done().getAsBoolean()) { if (!watchdog.completeStep(token)) return; passed.add(current.name()); current = null; }
        } catch (Throwable error) { fail(error); }
        finally { inTick = false; }
    }
    private boolean dismissTutorial() {
        String type = mc.screen == null ? "" : mc.screen.getClass().getName();
        boolean society = type.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
        if (!society && !type.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen")) return false;
        var screen = mc.screen; int width = Math.min(society ? 560 : 590, screen.width - 36), height = Math.min(society ? 300 : 318, screen.height - 36);
        int left = (screen.width - width) / 2, top = (screen.height - height) / 2, buttonWidth = (width - 60) / 3;
        check(screen.mouseClicked(left + 22 + buttonWidth * 1.5, top + height - 29, 0) && mc.screen != screen, "Original tutorial Later action failed"); return true;
    }
    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children) {
        var result = new ArrayList<AbstractWidget>();
        for (var child : children) { if (child instanceof AbstractWidget widget) result.add(widget);
            if (child instanceof ContainerEventHandler container) result.addAll(widgets(container.children())); }
        return result;
    }
    private void click(String label) {
        var screen = mc.screen; var widget = widgets(screen.children()).stream()
                .filter(w -> w.active && w.visible && w.getMessage().getString().equals(label)).findFirst().orElseThrow();
        double x = widget.getX() + widget.getWidth() / 2.0, y = widget.getY() + widget.getHeight() / 2.0;
        check(screen.mouseClicked(x, y, 0), "Native widget rejected " + label); screen.mouseReleased(x, y, 0);
    }
    private void fail(Throwable error) {
        if (finished || !watchdog.finish()) return; finished = true;
        LOG.error("HUNTERS_GATES_CLASH_FEEDBACK_CLIENT_FAILED at {}", current == null ? "startup" : current.name(), error);
        report("failed", error.toString()); probe.close(); mc.stop();
    }
    private void report(String status, String error) {
        try {
            var result = new LinkedHashMap<String, Object>(); result.put("schema", 1); result.put("status", status);
            result.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", System.getProperty("huntersgates.sourceCommit", "local")));
            result.put("screen_class", mc.screen == null ? "none" : mc.screen.getClass().getName());
            result.put("overlay_class", mc.getOverlay() == null ? "none" : mc.getOverlay().getClass().getName());
            result.put("recorded_at", Instant.now().toString()); result.put("world_folder", folder); result.put("player", playerId);
            result.put("fixture", "fresh actual integrated survival world; controlled native awakening/E rank/Fire family/mana, native level-one Ice Mage profile/fatigue, original player attack creates hostility; actual registered paid cast admissions; ordinary native ticks and transport; no fabricated feedback packets or Timeline calls");
            result.put("controlled_prerequisites", "quiet native gamerules; original emergency quests disabled only in this disposable fixture; supported platform; one explicit source pair per round; natural hit/cooldown outcomes retained; final death case has vulnerable player health and stronger original Ice profile before either cast");
            result.put("default_file_absent", defaultAbsent); result.put("preferences_survive_native_rejoin", rejoinedPreferences);
            result.put("before_rejoin_game_time", beforeRejoin); result.put("after_rejoin_game_time", afterRejoin);
            result.put("rounds", probe.evidence()); result.put("current_observation", probe.observation()); result.put("checks", List.copyOf(passed));
            result.put("ordinary_attack_inputs", Map.copyOf(attackInputs));
            result.put("current_step", current == null ? null : current.name()); result.put("human_visual_acceptance", "not_claimed");
            if (error != null) result.put("error", error);
            watchdog.publishReport(new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(result));
        } catch (Exception errorWriting) { LOG.error("Cannot retain native clash feedback evidence", errorWriting); }
    }
    private static void check(boolean valid, String message) { if (!valid) throw new IllegalStateException(message); }
    private record Step(String name, Runnable begin, BooleanSupplier done) {}
    private record AggressionReadiness(UUID hunter, long tick, long lastAttackTick, boolean complete, boolean ready) {}
}

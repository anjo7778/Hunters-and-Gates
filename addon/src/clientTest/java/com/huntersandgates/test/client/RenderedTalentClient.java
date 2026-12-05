package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.client.settings.SocietyClient;
import com.huntersandgates.client.settings.SocietyDetailScreen;
import com.huntersandgates.client.settings.SocietyScreen;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.network.SocietyView;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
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
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.init.SololevelingModGameRules;
import org.slf4j.Logger;

/** Real connected owner, funded native lesson, ordinary directory packets and actual paginated framebuffers. */
final class RenderedTalentClient {
    private static final Logger LOG = LogUtils.getLogger();
    private final Minecraft mc = Minecraft.getInstance();
    private final Path output;
    private final NativeTalentClientProbe probe;
    private final CityFixtureWatchdog watchdog;
    private final Queue<Step> steps = new ArrayDeque<>();
    private final List<String> passed = new ArrayList<>();
    private final Map<String, Object> cards = new LinkedHashMap<>();
    private final Map<String, Object> screenshots = new LinkedHashMap<>();
    private Step current;
    private long stepToken;
    private int frames, captureAfter;
    private String folder, captureName, captureState;
    private UUID playerId;
    private boolean creating, inTick, finished;

    RenderedTalentClient() {
        check(Boolean.getBoolean("huntersgates.talentClient"), "Explicit isolated talent client required");
        output = mc.gameDirectory.toPath().resolve("talent-client-evidence");
        probe = new NativeTalentClientProbe(output);
        watchdog = new CityFixtureWatchdog(CityFixtureWatchdog.Fixture.TALENT, output, System.nanoTime(),
                1_200_000_000_000L, 180_000_000_000L);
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
        action("configure disclosed quiet survival prerequisite", () -> {
            var state = ((CreateWorldScreen) mc.screen).getUiState();
            state.setName("hg-talent-native-" + UUID.randomUUID()); folder = state.getTargetFolder();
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
        waitFor("actual survival owner connected", () -> mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null);
        action("retain original connected owner", () -> { playerId = mc.player.getUUID(); creating = false; });
        serverAwait("normal original bootstrap completes", NativeWaitClientProbe::initializeOriginalOwners);
        command("owner enables ordinary NPC growth", "hunterevolution npcs enable");
        command("owner enables prospective discipline talents", "hunterevolution npc_talents enable");
        serverAwait("original owner options acknowledged", p -> EvolutionPolicyServer.npcGrowthEnabled(p.server)
                && EvolutionPolicyServer.npcTalentsEnabled(p.server));
        serverAction("register disclosed native pupil and instructor prerequisites", probe::prepare);
        serverAwait("original bounded growth pass adopts actual records", probe::adopted);
        serverAction("one original paid lesson and native save reopen", probe::paidLesson);
        openCard("active");
        capturePages("active");
        action("close owner dossier for ordinary connected gameplay", () -> mc.setScreen(null));
        command("owner pauses discipline learning through original command", "hunterevolution npc_talents disable");
        serverAwait("original independent talent pause and stored native save", probe::paused);
        openCard("paused");
        capturePages("paused");
        action("close final original owner dossier", () -> mc.setScreen(null));
        serverAction("final read-only stored rates remain the same", p -> probe.expectedView(p, false));
        action("normal final integrated shutdown", () -> { if (mc.level != null) mc.level.disconnect(); mc.disconnect(new TitleScreen()); });
        waitFor("final native save and shutdown complete", () -> mc.getSingleplayerServer() == null && mc.level == null);
    }

    private void openCard(String state) {
        action(state + " open ordinary Hunter directory", () -> SocietyClient.open(null, SocietyView.Page.HUNTERS));
        waitFor(state + " ordinary directory reply received", () -> directoryReady(false));
        action(state + " search using original edit box and Filter", () -> {
            var search = widgets(mc.screen.children()).stream().filter(w -> w instanceof EditBox
                    && w.getMessage().getString().equals("Search society records")).map(w -> (EditBox) w).findFirst().orElseThrow();
            search.setValue(NativeTalentClientProbe.PUPIL_NAME); click("Filter");
        });
        waitFor(state + " original filtered identity received", () -> directoryReady(true));
        waitFrames(state + " filtered row actually rendered", 4);
        action(state + " open received dossier through native row widget", () -> {
            var screen = mc.screen;
            var snapshot = (SocietyView.Snapshot) field(screen, "snapshot");
            cards.put(state, new LinkedHashMap<>(Map.of("request_id", ((Number) field(screen, "requestId")).longValue(),
                    "revision", snapshot.revision(), "query", NativeTalentClientProbe.PUPIL_NAME,
                    "source", "ordinary_authenticated_directory_reply")));
            click("Open dossier");
        });
        waitFor(state + " actual owner dossier visible", () -> mc.screen instanceof SocietyDetailScreen screen
                && screen.displays(probe.pupil().toString()));
        action(state + " inspect received typed card without writing", () -> recordCard(state));
    }

    private boolean directoryReady(boolean filtered) {
        if (!(mc.screen instanceof SocietyScreen)) return false;
        if ((boolean) field(mc.screen, "pending")) return false;
        var snapshot = (SocietyView.Snapshot) field(mc.screen, "snapshot");
        if (snapshot == null) return false;
        check(snapshot.healthy() && snapshot.page() == SocietyView.Page.HUNTERS, "Original Hunter directory is unavailable");
        if (!filtered) return true;
        check(snapshot.rows().size() == 1 && snapshot.rows().getFirst().id().equals(probe.pupil().toString()),
                "Actual filtered directory must contain only the original pupil");
        return true;
    }

    @SuppressWarnings("unchecked")
    private void recordCard(String state) {
        var row = (SocietyView.Row) field(mc.screen, "record");
        check(row.id().equals(probe.pupil().toString()) && row.card() instanceof SocietyView.Dossier,
                "Normal detail navigation must retain the exact received native row");
        var dossier = (SocietyView.Dossier) row.card(); var evolution = dossier.evolution();
        check(evolution != null && evolution.disciplines() != null && row.lines().size() <= 5,
                "Owner rates must use the bounded typed card, not extra arbitrary row lines");
        var expected = (Map<String, Object>) probe.evidence().get(state); var rates = evolution.disciplines();
        check(rates.active() == state.equals("active") && evolution.growthActive()
                        && evolution.efficiency().equals(rate((int) expected.get("base_permille")))
                        && rates.physicalPermille() == (int) expected.get("physical_permille")
                        && rates.weaponTechniquePermille() == (int) expected.get("weapon_technique_permille")
                        && rates.arcanePermille() == (int) expected.get("arcane_permille")
                        && rates.healingPermille() == (int) expected.get("healing_permille")
                        && dossier.rank().equals(expected.get("native_rank")),
                "Actual received owner payload must match the original paid rates and independent policy");
        var card = (Map<String, Object>) cards.get(state);
        card.put("native_id", row.id()); card.put("title", row.title()); card.put("row_line_count", row.lines().size());
        card.put("registered_rank", dossier.rank()); card.put("registered", dossier.registered());
        card.put("base_rate", evolution.efficiency()); card.put("growth_active", evolution.growthActive());
        card.put("physical_permille", rates.physicalPermille()); card.put("weapon_technique_permille", rates.weaponTechniquePermille());
        card.put("arcane_permille", rates.arcanePermille()); card.put("healing_permille", rates.healingPermille());
        card.put("active", rates.active());
    }

    private void capturePages(String state) {
        class Pages implements BooleanSupplier {
            int page;
            void begin() { page = 0; arm(); }
            void arm() {
                check(mc.screen instanceof SocietyDetailScreen && (int) field(mc.screen, "detailPage") == page && page < 8,
                        "Bounded capture must follow each actual detail page in order");
                captureState = state; captureName = state + "_page_" + page; captureAfter = frames + 4;
            }
            public boolean getAsBoolean() {
                if (captureName != null) return false;
                var next = widgets(mc.screen.children()).stream().filter(w -> w.getMessage().getString().equals("More details"))
                        .findFirst().orElseThrow();
                if (next.visible && next.active) { click("More details"); page++; arm(); return false; }
                check((int) field(mc.screen, "detailPage") == page, "Last captured page changed unexpectedly");
                return true;
            }
        }
        var pages = new Pages(); steps.add(new Step(state + " all visible original detail pages captured", pages::begin, pages));
    }

    @SuppressWarnings("unchecked")
    private void frame(RenderFrameEvent.Post event) {
        frames++;
        if (finished || captureName == null || frames < captureAfter || !(mc.screen instanceof SocietyDetailScreen screen)) return;
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            check(screen.displays(probe.pupil().toString()) && !screen.showingMap() && mc.level != null,
                    "The actual owner dossier must remain on screen during capture");
            check(image.getWidth() >= 640 && image.getHeight() >= 360, "Talent framebuffer too small");
            var lines = (List<FormattedCharSequence>) field(screen, "lines");
            int page = (int) field(screen, "detailPage"), count = (int) field(screen, "visibleLines");
            int pitch = (int) field(screen, "pitch"), x = (int) field(screen, "x"), y = (int) field(screen, "y"), width = (int) field(screen, "w");
            int textTop = staticInt("com.huntersandgates.client.settings.DossierLayout", "TEXT_TOP");
            int textColor = staticInt("com.huntersandgates.client.settings.CivicTheme", "TEXT") & 0xffffff;
            check(count > 0 && lines.size() <= 64 && (boolean) field(field(screen, "dossierLayout"), "ready"),
                    "Only the ready original paginated renderer supplies visible text");
            int start = page * count; var visible = new ArrayList<String>(); var rows = new ArrayList<Map<String, Object>>();
            for (int i = start; i < Math.min(lines.size(), start + count); i++) {
                var text = new StringBuilder();
                lines.get(i).accept((index, style, point) -> { text.appendCodePoint(point); return true; });
                visible.add(text.toString());
                rows.add(Map.of("text", text.toString(), "x", x + 10, "y", y + textTop + (i - start) * pitch,
                        "width", width - 20, "height", pitch));
            }
            check(!visible.isEmpty(), "The native detail page must actually draw text");
            var colors = new HashSet<Integer>();
            for (int yy = 0; yy < image.getHeight(); yy += 11)
                for (int xx = 0; xx < image.getWidth(); xx += 11) colors.add(image.getPixelRGBA(xx, yy));
            check(colors.size() > 32, "Talent framebuffer lacks rendered detail");
            Files.createDirectories(output); String filename = captureName + ".png"; Path file = output.resolve(filename); image.writeToFile(file);
            var shot = new LinkedHashMap<String, Object>(); shot.put("filename", filename);
            shot.put("sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            shot.put("width", image.getWidth()); shot.put("height", image.getHeight()); shot.put("sampled_colors", colors.size());
            shot.put("frame", frames); shot.put("screen", screen.getClass().getName()); shot.put("state", captureState);
            shot.put("native_id", screen.portraitProfileId()); shot.put("page", page); shot.put("visible_start", start);
            shot.put("visible_capacity", count); shot.put("total_wrapped_lines", lines.size());
            shot.put("gui_width", screen.width); shot.put("gui_height", screen.height);
            shot.put("text_color_rgb", textColor); shot.put("visible_text_lines", List.copyOf(visible)); shot.put("text_rows", List.copyOf(rows));
            screenshots.put(captureName, shot); captureName = null;
        } catch (Throwable failure) { fail(failure); }
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished || !watchdog.active() || inTick) return;
        inTick = true;
        try {
            if (creating && mc.screen instanceof ConfirmScreen screen
                    && (screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))
                    || screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))) {
                click(Component.translatable("gui.yes").getString()); return;
            }
            if (dismissTutorial()) return;
            if (current == null) {
                current = steps.poll();
                if (current == null) {
                    check(cards.keySet().equals(java.util.Set.of("active", "paused")) && screenshots.size() >= 2,
                            "Missing real owner card observations");
                    if (!watchdog.finish()) return; finished = true; report("passed", null);
                    LOG.info("HUNTERS_GATES_TALENT_CLIENT_PASSED: {} native checks", passed.size()); mc.stop(); return;
                }
                stepToken = watchdog.beginStep(current.name(), System.nanoTime()); if (stepToken < 0) return;
                LOG.info("Talent integrated acceptance: {}", current.name()); report("running", null); current.begin().run();
            }
            if (current.done().getAsBoolean()) { if (!watchdog.completeStep(stepToken)) return; passed.add(current.name()); current = null; }
        } catch (Throwable failure) { fail(failure); }
        finally { inTick = false; }
    }

    private boolean dismissTutorial() {
        String type = mc.screen == null ? "" : mc.screen.getClass().getName();
        boolean society = type.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
        if (!society && !type.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen")) return false;
        var screen = mc.screen; int width = Math.min(society ? 560 : 590, screen.width - 36), height = Math.min(society ? 300 : 318, screen.height - 36);
        int left = (screen.width - width) / 2, top = (screen.height - height) / 2, buttonWidth = (width - 60) / 3;
        check(screen.mouseClicked(left + 22 + buttonWidth * 1.5, top + height - 29, 0) && mc.screen != screen,
                "Native tutorial Later handler failed"); return true;
    }

    private void action(String name, Runnable begin) { steps.add(new Step(name, begin, () -> true)); }
    private void waitFor(String name, BooleanSupplier done) { steps.add(new Step(name, () -> {}, done)); }
    private void waitFrames(String name, int count) { int[] end = new int[1]; steps.add(new Step(name, () -> end[0] = frames + count, () -> frames >= end[0])); }
    private void command(String name, String text) { action(name, () -> { check(mc.getConnection() != null, "Original client connection absent"); mc.getConnection().sendCommand(text); }); }
    private void serverAction(String name, Consumer<ServerPlayer> action) { serverAwait(name, p -> { action.accept(p); return true; }); }
    private void serverAwait(String name, Function<ServerPlayer, Boolean> condition) {
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            public boolean getAsBoolean() {
                if (pending == null) {
                    var server = mc.getSingleplayerServer(); check(server != null, "Actual integrated server absent: " + name);
                    pending = server.submit(() -> { var player = server.getPlayerList().getPlayer(playerId);
                        check(player != null, "Connected owner absent"); return condition.apply(player); }); return false;
                }
                if (!pending.isDone()) return false;
                boolean ready = pending.join(); pending = null; return ready;
            }
        }
        waitFor(name, new Poll());
    }
    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children) {
        var result = new ArrayList<AbstractWidget>();
        for (var child : children) { if (child instanceof AbstractWidget widget) result.add(widget);
            if (child instanceof ContainerEventHandler container) result.addAll(widgets(container.children())); }
        return result;
    }
    private void click(String label) {
        var screen = mc.screen; check(screen != null, "Original screen absent: " + label);
        var widget = widgets(screen.children()).stream().filter(w -> w.active && w.visible && w.getMessage().getString().equals(label)).findFirst().orElseThrow();
        double x = widget.getX() + widget.getWidth() / 2.0, y = widget.getY() + widget.getHeight() / 2.0;
        check(x >= 0 && y >= 0 && x < screen.width && y < screen.height && screen.mouseClicked(x, y, 0),
                "Original visible widget rejected input: " + label); screen.mouseReleased(x, y, 0);
    }
    private static Object field(Object owner, String name) {
        try { Field value = owner.getClass().getDeclaredField(name); value.setAccessible(true); return value.get(owner); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot observe original renderer field: " + name, error); }
    }
    private static int staticInt(String type, String name) {
        try { Field field = Class.forName(type).getDeclaredField(name); field.setAccessible(true); return field.getInt(null); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot observe original renderer constant", error); }
    }
    private static String rate(int permille) { return String.format(Locale.ROOT, "%d.%03d", permille / 1000, permille % 1000); }
    private void fail(Throwable failure) {
        if (finished || !watchdog.finish()) return; finished = true;
        LOG.error("HUNTERS_GATES_TALENT_CLIENT_FAILED at {}", current == null ? "startup" : current.name(), failure);
        report("failed", failure.toString()); mc.stop();
    }
    private void report(String status, String error) {
        try {
            var value = new LinkedHashMap<String, Object>(); value.put("schema", 1); value.put("status", status);
            value.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", System.getProperty("huntersgates.sourceCommit", "local")));
            value.put("recorded_at", Instant.now().toString()); value.put("world_folder", folder); value.put("player", playerId);
            value.put("native_evidence", probe.evidence()); value.put("cards", Map.copyOf(cards)); value.put("screenshots", Map.copyOf(screenshots));
            value.put("checks", List.copyOf(passed)); value.put("human_visual_acceptance", "not_claimed");
            value.put("current_step", current == null ? null : current.name());
            if (error != null) value.put("error", error);
            watchdog.publishReport(new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(value));
        } catch (Exception failure) { LOG.error("Cannot retain rendered talent evidence", failure); }
    }
    private static void check(boolean value, String message) { if (!value) throw new IllegalStateException(message); }
    private record Step(String name, Runnable begin, BooleanSupplier done) {}
}

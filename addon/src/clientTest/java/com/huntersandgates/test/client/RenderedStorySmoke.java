package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.client.settings.StorySceneDirector;
import com.huntersandgates.client.settings.StorySceneScreen;
import com.huntersandgates.client.settings.StoryScore;
import com.huntersandgates.client.settings.StoryScreen;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.story.NativeStoryBridge;
import com.huntersandgates.story.StoryJournal;
import com.huntersandgates.story.StoryView;
import com.huntersandgates.story.quest.CampaignQuestService;
import com.huntersandgates.story.quest.QuestProgress;
import com.huntersandgates.story.voice.StoryVoiceClient;
import com.huntersandgates.story.voice.VoiceResolver;
import com.huntersandgates.story.voice.LocalPiperSpeech;
import com.huntersandgates.story.voice.LocalSpeechSound;
import com.huntersandgates.story.voice.PcmWave;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.client.HunterSocietyTutorialState;
import fr.saruki.slrdungeons.cinematic.Cinematics;
import fr.saruki.slrdungeons.client.cinematic.ClientCinematics;
import fr.saruki.slrdungeons.network.CinematicNetwork;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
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
import java.util.function.Predicate;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.init.SololevelingModGameRules;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

/**
 * Real screen input, authenticated packets, audio, camera and saved-world lifecycle.
 * The only progression setup is an explicitly labelled native awakened-class fixture;
 * no System grant, quest completion, temple offer or journal receipt is manufactured.
 * Native earned temple progression has its own server GameTest. This is not a human
 * balance playthrough or a claim that a listener heard the sound device.
 */
public final class RenderedStorySmoke {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String WORLD = "hunters-gates-story-smoke";
    private static final long SEED = 4781901;
    private static final String MISSING_SCENE = "rendered_missing_clip";
    private static final String MISSING_TEXT = "The recording is unavailable. This entire line remains readable while your expedition waits for your decision.";
    private static final String NATIVE_CAMERA = "fr.saruki.slrdungeons.client.cinematic.CinematicCamera";
    private static final List<String> REQUIRED_CAPTURES = List.of("journal_lead", "journal_resized", "journal_audio",
            "scene_camera", "native_handoff", "missing_clip_subtitle", "campaign_ready", "campaign_world",
            "journal_rejoined", "campaign_rejoined", "campaign_resumed");

    private final Minecraft mc = Minecraft.getInstance();
    private final Path output = mc.gameDirectory.toPath().resolve("story-evidence");
    private final long startedAt = System.nanoTime();
    private final StoryFixtureWatchdog watchdog = new StoryFixtureWatchdog(output, startedAt);
    private final Queue<Step> steps = new ArrayDeque<>();
    private final List<String> passed = new ArrayList<>();
    private final List<Map<String, Object>> clicks = new ArrayList<>();
    private final List<Map<String, Object>> replies = new ArrayList<>();
    private final Map<String, Object> screenshots = new LinkedHashMap<>();
    private final Map<String, Object> audio = new LinkedHashMap<>();
    private final Map<String, Object> camera = new LinkedHashMap<>();
    private final Map<String, Object> layout = new LinkedHashMap<>();
    private final Map<String, Object> welcome = new LinkedHashMap<>();
    private final List<Map<String, Object>> welcomeActions = new ArrayList<>();
    private volatile Map<String, Object> nativeFixture = Map.of(), campaign = Map.of(), persistence = Map.of();
    private volatile Throwable asynchronousFailure;
    private volatile String savedJournal = "", savedQuest = "", beforePlaybackJournal = "";
    private volatile UUID savedAttempt;
    private volatile List<UUID> savedEnemies = List.of();
    private volatile int savedSlot = -1;
    private UUID playerId;
    private Step current;
    private long watchdogStep, audioStartedAt;
    private int tick, frames, worldFrames, lastGuiStepFrame = -1;
    private int captureAfterFrame, nativeRenderedFrames;
    private boolean creating, reloading, inTick, finished, handoffArmed, storyClosedBeforeNative;
    private String savedWorldFolder = WORLD, captureName;
    private BooleanSupplier captureReady;
    private StorySceneScreen handedOffScene;
    private Object handedOffNative;
    private CameraType originalCamera;
    private boolean originalHud;
    private StoryVoiceClient.PlaybackSnapshot recordedStart;
    private LocalSpeechSound pcmTone;
    private long pcmStartedAt;

    public RenderedStorySmoke() {
        if (!Boolean.getBoolean("huntersgates.storySmoke")) throw new IllegalStateException("Isolated story profile required");
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::frame);
        NeoForge.EVENT_BUS.addListener(this::worldFrame);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::screenClosing);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) -> {
            if (mc.screen == null) mc.mouseHandler.releaseMouse();
        });
        plan(); report("running", null);
    }

    private void plan() {
        waitFor("title screen ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
        action("open actual disposable world creation", () -> {
            check(ModList.get().isLoaded("slrdungeons"), "The pinned native cinematic provider is required");
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(4); mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(30); mc.options.enableVsync().set(false);
            mc.options.guiScale().set(2); mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
            mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(1.0);
            mc.options.getSoundSourceOptionInstance(SoundSource.VOICE).set(1.0);
            mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(1.0);
            CreateWorldScreen.openFresh(mc, new TitleScreen());
        });
        waitFor("native creation screen ready", () -> mc.screen instanceof CreateWorldScreen);
        action("configure labelled flat survival fixture before login", () -> {
            var state = ((CreateWorldScreen) mc.screen).getUiState();
            state.setName(WORLD); savedWorldFolder = state.getTargetFolder();
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
            state.setDifficulty(Difficulty.NORMAL); state.setAllowCommands(false);
            state.setSeed(Long.toString(SEED)); state.setGenerateStructures(false); state.setBonusChest(false);
            state.setWorldType(state.getNormalPresetList().stream().filter(type -> type.preset() != null
                    && type.preset().is(WorldPresets.FLAT)).findFirst().orElseThrow());
            var rules = state.getGameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(SololevelingModGameRules.SOLO_LEVELING_STORY_MODE).set(false, null);
            disableEmergencyFixtureRule(rules);
        });
        action("create actual story fixture world", () -> { creating = true; click(Component.translatable("selectWorld.create").getString()); });
        waitFor("actual story world joined", this::joined);
        action("retain actual client identity", () -> { creating = false; playerId = mc.player.getUUID(); });
        serverAction("prepare test-only native awakening without System access", this::preparePlayer);
        waitFor("native awakening synchronized and camera idle", () -> NativeHunterAccess.isAwakened(mc.player)
                && !StorySceneDirector.otherDirectorBusy() && mc.player.hurtTime == 0);
        waitTicks("initial server and audio registration settle", 20);
        // The native welcome managers defer their screens while another menu is open.
        // Let their real schedules and Later controls finish before owning a camera.
        steps.add(new Step("settle native welcome prompts through actual Later controls", () -> {
            welcome.put("started_tick", tick); welcome.put("before", welcomeState());
        }, () -> {
            var state = welcomeState();
            if (mc.screen != null || welcomePending(state)) return false;
            welcome.put("after", state); welcome.put("settled_tick", tick); return true;
        }));
        openJournal("initial");
        journalAction("Start journal", view -> view.started() && view.enabled() && view.offer().equals("AVAILABLE"));
        journalAction("Later", view -> view.offer().equals("DEFERRED"));
        journalAction("Revisit lead", view -> view.offer().equals("AVAILABLE"));
        journalAction("Follow lead", view -> view.offer().equals("ACCEPTED"));
        journalAction("Cautious", view -> view.approach().equals("CAUTIOUS"));
        journalAction("Pause journal", view -> !view.enabled());
        journalAction("Resume", StoryView::enabled);
        action("verify journal controls at GUI scale two", () -> {
            check(mc.options.guiScale().get() == 2, "GUI scale changed"); validateLayout();
            layout.put("gui_scale", 2); layout.put("initial_width", mc.screen.width); layout.put("initial_height", mc.screen.height);
        });
        capture("journal_lead", this::journalReady);
        action("resize actual window while journal remains open", () -> mc.getWindow().setWindowed(800, 500));
        waitFor("resized journal controls fit actual framebuffer", () -> mc.getWindow().getWidth() == 800 && mc.getWindow().getHeight() == 500
                && journalReady() && mc.screen.width == 400 && mc.screen.height == 250);
        action("verify resized controls do not overlap", () -> {
            validateLayout(); layout.put("resized_width", mc.screen.width); layout.put("resized_height", mc.screen.height);
            layout.put("all_visible_controls_within_bounds", true); layout.put("no_control_overlap", true);
        });
        capture("journal_resized", this::journalReady);
        action("restore actual window size", () -> mc.getWindow().setWindowed(960, 540));
        waitFor("restored journal dimensions", () -> mc.getWindow().getWidth() == 960 && mc.getWindow().getHeight() == 540
                && journalReady() && mc.screen.width == 480 && mc.screen.height == 270);
        serverAction("checkpoint journal before optional playback", player -> beforePlaybackJournal = player.getData(StoryJournal.HISTORY));
        action("open journal dialogue through its tab", () -> { click("Dialogue"); StoryVoiceClient.setAudioEnabled(true); });
        action("mute voice through real control", () -> click("Audio: on"));
        action("replay muted line while retaining its full text", () -> {
            click("Replay line");
            var subtitle = StoryVoiceClient.currentSubtitle().orElseThrow();
            check(subtitle.status() == VoiceResolver.Status.MUTED && !StoryVoiceClient.isPlayingAudio(), "Mute played audio");
            check(subtitle.subtitle().equals(view().dialogue().getFirst().text()), "Muted line text was lost");
            audio.put("mute_keeps_full_text", true);
        });
        action("enable audio without silently replaying", () -> {
            click("Audio: off"); check(!StoryVoiceClient.isPlayingAudio(), "Enabling audio restarted an old cue");
            audio.put("enable_does_not_autoplay", true);
        });
        action("explicitly replay authored recording", () -> click("Replay line"));
        waitFor("actual authored sound starts in SoundManager", () -> {
            var playing = StoryVoiceClient.playback();
            if (playing.isEmpty() || !playing.get().soundActive() || !playing.get().observedPlaying()) return false;
            recordedStart = playing.get();
            check(recordedStart.resolution().equals("RECORDED_AUDIO") && recordedStart.recordingDurationMillis() > 0,
                    "The authored clip did not resolve to verified packaged audio");
            check(recordedStart.lineId().equals(view().dialogue().getFirst().id()), "Another line took over the explicit replay");
            audioStartedAt = System.nanoTime(); audio.put("recorded_start", recordedStart); return true;
        });
        capture("journal_audio", () -> journalReady() && StoryVoiceClient.isPlayingAudio());
        waitFor("authored recording naturally finishes in SoundManager", () -> !StoryVoiceClient.isPlayingAudio());
        action("record natural authored audio completion", () -> {
            long elapsed = (System.nanoTime() - audioStartedAt) / 1_000_000;
            check(elapsed >= Math.max(200, recordedStart.recordingDurationMillis() - 1500), "The recording stopped before its recorded duration");
            audio.put("recorded_finished", true); audio.put("elapsed_playback_ms", elapsed);
            audio.put("completion_was_not_cancelled", true);
        });
        action("move dialogue forward through native button", () -> {
            click("Next line"); check(((Integer) read(mc.screen, "lineIndex")) == 1, "Next line did not advance");
        });
        action("move dialogue backward through native button", () -> {
            click("Earlier line"); check(((Integer) read(mc.screen, "lineIndex")) == 0, "Earlier line did not return");
            audio.put("line_navigation_reversible", true);
        });
        action("watch actual scene through its control", () -> {
            originalCamera = mc.options.getCameraType(); originalHud = mc.options.hideGui;
            check(view().stage().permitted(), "Server did not permit the safe scene"); click("Watch scene");
        });
        waitFor("story camera renders an actual world frame", () -> mc.screen instanceof StorySceneScreen scene && scene.hasRenderedCamera());
        waitFor("original story score starts in SoundManager", StoryScore::isPlaying);
        action("record actual original score ownership", () -> {
            check(StoryScore.activeTheme().equals("exploration"), "Wrong original score cue");
            audio.put("original_score_started", true);
        });
        action("pause scene automatic advance through its control", () -> click("Auto: on"));
        capture("scene_camera", () -> mc.screen instanceof StorySceneScreen scene && scene.hasRenderedCamera());
        action("Escape restores the prior camera and journal", () -> {
            var scene = (StorySceneScreen) mc.screen;
            check(scene.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0), "Scene did not handle Escape");
            check(mc.screen instanceof StoryScreen && mc.options.getCameraType() == originalCamera && mc.options.hideGui == originalHud,
                    "Escape did not restore the journal and owned presentation");
            check(!StoryVoiceClient.isPlayingAudio(), "Escape left owned scene speech playing");
            camera.put("rendered_story_camera", true); camera.put("escape_restored_camera", true);
            camera.put("escape_restored_hud", true); camera.put("escape_stopped_owned_voice", true);
        });
        action("watch scene again before real native takeover", () -> click("Watch scene"));
        waitFor("second story camera actually rendered", () -> mc.screen instanceof StorySceneScreen scene && scene.hasRenderedCamera());
        action("real native cinematic takes camera after story yields to null", this::nativeTakeover);
        waitFor("native cinematic renders with its own camera", () -> {
            check(nativeCurrent() == handedOffNative && nativeCameraTaken(),
                    "The armed native cinematic ended or lost its camera before three world frames; native ticks="
                            + read(handedOffNative, "ticks") + ", screen=" + screenType());
            return nativeRenderedFrames >= 3 && mc.screen == null;
        });
        capture("native_handoff", () -> mc.screen == null && nativeCurrent() == handedOffNative && nativeCameraTaken());
        waitFor("native cinematic naturally releases its camera", () -> nativeCurrent() == null && !StorySceneDirector.otherDirectorBusy());
        action("native completion restores original presentation", () -> {
            int nativeTicks = (int) read(handedOffNative, "ticks");
            check(nativeTicks == 120, "The native cinematic was interrupted before its unchanged duration: " + nativeTicks);
            check(mc.screen == null && mc.options.getCameraType() == originalCamera && mc.options.hideGui == originalHud
                    && mc.getCameraEntity() == mc.player, "Native completion restored stale Story presentation");
            camera.put("native_finished", true); camera.put("native_restored_original_camera", true);
            camera.put("native_ticks_at_finish", nativeTicks);
            camera.put("native_frames", nativeRenderedFrames); handoffArmed = false;
        });
        serverAction("playback and camera do not grant journal progress", player -> {
            check(player.getData(StoryJournal.HISTORY).equals(beforePlaybackJournal), "Optional playback changed the journal");
            check(!NativeHunterAccess.isSystemPlayer(player), "Optional playback granted native System access");
        });
        action("request intentionally unavailable test clip", () -> {
            StoryVoiceClient.playPrivate(MISSING_SCENE, "missing", 1, "Test narrator", MISSING_TEXT,
                    "huntersgates:narrator", "huntersgates:story.rendered_intentionally_missing");
            var subtitle = StoryVoiceClient.currentSubtitle().orElseThrow();
            check(subtitle.status() == VoiceResolver.Status.NO_RECORDING && subtitle.subtitle().equals(MISSING_TEXT)
                    && !StoryVoiceClient.isPlayingAudio() && !StoryVoiceClient.isPreparingAudio(), "Missing clip did not remain text-only");
            audio.put("missing_clip", Map.of("status", subtitle.status().name(), "full_subtitle", subtitle.subtitle(),
                    "audio_active", false, "rendered_without_menu", true));
        });
        capture("missing_clip_subtitle", () -> mc.screen == null && StoryVoiceClient.currentSubtitle()
                .filter(plan -> plan.subtitle().equals(MISSING_TEXT)).isPresent());
        action("close the missing-clip test cue", () -> StoryVoiceClient.cancelScene(MISSING_SCENE));
        action("play runtime PCM through the actual native sound hook", () -> {
            try {
                var buffer = ByteBuffer.allocate(44 + 32_000).order(ByteOrder.LITTLE_ENDIAN);
                buffer.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(buffer.capacity() - 8);
                buffer.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short) 1).putShort((short) 1);
                buffer.putInt(16_000).putInt(32_000).putShort((short) 2).putShort((short) 16);
                buffer.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(32_000);
                for (int sample = 0; sample < 16_000; sample++) buffer.putShort((short) (Math.sin(2 * Math.PI * 440 * sample / 16_000.0) * 5_000));
                var wave = PcmWave.decode(buffer.array());
                pcmTone = new LocalSpeechSound(new LocalPiperSpeech.Clip("a".repeat(64), wave, false), 1f);
                mc.getSoundManager().play(pcmTone);
            } catch (java.io.IOException invalid) { throw new IllegalStateException("Runtime PCM transport fixture failed", invalid); }
        });
        waitFor("actual custom PCM sound starts in SoundManager", () -> {
            if (pcmTone == null || !mc.getSoundManager().isActive(pcmTone)) return false;
            pcmStartedAt = System.nanoTime(); return true;
        });
        waitFor("actual custom PCM sound naturally finishes", () -> !mc.getSoundManager().isActive(pcmTone));
        action("record native custom PCM stream lifecycle", () -> {
            long elapsed = (System.nanoTime() - pcmStartedAt) / 1_000_000;
            check(elapsed >= 700 && elapsed < 10_000, "Custom PCM stream did not play its actual duration");
            audio.put("pcm_transport", Map.of("fixture", "runtime-generated one-second 440 Hz transport tone; not synthesized speech",
                    "sample_rate", 16_000, "duration_ms", 1_000, "elapsed_ms", elapsed, "actual_sound_started", true,
                    "naturally_finished", true, "model_download_required", false));
            pcmTone = null;
        });
        openJournal("campaign");
        action("open Campaign tab through real control", () -> click("Campaign"));
        questAction("Begin campaign", quest -> quest.started() && quest.phase().equals("READY"));
        capture("campaign_ready", this::journalReady);
        enterCampaign("Enter expedition", false);
        capture("campaign_world", () -> inCampaign() && mc.screen == null);
        leaveCampaign("first");
        serverAction("checkpoint actual journal and withdrawn campaign", this::checkpoint);
        action("save and close actual story world", () -> { reloading = true; closeJournal(); disconnect(); });
        waitFor("story server fully closed", () -> mc.player == null && mc.level == null && mc.getSingleplayerServer() == null);
        action("reopen exact saved story world", () -> mc.createWorldOpenFlows().openWorld(savedWorldFolder,
                () -> fail(new IllegalStateException("The actual saved story world could not reopen"))));
        waitFor("saved story world joined", this::joined);
        serverAction("rejoin preserves exact journal and campaign records", this::verifyRejoin);
        action("rejoin does not replay earlier voice", () -> {
            check(!StoryVoiceClient.isPlayingAudio() && StoryVoiceClient.playback().isEmpty(), "Rejoin replayed prior dialogue");
            audio.put("rejoin_does_not_autoplay", true);
        });
        openJournal("rejoined");
        action("rejoined lead retains cautious accepted choice", () -> {
            check(view().offer().equals("ACCEPTED") && view().approach().equals("CAUTIOUS") && view().enabled(), "Journal UI lost saved choices");
        });
        capture("journal_rejoined", this::journalReady);
        action("open rejoined Campaign tab", () -> click("Campaign"));
        action("rejoined campaign exposes resume without completing objectives", () -> {
            check(view().quest().phase().equals("WITHDRAWN") && view().quest().history().isEmpty()
                    && view().quest().options().stream().anyMatch(option -> option.id().equals("ENTER") && option.enabled()),
                    "Rejoined campaign lost its resumable physical attempt");
        });
        capture("campaign_rejoined", this::journalReady);
        enterCampaign("Resume expedition", true);
        capture("campaign_resumed", () -> inCampaign() && mc.screen == null);
        leaveCampaign("resumed");
        serverAction("final story fixture retains native ownership and no fabricated completion", player -> {
            var progress = CampaignQuestService.progress(player).orElseThrow();
            var nativeState = NativeStoryBridge.observe(player);
            check(!nativeState.systemPlayer() && !nativeState.nativeTempleResolved() && nativeState.nativeTempleInstance() <= 0,
                    "Rendered controls changed native temple or System ownership");
            check(progress.phase() == QuestProgress.Phase.WITHDRAWN && progress.chapter() == 0 && progress.history().isEmpty(),
                    "Leaving or replaying manufactured chapter completion");
            var result = new LinkedHashMap<>(campaign); result.put("no_fabricated_completion", true);
            result.put("native_system_unchanged", true); result.put("native_temple_unchanged", true); campaign = Map.copyOf(result);
        });
        action("all rendered story evidence complete", () -> {
            check(screenshots.keySet().containsAll(REQUIRED_CAPTURES), "Missing required rendered story capture");
            check(Boolean.TRUE.equals(camera.get("null_screen_before_native_capture")), "Native handoff ordering was not observed");
            check(Boolean.TRUE.equals(audio.get("recorded_finished")), "Authored audio did not finish");
            closeJournal();
        });
        action("clean story client shutdown", this::disconnect);
        waitFor("final story server fully closed", () -> mc.player == null && mc.level == null && mc.getSingleplayerServer() == null);
    }

    private void preparePlayer(ServerPlayer player) {
        check(player.serverLevel().getSeed() == SEED && player.level().dimension().equals(Level.OVERWORLD), "Wrong disposable world");
        check(!player.createCommandSourceStack().hasPermission(2), "Story access must be tested without operator permission");
        check(!NativeHunterAccess.isSystemPlayer(player), "Fresh fixture already has System access");
        check(HunterClassRegistry.assign(player, HunterClassRegistry.FIGHTER), "Native class fixture failed");
        check(NativeHunterAccess.isAwakened(player), "Native class assignment did not awaken fixture");
        player.setGameMode(GameType.SURVIVAL);
        player.serverLevel().setDayTime(6000);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++)
            player.serverLevel().setBlockAndUpdate(new BlockPos(x, 80, z), Blocks.STONE_BRICKS.defaultBlockState());
        player.teleportTo(player.serverLevel(), .5, 81, .5, -45, 0); player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
        nativeFixture = Map.of("native_class", NativeHunterAccess.hunterClass(player).toString(), "awakened", true,
                "system", false, "operator_permission", false, "survival", true,
                "setup", "test-only public native class assignment and 9x9 safe platform; no native temple or quest progress assigned",
                "native_story_mode_before_login", false, "native_emergency_quests_before_login", false);
    }

    private void openJournal(String phase) {
        action("open " + phase + " journal through actual client command", () -> {
            check(mc.screen == null && mc.player != null, "Journal command needs the unobstructed game");
            mc.player.connection.sendCommand("hunterstory campaign");
        });
        waitFor(phase + " journal receives private server projection", this::journalReady);
    }
    private void journalAction(String label, Predicate<StoryView> expected) {
        packetAction(label, false, expected);
    }
    private void questAction(String label, Predicate<StoryView.Quest> expected) {
        packetAction(label, true, view -> expected.test(view.quest()));
    }
    private void packetAction(String label, boolean quest, Predicate<StoryView> expected) {
        long[] previous = new long[1], request = new long[1];
        waitTicks(label + " request cooldown", 6);
        action("click " + label + " through actual journal screen", () -> {
            previous[0] = quest ? view().quest().revision() : view().revision(); click(label);
            request[0] = (Long) read(mc.screen, "pending"); check(request[0] > 0, "Click did not send a tracked packet: " + label);
        });
        waitFor(label + " authenticated reply applied", () -> journalReady() && expected.test(view()));
        action("record " + label + " server revision", () -> {
            long after = quest ? view().quest().revision() : view().revision();
            check(after > previous[0], "Server revision did not change: " + label);
            replies.add(Map.of("label", label, "channel", quest ? "campaign" : "journal", "request_id", request[0],
                    "before_revision", previous[0], "after_revision", after));
        });
    }

    private void enterCampaign(String label, boolean resume) {
        record Entered(UUID attempt, int chapter, int slot, List<UUID> enemies, long firstTick) {}
        Entered[] entered = new Entered[1];
        waitTicks(label + " request cooldown", 6);
        action("click " + label + " through actual Campaign screen", () -> click(label));
        waitFor(label + " client enters actual story dimension", this::inCampaign);
        // The dimension packet can reach the client before the native entity
        // manager publishes the saved hostile UUIDs. Observe that one attempt;
        // never create entities or replace a missing identity to satisfy it.
        serverAwait(label + " actual encounter entities become available", player -> {
            var state = CampaignQuestService.progress(player).orElseThrow();
            check(player.level().dimension().equals(CampaignQuestService.DIMENSION)
                            && state.phase() == QuestProgress.Phase.ACTIVE && state.run() != null,
                    "Entered campaign must remain active while its entities become available");
            long now = player.server.overworld().getGameTime();
            if (entered[0] == null) {
                check(!state.run().enemies().isEmpty(), "Entered campaign has no native hostile identities");
                entered[0] = new Entered(state.run().id(), state.chapter(), state.slot(), state.run().enemies(), now);
            }
            var expected = entered[0];
            check(state.run().id().equals(expected.attempt()) && state.chapter() == expected.chapter()
                            && state.slot() == expected.slot() && state.run().enemies().equals(expected.enemies())
                            && state.run().defeated().isEmpty() && state.history().isEmpty(),
                    "Encounter identity or objective progress changed during entry readiness");
            var missing = expected.enemies().stream().filter(id ->
                    !(player.serverLevel().getEntity(id) instanceof Mob mob) || !mob.isAlive()).toList();
            if (missing.isEmpty()) return true;
            check(now >= expected.firstTick() && now - expected.firstTick() < 41,
                    "Actual hostile publication exceeded 41 server ticks: attempt=" + expected.attempt() + ", missing=" + missing);
            return false;
        });
        serverAction(label + " server owns a real physical attempt", player -> {
            var state = CampaignQuestService.progress(player).orElseThrow();
            check(player.level().dimension().equals(CampaignQuestService.DIMENSION) && state.phase() == QuestProgress.Phase.ACTIVE,
                    "Campaign Enter packet did not produce an active encounter");
            check(state.chapter() == 0 && state.run() != null && state.run().defeated().isEmpty() && state.history().isEmpty(),
                    "Entering fabricated objective progress");
            check(state.run().id().equals(entered[0].attempt()) && state.slot() == entered[0].slot()
                            && state.run().enemies().equals(entered[0].enemies()),
                    "Physical validation must inspect the same ready encounter");
            check(state.run().enemies().stream().allMatch(id -> player.serverLevel().getEntity(id) instanceof Mob mob && mob.isAlive()),
                    "Campaign did not create or retain real live opposition");
            check(player.serverLevel().getBlockState(player.blockPosition().below()).is(Blocks.LIME_CONCRETE), "Player did not enter actual extraction geometry");
            var evidence = new LinkedHashMap<>(campaign);
            if (resume) {
                check(state.run().id().equals(savedAttempt) && state.run().enemies().equals(savedEnemies) && state.slot() == savedSlot,
                        "Resume silently replaced the saved encounter or enemy identities");
                evidence.put("resume_same_attempt", true); evidence.put("resume_same_enemy_ids", true); evidence.put("resume_same_slot", true);
            } else {
                evidence.put("entered", true); evidence.put("dimension", player.level().dimension().location().toString());
                evidence.put("attempt", state.run().id().toString()); evidence.put("enemy_count", state.run().enemies().size());
                evidence.put("physical_floor", "minecraft:lime_concrete");
            }
            campaign = Map.copyOf(evidence);
        });
        action("close journal after " + label, this::closeJournal);
        waitFor(label + " world is unobstructed", () -> inCampaign() && mc.screen == null);
        waitTicks(label + " world rendering settles", 8);
    }
    private void leaveCampaign(String phase) {
        openJournal(phase + " expedition");
        action("open " + phase + " expedition Campaign tab", () -> click("Campaign"));
        waitTicks(phase + " Leave request cooldown", 6);
        action("click " + phase + " Leave expedition", () -> click("Leave expedition"));
        waitFor(phase + " Leave restores actual Overworld", () -> mc.level != null && mc.level.dimension().equals(Level.OVERWORLD));
        serverAction(phase + " Leave retains unfinished physical attempt", player -> {
            var state = CampaignQuestService.progress(player).orElseThrow();
            check(player.level().dimension().equals(Level.OVERWORLD) && player.position().distanceToSqr(.5, 81, .5) < .1,
                    "Leave did not return to recorded safe ground");
            check(state.phase() == QuestProgress.Phase.WITHDRAWN && state.run() != null && state.history().isEmpty(),
                    "Leave lost the unfinished encounter");
            var evidence = new LinkedHashMap<>(campaign); evidence.put(phase + "_left", true);
            evidence.put("safe_return_position", List.of(player.getX(), player.getY(), player.getZ())); campaign = Map.copyOf(evidence);
        });
        action("close " + phase + " expedition journal", this::closeJournal);
        waitFor(phase + " safe world is unobstructed", this::joined);
    }

    private void checkpoint(ServerPlayer player) {
        savedJournal = player.getData(StoryJournal.HISTORY); savedQuest = player.getData(CampaignQuestService.PROGRESS);
        var state = CampaignQuestService.progress(player).orElseThrow();
        savedAttempt = state.run().id(); savedEnemies = state.run().enemies(); savedSlot = state.slot();
        check(!savedJournal.isBlank() && !savedQuest.isBlank(), "There are no actual records to persist");
        persistence = Map.of("before_journal_sha256", digest(savedJournal), "before_campaign_sha256", digest(savedQuest),
                "attempt", savedAttempt.toString(), "slot", savedSlot, "saved_phase", state.phase().name());
    }
    private void verifyRejoin(ServerPlayer player) {
        check(player.getUUID().equals(playerId), "Rejoin changed the actual client identity");
        check(savedJournal.equals(player.getData(StoryJournal.HISTORY)), "Rejoin changed serialized journal");
        check(savedQuest.equals(player.getData(CampaignQuestService.PROGRESS)), "Rejoin changed serialized withdrawn campaign");
        check(NativeHunterAccess.isAwakened(player) && !NativeHunterAccess.isSystemPlayer(player), "Rejoin changed native fixture state");
        var evidence = new LinkedHashMap<>(persistence);
        evidence.put("after_journal_sha256", digest(player.getData(StoryJournal.HISTORY)));
        evidence.put("after_campaign_sha256", digest(player.getData(CampaignQuestService.PROGRESS)));
        evidence.put("exact_journal_preserved", true); evidence.put("exact_campaign_preserved", true);
        evidence.put("same_player", true); evidence.put("actual_world_reopened", true); persistence = Map.copyOf(evidence);
    }

    private void nativeTakeover() {
        handedOffScene = (StorySceneScreen) mc.screen;
        check(handedOffScene.hasRenderedCamera() && !StorySceneDirector.otherDirectorBusy(), "Story camera never owned the handoff");
        check(welcome.containsKey("settled_tick") && !welcomePending(welcomeState()),
                "A native welcome is still pending before the camera handoff");
        handoffArmed = true; storyClosedBeforeNative = false; nativeRenderedFrames = 0;
        var pos = mc.player.position();
        ClientCinematics.accept(new CinematicNetwork.Play(71403, Cinematics.Kind.GATE.ordinal(), true, -1,
                pos.x, pos.y, pos.z, Component.literal("Rendered integration fixture"), Component.literal("Native handoff"),
                Component.literal("The native director owns this camera."), 0x81DAFF, 120, List.of()));
        check(storyClosedBeforeNative, "Story closure was not observed before native camera capture");
        check(mc.screen == null, "Native camera handoff retained a screen");
        check(nativeCameraTaken(), "Native director did not capture its camera after the story closed");
        handedOffNative = nativeCurrent();
        check(readStatic(NATIVE_CAMERA, "previousType") == originalCamera, "Native camera captured Story's temporary camera type");
        check(!StoryVoiceClient.isPlayingAudio(), "Native takeover left owned story voice playing");
        check(!StoryScore.isPlaying() && StoryScore.activeTheme().isEmpty(), "Native takeover left owned original music playing");
        audio.put("original_score_yielded", true);
        camera.put("null_screen_before_native_capture", true); camera.put("native_current_absent_at_story_close", true);
        camera.put("original_camera_restored_before_native_capture", true); camera.put("native_camera_taken", true);
        camera.put("native_previous_camera", originalCamera.name()); camera.put("native_kind", "GATE");
        camera.put("native_serial", 71403); camera.put("native_duration_ticks", 120);
        camera.put("handoff_tick", tick); camera.put("optional_welcomes_settled_before_handoff", true);
    }
    private void screenClosing(ScreenEvent.Closing event) {
        if (!handoffArmed || event.getScreen() != handedOffScene) return;
        try {
            // NeoForge posts Opening only for a non-null destination. Closing
            // runs before removed() and before mc.screen is assigned, so this
            // observes our restored presentation before the native start. The
            // caller separately checks the resulting null screen and capture.
            check(nativeCurrent() == null && mc.options.getCameraType() == originalCamera && mc.options.hideGui == originalHud,
                    "Story presentation was not restored before native start");
            storyClosedBeforeNative = true;
        } catch (Throwable failure) { asynchronousFailure = failure; }
    }
    private Object nativeCurrent() { return readStatic(ClientCinematics.class.getName(), "current"); }
    private boolean nativeCameraTaken() {
        Object currentNative = nativeCurrent();
        return currentNative != null && Boolean.TRUE.equals(read(currentNative, "cameraTaken"));
    }

    private List<Map<String, Object>> welcomeState() {
        boolean society = ModList.get().isLoaded("hunter_society"), system = ModList.get().isLoaded("sls");
        boolean systemEligible = system && mc.player != null && systemWelcomeEligible();
        return List.of(Map.of("provider", "hunter_society", "loaded", society, "eligible", society,
                        "should_prompt", society && HunterSocietyTutorialState.shouldPrompt()),
                Map.of("provider", "sls", "loaded", system, "eligible", systemEligible,
                        "should_prompt", system && readPublicBoolean("com.nexs.sls.client.SLSTutorialState", "shouldPrompt")));
    }
    private boolean systemWelcomeEligible() {
        // SLS is runtime-only in this fixture. Read its pinned public eligibility
        // API without promoting the optional provider to a compile dependency.
        try {
            Class<?> type = Class.forName("com.nexs.sls.client.hud.SystemHudManager", false,
                    RenderedStorySmoke.class.getClassLoader());
            Object manager = type.getMethod("get").invoke(null);
            return (boolean) type.getMethod("canUseSystem", net.minecraft.client.player.LocalPlayer.class).invoke(manager, mc.player);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Pinned public SLS welcome eligibility API changed", failure);
        }
    }
    private static boolean readPublicBoolean(String type, String method) {
        try {
            return (boolean) Class.forName(type, false, RenderedStorySmoke.class.getClassLoader()).getMethod(method).invoke(null);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Pinned public welcome API changed: " + type + "." + method, failure);
        }
    }
    private static boolean welcomePending(List<Map<String, Object>> state) {
        return state.stream().anyMatch(provider -> Boolean.TRUE.equals(provider.get("eligible"))
                && Boolean.TRUE.equals(provider.get("should_prompt")));
    }
    private String screenType() { return mc.screen == null ? "world" : mc.screen.getClass().getName(); }

    private static void disableEmergencyFixtureRule(GameRules rules) {
        var matches = new ArrayList<GameRules.Key<GameRules.BooleanValue>>();
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) {
                if (key.getId().equals("slrEmergencyQuests")) matches.add(key);
            }
        });
        check(matches.size() == 1, "Pinned emergency quest fixture rule missing");
        rules.getRule(matches.getFirst()).set(false, null);
    }

    private boolean journalReady() {
        return mc.screen instanceof StoryScreen && read(mc.screen, "view") instanceof StoryView view && view.healthy()
                && (Long) read(mc.screen, "pending") < 0;
    }
    private StoryView view() { check(journalReady(), "Story projection not ready"); return (StoryView) read(mc.screen, "view"); }
    private boolean joined() { return mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null; }
    private boolean inCampaign() { return mc.player != null && mc.level != null && mc.level.dimension().equals(CampaignQuestService.DIMENSION); }
    private void closeJournal() { if (mc.screen instanceof StoryScreen) mc.screen.onClose(); }
    private void disconnect() { if (mc.level != null) mc.level.disconnect(); mc.disconnect(new TitleScreen()); }

    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children) {
        var result = new ArrayList<AbstractWidget>();
        for (var child : children) {
            if (child instanceof AbstractWidget widget) result.add(widget);
            if (child instanceof ContainerEventHandler container) result.addAll(widgets(container.children()));
        }
        return result;
    }
    private void click(String label) {
        var screen = mc.screen; check(screen != null, "No native screen for " + label);
        var widget = widgets(screen.children()).stream().filter(item -> item.active && item.visible
                && item.getMessage().getString().equals(label)).findFirst().orElseThrow(() -> new IllegalStateException("Missing active native widget: " + label));
        check(widget.getX() >= 0 && widget.getY() >= 0 && widget.getRight() <= screen.width && widget.getBottom() <= screen.height,
                "Control lies outside actual viewport: " + label);
        double x = widget.getX() + widget.getWidth() / 2.0, y = widget.getY() + widget.getHeight() / 2.0;
        check(screen.mouseClicked(x, y, 0), "Real screen rejected click: " + label); screen.mouseReleased(x, y, 0);
        clicks.add(Map.of("label", label, "screen", screen.getClass().getSimpleName(), "screen_width", screen.width,
                "screen_height", screen.height, "bounds", List.of(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight())));
    }
    private void validateLayout() {
        var visible = widgets(mc.screen.children()).stream().filter(widget -> widget.visible).toList();
        check(visible.size() >= 8, "Journal controls collapsed at a supported viewport");
        for (int i = 0; i < visible.size(); i++) {
            var a = visible.get(i);
            check(a.getX() >= 0 && a.getY() >= 0 && a.getRight() <= mc.screen.width && a.getBottom() <= mc.screen.height,
                    "Visible journal control outside viewport: " + a.getMessage().getString());
            for (int j = i + 1; j < visible.size(); j++) {
                var b = visible.get(j);
                check(a.getRight() <= b.getX() || b.getRight() <= a.getX() || a.getBottom() <= b.getY() || b.getBottom() <= a.getY(),
                        "Journal controls overlap");
            }
        }
    }

    private void action(String name, Runnable begin) { steps.add(new Step(name, begin, () -> true)); }
    private void waitFor(String name, BooleanSupplier done) { steps.add(new Step(name, () -> {}, done)); }
    private void waitTicks(String name, int count) {
        int[] until = new int[1]; steps.add(new Step(name, () -> until[0] = tick + count, () -> tick >= until[0]));
    }
    private void serverAction(String name, Consumer<ServerPlayer> action) { serverAwait(name, player -> { action.accept(player); return true; }); }
    private void serverAwait(String name, Function<ServerPlayer, Boolean> condition) {
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            @Override public boolean getAsBoolean() {
                if (pending == null) {
                    var server = mc.getSingleplayerServer(); check(server != null, "Missing actual integrated server: " + name);
                    pending = server.submit(() -> {
                        var player = server.getPlayerList().getPlayer(playerId); check(player != null, "Missing actual server player: " + name);
                        return condition.apply(player);
                    }); return false;
                }
                if (!pending.isDone()) return false;
                boolean result = pending.join(); pending = null; return result;
            }
        }
        steps.add(new Step(name, () -> {}, new Poll()));
    }
    private void capture(String name, BooleanSupplier ready) {
        action("request " + name + " framebuffer", () -> {
            captureName = name; captureReady = ready; captureAfterFrame = frames + 3;
        });
        waitFor(name + " framebuffer saved", () -> screenshots.containsKey(name));
    }
    private void worldFrame(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        worldFrames++;
        if (handoffArmed && mc.screen == null && nativeCurrent() == handedOffNative && nativeCameraTaken()) nativeRenderedFrames++;
    }
    private void frame(RenderFrameEvent.Post event) {
        frames++;
        if (finished || !watchdog.active() || captureName == null || frames < captureAfterFrame || !captureReady.getAsBoolean()) return;
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            check(image.getWidth() >= 640 && image.getHeight() >= 360, "Actual framebuffer too small");
            var colors = new HashSet<Integer>();
            for (int y = 0; y < image.getHeight(); y += 11) for (int x = 0; x < image.getWidth(); x += 11) colors.add(image.getPixelRGBA(x, y));
            Files.createDirectories(output); Path file = output.resolve(captureName + ".png"); image.writeToFile(file);
            check(mc.screen instanceof StoryScreen ? CityFramebufferDetail.hasDashboardDetail(image) : colors.size() > 32,
                    "Actual framebuffer lacks rendered content: " + captureName);
            var shot = new LinkedHashMap<String, Object>();
            shot.put("filename", captureName + ".png"); shot.put("width", image.getWidth()); shot.put("height", image.getHeight());
            shot.put("sampled_colors", colors.size()); shot.put("world_frame", worldFrames); shot.put("frame", frames);
            shot.put("sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            shot.put("screen", mc.screen == null ? "world" : mc.screen.getClass().getSimpleName());
            shot.put("dimension", mc.level.dimension().location().toString()); shot.put("gui_scale", mc.options.guiScale().get());
            shot.put("camera_type", mc.options.getCameraType().name());
            shot.put("camera_position", List.of(mc.gameRenderer.getMainCamera().getPosition().x,
                    mc.gameRenderer.getMainCamera().getPosition().y, mc.gameRenderer.getMainCamera().getPosition().z));
            if (mc.screen instanceof StoryScreen) {
                shot.put("tab", read(mc.screen, "tab").toString()); shot.put("journal_revision", view().revision());
                shot.put("campaign_revision", view().quest().revision()); shot.put("campaign_phase", view().quest().phase());
                shot.put("rendered_text_lines", ((List<?>) read(mc.screen, "lines")).size());
            }
            if (mc.screen instanceof StorySceneScreen scene) {
                shot.put("camera_observed", scene.hasRenderedCamera()); shot.put("scene", scene.sceneId()); shot.put("line_index", scene.lineIndex());
            }
            screenshots.put(captureName, Map.copyOf(shot)); captureName = null;
        } catch (Throwable error) { fail(error); }
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished || !watchdog.active() || inTick) return;
        inTick = true;
        try {
            if (asynchronousFailure != null) throw new IllegalStateException("Native handoff observation failed", asynchronousFailure);
            tick++;
            if (creating && mc.screen instanceof ConfirmScreen screen
                    && (screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))
                    || screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))) {
                click(Component.translatable("gui.yes").getString()); return;
            }
            if (dismissKnownTutorial()) return;
            if (reloading && mc.screen instanceof BackupConfirmScreen screen) {
                screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                        .filter(button -> button.getMessage().equals(Component.translatable("selectWorld.backupJoinSkipButton")))
                        .findFirst().orElseThrow().onPress(); return;
            }
            if (current == null) {
                if (mc.screen != null && frames == lastGuiStepFrame) return;
                current = steps.poll();
                if (current == null) {
                    if (!watchdog.finish()) return;
                    finished = true; report("passed", null);
                    LOG.info("HUNTERS_GATES_STORY_SMOKE_PASSED: {} checks, {} actual framebuffers", passed.size(), screenshots.size());
                    mc.stop(); return;
                }
                LOG.info("Story verification: {}", current.name()); watchdogStep = watchdog.begin(current.name());
                if (watchdogStep < 0) return;
                report("running", null); current.begin().run();
            }
            if (current.done().getAsBoolean()) {
                if (!watchdog.complete(watchdogStep)) return;
                passed.add(current.name()); current = null;
                if (mc.screen != null) lastGuiStepFrame = frames;
            }
        } catch (Throwable error) { fail(error); }
        finally { inTick = false; }
    }
    private boolean dismissKnownTutorial() {
        String type = screenType();
        boolean society = type.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
        boolean system = type.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen");
        if (!society && !system) return false;
        var screen = mc.screen; int width = Math.min(society ? 560 : 590, screen.width - 36);
        int height = Math.min(society ? 300 : 318, screen.height - 36);
        int left = (screen.width - width) / 2, top = (screen.height - height) / 2, button = (width - 60) / 3;
        double x = left + 14 + button + 8 + button / 2.0, y = top + height - 29;
        check(screen.mouseClicked(x, y, 0) && mc.screen != screen,
                "Known tutorial LATER control failed");
        welcomeActions.add(Map.of("provider", society ? "hunter_society" : "sls", "screen", type,
                "control", "Later", "tick", tick, "screen_width", screen.width, "screen_height", screen.height,
                "x", x, "y", y, "step", current == null ? "between steps" : current.name()));
        LOG.info("Story verification: postponed {} welcome through its actual Later control at tick {}",
                society ? "Hunter Society" : "System", tick);
        passed.add("postponed known optional tutorial in disposable session"); return true;
    }
    private void fail(Throwable error) {
        if (finished || !watchdog.finish()) return;
        finished = true;
        if (pcmTone != null) { mc.getSoundManager().stop(pcmTone); pcmTone = null; }
        LOG.error("HUNTERS_GATES_STORY_SMOKE_FAILED at {}", current == null ? "startup" : current.name(), error);
        report("failed", error.toString()); mc.stop();
    }
    private void report(String status, String error) {
        try {
            var result = new LinkedHashMap<String, Object>(); result.put("schema", 1); result.put("status", status);
            result.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", System.getProperty("huntersgates.sourceCommit", "local")));
            result.put("recorded_at", Instant.now().toString()); result.put("elapsed_ms", (System.nanoTime() - startedAt) / 1_000_000);
            result.put("watchdog_limit_ms", StoryFixtureWatchdog.TOTAL_NANOS / 1_000_000);
            result.put("input", "actual native-screen mouse handlers and client commands; authenticated integrated-server packet roundtrips");
            result.put("fixture", nativeFixture); result.put("world", Map.of("seed", SEED, "preset", "minecraft:flat", "folder", savedWorldFolder));
            result.put("human_visual_acceptance", "not_claimed"); result.put("human_audio_audition", "not_claimed");
            result.put("earned_temple_journey", "separate_native_gametest"); result.put("world_frames", worldFrames);
            result.put("layout", Map.copyOf(layout)); result.put("audio", Map.copyOf(audio)); result.put("camera", Map.copyOf(camera));
            var welcomeEvidence = new LinkedHashMap<>(welcome); welcomeEvidence.put("later_actions", List.copyOf(welcomeActions));
            result.put("welcome", welcomeEvidence);
            result.put("campaign", campaign); result.put("persistence", persistence); result.put("clicks", List.copyOf(clicks));
            result.put("authenticated_replies", List.copyOf(replies)); result.put("checks", List.copyOf(passed));
            result.put("screenshots", Map.copyOf(screenshots));
            if (current != null) result.put("current_step", current.name()); if (error != null) result.put("error", error);
            watchdog.publish(new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(result));
        } catch (Exception errorWriting) { LOG.error("Cannot write rendered Story evidence", errorWriting); }
    }
    private static Object read(Object object, String name) {
        try { Field field = object.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(object); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException("Read-only rendered probe changed: " + name, failure); }
    }
    private static Object readStatic(String type, String name) {
        try { Field field = Class.forName(type, false, RenderedStorySmoke.class.getClassLoader()).getDeclaredField(name);
            field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException("Read-only native probe changed: " + type + "." + name, failure); }
    }
    private static String digest(String text) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    private record Step(String name, Runnable begin, BooleanSupplier done) {}
}

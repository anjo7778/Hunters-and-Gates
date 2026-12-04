package com.huntersandgates.story.voice;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client-thread-only, private resource-pack playback. Register only from client setup.
 * Never broadcasts sound, changes a camera or grants progress. Optional local synthesis is explicitly configured.
 */
public final class StoryVoiceClient {
    private static final VoicePlaybackQueue QUEUE = new VoicePlaybackQueue();
    private static final VoiceCatalog CATALOG = VoiceCatalog.storyDefaults();
    private static final EnumMap<VoiceCue.Channel, Float> VOLUMES = new EnumMap<>(VoiceCue.Channel.class);
    private static ClientLevel world;
    private static UUID listener;
    private static long tick;
    private static boolean registered, audioEnabled = true;
    private static VoicePlaybackQueue.Active current;
    private static VoiceResolver.Plan plan;
    private static SoundInstance sound;
    private static VoiceAssetIndex assets = VoiceAssetIndex.empty();
    private static boolean observedPlaying;
    private static LocalPiperSpeech localSpeech;
    private static CompletableFuture<LocalPiperSpeech.Clip> preparing;
    private static LocalPiperSpeech.Clip localClip;
    private static long preparingAt, audioStartedAt;

    public record PlaybackSnapshot(String sceneId, String lineId, long revision, String soundId,
                                   String resolution, int recordingDurationMillis, long elapsedTicks,
                                   boolean soundActive, boolean observedPlaying) {}

    static { for (var channel : VoiceCue.Channel.values()) VOLUMES.put(channel, 1f); }
    private StoryVoiceClient() {}

    public static void register() {
        if (registered) return;
        registered = true;
        loadSettings();
        NeoForge.EVENT_BUS.addListener(StoryVoiceClient::onTick);
        NeoForge.EVENT_BUS.addListener(StoryVoiceClient::onRender);
    }

    /**
     * Explicit scene playback only. Use a newer revision for an explicit replay/next selection.
     * Empty soundId means an authored line currently has subtitles only.
     */
    public static VoicePlaybackQueue.Admission playPrivate(String sceneId, String lineId, long revision,
            String speakerName, String subtitle, String profileId, String soundId) {
        checkWorld();
        if (world == null || listener == null) return VoicePlaybackQueue.Admission.EXPIRED;
        var mc = Minecraft.getInstance();
        assets = loadAssets();
        var initial = VoiceCue.privateLine(sceneId, lineId, revision, listener, speakerName, subtitle,
                mc.options.languageCode, profileId, soundId, tick);
        int duration = Math.max(initial.durationTicks(), assets.find(soundId, profileId, subtitle)
                .map(VoiceAssetIndex.Clip::durationTicks).orElse(0));
        var cue = new VoiceCue(initial.identity(), initial.speakerName(), initial.subtitle(), initial.locale(),
                initial.profileId(), initial.soundId(), initial.audience(), initial.recipients(), initial.channel(),
                initial.priority(), VoiceCue.addTicks(tick, VoiceCue.MAX_DURATION_TICKS), duration, initial.interruptible());
        var result = QUEUE.offer(cue, listener, tick);
        if (result == VoicePlaybackQueue.Admission.INTERRUPTED) {
            stopOwnSound(); current = null; plan = null;
        }
        sync();
        return result;
    }

    public static void cancelScene(String sceneId) {
        QUEUE.interruptScene(sceneId);
        if (current != null && current.cue().identity().sceneId().equals(sceneId)) {
            stopOwnSound(); current = null; plan = null;
        }
        sync();
    }

    public static void clear() {
        QUEUE.clear();
        stopOwnSound();
        if (localSpeech != null) { localSpeech.close(); localSpeech = null; }
        current = null;
        plan = null;
        world = null;
        listener = null;
        tick = 0;
        observedPlaying = false;
        assets = VoiceAssetIndex.empty();
    }

    public static Optional<VoiceResolver.Plan> currentSubtitle() {
        checkWorld();
        sync();
        return Optional.ofNullable(plan);
    }

    /** Actual SoundManager observation for rendered acceptance; does not claim a human heard the clip. */
    public static Optional<PlaybackSnapshot> playback() {
        checkWorld(); sync();
        if (current == null || plan == null) return Optional.empty();
        var cue = current.cue();
        return Optional.of(new PlaybackSnapshot(cue.identity().sceneId(), cue.identity().lineId(), cue.identity().revision(),
                plan.soundId().orElse(""), plan.status().name(), localClip != null ? localClip.wave().durationMillis()
                : assets.find(cue.soundId(), cue.profileId(), cue.subtitle()).map(VoiceAssetIndex.Clip::durationMillis).orElse(0),
                Math.max(0, tick - audioStartedAt),
                sound != null && Minecraft.getInstance().getSoundManager().isActive(sound), observedPlaying));
    }

    public static boolean audioEnabled() { return audioEnabled; }
    public static boolean isAudioEnabled() { return audioEnabled; }
    public static boolean isPlayingAudio() {
        return sound != null && Minecraft.getInstance().getSoundManager().isActive(sound);
    }
    public static boolean isPreparingAudio() { return preparing != null; }
    public static int durationTicks(String soundId, String subtitle) {
        int reading = Math.max(120, Math.min(800, 60 + subtitle.length() * 2));
        return Math.max(reading, loadAssets().findByText(soundId, subtitle)
                .map(VoiceAssetIndex.Clip::durationTicks).orElse(0));
    }
    public static float volume(VoiceCue.Channel channel) { return VOLUMES.get(channel); }

    public static void setAudioEnabled(boolean enabled) {
        audioEnabled = enabled;
        if (!enabled) stopOwnSound();
        refreshPlan();
        saveSettings();
    }

    /** Nonzero gain changes apply to the next line; muting also stops the current line. */
    public static void setVolume(VoiceCue.Channel channel, float value) {
        if (!Float.isFinite(value) || value < 0 || value > 1) throw new IllegalArgumentException("Invalid voice volume");
        VOLUMES.put(java.util.Objects.requireNonNull(channel), value);
        if (value == 0 && current != null && current.cue().channel() == channel) stopOwnSound();
        refreshPlan();
        saveSettings();
    }

    private static void checkWorld() {
        var mc = Minecraft.getInstance();
        UUID actualListener = mc.player == null ? null : mc.player.getUUID();
        if (world != mc.level || !java.util.Objects.equals(listener, actualListener)) {
            clear();
            world = mc.level;
            listener = actualListener;
            tick = 0;
            if (world != null && listener != null) {
                try {
                    localSpeech = LocalPiperSpeech.configured(FMLPaths.CONFIGDIR.get().resolve("huntersgates-local-voice.properties"),
                            FMLPaths.GAMEDIR.get().resolve("huntersgates-voice-cache")).orElse(null);
                } catch (IOException | RuntimeException invalid) {
                    LogUtils.getLogger().warn("Optional local voice configuration unavailable; packaged speech/subtitles remain active", invalid);
                }
            }
        }
    }

    private static void onTick(ClientTickEvent.Post event) {
        checkWorld();
        if (world == null || listener == null) return;
        if (!Minecraft.getInstance().isPaused() && tick < Long.MAX_VALUE) tick++;
        sync();
    }

    private static void sync() {
        if (world == null || listener == null) {
            stopOwnSound(); current = null; plan = null;
            return;
        }
        pollLocalSpeech();
        // The recording may outlast the text reading estimate or be replaced by a longer resource-pack clip.
        // Keep it until its own SoundManager lifecycle ends, bounded by the explicit three-minute watchdog.
        if (sound != null && current != null && Minecraft.getInstance().getSoundManager().isActive(sound)) {
            observedPlaying = true;
            QUEUE.retainPlaying(current.cue().identity(), tick, 4);
        }
        var next = QUEUE.active(tick).orElse(null);
        if (next == null) {
            stopOwnSound(); current = null; plan = null;
            return;
        }
        if (current != null && next.cue().identity().equals(current.cue().identity())) {
            current = next; // Keep the subtitle pagination/probe on the extended owned-audio lifetime.
            return;
        }
        stopOwnSound();
        current = next;
        observedPlaying = false;
        audioStartedAt = tick;
        refreshPlan();
        if (plan.soundId().isPresent()) {
            var cue = current.cue();
            var location = ResourceLocation.parse(plan.soundId().orElseThrow());
            sound = new SimpleSoundInstance(location, SoundSource.VOICE, VOLUMES.get(cue.channel()), 1f,
                    RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
            Minecraft.getInstance().getSoundManager().play(sound);
        } else if (plan.status() == VoiceResolver.Status.NO_RECORDING && localSpeech != null) {
            var cue = current.cue();
            preparingAt = tick;
            preparing = localSpeech.request(cue.profileId(), cue.locale(), cue.subtitle());
            plan = new VoiceResolver.Plan(cue.speakerName(), cue.subtitle(), Optional.empty(), VoiceResolver.Status.LOCAL_PREPARING);
        }
    }

    /** Completion is consumed on the client thread only; expired/cancelled lines cannot restart. */
    private static void pollLocalSpeech() {
        if (preparing == null || current == null) return;
        if (!audioEnabled || VOLUMES.get(current.cue().channel()) == 0 || tick - preparingAt > LocalPiperSpeech.MAX_SECONDS * 20L) {
            if (localSpeech != null) localSpeech.cancelAll();
            preparing = null;
            plan = new VoiceResolver.Plan(current.cue().speakerName(), current.cue().subtitle(), Optional.empty(), VoiceResolver.Status.LOCAL_FAILED);
            return;
        }
        // Bounded pending work retains subtitles; the director can consult isPreparingAudio().
        QUEUE.retainPlaying(current.cue().identity(), tick, 4);
        if (!preparing.isDone()) return;
        try {
            localClip = preparing.join();
            QUEUE.retainPlaying(current.cue().identity(), tick, 40); // Allow native channel startup before the first active observation.
            sound = new LocalSpeechSound(localClip, VOLUMES.get(current.cue().channel()));
            audioStartedAt = tick;
            Minecraft.getInstance().getSoundManager().play(sound);
            plan = new VoiceResolver.Plan(current.cue().speakerName(), current.cue().subtitle(),
                    Optional.of(sound.getLocation().toString()), VoiceResolver.Status.LOCAL_AUDIO);
        } catch (RuntimeException unavailable) {
            localClip = null;
            plan = new VoiceResolver.Plan(current.cue().speakerName(), current.cue().subtitle(), Optional.empty(), VoiceResolver.Status.LOCAL_FAILED);
            LogUtils.getLogger().debug("Optional local speech unavailable; retaining subtitle", unavailable);
        } finally { preparing = null; }
    }

    private static void refreshPlan() {
        if (current == null) return;
        var cue = current.cue();
        if (localClip != null && sound != null && audioEnabled && VOLUMES.get(cue.channel()) > 0) {
            plan = new VoiceResolver.Plan(cue.speakerName(), cue.subtitle(), Optional.of(sound.getLocation().toString()), VoiceResolver.Status.LOCAL_AUDIO);
            return;
        }
        plan = VoiceResolver.resolve(cue, CATALOG, audioEnabled && VOLUMES.get(cue.channel()) > 0,
                id -> {
                    if (assets.contains(id) && assets.find(id, cue.profileId(), cue.subtitle()).isEmpty()) return false;
                    var event = Minecraft.getInstance().getSoundManager().getSoundEvent(ResourceLocation.parse(id));
                    return event != null && event.getWeight() > 0;
                });
    }

    private static VoiceAssetIndex loadAssets() {
        var id = ResourceLocation.fromNamespaceAndPath("huntersgates", "sounds/story/manifest.json");
        var resource = Minecraft.getInstance().getResourceManager().getResource(id);
        if (resource.isEmpty()) return VoiceAssetIndex.empty();
        try (var input = resource.orElseThrow().open()) {
            byte[] bytes = input.readNBytes(VoiceAssetIndex.MAX_BYTES + 1);
            if (bytes.length > VoiceAssetIndex.MAX_BYTES) throw new IOException("Voice asset index too large");
            return VoiceAssetIndex.read(new String(bytes, StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException invalid) {
            LogUtils.getLogger().warn("Could not read story recording metadata; optional clips use bounded native playback", invalid);
            return VoiceAssetIndex.empty();
        }
    }

    private static void stopOwnSound() {
        if (preparing != null) {
            if (localSpeech != null) localSpeech.cancelAll();
            preparing = null;
        }
        localClip = null;
        if (sound != null) {
            Minecraft.getInstance().getSoundManager().stop(sound);
            sound = null;
        }
    }

    private static void onRender(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        // A story Screen renders its own text; avoid duplicate subtitles over any menu.
        if (mc.screen != null || mc.options.hideGui || current == null || plan == null) return;
        var gui = event.getGuiGraphics();
        int width = Math.max(80, Math.min(480, gui.guiWidth() - 24));
        var lines = mc.font.split(Component.literal(plan.subtitle()), width - 20);
        int perPage = 4, pages = Math.max(1, (lines.size() + perPage - 1) / perPage);
        long elapsed = Math.max(0, tick - current.startedTick());
        long duration = Math.max(1, current.endsTick() - current.startedTick());
        int page = (int) Math.min(pages - 1, elapsed * pages / duration);
        int first = page * perPage, count = Math.min(perPage, lines.size() - first);
        int left = (gui.guiWidth() - width) / 2;
        int height = 24 + count * mc.font.lineHeight;
        int top = Math.max(8, gui.guiHeight() - 58 - height);
        gui.fill(left, top, left + width, top + height, 0xD916202E);
        String label = plan.speaker() + (pages > 1 ? " (" + (page + 1) + "/" + pages + ")" : "");
        gui.drawString(mc.font, mc.font.plainSubstrByWidth(label, width - 20), left + 10, top + 6, 0xFF81DAFF);
        for (int i = 0; i < count; i++)
            gui.drawString(mc.font, lines.get(first + i), left + 10, top + 18 + i * mc.font.lineHeight, 0xFFF2F4F8);
    }

    private static Path settingsPath() {
        return FMLPaths.CONFIGDIR.get().resolve("huntersgates-story-voice.properties");
    }

    private static void loadSettings() {
        Path path = settingsPath();
        try {
            if (!Files.isRegularFile(path) || Files.size(path) > 16_384) return;
            var values = new Properties();
            try (InputStream input = Files.newInputStream(path)) { values.load(input); }
            audioEnabled = values.getProperty("audioEnabled", "true").equalsIgnoreCase("true");
            for (var channel : VoiceCue.Channel.values()) {
                try {
                    float value = Float.parseFloat(values.getProperty("volume." + channel.name(), "1"));
                    if (Float.isFinite(value) && value >= 0 && value <= 1) VOLUMES.put(channel, value);
                } catch (NumberFormatException ignored) { /* Keep this channel's default. */ }
            }
        } catch (IOException | IllegalArgumentException failure) {
            LogUtils.getLogger().warn("Could not load Hunters & Gates story voice settings; using defaults", failure);
        }
    }

    private static void saveSettings() {
        Path path = settingsPath(), temporary = null;
        try {
            Files.createDirectories(path.getParent());
            var values = new Properties();
            values.setProperty("audioEnabled", Boolean.toString(audioEnabled));
            VOLUMES.forEach((channel, gain) -> values.setProperty("volume." + channel.name(), Float.toString(gain)));
            temporary = Files.createTempFile(path.getParent(), "huntersgates-story-voice-", ".tmp");
            try (OutputStream output = Files.newOutputStream(temporary)) { values.store(output, "Hunters & Gates story voice"); }
            try { Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException unsupported) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException failure) {
            LogUtils.getLogger().warn("Could not save Hunters & Gates story voice settings", failure);
        } finally {
            if (temporary != null) try { Files.deleteIfExists(temporary); } catch (IOException ignored) {}
        }
    }
}

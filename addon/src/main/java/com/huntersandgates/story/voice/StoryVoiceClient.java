package com.huntersandgates.story.voice;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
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
 * Never broadcasts a sound, changes a camera, generates speech, or grants story progress.
 */
public final class StoryVoiceClient {
    private static final VoicePlaybackQueue QUEUE = new VoicePlaybackQueue();
    private static final VoiceCatalog CATALOG = VoiceCatalog.storyDefaults();
    private static final EnumMap<VoiceCue.Channel, Float> VOLUMES = new EnumMap<>(VoiceCue.Channel.class);
    private static ClientLevel world;
    private static UUID listener;
    private static long tick;
    private static boolean registered, audioEnabled;
    private static VoicePlaybackQueue.Active current;
    private static VoiceResolver.Plan plan;
    private static SoundInstance sound;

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
        var cue = VoiceCue.privateLine(sceneId, lineId, revision, listener, speakerName, subtitle,
                mc.options.languageCode, profileId, soundId, tick);
        var result = QUEUE.offer(cue, listener, tick);
        sync();
        return result;
    }

    public static void cancelScene(String sceneId) {
        QUEUE.interruptScene(sceneId);
        sync();
    }

    public static void clear() {
        QUEUE.clear();
        stopOwnSound();
        current = null;
        plan = null;
        world = null;
        listener = null;
        tick = 0;
    }

    public static Optional<VoiceResolver.Plan> currentSubtitle() {
        checkWorld();
        sync();
        return Optional.ofNullable(plan);
    }

    public static boolean audioEnabled() { return audioEnabled; }
    public static boolean isAudioEnabled() { return audioEnabled; }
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
        var next = QUEUE.active(tick).orElse(null);
        if (next == null) {
            stopOwnSound(); current = null; plan = null;
            return;
        }
        if (current != null && next.cue().identity().equals(current.cue().identity())) return;
        stopOwnSound();
        current = next;
        refreshPlan();
        if (plan.soundId().isPresent()) {
            var cue = current.cue();
            var location = ResourceLocation.parse(plan.soundId().orElseThrow());
            sound = new SimpleSoundInstance(location, SoundSource.VOICE, VOLUMES.get(cue.channel()), 1f,
                    RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
            Minecraft.getInstance().getSoundManager().play(sound);
        }
    }

    private static void refreshPlan() {
        if (current == null) return;
        var cue = current.cue();
        plan = VoiceResolver.resolve(cue, CATALOG, audioEnabled && VOLUMES.get(cue.channel()) > 0,
                id -> {
                    var event = Minecraft.getInstance().getSoundManager().getSoundEvent(ResourceLocation.parse(id));
                    return event != null && event.getWeight() > 0;
                });
    }

    private static void stopOwnSound() {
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
            audioEnabled = values.getProperty("audioEnabled", "false").equalsIgnoreCase("true");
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

package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.story.StoryView;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Three original cues, crossfaded only within owned story spaces and explicitly watched scenes. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class StoryScore {
    private static final Set<String> DANGER = Set.of("national_catastrophes", "dimensional_war", "beyond_divinity");
    private static StoryView latest;
    private static ClientLevel world;
    private static Loop current, fading;
    private static long ticks, retryAt;
    private StoryScore() {}
    public static void update(StoryView view) { latest = view; }
    public static String activeTheme() { return current == null ? "" : current.theme; }
    public static boolean isPlaying() { return current != null && Minecraft.getInstance().getSoundManager().isActive(current); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        ticks++;
        if (world != mc.level) { stopLoops(); world = mc.level; }
        if (mc.player == null || mc.level == null || !mc.player.isAlive() || StorySceneDirector.otherDirectorBusy()) { stopLoops(); return; }
        String theme = "";
        if (mc.screen instanceof StorySceneScreen scene && scene.cameraActive()) {
            theme = scene.sceneId().startsWith("ending_") ? "resolution"
                    : latest != null && DANGER.contains(latest.quest().chapterId()) ? "danger" : "exploration";
        } else if (latest != null && latest.quest().active()
                && mc.level.dimension().location().toString().equals("huntersgates:story_realm")) {
            theme = latest.quest().phase().equals("CLEARED") || latest.quest().phase().equals("ENDED") ? "resolution"
                    : DANGER.contains(latest.quest().chapterId()) ? "danger" : "exploration";
        }
        if (mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0
                || mc.options.getSoundSourceVolume(SoundSource.MUSIC) <= 0) {
            stopLoops(); return;
        }
        transition(theme);
    }
    private static void transition(String theme) {
        var manager = Minecraft.getInstance().getSoundManager();
        if (fading != null && fading.isStopped()) fading = null;
        if (current != null && current.theme.equals(theme)) {
            if (!current.isStopped() && (manager.isActive(current) || ticks - current.started < 12)) return;
            // Resource reload can remove a native sound without ticking its
            // instance to stopped. Retry this owned loop after a short delay.
            manager.stop(current); current = null; retryAt = ticks + 20;
        }
        if (current == null && theme.isBlank()) return; // Let the prior fade finish.
        if (current == null && ticks < retryAt) return;
        if (fading != null) { manager.stop(fading); fading = null; }
        if (current != null) { current.fadeOut = true; fading = current; current = null; }
        if (theme.isBlank()) return;
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "story.music." + theme);
        var definition = manager.getSoundEvent(id);
        if (definition == null || definition.getWeight() == 0) { retryAt = ticks + 40; return; }
        current = new Loop(theme, id); manager.play(current);
    }
    public static void clear() { stopLoops(); latest = null; world = null; }
    public static void yieldToNative() { stopLoops(); }
    private static void stopLoops() {
        var manager = Minecraft.getInstance().getSoundManager();
        if (current != null) manager.stop(current);
        if (fading != null) manager.stop(fading);
        current = null; fading = null; retryAt = 0;
    }
    private static final class Loop extends AbstractTickableSoundInstance {
        final String theme;
        final long started = ticks;
        boolean fadeOut;
        Loop(String theme, ResourceLocation id) {
            super(SoundEvent.createVariableRangeEvent(id), SoundSource.MUSIC, RandomSource.create());
            this.theme = theme; looping = true; delay = 0; relative = true;
            attenuation = SoundInstance.Attenuation.NONE; volume = .01f;
        }
        @Override public void tick() {
            if (fadeOut) { volume = Math.max(0, volume - .006f); if (volume == 0) stop(); }
            else volume = Math.min(.18f, volume + .006f);
        }
    }
}

package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.CombatFeedbackNetwork;
import com.huntersandgates.appearance.CombatFeedbackSettings;
import com.huntersandgates.appearance.CombatFeedbackStore;
import com.huntersandgates.appearance.CombatFeedbackTimeline;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Render-only additions: never writes a player's look, movement, clock, resources or damage. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class ClientCombatFeedback {
    private static final CombatFeedbackTimeline TIMELINE = new CombatFeedbackTimeline();
    private static CombatFeedbackSettings settings;
    private static ClientLevel world;
    private static Object connection;
    private static long ticks;
    private ClientCombatFeedback() {}
    private static Path file() { return Minecraft.getInstance().gameDirectory.toPath().resolve("config/huntersgates-combat-feedback.txt"); }
    public static CombatFeedbackSettings settings() { if (settings == null) settings = CombatFeedbackStore.load(file()); return settings; }
    public static boolean settings(CombatFeedbackSettings value) {
        settings = java.util.Objects.requireNonNull(value); TIMELINE.cancelEffects();
        try { CombatFeedbackStore.save(file(), value); return true; }
        catch (IOException failure) { return false; }
    }
    public static void receive(CombatFeedbackNetwork.Impact payload) {
        var mc = Minecraft.getInstance();
        if (!context() || !payload.dimension().equals(mc.level.dimension().location())) return;
        var point = new Vec3(payload.x(), payload.y(), payload.z());
        var eye = mc.gameRenderer.getMainCamera().getPosition();
        double distance = eye.distanceTo(point);
        if (distance >= 32 || mc.level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)).getType() != HitResult.Type.MISS) return;
        TIMELINE.offer(payload.event(), ticks, System.nanoTime(), point.x - eye.x, point.z - eye.z, distance, payload.strength(), settings());
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!context()) return;
        if (ticks == Long.MAX_VALUE - 100) { TIMELINE.clear(); ticks = 0; }
        ticks++; TIMELINE.expire(ticks, System.nanoTime());
    }
    @SubscribeEvent(priority = EventPriority.LOW) public static void camera(ViewportEvent.ComputeCameraAngles event) {
        var mc = Minecraft.getInstance();
        if (!context() || event.getCamera().getEntity() != mc.player || settings().shakePercent() == 0) return;
        var offset = TIMELINE.camera(ticks, event.getPartialTick(), System.nanoTime(), event.getYaw());
        event.setYaw(event.getYaw() + offset.yaw()); event.setPitch(event.getPitch() + offset.pitch()); event.setRoll(event.getRoll() + offset.roll());
    }
    @SubscribeEvent public static void frame(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (!context() || mc.options.hideGui || settings().impactPercent() == 0) return;
        int alpha = TIMELINE.takeFrame(ticks, System.nanoTime());
        if (alpha <= 0) return;
        var g = event.getGuiGraphics(); int width = g.guiWidth(), height = g.guiHeight();
        int border = Math.max(1, Math.min(6, Math.min(width, height) / 60)), argb = alpha << 24 | 0x101726;
        g.fill(0, 0, width, border, argb); g.fill(0, height - border, width, height, argb);
        g.fill(0, border, border, height - border, argb); g.fill(width - border, border, width, height - border, argb);
    }
    private static boolean context() {
        var mc = Minecraft.getInstance();
        if (world != mc.level || connection != mc.getConnection()) {
            TIMELINE.clear(); ticks = 0; world = mc.level; connection = mc.getConnection();
        }
        if (mc.level == null || mc.player == null || !mc.player.isAlive() || mc.player.isSleeping()
                || mc.player.isSpectator() || mc.isPaused() || mc.screen != null || mc.gameRenderer.getMainCamera().getEntity() != mc.player) {
            TIMELINE.cancelEffects(); return false;
        }
        return true;
    }
    @SubscribeEvent public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
        TIMELINE.clear(); world = null; connection = null; ticks = 0;
    }
}

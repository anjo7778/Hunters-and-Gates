package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.client.mixin.CameraPositionInvoker;
import com.huntersandgates.story.voice.StoryVoiceClient;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Camera ownership exists only while the player explicitly watches our scene screen. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class StorySceneDirector {
    private static boolean inspected, inspectionFailed;
    private static Field nativeCurrent, nativeQueue;
    private static Method nativeCameraTaken;
    private StorySceneDirector() {}

    public static boolean otherDirectorBusy() {
        if (!ModList.get().isLoaded("slrdungeons")) return false;
        if (!inspected) {
            inspected = true;
            try {
                Class<?> type = Class.forName("fr.saruki.slrdungeons.client.cinematic.ClientCinematics", false,
                        StorySceneDirector.class.getClassLoader());
                nativeCurrent = type.getDeclaredField("current"); nativeCurrent.setAccessible(true);
                nativeQueue = type.getDeclaredField("QUEUE"); nativeQueue.setAccessible(true);
                Class<?> camera = Class.forName("fr.saruki.slrdungeons.client.cinematic.CinematicCamera", false,
                        StorySceneDirector.class.getClassLoader());
                nativeCameraTaken = camera.getDeclaredMethod("taken"); nativeCameraTaken.setAccessible(true);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) { inspectionFailed = true; }
        }
        if (inspectionFailed) return true;
        try { return nativeCurrent.get(null) != null || nativeQueue.get(null) instanceof Collection<?> queue && !queue.isEmpty(); }
        catch (IllegalAccessException | RuntimeException unavailable) { return true; }
    }

    /** A queued native scene has priority but has not yet captured presentation state. */
    static boolean otherDirectorOwnsCamera() {
        if (!ModList.get().isLoaded("slrdungeons")) return false;
        if (!inspected) otherDirectorBusy();
        if (inspectionFailed) return true;
        try { return Boolean.TRUE.equals(nativeCameraTaken.invoke(null)); }
        catch (ReflectiveOperationException | RuntimeException unavailable) { return true; }
    }

    public static boolean mayBegin() {
        var mc = Minecraft.getInstance();
        return mc.player != null && mc.level != null && mc.player.isAlive() && !mc.player.isSpectator()
                && !mc.player.isPassenger() && mc.player.hurtTime == 0 && !otherDirectorBusy();
    }

    /** Called before the native owner captures its camera and input state. */
    public static void yieldToNative() {
        var mc = Minecraft.getInstance();
        StoryConversation.clear(); StoryScore.yieldToNative();
        StoryVoiceClient.clear();
        if (mc.screen instanceof StorySceneScreen scene) scene.yieldForNative();
        else if (mc.screen instanceof StoryScreen) mc.setScreen(null);
    }

    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles event) {
        var mc = Minecraft.getInstance();
        if (!(mc.screen instanceof StorySceneScreen scene) || !scene.cameraActive() || mc.player == null || mc.level == null
                || otherDirectorBusy()) return;
        Vec3 focus = scene.focus();
        float angle = scene.orbitAngle(event.getPartialTick());
        double radius = scene.closeShot() ? 3.1 : 5.2;
        Vec3 desired = focus.add(Math.cos(angle) * radius, scene.closeShot() ? .45 : 1.2, Math.sin(angle) * radius);
        var obstruction = mc.level.clip(new ClipContext(focus, desired, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        if (obstruction.getType() != HitResult.Type.MISS) {
            Vec3 direction = desired.subtract(focus).normalize();
            desired = obstruction.getLocation().subtract(direction.scale(.25));
        }
        Vec3 look = focus.subtract(desired);
        if (look.lengthSqr() < .04) return;
        ((CameraPositionInvoker) event.getCamera()).huntersgates$setPosition(desired.x, desired.y, desired.z);
        event.setYaw((float) (Mth.atan2(-look.x, look.z) * 180 / Math.PI));
        event.setPitch((float) (-Mth.atan2(look.y, look.horizontalDistance()) * 180 / Math.PI));
        event.setRoll(0);
        scene.cameraObserved();
    }

    @SubscribeEvent public static void hand(RenderHandEvent event) {
        if (Minecraft.getInstance().screen instanceof StorySceneScreen scene && scene.cameraActive() && !otherDirectorBusy())
            event.setCanceled(true);
    }
}

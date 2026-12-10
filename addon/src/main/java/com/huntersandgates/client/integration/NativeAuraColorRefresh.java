package com.huntersandgates.client.integration;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.auras.AuraColorRefresh;
import com.huntersandgates.integration.auras.MonarchAuraBridge;
import com.huntersandgates.integration.auras.SlrAuraPins;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** One local color observation; native Aura packets already synchronize tracking players and respawns. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class NativeAuraColorRefresh {
    private static final String OWNER = "net.slraura.client.aura.HunterAuraClient";
    private static final AuraColorRefresh OBSERVATION = new AuraColorRefresh();
    private static ClientLevel level;
    private static LocalPlayer player;
    private static Method resolve, visible, resync;
    private static Field predictedOn;
    private static boolean unavailable;

    private NativeAuraColorRefresh() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (level != mc.level || player != mc.player) {
            reset();
            level = mc.level;
            player = mc.player;
        }
        if (!SlrAuraPins.archivesReviewed() || unavailable || level == null || player == null) return;
        // Retain the last color while paused; resuming can then synchronize an effective setting change.
        if (mc.isPaused()) return;
        if (!player.isAlive() || player.isRemoved()) { OBSERVATION.reset(); return; }
        try {
            methods();
            Object resolved = resolve.invoke(null, player);
            if (!SlrAuraPins.supported() || !(resolved instanceof Enum<?> palette)
                    || !MonarchAuraBridge.PALETTE_CLASS.equals(palette.getDeclaringClass().getName())) {
                OBSERVATION.reset();
                return;
            }
            String identity = MonarchAuraBridge.mappedIdentity(player).orElse("");
            // Native visibility can briefly retain the old server-on state after the user toggles off.
            // Reading the same owner's prediction prevents a color refresh from undoing that pending off request.
            boolean alreadyOn = predictedOn.getBoolean(null) && Boolean.TRUE.equals(visible.invoke(null, player));
            if (OBSERVATION.observe(identity, palette.name(), alreadyOn)) resync.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            unavailable = true;
            reset();
            LogUtils.getLogger().warn("Hunters & Gates: native Aura color refresh unavailable; retaining original input and synchronization", error);
        }
    }

    private static void methods() throws ReflectiveOperationException {
        if (resolve != null) return;
        // A forced color need not call the automatic lookup. Load it without initialization
        // so readiness still witnesses the actual optional transformation in that configuration.
        Class.forName(SlrAuraPins.TARGET, false, NativeAuraColorRefresh.class.getClassLoader());
        Class<?> owner = Class.forName(OWNER, false, NativeAuraColorRefresh.class.getClassLoader());
        Method nextResolve = owner.getMethod("resolveOwnPalette", Player.class);
        Method nextVisible = owner.getMethod("isAuraVisible", Player.class);
        Method nextResync = owner.getMethod("resyncOwnColor");
        Field nextPrediction = owner.getDeclaredField("predictedOn");
        if (!Modifier.isStatic(nextResolve.getModifiers())
                || !MonarchAuraBridge.PALETTE_CLASS.equals(nextResolve.getReturnType().getName())
                || !Modifier.isStatic(nextVisible.getModifiers()) || nextVisible.getReturnType() != boolean.class
                || !Modifier.isStatic(nextResync.getModifiers()) || nextResync.getReturnType() != void.class
                || !Modifier.isStatic(nextPrediction.getModifiers()) || nextPrediction.getType() != boolean.class)
            throw new NoSuchMethodException("Reviewed native Aura signatures changed");
        nextPrediction.setAccessible(true);
        visible = nextVisible;
        resync = nextResync;
        predictedOn = nextPrediction;
        resolve = nextResolve;
    }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) { reset(); }

    private static void reset() {
        OBSERVATION.reset();
        level = null;
        player = null;
    }
}

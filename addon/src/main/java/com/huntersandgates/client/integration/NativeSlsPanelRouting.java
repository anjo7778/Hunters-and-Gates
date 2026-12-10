package com.huntersandgates.client.integration;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.client.appearance.SlsSkillIconBridge;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Let the pinned native SLS bridge evaluate the original System panel before
 * another addon can replace its screen class. SLS retains its eligibility,
 * cancellation, pending-open queue, container close and window ownership.
 */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class NativeSlsPanelRouting {
    private static final String PANEL = "net.solocraft.client.gui.system.SystemPanelScreen";
    private static final String BRIDGE = "com.nexs.sls.client.hud.SLRPanelBridge";
    // Screen-opening events are dispatched on the client thread. Resolve only
    // after the installed SLS archive has passed the existing exact-byte pin.
    private static Method delegate;
    private static boolean unavailable;

    private NativeSlsPanelRouting() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenOpening(ScreenEvent.Opening event) {
        var next = event.getNewScreen();
        if (unavailable || event.isCanceled() || next == null
                || !PANEL.equals(next.getClass().getName())) return;
        try {
            if (!SlsSkillIconBridge.isSupported()) return;
            if (delegate == null) {
                var type = Class.forName(BRIDGE, false, NativeSlsPanelRouting.class.getClassLoader());
                var method = type.getMethod("onScreenOpening", ScreenEvent.Opening.class);
                if (!Modifier.isStatic(method.getModifiers()) || method.getReturnType() != boolean.class) {
                    throw new NoSuchMethodException("Expected public static boolean SLRPanelBridge.onScreenOpening(Opening)");
                }
                delegate = method;
            }
            // The upstream bridge checks native Player access. When it denies
            // access it leaves this event untouched for the original handlers.
            // When accepted, the native bridge cancels and services its own
            // pending request on its normal client tick; do not enqueue another.
            delegate.invoke(null, event);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            unavailable = true;
            // Do not undo an upstream cancellation or retry a partially handled
            // request. Unsupported APIs retain their original event handlers.
            LogUtils.getLogger().warn("Hunters & Gates: native SLS panel ordering adapter unavailable; retaining upstream routing", error);
        }
    }
}

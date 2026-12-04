package com.huntersandgates.test;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.solocraft.network.SololevelingModVariables;

/** Test-scoped witnesses of the original native publication, consumption and
 * settlement calls. The focused fixture alone may invoke the original consumer
 * at a real publication; this support never writes a token or awards credit. */
public final class NativeGateClearObservation {
    public interface Listener {
        void published(LevelAccessor world, String gate, String queued);
        void consumed(LevelAccessor world, Entity gate, String before, String after, String eventClass);
        void settlement(ServerPlayer player, boolean after);
    }

    private static Listener current;
    private NativeGateClearObservation() {}

    public static void watch(Listener listener) {
        if (current != null && current != listener) {
            throw new IllegalStateException("A native gate observer is already active");
        }
        current = listener;
    }

    public static void clear(Listener listener) {
        if (current == listener) current = null;
    }

    public static void published(LevelAccessor world, String gate) {
        var listener = current;
        if (listener != null) {
            listener.published(world, gate, SololevelingModVariables.MapVariables.get(world).GatesCleared);
        }
    }

    public static void consumed(LevelAccessor world, Entity gate, String before, String after, String eventClass) {
        var listener = current;
        if (listener != null) listener.consumed(world, gate, before, after, eventClass);
    }

    public static void settlement(ServerPlayer player, boolean after) {
        var listener = current;
        if (listener != null) listener.settlement(player, after);
    }
}

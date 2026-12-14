package com.huntersandgates.test;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.solocraft.network.SololevelingModVariables;

/** Read-only, exact-test witness; never publishes or consumes native completion. */
public final class NativeGateClearObservation {
    public interface Listener {
        void career(net.minecraft.server.level.ServerPlayer hunter, java.util.UUID gate, int rank, boolean red);
        void published(LevelAccessor world, String gate, String queued);
        void consumed(LevelAccessor world, Entity gate, String before, String after);
    }
    public static void career(net.minecraft.server.level.ServerPlayer hunter, java.util.UUID gate, int rank, boolean red) {
        var listener = current;
        if (listener != null) listener.career(hunter, gate, rank, red);
    }
    private static Listener current;
    private NativeGateClearObservation() {}
    public static void watch(Listener listener) {
        if (current != null && current != listener) throw new IllegalStateException("A native gate observer is already active");
        current = listener;
    }
    public static void clear(Listener listener) { if (current == listener) current = null; }
    public static void published(LevelAccessor world, String gate) {
        var listener = current;
        if (listener != null) listener.published(world, gate, SololevelingModVariables.MapVariables.get(world).GatesCleared);
    }
    public static void consumed(LevelAccessor world, Entity gate, String before, String after) {
        var listener = current;
        if (listener != null) listener.consumed(world, gate, before, after);
    }
}

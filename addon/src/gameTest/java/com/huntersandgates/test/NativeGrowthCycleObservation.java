package com.huntersandgates.test;

import net.minecraft.server.MinecraftServer;

/** Test-only read-only observation of one exact native operation. No listener
 * is installed by ordinary gameplay or by any other development journey. */
public final class NativeGrowthCycleObservation {
    public interface Listener {
        void before(boolean firstFlag, boolean secondFlag, boolean metricsNull);
        void after(boolean firstFlag, boolean secondFlag, boolean metricsNull, int result);
        void failed(String boundary, Throwable failure);
    }
    private static MinecraftServer owner;
    private static Listener active;
    private NativeGrowthCycleObservation() {}
    public static void begin(MinecraftServer server, Listener listener) {
        if (!server.isSameThread() || listener == null || active != null)
            throw new IllegalStateException("Native cycle observation already owned or off-thread");
        owner = server; active = listener;
    }
    public static void end(MinecraftServer server, Listener listener) {
        if (active == null) return;
        if (!server.isSameThread() || owner != server || active != listener)
            throw new IllegalStateException("Cannot release another native cycle observer");
        owner = null; active = null;
    }
    public static void before(MinecraftServer server, boolean first, boolean second, boolean metricsNull) {
        var listener = active; if (listener == null || owner != server) return;
        try { listener.before(first, second, metricsNull); }
        catch (RuntimeException | Error failure) { listener.failed("HEAD", failure); }
    }
    public static void after(MinecraftServer server, boolean first, boolean second, boolean metricsNull, int result) {
        var listener = active; if (listener == null || owner != server) return;
        try { listener.after(first, second, metricsNull, result); }
        catch (RuntimeException | Error failure) { listener.failed("RETURN", failure); }
    }
}

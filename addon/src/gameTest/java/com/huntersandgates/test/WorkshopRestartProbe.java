package com.huntersandgates.test;

import net.minecraft.server.level.ServerLevel;

/** Optional-dependency-neutral, test-mod-only observation bridge. No production hook. */
public final class WorkshopRestartProbe {
    @FunctionalInterface public interface Observer {
        void returned(String owner, ServerLevel level, boolean success, long nanos);
    }
    private static Observer observer;
    private WorkshopRestartProbe() {}
    public static void install(Observer value) {
        if (!Boolean.getBoolean("huntersgates.workshopRestart") || observer != null || value == null)
            throw new IllegalStateException("Restart observer requires one explicit dedicated test run");
        observer = value;
    }
    public static long started() { return observer == null ? 0 : System.nanoTime(); }
    public static void returned(String owner, ServerLevel level, boolean success, long began) {
        if (observer != null && began != 0) observer.returned(owner, level, success, System.nanoTime() - began);
    }
}

package com.huntersandgates.test;

import fr.saruki.slrdungeons.content.Landmarks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Test-mod-only observation of the original native builder; never cancels or places blocks. */
public final class NativeLandmarkBuildObservation {
    public interface Listener { void building(ServerLevel level, BlockPos at, Landmarks.Kind kind); }
    private static Listener current;
    private NativeLandmarkBuildObservation() {}
    public static void watch(Listener listener) {
        if (current != null) throw new IllegalStateException("A landmark observer is already active");
        current = listener;
    }
    public static void clear(Listener listener) { if (current == listener) current = null; }
    public static void building(ServerLevel level, BlockPos at, Landmarks.Kind kind) {
        if (current != null) current.building(level, at, kind);
    }
}

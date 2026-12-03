package com.huntersandgates.society.raid;

import java.util.List;
import java.util.Objects;
import static com.huntersandgates.society.raid.RaidInstanceScope.*;

/** Native saved return state plus already observed waypoints. Never an exit interaction permit. */
public final class RaidExitEvidence {
    public enum Status { UNKNOWN, SUPPRESSED, DEFERRED, NOT_REGISTERED, NOT_OBSERVED, OBSERVED }
    public record NativeExit(boolean completed, boolean suppressed, boolean deferred, Point position) {}
    public record Report(Status status, boolean completed, Point observedPosition) {
        public Report {
            Objects.requireNonNull(status);
            if ((status == Status.OBSERVED) != (observedPosition != null))
                throw new IllegalArgumentException("Invalid exit evidence");
        }
    }
    private RaidExitEvidence() {}

    public static Report review(NativeExit nativeExit,List<Volume> volumes,List<Point> visited) {
        if (nativeExit == null) return new Report(Status.UNKNOWN,false,null);
        boolean completed = nativeExit.completed();
        if (nativeExit.suppressed()) return new Report(Status.SUPPRESSED,completed,null);
        if (nativeExit.deferred()) return new Report(Status.DEFERRED,completed,null);
        Point exit = nativeExit.position();
        if (exit == null) return new Report(Status.NOT_REGISTERED,completed,null);
        if (!RaidInstanceScope.contains(volumes,exit)) return new Report(Status.UNKNOWN,completed,null);
        if (visited == null || visited.isEmpty() || visited.size() > RaidTraversalTrail.MAX_POINTS)
            return new Report(Status.NOT_OBSERVED,completed,null);
        for (Point point:visited) if (!RaidInstanceScope.contains(volumes,point))
            return new Report(Status.UNKNOWN,completed,null);
        return visited.contains(exit) ? new Report(Status.OBSERVED,completed,exit)
                : new Report(Status.NOT_OBSERVED,completed,null);
    }
}

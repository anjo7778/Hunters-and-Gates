package com.huntersandgates.families.shrine;

import java.util.List;

/** Finite surface cuts, rather than projectiles or destructive world edits. */
public final class CutLattice {
    public enum Pattern { READING, CLEAVE, CROSSCUT, LINE, SPLIT }
    public record Point(double x, double y, double z) {}
    public record Cut(Point from, Point to) {}

    private CutLattice() {}

    public static List<Cut> cuts(Pattern pattern) {
        return switch (pattern) {
            case READING -> List.of(cut(-.45, -.55, 0, -.45, .55, 0), cut(.45, -.55, 0, .45, .55, 0));
            case CLEAVE -> List.of(cut(-1.25, -.55, 0, 1.25, .55, 0));
            case CROSSCUT -> List.of(cut(-3, -.45, 0, 3, .45, 0), cut(0, .45, -3, 0, -.45, 3));
            case LINE -> List.of(cut(0, 0, .4, 0, 0, 16));
            case SPLIT -> List.of(
                    cut(-3, -.4, -2, 3, .4, -2), cut(-3, .4, 0, 3, -.4, 0),
                    cut(-3, -.4, 2, 3, .4, 2), cut(-2, .4, -3, -2, -.4, 3),
                    cut(2, -.4, -3, 2, .4, 3));
        };
    }

    private static Cut cut(double ax, double ay, double az, double bx, double by, double bz) {
        return new Cut(new Point(ax, ay, az), new Point(bx, by, bz));
    }

    /** One attempted cut consumes one allocation even when the target escapes it. */
    public static int remainingAfter(int remaining, int attempted) {
        if (remaining < 0 || remaining > 24 || attempted < 0 || attempted > 5)
            throw new IllegalArgumentException("Unsupported Shrine allocation");
        return Math.max(0, remaining - attempted);
    }
}

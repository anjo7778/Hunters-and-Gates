package com.huntersandgates.test;

/** Ordinary-input decision for a disposable rail customer waiting on the
 * existing generated platform. It cannot recover a fall or create a path. */
public final class NativePlatformWait {
    public static final double DEAD_BAND = .25, MAX_RETURN_DISTANCE = 4;
    private static final double HALF_WIDTH = .3;

    public record Point(double x, double y, double z) {
        private boolean valid() {
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                    && Math.abs(x) < Integer.MAX_VALUE - 2d && Math.abs(y) < Integer.MAX_VALUE - 2d
                    && Math.abs(z) < Integer.MAX_VALUE - 2d;
        }
    }
    @FunctionalInterface public interface Footing {
        /** True only for an already loaded, actual native platform cell. */
        boolean platform(int x, int y, int z);
    }
    public enum Decision {
        WAITING, RETURNING, INVALID_POSITION, AIRBORNE, DIFFERENT_HEIGHT, TOO_FAR, UNSAFE_FOOTING;
        public boolean forward() { return this == RETURNING; }
    }

    private NativePlatformWait() {}

    public static Decision decide(Point player, Point waiting, boolean grounded, Footing footing) {
        if (!player.valid() || !waiting.valid()) return Decision.INVALID_POSITION;
        if (!grounded) return Decision.AIRBORNE;
        if (Math.abs(player.y - waiting.y) > .25) return Decision.DIFFERENT_HEIGHT;
        double distance = Math.hypot(waiting.x - player.x, waiting.z - player.z);
        if (distance > MAX_RETURN_DISTANCE) return Decision.TOO_FAR;
        int floor = (int)Math.floor(waiting.y) - 1;
        // Conservatively check the complete rectangle containing the short
        // swept player footprint, including both ends. Do not infer support
        // across a gap or inspect any cells beyond this finite local area.
        int minX = (int)Math.floor(Math.min(player.x, waiting.x) - HALF_WIDTH);
        int maxX = (int)Math.floor(Math.max(player.x, waiting.x) + HALF_WIDTH);
        int minZ = (int)Math.floor(Math.min(player.z, waiting.z) - HALF_WIDTH);
        int maxZ = (int)Math.floor(Math.max(player.z, waiting.z) + HALF_WIDTH);
        for (int x = minX; x <= maxX; x++)
            for (int z = minZ; z <= maxZ; z++)
                if (!footing.platform(x, floor, z)) return Decision.UNSAFE_FOOTING;
        return distance <= DEAD_BAND ? Decision.WAITING : Decision.RETURNING;
    }
}

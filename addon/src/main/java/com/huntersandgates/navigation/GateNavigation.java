package com.huntersandgates.navigation;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** A disclosed native destination and its presentation state, never a Gate permit or reservation. */
public final class GateNavigation {
    public static final int MAX_COORDINATE = 30_000_000;
    public static final int MAX_DIMENSION_LENGTH = 160;
    private static final Pattern DIMENSION = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final String[] DIRECTIONS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    public enum Status { NONE, REGISTERED, LAST_KNOWN, PREPARING, ENTERED, CLEARED, UNAVAILABLE }

    public record Target(UUID gate, String dimension, int x, int y, int z) {
        public Target {
            Objects.requireNonNull(gate, "Gate identity");
            requireDimension(dimension);
            if (Math.abs((long) x) > MAX_COORDINATE || Math.abs((long) y) > MAX_COORDINATE
                    || Math.abs((long) z) > MAX_COORDINATE)
                throw new IllegalArgumentException("Gate destination outside world bounds");
        }
    }

    public record View(boolean enabled, Status status, Target target) {
        public View {
            Objects.requireNonNull(status, "Gate navigation status");
            if (status == Status.NONE && target != null)
                throw new IllegalArgumentException("An empty assignment cannot have a destination");
            if ((status == Status.REGISTERED || status == Status.LAST_KNOWN) && target == null)
                throw new IllegalArgumentException("Guidance requires an observed destination");
        }
        public static View empty(boolean enabled) { return new View(enabled, Status.NONE, null); }
    }

    public record Guidance(long blocks, String cardinal, double relativeYaw, int elevation) {}

    private GateNavigation() {}

    public static String requireDimension(String dimension) {
        if (dimension == null || dimension.length() > MAX_DIMENSION_LENGTH || !DIMENSION.matcher(dimension).matches())
            throw new IllegalArgumentException("Invalid navigation dimension");
        return dimension;
    }

    /** Distances and arrows are meaningful only for a currently tracked target in the same dimension. */
    public static boolean canGuide(View view, String dimension) {
        return view != null && view.enabled() && view.target() != null
                && (view.status() == Status.REGISTERED || view.status() == Status.LAST_KNOWN)
                && view.target().dimension().equals(dimension);
    }

    /** Minecraft yaw is zero to the south and increases towards the west. Distance is horizontal blocks. */
    public static Guidance guidance(Target target, double playerX, double playerY, double playerZ, float yaw) {
        Objects.requireNonNull(target, "Gate destination");
        if (!Double.isFinite(playerX) || !Double.isFinite(playerY) || !Double.isFinite(playerZ) || !Float.isFinite(yaw))
            throw new IllegalArgumentException("Non-finite navigation position");
        double dx = target.x() - playerX, dz = target.z() - playerZ;
        double distance = Math.hypot(dx, dz);
        double bearing = Math.toDegrees(Math.atan2(-dx, dz));
        int direction = Math.floorMod((int) Math.floor((bearing + 22.5) / 45.0), DIRECTIONS.length);
        double relative = ((bearing - yaw) % 360.0 + 540.0) % 360.0 - 180.0;
        long elevation = Math.round(target.y() - playerY);
        int boundedElevation = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, elevation));
        return new Guidance(Math.round(distance), distance < 0.5 ? "Here" : DIRECTIONS[direction],
                distance < 0.5 ? 0.0 : relative, boundedElevation);
    }
}

package com.huntersandgates.families.sans;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/** Server-tick choreography only. Native lease, collision, damage and animation remain the caller's responsibility. */
public final class SansJudgmentTimeline {
    public static final int DURATION = 240, COMMAND_LEAD = 10, FLIGHT = 5;
    public static final int LIFT_START = 8, LIFT_END = 29, BLASTER_SUMMON = 154,
            BLASTER_FIRE = 170, AUTONOMOUS_FIRE = 197, FINAL_COMMAND = 209;
    public static final double SURFACE_RANGE = 12, FLOATING_RANGE = 8;
    public enum Direction { LEFT, RIGHT, UP, DOWN }
    public enum Phase { SEIZE, HOLD, COMMAND, THROW, IMPACT, BLASTER_SUMMON, BLASTER_FIRE, AUTONOMOUS_FIRE, RECOVERY, COMPLETE }
    public record Strike(int index, Direction direction, int command) {
        public int launch() { return command + COMMAND_LEAD; }
        public int impact() { return launch() + FLIGHT; }
    }
    private static final List<Direction> DIRECTIONS = List.of(Direction.LEFT, Direction.RIGHT, Direction.UP,
            Direction.DOWN, Direction.LEFT, Direction.RIGHT);
    private static final List<Strike> STRIKES = IntStream.range(0, DIRECTIONS.size())
            .mapToObj(i -> new Strike(i, DIRECTIONS.get(i), (int)Math.round((.14 + i * .081) * DURATION))).toList();
    private static final Strike FINALE = new Strike(6, Direction.DOWN, FINAL_COMMAND);
    private SansJudgmentTimeline() {}
    public static List<Strike> strikes() { return STRIKES; }
    public static Strike finale() { return FINALE; }
    public static Optional<Strike> activeStrike(int tick) {
        if (tick < 0 || tick >= DURATION) return Optional.empty();
        return java.util.stream.Stream.concat(STRIKES.stream(), java.util.stream.Stream.of(FINALE))
                .filter(s -> tick >= s.command() && tick <= s.impact()).findFirst();
    }
    public static Phase phase(int tick) {
        if (tick >= DURATION) return Phase.COMPLETE;
        if (tick < LIFT_END) return Phase.SEIZE;
        var strike = activeStrike(tick);
        if (strike.isPresent()) {
            var s = strike.get();
            if (tick < s.launch()) return Phase.COMMAND;
            if (tick < s.impact()) return Phase.THROW;
            return Phase.IMPACT;
        }
        if (tick > FINALE.impact()) return Phase.RECOVERY;
        if (tick >= AUTONOMOUS_FIRE) return Phase.AUTONOMOUS_FIRE;
        if (tick >= BLASTER_FIRE) return Phase.BLASTER_FIRE;
        if (tick >= BLASTER_SUMMON) return Phase.BLASTER_SUMMON;
        return Phase.HOLD;
    }
    /** Smooth fraction of the finite throw, never advances before the command lead. */
    public static double travel(Strike strike, int tick) {
        if (tick <= strike.launch()) return 0;
        if (tick >= strike.impact()) return 1;
        double t = (double)(tick - strike.launch()) / FLIGHT;
        return t * t * (3 - 2 * t);
    }
    public record Point(double x, double y, double z) {
        public Point {
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z))
                throw new IllegalArgumentException("Nonfinite Judgment point");
        }
        public Point add(Point p) { return new Point(x + p.x, y + p.y, z + p.z); }
        public Point subtract(Point p) { return new Point(x - p.x, y - p.y, z - p.z); }
        public Point scale(double f) { return new Point(x * f, y * f, z * f); }
        public double dot(Point p) { return x * p.x + y * p.y + z * p.z; }
    }
    /** Freeze one target-centered vertical plane once per paid cast; no later camera or aim changes. */
    public static final class Plane {
        private final Point origin, right, normal;
        public Plane(Point origin, double headingRadians) {
            if (origin == null || !Double.isFinite(headingRadians)) throw new IllegalArgumentException("Invalid plane");
            this.origin = origin;
            right = new Point(Math.cos(headingRadians), 0, -Math.sin(headingRadians));
            normal = new Point(Math.sin(headingRadians), 0, Math.cos(headingRadians));
        }
        public Point project(Point point) { return point.subtract(normal.scale(point.subtract(origin).dot(normal))); }
        public Point direction(Direction direction) {
            return switch (direction) {
                case LEFT -> right.scale(-1);
                case RIGHT -> right;
                case UP -> new Point(0, 1, 0);
                case DOWN -> new Point(0, -1, 0);
            };
        }
        /** A surface hit must come from the native swept-body query, not client aim or a center ray.
         * Empty means a confirmed clear surface-search interval; unloaded/unknown must abort before calling.
         * A close obstruction stops the throw rather than reversing it. The returned point is only a plan. */
        public Point destination(Point from, Direction direction, java.util.OptionalDouble surfaceDistance, double clearance) {
            if (!Double.isFinite(clearance) || clearance < 0 || clearance > SURFACE_RANGE)
                throw new IllegalArgumentException("Invalid clearance");
            double range = FLOATING_RANGE;
            if (surfaceDistance.isPresent()) {
                range = surfaceDistance.getAsDouble();
                if (!Double.isFinite(range) || range < 0 || range > SURFACE_RANGE)
                    throw new IllegalArgumentException("Invalid surface distance");
            }
            return project(project(from).add(direction(direction).scale(Math.max(0, range - clearance))));
        }
    }
}

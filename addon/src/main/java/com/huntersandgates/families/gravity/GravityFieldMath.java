package com.huntersandgates.families.gravity;

import java.util.List;
import java.util.Objects;

/** Bounded force law adapted from the lead's preserved experimental Gravity draft. */
public final class GravityFieldMath {
    public static final double MAX_ACCELERATION = .25;
    public static final double MAX_SPEED = 1.1;
    public static final double MAX_LIFT = 3;
    public enum Axis { ATTRACT, REPEL, LIFT, SLAM }

    public record Point(double x, double y, double z) {
        public static final Point ZERO = new Point(0, 0, 0);
        public Point {
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z))
                throw new IllegalArgumentException("Non-finite gravity vector");
        }
        public double length() { return Math.hypot(Math.hypot(x, y), z); }
        public Point scale(double amount) { return new Point(x * amount, y * amount, z * amount); }
        public Point plus(Point other) { return new Point(x + other.x, y + other.y, z + other.z); }
        public Point clamp(double maximum) {
            if (!Double.isFinite(maximum) || maximum < 0)
                throw new IllegalArgumentException("Invalid gravity budget");
            double length = length();
            return length > maximum ? scale(maximum / length) : this;
        }
    }

    private GravityFieldMath() {}

    /** A malformed native resistance attribute denies force instead of poisoning the simulation. */
    public static double nativeResistance(double value) {
        return Double.isFinite(value) ? Math.max(0, Math.min(1, value)) : 1;
    }

    /** Relative position is target minus anchor; full native resistance prevents every axis. */
    public static Point force(Point relative, Axis axis, double strength, double resistance,
                              double rise, double maximumRise) {
        Objects.requireNonNull(relative);
        Objects.requireNonNull(axis);
        if (!Double.isFinite(strength) || strength < 0 || strength > MAX_ACCELERATION
                || !Double.isFinite(resistance) || resistance < 0 || resistance > 1
                || !Double.isFinite(rise) || !Double.isFinite(maximumRise)
                || maximumRise < 0 || maximumRise > MAX_LIFT)
            throw new IllegalArgumentException("Unsafe gravity force bounds");
        double power = strength * (1 - resistance);
        if (power == 0) return Point.ZERO;
        if (axis == Axis.LIFT)
            return new Point(0, Math.min(power, Math.max(0, maximumRise - rise)), 0);
        if (axis == Axis.SLAM) return new Point(0, -power, 0);
        double distance = relative.length();
        if (distance < .15) return Point.ZERO;
        double sign = axis == Axis.REPEL ? 1 : -1;
        var result = new Point(relative.x * sign / distance,
                         Math.max(-.6, Math.min(.6, relative.y * sign / distance)),
                         relative.z * sign / distance).scale(power).clamp(MAX_ACCELERATION);
        return result.y() > 0 ? new Point(result.x(), Math.min(result.y(), Math.max(0, maximumRise - rise)), result.z()) : result;
    }

    /** Every admitted field shares a final speed ceiling even after repeated role changes. */
    public static Point velocity(Point existing, Point acceleration) {
        return existing.plus(acceleration.clamp(MAX_ACCELERATION)).clamp(MAX_SPEED);
    }

    public static Point anchor(int index, int count, Point aim) {
        if ((count != 1 && count != 3) || index < 0 || index >= count)
            throw new IllegalArgumentException("Gravity supports one or three anchors");
        if (count == 1) return Point.ZERO;
        double length = Math.hypot(aim.x, aim.z);
        double x = length < 1e-8 ? 0 : aim.x / length;
        double z = length < 1e-8 ? 1 : aim.z / length;
        return switch (index) {
            case 0 -> new Point(-z * 2, 0, x * 2);
            case 1 -> new Point(z * 2, 0, -x * 2);
            default -> new Point(0, 1.5, 0);
        };
    }

    /** One nearest field per target; equal distances preserve stable anchor ordering. */
    public static int nearest(Point target, List<Point> anchors) {
        if (anchors.size() != 1 && anchors.size() != 3)
            throw new IllegalArgumentException("Invalid gravity anchor allocation");
        int result = 0;
        double distance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < anchors.size(); i++) {
            Point a = anchors.get(i);
            double next = new Point(target.x - a.x, target.y - a.y, target.z - a.z).length();
            if (next < distance) { distance = next; result = i; }
        }
        return result;
    }
}

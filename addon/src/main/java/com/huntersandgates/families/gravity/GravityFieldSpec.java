package com.huntersandgates.families.gravity;

import com.huntersandgates.platform.PowerCatalog;
import java.util.Set;

/** Pure, typed validation of the reviewed Gravity configurations. */
public record GravityFieldSpec(String mode, int nodes, int duration, int charge,
                               double range, double radius, double strength, double damage) {
    public static final Set<String> MODES = Set.of("lift", "slam", "conjunction", "singularity", "sovereign");
    public static GravityFieldSpec read(PowerCatalog.Step step) {
        var mode = step.parameters().get("mode");
        if (mode == null || !mode.isJsonPrimitive() || !mode.getAsJsonPrimitive().isString())
            throw new IllegalArgumentException("Gravity needs a typed mode");
        String name = mode.getAsString();
        if (!MODES.contains(name)) throw new IllegalArgumentException("Unsupported gravity mode");
        int nodes = integer(step, "node_count", 1, 3);
        int duration = integer(step, "duration_ticks", 40, 420);
        int charge = integer(step, "charge_ticks", 1, 40);
        double range = number(step, "range", 4, 24);
        double radius = number(step, "radius", 1, 6);
        double strength = number(step, "strength", .01, GravityFieldMath.MAX_ACCELERATION);
        double damage = number(step, "damage", 0, 8);
        boolean multiple = name.equals("conjunction") || name.equals("sovereign");
        boolean damaging = name.equals("slam") || name.equals("singularity");
        if (nodes != (multiple ? 3 : 1) || duration < charge + 30 || radius > range
                || damaging && damage <= 0 || !damaging && damage != 0)
            throw new IllegalArgumentException("Inconsistent gravity allocation or outcome");
        return new GravityFieldSpec(name, nodes, duration, charge, range, radius, strength, damage);
    }
    private static int integer(PowerCatalog.Step step, String key, int low, int high) {
        double result = number(step, key, low, high);
        if (result != Math.rint(result)) throw new IllegalArgumentException("Fractional gravity bound: " + key);
        return (int) result;
    }
    private static double number(PowerCatalog.Step step, String key, double low, double high) {
        var value = step.parameters().get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new IllegalArgumentException("Missing numeric gravity bound: " + key);
        double result = value.getAsDouble();
        if (!Double.isFinite(result) || result < low || result > high)
            throw new IllegalArgumentException("Unsafe gravity bound: " + key);
        return result;
    }
}

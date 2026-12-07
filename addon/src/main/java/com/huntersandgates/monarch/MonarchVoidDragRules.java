package com.huntersandgates.monarch;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Single-impulse spatial drag allowance, owned only by the original paid field. */
public final class MonarchVoidDragRules {
    public static final int LIMIT = 3;
    public static final double MIN_TRAVEL = 2;
    public static final double MIN_HORIZONTAL_SPEED_SQUARED = .0025;
    private final Set<UUID> spent = new HashSet<>();

    public int remaining() { return LIMIT - spent.size(); }

    public double quote(UUID target, double travelled, double horizontalSpeedSquared, double resistance) {
        if (target == null || spent.contains(target) || remaining() <= 0
                || !Double.isFinite(travelled) || travelled < MIN_TRAVEL
                || !Double.isFinite(horizontalSpeedSquared) || horizontalSpeedSquared < MIN_HORIZONTAL_SPEED_SQUARED
                || !Double.isFinite(resistance)) return 0;
        return .6 * (1 - Math.max(0, Math.min(1, resistance)));
    }

    public boolean commit(UUID target, double travelled, double horizontalSpeedSquared, double resistance) {
        return quote(target, travelled, horizontalSpeedSquared, resistance) > 0 && spent.add(target);
    }
}

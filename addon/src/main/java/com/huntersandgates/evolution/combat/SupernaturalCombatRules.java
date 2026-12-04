package com.huntersandgates.evolution.combat;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

/** Finite physical budgets used by real paid constructs and the original domain owner. */
public final class SupernaturalCombatRules {
    private static final Set<String> MATERIAL_PROJECTILES = Set.of(
            "fire", "ice", "water", "wind", "lightning", "earth", "crystal", "plasma", "spirit_arsenal");
    public record Clash(float firstRemaining, float secondRemaining, float spentFromEach, double shockImpulse) {}
    private SupernaturalCombatRules() {}

    public static boolean clashCompatible(String first, String second) {
        return first != null && second != null && MATERIAL_PROJECTILES.contains(first) && MATERIAL_PROJECTILES.contains(second);
    }

    /** Both attacks lose the same finite contact budget; their payments are never repeated. */
    public static Optional<Clash> clash(String firstFamily, String secondFamily, float first, float second) {
        if (!clashCompatible(firstFamily, secondFamily) || !Float.isFinite(first) || !Float.isFinite(second)
                || first <= 0 || second <= 0 || first > 1024 || second > 1024) return Optional.empty();
        float consumed = Math.min(first, second);
        return Optional.of(new Clash(first - consumed, second - consumed, consumed, Math.min(.6, consumed / 32.0)));
    }

    /** Closest simultaneous contact within one already-clipped server-tick trajectory. */
    public static OptionalDouble contact(double rx, double ry, double rz, double vx, double vy, double vz, double radius) {
        double r2 = rx * rx + ry * ry + rz * rz, v2 = vx * vx + vy * vy + vz * vz;
        if (!Double.isFinite(r2) || !Double.isFinite(v2) || !Double.isFinite(radius)
                || r2 > 4096 || v2 < 1e-9 || v2 > 256 || radius <= 0 || radius > 2) return OptionalDouble.empty();
        double time = Math.max(0, Math.min(1, -(rx * vx + ry * vy + rz * vz) / v2));
        double x = rx + vx * time, y = ry + vy * time, z = rz + vz * time;
        return x * x + y * y + z * z <= radius * radius ? OptionalDouble.of(time) : OptionalDouble.empty();
    }

    public static boolean opposingDomains(String first, String second) {
        return "fire".equals(first) && "ice".equals(second) || "ice".equals(first) && "fire".equals(second);
    }

    /** A contested overlap consumes output locally, leaving the original duration and outside area intact. */
    public static double domainRemainder(double strength, double opposition) {
        if (!Double.isFinite(strength) || !Double.isFinite(opposition) || strength <= 0 || opposition < 0)
            return 0;
        return Math.max(0, Math.min(1, (strength - opposition) / strength));
    }

    /** Awareness and an active hostile encounter are checked by the native adapter before this calculation. */
    public static boolean pressureOvercomes(double strength, double resistance, double resolve, int nearbyAllies) {
        return Double.isFinite(strength) && Double.isFinite(resistance) && Double.isFinite(resolve)
                && strength > 0 && resistance > 0 && resolve >= 0 && resolve <= 1
                && nearbyAllies >= 0 && nearbyAllies <= 7
                && strength >= resistance * (2 + resolve + nearbyAllies * .25);
    }

    public static boolean limitBreak(double healthFraction, double realEnemyDamageFraction, long elapsedTicks,
                                     int earnedMastery, boolean recovering) {
        return Double.isFinite(healthFraction) && Double.isFinite(realEnemyDamageFraction)
                && healthFraction > 0 && healthFraction <= .3 && realEnemyDamageFraction >= .2
                && elapsedTicks >= 0 && elapsedTicks <= 100 && earnedMastery >= 3 && earnedMastery <= 5 && !recovering;
    }
}

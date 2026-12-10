package com.huntersandgates.society;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Earned progress for an authenticated NPC sovereign. This is neither the
 * player's System nor Hunter Society's bounded native mastery level. The
 * owning growth record supplies already-consumed, server-observed outcomes.
 */
public record NpcMonarchProgress(String identity, long level, long progress) {
    public static final long UNITS_PER_LEVEL = 100;
    public static final NpcMonarchProgress NONE = new NpcMonarchProgress("", 0, 0);
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]{0,79}");

    public NpcMonarchProgress {
        Objects.requireNonNull(identity, "identity");
        if (identity.isEmpty()) {
            if (level != 0 || progress != 0) throw new IllegalArgumentException("Unbound Monarch progress");
        } else if (!ID.matcher(identity).matches() || level < 1 || progress < 0
                || progress >= UNITS_PER_LEVEL || level == Long.MAX_VALUE && progress != 0) {
            throw new IllegalArgumentException("Invalid NPC Monarch progress");
        }
    }

    public static NpcMonarchProgress begin(String identity) {
        if (identity == null || identity.isEmpty()) throw new IllegalArgumentException("Missing Monarch identity");
        return new NpcMonarchProgress(identity, 1, 0);
    }

    public boolean bound() { return !identity.isEmpty(); }

    public boolean authenticates(String verifiedIdentity) {
        return bound() && identity.equals(verifiedIdentity);
    }

    /** Constant work even for a large validated award; arithmetic never wraps. */
    public NpcMonarchProgress earn(long units) {
        if (units < 0) throw new IllegalArgumentException("Negative Monarch progression");
        if (!bound() || units == 0 || level == Long.MAX_VALUE) return this;
        long remainder = progress + units % UNITS_PER_LEVEL;
        long gained = units / UNITS_PER_LEVEL + remainder / UNITS_PER_LEVEL;
        if (gained >= Long.MAX_VALUE - level)
            return new NpcMonarchProgress(identity, Long.MAX_VALUE, 0);
        return new NpcMonarchProgress(identity, level + gained, remainder % UNITS_PER_LEVEL);
    }

    /**
     * Provisional linear raw-power growth: each earned level adds two percent
     * of the character's own human baseline, with no player-stat input. Native
     * equipment, mastery, injury and combat-resource rules still apply later.
     */
    public long project(long baseline) {
        if (baseline < 0) throw new IllegalArgumentException("Negative power baseline");
        if (!bound() || level == 1 || baseline == 0) return baseline;
        long levels = level - 1;
        long whole = multiply(baseline, levels / 50);
        long remainder = levels % 50;
        // Both products below are bounded by the original nonnegative baseline.
        long fraction = baseline / 50 * remainder + baseline % 50 * remainder / 50;
        return add(add(baseline, whole), fraction);
    }

    private static long multiply(long a, long b) {
        return b != 0 && a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
    }

    private static long add(long a, long b) {
        return b > Long.MAX_VALUE - a ? Long.MAX_VALUE : a + b;
    }
}

package com.huntersandgates.monarch;

import java.util.LinkedHashMap;
import java.util.Set;
import java.util.UUID;

/** Finite, expiring impact receipts belonging to one paid Rebuke. This is not a saved resource. */
public final class IronDefenseRules {
    public static final int MAX_AGGRESSORS = 4;
    public static final int COUNTER_TICKS = 60;
    public static final int SECONDARY_TARGETS = 2;
    public static final double CAST_IMPACT = 9;
    public static final double TARGET_IMPACT = 6;
    public static final double PROTECTION_RANGE = 4;
    public static final double COUNTER_RANGE = 5;
    public static final double BREACH_RANGE = 3;
    private record Impact(double amount, long until) {}
    private final LinkedHashMap<UUID, Impact> impacts = new LinkedHashMap<>();
    private double credited;
    private long observedTick = -1;

    /** Credit only an actual reduction already debited from the original thirty-six-point defense reserve. */
    public double prevented(UUID aggressor, long tick, double prevented) {
        if (!advance(tick) || aggressor == null || !Double.isFinite(prevented) || prevented <= 0) return 0;
        var previous = impacts.get(aggressor);
        if (previous == null && impacts.size() >= MAX_AGGRESSORS) return 0;
        double held = previous == null ? 0 : previous.amount();
        double added = Math.min(prevented * .25, Math.min(CAST_IMPACT - credited, TARGET_IMPACT - held));
        if (added <= 0) return 0;
        credited += added;
        impacts.put(aggressor, new Impact(held + added, tick > Long.MAX_VALUE - COUNTER_TICKS ? Long.MAX_VALUE : tick + COUNTER_TICKS));
        return added;
    }

    public double consume(UUID aggressor, long tick) {
        if (!advance(tick) || aggressor == null) return 0;
        var impact = impacts.remove(aggressor);
        return impact == null ? 0 : impact.amount();
    }

    /** Read-only readiness: inspecting an impact cannot consume, renew or recreate it. */
    public boolean available(UUID aggressor,long tick){
        var impact=impacts.get(aggressor);
        return tick>=0&&tick>=observedTick&&impact!=null&&tick<impact.until()&&impact.amount()>0;
    }

    public void tick(long tick) { advance(tick); }
    public void forget(UUID aggressor) { impacts.remove(aggressor); }
    public Set<UUID> aggressors() { return Set.copyOf(impacts.keySet()); }
    public void clear() { impacts.clear(); }
    public double credited() { return credited; }

    private boolean advance(long tick) {
        if (tick < 0 || tick < observedTick) { impacts.clear(); return false; }
        observedTick = tick;
        impacts.values().removeIf(impact -> tick >= impact.until());
        return true;
    }

    public static float protection(float incoming, double remainingReserve) {
        if (!Float.isFinite(incoming) || incoming <= 0 || !Double.isFinite(remainingReserve) || remainingReserve <= 0) return 0;
        return (float) Math.min(remainingReserve, incoming * .35);
    }

    public static boolean interposed(double ownerToAllySquared, double attackerToOwnerSquared,
                                     double attackerToAllySquared, boolean bodyIntersectsRay) {
        return Double.isFinite(ownerToAllySquared) && Double.isFinite(attackerToOwnerSquared)
                && Double.isFinite(attackerToAllySquared) && ownerToAllySquared > .01
                && ownerToAllySquared <= PROTECTION_RANGE * PROTECTION_RANGE
                && attackerToOwnerSquared >= 0 && attackerToOwnerSquared < attackerToAllySquared
                && bodyIntersectsRay;
    }

    public static double counterForce(double impact) {
        return !Double.isFinite(impact) || impact <= 0 ? 0 : Math.min(.8, .2 + impact * .1);
    }

    public static double breachBudget(double impact) {
        return !Double.isFinite(impact) || impact <= 0 ? 0 : Math.min(TARGET_IMPACT, impact);
    }
}

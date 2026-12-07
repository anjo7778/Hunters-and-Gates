package com.huntersandgates.monarch;

import java.util.Arrays;

/** Finite allowances belonging to one original paid cohort, with no saved progression or resource ownership. */
public final class MonarchArmyAuthorityRules {
    public static final int PULSE = 20;
    public static final double EXCHANGE_RANGE = 6, LEASH = 12, BODY_ATTACK_RANGE = 10;
    private final boolean complete;
    private final long admitted, until;
    private final int pulseLimit;
    private final long[] lastPulse;
    private final int[] pulses;
    private final boolean[] cleaved;
    private boolean exchangedOwner, exchangedMember, interposed, closed;

    public MonarchArmyAuthorityRules(boolean complete, int members, long admitted, int duration) {
        if (members < 1 || members > 6 || admitted < 0 || duration < 1 || duration > 1200 || admitted > Long.MAX_VALUE - duration)
            throw new IllegalArgumentException("Invalid finite army Authority allowance");
        this.complete = complete; this.admitted = admitted; until = admitted + duration;
        long first = admitted + (PULSE - admitted % PULSE) % PULSE;
        pulseLimit = first < until ? (int) ((until - 1 - first) / PULSE + 1) : 0;
        lastPulse = new long[members]; Arrays.fill(lastPulse, -PULSE);
        pulses = new int[members]; cleaved = new boolean[members];
    }

    /** Staggering redistributes each member's existing strike opportunities, never adds an attack or catches up missed ticks. */
    public boolean pulse(int member, long now, boolean stagger, boolean ordinaryPulse) {
        if (closed || member < 0 || member >= pulses.length || now < admitted || now >= until
                || pulses[member] >= pulseLimit || now < lastPulse[member] || now - lastPulse[member] < PULSE
                || !(stagger ? now % PULSE == member * 6 % PULSE : ordinaryPulse)) return false;
        lastPulse[member] = now; pulses[member]++; return true;
    }
    public boolean ownerExchange() {
        if (closed || exchangedOwner) return false;
        exchangedOwner = true; return true;
    }
    public boolean memberExchange() {
        if (closed || !complete || exchangedMember) return false;
        exchangedMember = true; return true;
    }
    public boolean cleave(int member) {
        if (closed || !complete || member < 0 || member >= cleaved.length || cleaved[member]) return false;
        cleaved[member] = true; return true;
    }
    public boolean interpose() {
        if (closed || !complete || interposed) return false;
        interposed = true; return true;
    }
    public boolean ownerExchangeReady() { return !closed && !exchangedOwner; }
    public boolean memberExchangeReady() { return !closed && complete && !exchangedMember; }
    public boolean cleaveReady(int member) { return !closed && complete && member >= 0 && member < cleaved.length && !cleaved[member]; }
    public boolean interpositionReady() { return !closed && complete && !interposed; }
    public int pulseCount(int member) { return member >= 0 && member < pulses.length ? pulses[member] : 0; }
    public boolean currentPulse(int member, long tick) { return !closed && member >= 0 && member < lastPulse.length && pulses[member] > 0 && lastPulse[member] == tick; }
    public int pulseLimit() { return pulseLimit; }
    public void close() { closed = true; }

    public static float redirect(float incoming, float availableHealth) {
        return !Float.isFinite(incoming) || !Float.isFinite(availableHealth) || incoming <= 0 || availableHealth <= 0
                ? 0 : Math.min(4, Math.min(incoming * .5f, availableHealth));
    }
    public static float confirmed(float quoted, float before, float after) {
        return !Float.isFinite(quoted) || !Float.isFinite(before) || !Float.isFinite(after)
                || quoted <= 0 || before < 0 || after < 0 ? 0 : Math.min(quoted, Math.max(0, before - after));
    }
}

package com.huntersandgates.bestiary;

import java.util.Objects;
import java.util.UUID;

/**
 * Server-owned, transient melee attack lifecycle for future custom monster entities.
 * No damage, entity spawning or native SLR rewards are owned by this class.
 * The entity adapter must call tick on the server, then validate range, line of
 * sight, hostility and damage ownership before consuming a one-shot impact.
 * Cancel on removal/unload; never deserialize an in-flight strike.
 */
public final class MonsterAttackCycle {
    public enum Phase { IDLE, WINDUP, STRIKE, RECOVERY, COOLDOWN }

    public record Profile(int windupTicks, int recoveryTicks, int cooldownTicks) {
        public Profile {
            if (windupTicks < 1 || windupTicks > 100
                    || recoveryTicks < 1 || recoveryTicks > 100
                    || cooldownTicks < 1 || cooldownTicks > 200) {
                throw new IllegalArgumentException("Unbounded or invalid monster attack timing");
            }
        }

        public int duration() {
            return windupTicks + 1 + recoveryTicks;
        }
    }

    /** Target is present only during the current attack. Impact is issued once by tick. */
    public record Frame(Phase phase, UUID target, long startTick, boolean impact) {}

    private final Profile profile;
    private UUID target;
    private long startTick = -1;
    private long nextAttackTick;
    private long lastTick = -1;
    private boolean impactConsumed;

    public MonsterAttackCycle(Profile profile) {
        this.profile = Objects.requireNonNull(profile);
    }

    public Profile profile() {
        return profile;
    }

    private void checkTick(long tick) {
        // Minecraft game times are nonnegative; reserve room for bounded additions.
        if (tick < 0 || tick < lastTick || tick > Long.MAX_VALUE - 1000) {
            throw new IllegalArgumentException("Invalid or nonmonotonic server tick");
        }
        lastTick = tick;
    }

    public boolean begin(long tick, UUID victim) {
        checkTick(tick);
        Objects.requireNonNull(victim);
        if (target != null || tick < nextAttackTick) return false;
        target = victim;
        startTick = tick;
        impactConsumed = false;
        nextAttackTick = tick + profile.duration() + profile.cooldownTicks();
        return true;
    }

    public Frame tick(long tick, boolean targetValid) {
        checkTick(tick);
        if (target == null) return idle(tick);
        if (!targetValid) {
            cancelCurrent(tick);
            return idle(tick);
        }
        long age = tick - startTick;
        if (age >= profile.duration()) {
            clear();
            return idle(tick);
        }
        if (age < profile.windupTicks()) return frame(Phase.WINDUP, false);
        if (age == profile.windupTicks()) {
            boolean hit = !impactConsumed;
            impactConsumed = true;
            return frame(Phase.STRIKE, hit);
        }
        // Skipping the exact impact tick never causes a delayed or replayed hit.
        impactConsumed = true;
        return frame(Phase.RECOVERY, false);
    }

    public void cancel(long tick) {
        checkTick(tick);
        cancelCurrent(tick);
    }

    private void cancelCurrent(long tick) {
        if (target == null) return;
        nextAttackTick = Math.max(nextAttackTick, tick + profile.cooldownTicks());
        clear();
    }

    private void clear() {
        target = null;
        startTick = -1;
        impactConsumed = true;
    }

    private Frame idle(long tick) {
        return new Frame(tick < nextAttackTick ? Phase.COOLDOWN : Phase.IDLE, null, -1, false);
    }

    private Frame frame(Phase phase, boolean hit) {
        return new Frame(phase, target, startTick, hit);
    }
}

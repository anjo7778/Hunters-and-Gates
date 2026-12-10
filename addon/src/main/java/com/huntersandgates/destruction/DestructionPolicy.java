package com.huntersandgates.destruction;

import java.util.Objects;

/** Saved world policy. Even Unrestricted retains finite server-work limits. */
public record DestructionPolicy(Mode mode, boolean players, boolean npcs, boolean monsters,
                                boolean playerProperty, boolean automaticPublicRepairs,
                                int perTickMutations, int perTickInspections, long repairDelayTicks) {
    public enum Mode { OFF, VISUAL, LIMITED, REALISTIC, UNRESTRICTED }
    public enum Source { PLAYER, NPC, MONSTER }
    public static final int MAX_MUTATIONS = 256, MAX_INSPECTIONS = 4096;
    public static final long MAX_REPAIR_DELAY = 24_000L * 365;

    public DestructionPolicy {
        Objects.requireNonNull(mode, "mode");
        if (perTickMutations < 2 || perTickMutations > MAX_MUTATIONS
                || perTickInspections < perTickMutations || perTickInspections > MAX_INSPECTIONS
                || repairDelayTicks < 0 || repairDelayTicks > MAX_REPAIR_DELAY)
            throw new IllegalArgumentException("Invalid destruction work limits");
    }
    /** Existing saves and development fixtures need an explicit owner opt-in. */
    public static DestructionPolicy defaults() {
        return new DestructionPolicy(Mode.OFF, true, true, true, false, true, 64, 512, 24_000);
    }
    public boolean physical() { return mode != Mode.OFF && mode != Mode.VISUAL; }
    public boolean admits(Source source) {
        Objects.requireNonNull(source, "source");
        return mode != Mode.OFF && switch (source) {
            case PLAYER -> players; case NPC -> npcs; case MONSTER -> monsters;
        };
    }
    public DestructionPolicy withMode(Mode next) {
        return new DestructionPolicy(next, players, npcs, monsters, playerProperty, automaticPublicRepairs,
                perTickMutations, perTickInspections, repairDelayTicks);
    }
    public DestructionPolicy withSources(boolean player, boolean npc, boolean monster) {
        return new DestructionPolicy(mode, player, npc, monster, playerProperty, automaticPublicRepairs,
                perTickMutations, perTickInspections, repairDelayTicks);
    }
    public DestructionPolicy withPlayerProperty(boolean enabled) {
        return new DestructionPolicy(mode, players, npcs, monsters, enabled, automaticPublicRepairs,
                perTickMutations, perTickInspections, repairDelayTicks);
    }
    public DestructionPolicy withAutomaticPublicRepairs(boolean enabled) {
        return new DestructionPolicy(mode, players, npcs, monsters, playerProperty, enabled,
                perTickMutations, perTickInspections, repairDelayTicks);
    }
    public DestructionPolicy withBudgets(int mutations, int inspections) {
        return new DestructionPolicy(mode, players, npcs, monsters, playerProperty, automaticPublicRepairs,
                mutations, inspections, repairDelayTicks);
    }
    public DestructionPolicy withRepairDelay(long ticks) {
        return new DestructionPolicy(mode, players, npcs, monsters, playerProperty, automaticPublicRepairs,
                perTickMutations, perTickInspections, ticks);
    }
}

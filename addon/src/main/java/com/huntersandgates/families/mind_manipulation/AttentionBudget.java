package com.huntersandgates.families.mind_manipulation;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Temporary cognitive attention, never saved mastery, XP, mana or an identity owner. */
public final class AttentionBudget {
    private final Set<UUID> seen = new HashSet<>();
    private final Set<UUID> active = new HashSet<>();
    private int remaining;

    public AttentionBudget(int allocations) {
        if (allocations < 1 || allocations > 6) throw new IllegalArgumentException("Unbounded attention");
        remaining = allocations;
    }
    public boolean mayEngage(UUID target) { return target != null && remaining > 0 && active.size() < 3 && !seen.contains(target); }
    public boolean engage(UUID target) {
        if (!mayEngage(target)) return false;
        remaining--; seen.add(target); active.add(target); return true;
    }
    public void release(UUID target) { active.remove(target); }
    public int remaining() { return remaining; }
    public int active() { return active.size(); }
}

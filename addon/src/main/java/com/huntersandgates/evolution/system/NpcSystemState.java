package com.huntersandgates.evolution.system;

import java.util.Objects;
import java.util.UUID;

/** Server-domain NPC System state. No player identity, native XP, items or rewards are mutated here. */
public record NpcSystemState(UUID hunter, UUID awakening, Selection selection, long sequence,
                             Counters observed, Quest quest) {
    public enum Selection { NONE, TRAINING, RAID, SUPPORT }
    public enum Status { ACTIVE, READY, SETTLED, ABANDONED }
    public record Policy(boolean enabled, int chancePerMillion) {
        public Policy {
            if (chancePerMillion < 0 || chancePerMillion > 1_000_000)
                throw new IllegalArgumentException("Invalid System rarity");
        }
        public static Policy disabled() { return new Policy(false, 0); }
    }
    /** Monotonic, already committed activity totals supplied by the original native owner. */
    public record Counters(long training, long raidWins, long support) {
        public Counters {
            if (training < 0 || raidWins < 0 || support < 0) throw new IllegalArgumentException("Negative activity total");
        }
        public boolean precedes(Counters next) {
            return training <= next.training && raidWins <= next.raidWins && support <= next.support;
        }
        long forSelection(Selection selection) {
            return switch (selection) {
                case TRAINING -> training;
                case RAID -> raidWins;
                case SUPPORT -> support;
                case NONE -> throw new IllegalArgumentException("No System quest");
            };
        }
    }
    /** Reward intent identity is the owner plus quest serial. The native owner must settle it durably. */
    public record RewardKey(UUID hunter, long serial) {
        public RewardKey { Objects.requireNonNull(hunter); if (serial < 1) throw new IllegalArgumentException("Invalid reward key"); }
    }
    public record Quest(long serial, long startTotal, int target, int earned, Status status) {
        public Quest {
            Objects.requireNonNull(status);
            if (serial < 1 || startTotal < 0 || target < 1 || target > 10_000 || earned < 0 || earned > target
                    || status == Status.ACTIVE && earned == target
                    || (status == Status.READY || status == Status.SETTLED) && earned != target)
                throw new IllegalArgumentException("Invalid System quest");
        }
    }
    public NpcSystemState {
        Objects.requireNonNull(hunter); Objects.requireNonNull(awakening);
        Objects.requireNonNull(selection); Objects.requireNonNull(observed);
        if (sequence < 0 || selection == Selection.NONE && (sequence != 0 || quest != null)
                || (quest == null) != (sequence == 0) || quest != null && (quest.serial() != sequence || quest.target() != targetFor(selection)
                    || quest.startTotal() > observed.forSelection(selection)
                    || quest.earned() > observed.forSelection(selection) - quest.startTotal()))
            throw new IllegalArgumentException("Inconsistent System owner or quest");
    }
    /** Only call once, for a verified original awakening. Persist even NONE; never reroll an existing decision. */
    public static NpcSystemState select(UUID hunter, UUID awakening, long worldSalt, Policy policy, Counters baseline) {
        return select(hunter, awakening, worldSalt, policy, baseline, true);
    }
    /** Runtime adapters may select only from supported native quest producers. */
    public static NpcSystemState select(UUID hunter, UUID awakening, long worldSalt, Policy policy,
                                        Counters baseline, boolean supportAvailable) {
        Objects.requireNonNull(policy);
        long draw = mix(worldSalt ^ mix(hunter.getMostSignificantBits()) ^ Long.rotateLeft(mix(hunter.getLeastSignificantBits()), 23)
                ^ mix(awakening.getMostSignificantBits()) ^ Long.rotateLeft(mix(awakening.getLeastSignificantBits()), 41));
        Selection chosen = Selection.NONE;
        if (policy.enabled() && Long.remainderUnsigned(draw, 1_000_000L) < policy.chancePerMillion())
            chosen = Selection.values()[1 + (int) Long.remainderUnsigned(mix(draw ^ 0x35c98f27a6bd1123L), supportAvailable ? 3 : 2)];
        return new NpcSystemState(hunter, awakening, chosen, 0, baseline, null);
    }
    /** Selection is permanent; policy merely suspends future activity and access. */
    public NpcSystemState issue(Policy policy, Counters baseline) {
        Objects.requireNonNull(policy); Objects.requireNonNull(baseline);
        if (!observed.precedes(baseline)) throw new IllegalArgumentException("Native activity rollback");
        if (!policy.enabled() || selection == Selection.NONE || quest != null && (quest.status() == Status.ACTIVE || quest.status() == Status.READY))
            return this;
        long next = Math.addExact(sequence, 1);
        int target = targetFor(selection);
        return new NpcSystemState(hunter, awakening, selection, next, baseline,
                new Quest(next, baseline.forSelection(selection), target, 0, Status.ACTIVE));
    }
    /** No elapsed-time awards. Disabled periods consume checkpoints without banking quest credit. */
    public NpcSystemState observe(Policy policy, Counters next) {
        Objects.requireNonNull(policy); Objects.requireNonNull(next);
        if (!observed.precedes(next)) throw new IllegalArgumentException("Native activity rollback");
        if (observed.equals(next)) return this;
        Quest updated = quest;
        if (quest != null && quest.status() == Status.ACTIVE && policy.enabled()) {
            long delta = next.forSelection(selection) - observed.forSelection(selection);
            int earned = quest.earned() + (int) Math.min(delta, quest.target() - quest.earned());
            updated = new Quest(sequence, quest.startTotal(), quest.target(), earned,
                    earned == quest.target() ? Status.READY : Status.ACTIVE);
        }
        return new NpcSystemState(hunter, awakening, selection, sequence, next, updated);
    }
    public RewardKey pendingReward(Policy policy) {
        Objects.requireNonNull(policy);
        return policy.enabled() && quest != null && quest.status() == Status.READY ? new RewardKey(hunter, sequence) : null;
    }
    /** Acknowledgment ONLY after an external idempotent native reward transaction has committed this exact key. */
    public NpcSystemState acknowledgeCommitted(RewardKey key) {
        Objects.requireNonNull(key);
        if (!hunter.equals(key.hunter()) || quest == null || key.serial() != sequence
                || quest.status() != Status.READY && quest.status() != Status.SETTLED)
            throw new IllegalArgumentException("Foreign or unearned reward receipt");
        if (quest.status() == Status.SETTLED) return this;
        return new NpcSystemState(hunter, awakening, selection, sequence, observed,
                new Quest(sequence, quest.startTotal(), quest.target(), quest.earned(), Status.SETTLED));
    }
    /** READY rewards cannot be abandoned while their external transaction may be unresolved. */
    public NpcSystemState abandonActive() {
        if (quest == null || quest.status() != Status.ACTIVE) return this;
        return new NpcSystemState(hunter, awakening, selection, sequence, observed,
                new Quest(sequence, quest.startTotal(), quest.target(), quest.earned(), Status.ABANDONED));
    }
    private static int targetFor(Selection selection) {
        return switch (selection) { case TRAINING -> 8; case RAID -> 3; case SUPPORT -> 5; case NONE -> throw new IllegalArgumentException("No System quest"); };
    }
    private static long mix(long x) {
        x = (x ^ (x >>> 30)) * 0xbf58476d1ce4e5b9L;
        x = (x ^ (x >>> 27)) * 0x94d049bb133111ebL;
        return x ^ (x >>> 31);
    }
}

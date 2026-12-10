package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** Temporary entity metadata; an empty policy pool must not discard its ceiling or cooldowns. */
public record NativePowerMigration(NativePowerState powers, HumanRank previousPotential,
                                   Unassigned unassigned) {
    public NativePowerMigration {
        if ((powers == null) == (unassigned == null)) {
            throw new IllegalArgumentException("Migration needs exactly one assigned or unassigned form");
        }
    }

    public NativePowerMigration(NativePowerState powers, HumanRank previousPotential) {
        this(Objects.requireNonNull(powers, "powers"), previousPotential, null);
    }

    public static NativePowerMigration unassigned(UUID hunterId, Map<String, Long> readyAt,
                                                   HumanRank previousPotential) {
        return new NativePowerMigration(null, previousPotential, new Unassigned(hunterId, readyAt));
    }

    public UUID hunterId() { return powers == null ? unassigned.hunterId() : powers.hunterId(); }
    public boolean hasFamily() { return powers != null; }

    public NativePowerMigration withFamily(String familyId) {
        if (hasFamily()) throw new IllegalStateException("A captured family cannot be replaced");
        // This key indexes class-compatible cooldown storage. Binding a native
        // class must not create an independently earned family portfolio.
        return new NativePowerMigration(new NativePowerState(unassigned.hunterId(), familyId,
                0, unassigned.readyAt(),com.huntersandgates.policy.PowerMastery.BEGINNER), previousPotential);
    }

    public NativePowerMigration withoutPreviousPotential() {
        return previousPotential == null ? this : new NativePowerMigration(powers, null, unassigned);
    }

    public record Unassigned(UUID hunterId, Map<String, Long> readyAt) {
        private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]{0,79}");

        public Unassigned {
            Objects.requireNonNull(hunterId, "hunterId");
            if (readyAt == null || readyAt.size() > NativePowerState.MAX_COOLDOWNS) {
                throw new IllegalArgumentException("Invalid pending power deadlines");
            }
            var copy = new LinkedHashMap<String, Long>();
            readyAt.forEach((id, until) -> {
                if (id == null || !ID.matcher(id).matches() || until == null || until < 0) {
                    throw new IllegalArgumentException("Invalid pending ability deadline");
                }
                copy.put(id, until);
            });
            readyAt = Map.copyOf(copy);
        }
    }

    /** Capture remaining duration once; pending saves already use the persistent overworld clock. */
    static long overworldDeadline(long deadline, long sourceNow, long overworldNow) {
        if (deadline < 0 || sourceNow < 0 || overworldNow < 0) {
            throw new IllegalArgumentException("Invalid legacy cooldown clock");
        }
        if (deadline <= sourceNow) return 0;
        long remaining = deadline - sourceNow;
        return overworldNow > Long.MAX_VALUE - remaining ? Long.MAX_VALUE : overworldNow + remaining;
    }
}

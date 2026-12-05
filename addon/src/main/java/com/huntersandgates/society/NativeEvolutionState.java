package com.huntersandgates.society;

import java.math.BigInteger;
import java.util.Objects;

/** Optional versioned continuation inside the existing native growth owner. */
public record NativeEvolutionState(EvolutionProgress progress, int efficiencyPermille,
                                   int initialNativeLevel, long initialAwakeningPower,
                                   long initialPowerCeiling, long initialCombatPower,
                                   NativeMedicalSupportReceipt medicalSupport) {
    /** Existing actors retain the absent source receipt until an actual appointment commits. */
    public NativeEvolutionState(EvolutionProgress progress, int efficiencyPermille,
                                int initialNativeLevel, long initialAwakeningPower,
                                long initialPowerCeiling, long initialCombatPower) {
        this(progress, efficiencyPermille, initialNativeLevel, initialAwakeningPower,
                initialPowerCeiling, initialCombatPower, null);
    }
    public NativeEvolutionState {
        Objects.requireNonNull(progress, "progress");
        if (efficiencyPermille < 1 || efficiencyPermille > 10_000
                || initialNativeLevel < 1 || initialNativeLevel > 100
                || progress.level().compareTo(BigInteger.valueOf(initialNativeLevel)) < 0
                || initialAwakeningPower <= 0 || initialPowerCeiling < initialAwakeningPower
                || initialCombatPower <= 0 || progress.level().bitLength() > 12_000
                || progress.xp().bitLength() > 12_000) {
            throw new IllegalArgumentException("Invalid native evolution baseline");
        }
    }

    public static NativeEvolutionState migrate(int level, long xp, int aptitude,
                                               long awakeningPower, long powerCeiling, long combatPower) {
        if (aptitude < 1 || aptitude > 100) throw new IllegalArgumentException("Invalid native aptitude");
        // The pinned native learning formula is 0.85 + potential / 250.
        // Freeze its exact rational equivalent; legacy rank potential is not used.
        return new NativeEvolutionState(EvolutionProgress.fromNative(level, xp), 850 + 4 * aptitude,
                level, awakeningPower, powerCeiling, combatPower);
    }

    public NativeEvolutionState award(long rawAmount) {
        return new NativeEvolutionState(progress.award(rawAmount, efficiencyPermille), efficiencyPermille,
                initialNativeLevel, initialAwakeningPower, initialPowerCeiling, initialCombatPower, medicalSupport);
    }

    /** Original professional-work cycles are monotonic; disabled appointments remain consumed. */
    NativeEvolutionState medicalSupport(NativeMedicalSupportReceipt receipt, boolean mayGrow) {
        Objects.requireNonNull(receipt);
        if (medicalSupport != null && (receipt.cycle() <= medicalSupport.cycle()
                || receipt.wound().equals(medicalSupport.wound()))) return this;
        return new NativeEvolutionState(mayGrow ? progress.award(receipt.rawXp(), efficiencyPermille) : progress,
                efficiencyPermille, initialNativeLevel, initialAwakeningPower, initialPowerCeiling,
                initialCombatPower, receipt);
    }

    public BigInteger exactAwakeningPower() { return scale(initialAwakeningPower); }
    public BigInteger exactPowerCeiling() { return scale(initialPowerCeiling); }
    public long projectedAwakeningPower() { return finiteNative(exactAwakeningPower()); }
    public long projectedPowerCeiling() { return finiteNative(exactPowerCeiling()); }

    private BigInteger scale(long baseline) {
        return BigInteger.valueOf(baseline).multiply(progress.level())
                .divide(BigInteger.valueOf(initialNativeLevel));
    }

    private static long finiteNative(BigInteger exact) {
        return exact.min(BigInteger.valueOf(Long.MAX_VALUE)).longValueExact();
    }
}

package com.huntersandgates.society;

import java.math.BigInteger;
import java.util.Objects;

/** Optional versioned continuation inside the existing native growth owner. */
public record NativeEvolutionState(EvolutionProgress progress, int efficiencyPermille,
                                   int initialNativeLevel, long initialAwakeningPower,
                                   long initialPowerCeiling, long initialCombatPower,
                                   NativeMedicalSupportReceipt medicalSupport,
                                   NativeDisciplineTalents talents,
                                   NativeLocalLogisticsReceipt localLogistics,
                                   NativeGateSurveys scouting) {
    /** Existing copies do not invent a historical survey archive. */
    public NativeEvolutionState(EvolutionProgress progress, int efficiencyPermille,
                                int initialNativeLevel, long initialAwakeningPower,
                                long initialPowerCeiling, long initialCombatPower,
                                NativeMedicalSupportReceipt medicalSupport, NativeDisciplineTalents talents,
                                NativeLocalLogisticsReceipt localLogistics) {
        this(progress, efficiencyPermille, initialNativeLevel, initialAwakeningPower,
                initialPowerCeiling, initialCombatPower, medicalSupport, talents, localLogistics, null);
    }
    /** Existing continuation callers acquire no logistics receipt merely by copying or loading. */
    public NativeEvolutionState(EvolutionProgress progress, int efficiencyPermille,
                                int initialNativeLevel, long initialAwakeningPower,
                                long initialPowerCeiling, long initialCombatPower,
                                NativeMedicalSupportReceipt medicalSupport, NativeDisciplineTalents talents) {
        this(progress, efficiencyPermille, initialNativeLevel, initialAwakeningPower,
                initialPowerCeiling, initialCombatPower, medicalSupport, talents, null);
    }
    /** Existing actors retain the absent source receipt until an actual appointment commits. */
    public NativeEvolutionState(EvolutionProgress progress, int efficiencyPermille,
                                int initialNativeLevel, long initialAwakeningPower,
                                long initialPowerCeiling, long initialCombatPower) {
        this(progress, efficiencyPermille, initialNativeLevel, initialAwakeningPower,
                initialPowerCeiling, initialCombatPower, null, null);
    }
    /** Existing medical saves acquire no new talent state merely by loading. */
    public NativeEvolutionState(EvolutionProgress progress, int efficiencyPermille,
                                int initialNativeLevel, long initialAwakeningPower,
                                long initialPowerCeiling, long initialCombatPower,
                                NativeMedicalSupportReceipt medicalSupport) {
        this(progress, efficiencyPermille, initialNativeLevel, initialAwakeningPower,
                initialPowerCeiling, initialCombatPower, medicalSupport, null);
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
                initialNativeLevel, initialAwakeningPower, initialPowerCeiling, initialCombatPower, medicalSupport, talents, localLogistics, scouting);
    }

    NativeEvolutionState awardLesson(long rawAmount, NativePaidLessonReceipt receipt, boolean useTalents) {
        if (!useTalents) return award(rawAmount);
        var learning = talents == null ? NativeDisciplineTalents.enroll(receipt.hunter()) : talents;
        return new NativeEvolutionState(progress.award(rawAmount, learning.efficiency(efficiencyPermille, receipt.discipline())),
                efficiencyPermille, initialNativeLevel, initialAwakeningPower, initialPowerCeiling,
                initialCombatPower, medicalSupport, learning, localLogistics, scouting);
    }

    NativeEvolutionState completedLesson(NativePaidLessonReceipt receipt, boolean mayImprove) {
        if (talents == null) return this;
        var learning = talents.completedLesson(receipt, mayImprove);
        return learning == talents ? this : new NativeEvolutionState(progress, efficiencyPermille,
                initialNativeLevel, initialAwakeningPower, initialPowerCeiling, initialCombatPower, medicalSupport, learning, localLogistics, scouting);
    }

    /** The real bout improves future discipline learning only; it never issues an XP award. */
    NativeEvolutionState completedSparring(NativeSparringReceipt receipt, boolean mayImprove) {
        Objects.requireNonNull(receipt);
        var learning = talents == null ? NativeDisciplineTalents.enroll(receipt.hunter()) : talents;
        var next = learning.completedSparring(receipt, mayImprove);
        return next == talents ? this : new NativeEvolutionState(progress, efficiencyPermille,
                initialNativeLevel, initialAwakeningPower, initialPowerCeiling, initialCombatPower,
                medicalSupport, next, localLogistics, scouting);
    }

    /** Original professional-work cycles are monotonic; disabled appointments remain consumed. */
    NativeEvolutionState medicalSupport(NativeMedicalSupportReceipt receipt, boolean mayGrow) {
        return medicalSupport(receipt, mayGrow, false);
    }

    NativeEvolutionState medicalSupport(NativeMedicalSupportReceipt receipt, boolean mayGrow, boolean useTalents) {
        Objects.requireNonNull(receipt);
        if (medicalSupport != null && (receipt.cycle() <= medicalSupport.cycle()
                || receipt.wound().equals(medicalSupport.wound()))) return this;
        var learning = talents;
        if (mayGrow && useTalents && learning == null) learning = NativeDisciplineTalents.enroll(receipt.hunter());
        int efficiency = mayGrow && useTalents
                ? learning.efficiency(efficiencyPermille, NativeDisciplineTalents.Discipline.HEALING) : efficiencyPermille;
        // The actual appointment receives its one existing award using the previous efficiency.
        var nextProgress = mayGrow ? progress.award(receipt.rawXp(), efficiency) : progress;
        if (learning != null) learning = learning.completedMedical(receipt, mayGrow && useTalents);
        return new NativeEvolutionState(nextProgress,
                efficiencyPermille, initialNativeLevel, initialAwakeningPower, initialPowerCeiling,
                initialCombatPower, receipt, learning, localLogistics, scouting);
    }

    /** Fresh committed local work only. Paused completions are terminal and never banked. */
    NativeEvolutionState localLogistics(NativeLocalLogisticsReceipt receipt, boolean mayGrow) {
        Objects.requireNonNull(receipt);
        if (localLogistics != null && (receipt.cycle() <= localLogistics.cycle()
                || receipt.previousWorkCycle() < localLogistics.cycle()
                || receipt.collectedTick() < localLogistics.collectedTick()
                || receipt.event().equals(localLogistics.event()))) return this;
        var next = mayGrow ? progress.award(receipt.rawXp(), efficiencyPermille) : progress;
        return new NativeEvolutionState(next, efficiencyPermille, initialNativeLevel, initialAwakeningPower,
                initialPowerCeiling, initialCombatPower, medicalSupport, talents, receipt, scouting);
    }

    /** Current native work records a distinct Gate once; disabled work remains consumed. */
    NativeEvolutionState surveyedGate(NativeGateSurveyReceipt receipt, boolean mayGrow) {
        Objects.requireNonNull(receipt);
        var observations = scouting == null ? NativeGateSurveys.first(receipt) : scouting.observe(receipt);
        if (observations == scouting) return this;
        boolean first = scouting == null || !scouting.contains(receipt.gate());
        var next = mayGrow && first ? progress.award(NativeGateSurveyReceipt.RAW_XP, efficiencyPermille) : progress;
        return new NativeEvolutionState(next, efficiencyPermille, initialNativeLevel, initialAwakeningPower,
                initialPowerCeiling, initialCombatPower, medicalSupport, talents, localLogistics, observations);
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

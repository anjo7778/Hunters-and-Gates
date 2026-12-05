package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthLedger.Curve;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.util.EnumMap;
import java.util.Objects;
import java.util.UUID;

/**
 * Private extension of an existing Hunter Society profile. Native cumulative
 * outcomes and authenticated support work are its producers; it creates no
 * parallel XP balance, activity counters or timer.
 * Persist this entire value alongside its native profile before exposing it.
 */
public record NativeGrowthState(UUID hunterId, NpcGrowthProfile growth, Curve curve,
                                long baseAwakeningPower, long basePowerCeiling,
                                int nativeMasteryPotential, long trainingSessions,
                                long raids, long wins, long lastEvaluationCycle,
                                long sequence, NativeEvolutionState evolution) {
    private static final int OUTCOME_BUDGET = 64;
    private static final long EVALUATION_INTERVAL = 7;
    private static final Curve INITIAL_CURVE = initialCurve();
    private static final long POTENTIAL_SALT = 0x6c4f762d681d3e27L;
    private static final long TRAINING_SALT = 0x119e0b2d50349e4fL;
    private static final long RAID_SALT = 0x7a36d29b21489563L;

    /** Schema-1/source compatibility; legacy worlds retain the original rules. */
    public NativeGrowthState(UUID hunterId, NpcGrowthProfile growth, Curve curve,
                             long baseAwakeningPower, long basePowerCeiling,
                             int nativeMasteryPotential, long trainingSessions,
                             long raids, long wins, long lastEvaluationCycle, long sequence) {
        this(hunterId, growth, curve, baseAwakeningPower, basePowerCeiling,
                nativeMasteryPotential, trainingSessions, raids, wins, lastEvaluationCycle, sequence, null);
    }

    public NativeGrowthState {
        Objects.requireNonNull(hunterId, "hunterId");
        Objects.requireNonNull(growth, "growth");
        Objects.requireNonNull(curve, "curve");
        if (baseAwakeningPower <= 0 || basePowerCeiling < baseAwakeningPower
                || nativeMasteryPotential < 1 || nativeMasteryPotential > 100
                || lastEvaluationCycle < 0 || sequence < 0) {
            throw new IllegalArgumentException("Invalid native hunter growth baseline");
        }
        validateCounters(trainingSessions, raids, wins);
        if (evolution != null && evolution.medicalSupport() != null
                && !hunterId.equals(evolution.medicalSupport().hunter()))
            throw new IllegalArgumentException("Medical support belongs to another native Hunter");
        if (evolution != null && evolution.localLogistics() != null
                && !hunterId.equals(evolution.localLogistics().hunter()))
            throw new IllegalArgumentException("Local delivery belongs to another native Hunter");
        if (evolution != null && evolution.scouting() != null
                && !hunterId.equals(evolution.scouting().hunter()))
            throw new IllegalArgumentException("Gate surveys belong to another native Hunter");
        if (evolution != null && evolution.talents() != null) {
            if (!hunterId.equals(evolution.talents().hunter()))
                throw new IllegalArgumentException("Discipline talents belong to another native Hunter");
            var lesson = evolution.talents().lastLesson();
            if (lesson != null && lesson.trainingSessions() > trainingSessions)
                throw new IllegalArgumentException("Talent lesson exceeds the original native training checkpoint");
        }
        // Reuse the ledger's saved-profile/curve invariant without creating a
        // second ledger or copying any native XP, ownership or identity state.
        new NpcGrowthLedger.Entry(hunterId, growth, curve, sequence);
    }

    /**
     * Called once for a verified native identity. Existing native counters become
     * checkpoints, so installing this extension awards no historical growth.
     * The caller must restore an existing extension instead of enrolling again.
     */
    public static NativeGrowthState enroll(UUID id, HumanRank start, long innate, long cap,
                                           int mastery, long sessions, long raids,
                                           long wins, long cycle) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(start, "start");
        HumanRank rolled = potential(id);
        HumanRank absolute = start.ordinal() >= rolled.ordinal() ? start : rolled;
        HumanRank unlocked = HumanRank.values()[Math.min(start.ordinal() + 1, absolute.ordinal())];
        return new NativeGrowthState(id, NpcGrowthProfile.awaken(start, unlocked, absolute),
                INITIAL_CURVE, innate, cap, mastery, sessions, raids, wins, cycle, 0);
    }

    /**
     * One-time migration before any earned growth: adopt a published entity's
     * previous hidden ceiling, floored by its real native starting strength.
     * The power profile records completion of this binding. Later entity tags
     * can never replace an already persisted character's ceiling.
     */
    public NativeGrowthState inheritInitialPotential(HumanRank previous) {
        Objects.requireNonNull(previous, "previous");
        if (evolution != null) return this;
        if (sequence != 0 || growth.currentRank() != growth.awakeningRank()
                || growth.trainingProgress() != 0) return this;
        HumanRank start = growth.awakeningRank();
        HumanRank absolute = previous.ordinal() < start.ordinal() ? start : previous;
        HumanRank unlocked = HumanRank.values()[Math.min(start.ordinal() + 1, absolute.ordinal())];
        return with(NpcGrowthProfile.awaken(start, unlocked, absolute), trainingSessions,
                raids, wins, lastEvaluationCycle, sequence);
    }

    /**
     * Observe native totals on their owning server thread. A rollback is ignored;
     * inconsistent totals fail before any state changes. Up to 64 outcomes earn
     * growth per call. When several outcomes were missed, their historical order
     * is unavailable: consume wins first, then losses, then training. Each win
     * consumes one raid. The supplied gate rank describes only the latest native
     * raid: earlier aggregate raids can earn training but cannot reawaken using
     * that later raid's difficulty. The last raid remains identifiable when a
     * backlog spans several calls.
     *
     * Disabled growth discards the complete backlog in constant time, so death
     * or retirement cannot bank rewards for a later revival. Sequence exhaustion
     * behaves the same way. No elapsed-world-time or wall-clock award is made.
     * Gate ranks are native E=1 through S=6, extended gates 7..9, or 0 if unknown.
     */
    public NativeGrowthState observe(long sessions, long observedRaids, long observedWins,
                                     int gateRank, boolean mayGrow) {
        return observe(sessions, observedRaids, observedWins, gateRank, mayGrow, true);
    }

    /**
     * Reawakening permission is independent of earned human rank growth. When
     * disabled, outcomes at a locked ceiling are still consumed and cannot
     * be replayed as eligible reawakening events later.
     */
    public NativeGrowthState observe(long sessions, long observedRaids, long observedWins,
                                     int gateRank, boolean mayGrow, boolean mayReawaken) {
        validateCounters(sessions, observedRaids, observedWins);
        if (gateRank < 0 || gateRank > 9) throw new IllegalArgumentException("Invalid native gate rank");
        if (sessions < trainingSessions || observedRaids < raids || observedWins < wins) return this;
        long newTraining = sessions - trainingSessions;
        long newRaids = observedRaids - raids;
        long newWins = observedWins - wins;
        if (newWins > newRaids) throw new IllegalArgumentException("Native wins exceed new raid outcomes");
        if (newTraining == 0 && newRaids == 0) return this;
        // Continued XP is accepted only by the actual native award callback.
        // A reconciliation pass consumes missed outcomes without inventing XP.
        if (evolution != null) return discard(sessions, observedRaids, observedWins);
        if (!mayGrow || sequence == Long.MAX_VALUE) {
            return discard(sessions, observedRaids, observedWins);
        }

        long consumedTraining = trainingSessions;
        long consumedRaids = raids;
        long consumedWins = wins;
        long nextSequence = sequence;
        NpcGrowthProfile nextGrowth = growth;
        for (int remaining = OUTCOME_BUDGET; remaining > 0; remaining--) {
            if (nextSequence == Long.MAX_VALUE) {
                return with(nextGrowth, consumedTraining, consumedRaids, consumedWins,
                        lastEvaluationCycle, nextSequence).discard(sessions, observedRaids, observedWins);
            }
            boolean raid;
            long units;
            if (consumedWins < observedWins) {
                consumedWins++;
                consumedRaids++;
                raid = true;
                units = 24;
            } else if (consumedRaids < observedRaids) {
                consumedRaids++;
                raid = true;
                units = 16;
            } else if (consumedTraining < sessions) {
                consumedTraining++;
                raid = false;
                units = 4;
            } else {
                break;
            }
            nextSequence++;
            if (units > curve.maxTrainingAward()) {
                throw new IllegalArgumentException("Native growth award exceeds the frozen curve limit");
            }
            boolean locked = nextGrowth.currentRank() == nextGrowth.unlockedCeiling()
                    && nextGrowth.unlockedCeiling() != nextGrowth.potentialCeiling();
            boolean eligible = !raid || (consumedRaids == observedRaids
                    && gateRank >= Math.min(nextGrowth.currentRank().ordinal() + 1, 6));
            if (mayReawaken && locked && eligible && awakens(nextSequence, raid)) {
                // A reawakening event unlocks capacity only. Its training award
                // is discarded; later native outcomes must earn the next rank.
                nextGrowth = nextGrowth.unlockCapacity();
            } else {
                nextGrowth = nextGrowth.train(units, curve::threshold);
            }
        }
        return with(nextGrowth, consumedTraining, consumedRaids, consumedWins,
                lastEvaluationCycle, nextSequence);
    }

    /**
     * Routine evaluation respects an eligible low-profile Hunter's choice only
     * for a bounded interval. Explicit authoritative reassess() is unchanged.
     */
    public NativeGrowthState routineReassess(long cycle, boolean lowProfilePreference) {
        if (cycle < 0) throw new IllegalArgumentException("Negative native evaluation cycle");
        if (com.huntersandgates.immersion.RankConcealmentPolicy.suppresses(
                growth,lowProfilePreference,lastEvaluationCycle,cycle)) return this;
        return reassess(cycle);
    }

    /** Refresh public registration after seven native simulation cycles. */
    public NativeGrowthState reassess(long cycle) {
        if (cycle < 0) throw new IllegalArgumentException("Negative native evaluation cycle");
        if (cycle < lastEvaluationCycle || cycle - lastEvaluationCycle < EVALUATION_INTERVAL) return this;
        return with(growth.reassess(), trainingSessions, raids, wins, cycle, sequence);
    }

    public long projectedAwakeningPower() {
        return evolution == null ? scale(baseAwakeningPower) : evolution.projectedAwakeningPower();
    }

    public long projectedPowerCeiling() {
        return evolution == null ? scale(basePowerCeiling) : evolution.projectedPowerCeiling();
    }

    /**
     * Explicit opt-in migration at a settled native profile. Exact earned XP and
     * currently projected strength are retained; the old frozen curve, private
     * potential and rank history remain archived in this same owner.
     */
    public NativeGrowthState enableEvolution(int nativeLevel, long nativeXp, long nativeCombatPower,
                                             long sessions, long observedRaids, long observedWins) {
        if (evolution != null) return this;
        validateCounters(sessions, observedRaids, observedWins);
        if (sessions < trainingSessions || observedRaids < raids || observedWins < wins) {
            throw new IllegalArgumentException("Cannot migrate a regressed native profile");
        }
        var continuation = NativeEvolutionState.migrate(nativeLevel, nativeXp, nativeMasteryPotential,
                projectedAwakeningPower(), projectedPowerCeiling(), nativeCombatPower);
        return new NativeGrowthState(hunterId, growth, curve, baseAwakeningPower, basePowerCeiling,
                nativeMasteryPotential, sessions, observedRaids, observedWins, lastEvaluationCycle,
                sequence, continuation);
    }

    /**
     * One native activity outcome authorizes one committed XP award. There is no
     * elapsed-time award, arbitrary client award or player-level input. Duplicate
     * callbacks and counter rollback cannot replay it. Disabled/dead/retired
     * periods consume checkpoints without banking awards for later activation.
     */
    public NativeGrowthState awardEvolution(long rawAmount, long sessions, long observedRaids,
                                            long observedWins, boolean mayGrow) {
        return awardEvolution(rawAmount, sessions, observedRaids, observedWins, mayGrow, null, false);
    }

    NativeGrowthState awardEvolution(long rawAmount, long sessions, long observedRaids,
                                    long observedWins, boolean mayGrow,
                                    NativePaidLessonReceipt lesson, boolean useTalents) {
        if (evolution == null) throw new IllegalStateException("Evolution not migrated");
        if (rawAmount < 0) throw new IllegalArgumentException("Negative native XP award");
        validateCounters(sessions, observedRaids, observedWins);
        if (sessions < trainingSessions || observedRaids < raids || observedWins < wins) return this;
        long newRaids = observedRaids - raids;
        if (observedWins - wins > newRaids) throw new IllegalArgumentException("Invalid new raid wins");
        if (sessions == trainingSessions && newRaids == 0) return this;
        if (lesson != null && (!hunterId.equals(lesson.hunter()) || lesson.rawXp() != rawAmount
                || lesson.trainingSessions() != sessions)) throw new IllegalArgumentException("Mismatched native lesson source");
        boolean exactLesson = exactLesson(lesson, sessions, observedRaids, observedWins);
        var nextEvolution = !mayGrow || rawAmount == 0 ? evolution : exactLesson
                ? evolution.awardLesson(rawAmount, lesson, useTalents) : evolution.award(rawAmount);
        long consumed = saturatedAdd(sessions - trainingSessions, newRaids);
        return new NativeGrowthState(hunterId, growth, curve, baseAwakeningPower, basePowerCeiling,
                nativeMasteryPotential, sessions, observedRaids, observedWins, lastEvaluationCycle,
                saturatedAdd(sequence, consumed), nextEvolution);
    }

    boolean exactLesson(NativePaidLessonReceipt lesson, long sessions, long observedRaids, long observedWins) {
        return lesson != null && trainingSessions < Long.MAX_VALUE && sessions == trainingSessions + 1
                && lesson.trainingSessions() == sessions && lesson.hunter().equals(hunterId)
                && observedRaids == raids && observedWins == wins;
    }

    /** Completion can improve only after the actual original tuition, award and fatigue transaction. */
    NativeGrowthState completedLesson(NativePaidLessonReceipt receipt, boolean mayImprove) {
        if (!hunterId.equals(receipt.hunter())) throw new IllegalArgumentException("Foreign native lesson completion");
        if (evolution == null || receipt.trainingSessions() != trainingSessions) return this;
        var next = evolution.completedLesson(receipt, mayImprove);
        return next == evolution ? this : new NativeGrowthState(hunterId, growth, curve, baseAwakeningPower,
                basePowerCeiling, nativeMasteryPotential, trainingSessions, raids, wins, lastEvaluationCycle, sequence, next);
    }

    /** A private runtime completion authenticates the original paid match before reaching this value owner. */
    NativeGrowthState completedSparring(NativeSparringReceipt receipt, boolean mayImprove) {
        Objects.requireNonNull(receipt);
        if (!hunterId.equals(receipt.hunter())) throw new IllegalArgumentException("Foreign native sparring completion");
        if (evolution == null) return this;
        var next = evolution.completedSparring(receipt, mayImprove);
        return next == evolution ? this : new NativeGrowthState(hunterId, growth, curve, baseAwakeningPower,
                basePowerCeiling, nativeMasteryPotential, trainingSessions, raids, wins, lastEvaluationCycle, sequence, next);
    }

    /** The runtime adapter requires an actual committed treatment; this value never scans old work totals. */
    public NativeGrowthState medicalSupport(NativeMedicalSupportReceipt receipt, boolean mayGrow) {
        return medicalSupport(receipt, mayGrow, false);
    }

    NativeGrowthState medicalSupport(NativeMedicalSupportReceipt receipt, boolean mayGrow, boolean useTalents) {
        Objects.requireNonNull(receipt);
        if (!hunterId.equals(receipt.hunter())) throw new IllegalArgumentException("Foreign medical support receipt");
        if (evolution == null) return this;
        var next = evolution.medicalSupport(receipt, mayGrow, useTalents);
        if (next == evolution) return this;
        return new NativeGrowthState(hunterId, growth, curve, baseAwakeningPower, basePowerCeiling,
                nativeMasteryPotential, trainingSessions, raids, wins, lastEvaluationCycle, sequence, next);
    }

    /** No counter scan or enrollment: only a privately authenticated completed local delivery. */
    public NativeGrowthState localLogistics(NativeLocalLogisticsReceipt receipt, boolean mayGrow) {
        Objects.requireNonNull(receipt);
        if (!hunterId.equals(receipt.hunter())) throw new IllegalArgumentException("Foreign local delivery");
        if (evolution == null) return this;
        var next = evolution.localLogistics(receipt, mayGrow);
        return next == evolution ? this : new NativeGrowthState(hunterId, growth, curve, baseAwakeningPower,
                basePowerCeiling, nativeMasteryPotential, trainingSessions, raids, wins, lastEvaluationCycle,
                sequence, next);
    }

    /** Only the native inspection producer can authenticate the runtime completion. */
    public NativeGrowthState surveyedGate(NativeGateSurveyReceipt receipt, boolean mayGrow) {
        Objects.requireNonNull(receipt);
        if (!hunterId.equals(receipt.hunter())) throw new IllegalArgumentException("Foreign Gate survey");
        if (evolution == null) return this;
        var next = evolution.surveyedGate(receipt, mayGrow);
        return next == evolution ? this : new NativeGrowthState(hunterId, growth, curve, baseAwakeningPower,
                basePowerCeiling, nativeMasteryPotential, trainingSessions, raids, wins, lastEvaluationCycle,
                sequence, next);
    }

    /** Package-private settlement arithmetic; the canonical runtime owner requires a completed-quest capability. */
    NativeGrowthState completedSystemQuest() {
        if (evolution == null) throw new IllegalStateException("A System quest cannot adopt continued growth");
        return new NativeGrowthState(hunterId, growth, curve, baseAwakeningPower, basePowerCeiling,
                nativeMasteryPotential, trainingSessions, raids, wins, lastEvaluationCycle, sequence,
                evolution.award(NativeNpcSystemState.QUEST_RAW_XP));
    }

    /** Native Hunter Society exposes E..S; our private extension retains higher ranks. */
    public String nativeRegisteredRank() {
        HumanRank registered = growth.registeredRank();
        return registered.ordinal() > HumanRank.S.ordinal() ? "S" : registered.name();
    }

    private NativeGrowthState discard(long sessions, long observedRaids, long observedWins) {
        long discarded = saturatedAdd(sessions - trainingSessions, observedRaids - raids);
        return with(growth, sessions, observedRaids, observedWins, lastEvaluationCycle,
                saturatedAdd(sequence, discarded));
    }

    private NativeGrowthState with(NpcGrowthProfile next, long sessions, long raids,
                                    long wins, long cycle, long sequence) {
        return new NativeGrowthState(hunterId, next, curve, baseAwakeningPower,
                basePowerCeiling, nativeMasteryPotential, sessions, raids, wins, cycle, sequence, evolution);
    }

    private long scale(long original) {
        int bands = growth.currentRank().ordinal() - growth.awakeningRank().ordinal();
        return original > (Long.MAX_VALUE >> bands) ? Long.MAX_VALUE : original << bands;
    }

    private boolean awakens(long eventSequence, boolean raid) {
        long mixed = mix(identityBits(hunterId) ^ mix(eventSequence) ^ (raid ? RAID_SALT : TRAINING_SALT));
        return (mixed & (raid ? 127L : 511L)) == 0;
    }

    private static HumanRank potential(UUID id) {
        // One million equal buckets: E25%, D25%, C20%, B15%, A10%, S4%,
        // SS0.8%, SSS0.15%, EX0.04%, X0.01%. Raising to the starting rank
        // preserves existing strong native hunters and does not reroll them.
        long bucket = Long.remainderUnsigned(mix(identityBits(id) ^ POTENTIAL_SALT), 1_000_000);
        int[] cumulative = {250_000, 500_000, 700_000, 850_000, 950_000,
                990_000, 998_000, 999_500, 999_900, 1_000_000};
        for (int i = 0; i < cumulative.length; i++) {
            if (bucket < cumulative[i]) return HumanRank.values()[i];
        }
        throw new IllegalStateException("Potential bucket outside its distribution");
    }

    private static long identityBits(UUID id) {
        return mix(id.getMostSignificantBits()) ^ Long.rotateLeft(mix(id.getLeastSignificantBits()), 29);
    }

    /** Stable SplitMix64 finalizer; wrapping multiplication is intentional hashing. */
    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    private static long saturatedAdd(long left, long right) {
        return right > Long.MAX_VALUE - left ? Long.MAX_VALUE : left + right;
    }

    private static void validateCounters(long sessions, long raids, long wins) {
        if (sessions < 0 || raids < 0 || wins < 0 || wins > raids) {
            throw new IllegalArgumentException("Invalid native activity counters");
        }
    }

    private static Curve initialCurve() {
        var thresholds = new EnumMap<HumanRank, Long>(HumanRank.class);
        long threshold = 80;
        for (HumanRank rank : HumanRank.values()) {
            if (rank != HumanRank.X) {
                thresholds.put(rank, threshold);
                threshold *= 2;
            }
        }
        return new Curve("native-society-v1", thresholds, 100_000);
    }
}

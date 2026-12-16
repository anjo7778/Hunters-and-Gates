package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthLedger.Curve;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.util.EnumMap;
import java.util.Objects;
import java.util.UUID;

/**
 * Private extension of an existing Hunter Society profile. Native cumulative
 * outcomes are the only producer; this type owns neither native XP nor a timer.
 * Persist this entire value alongside its native profile before exposing it.
 */
public record NativeGrowthState(UUID hunterId, NpcGrowthProfile growth, Curve curve,
                                long baseAwakeningPower, long basePowerCeiling,
                                int nativeMasteryPotential, long trainingSessions,
                                long raids, long wins, long lastEvaluationCycle,
                                long sequence, BoundedNpcProgress boundedProgress) {
    public static final String LEGACY_RULES = "native-society-v1";
    public static final String BOUNDED_RULES = "native-society-v2-bounded";
    private static final int OUTCOME_BUDGET = 64;
    private static final long EVALUATION_INTERVAL = 7;
    private static final Curve INITIAL_CURVE = initialCurve();
    private static final long POTENTIAL_SALT = 0x6c4f762d681d3e27L;
    private static final long TRAINING_SALT = 0x119e0b2d50349e4fL;
    private static final long RAID_SALT = 0x7a36d29b21489563L;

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
        // Reuse the ledger's saved-profile/curve invariant without creating a
        // second ledger or copying any native XP, ownership or identity state.
        new NpcGrowthLedger.Entry(hunterId, growth, curve, sequence);
        if (curve.id().equals(BOUNDED_RULES)) {
            Objects.requireNonNull(boundedProgress, "boundedProgress");
            if (boundedProgress.deferredRaid() != 0 && boundedProgress.deferredRaid() <= raids)
                throw new IllegalArgumentException("Deferred raid already consumed");
            if (boundedProgress.closedTrainingThrough() != 0 && boundedProgress.closedTrainingThrough() <= trainingSessions)
                throw new IllegalArgumentException("Closed training range already consumed");
            int current = growth.currentRank().ordinal();
            int target = boundedProgress.rawGrowthTarget().ordinal();
            if (target < current || target > current + 1 || target > growth.unlockedCeiling().ordinal())
                throw new IllegalArgumentException("Invalid bounded growth target");
        } else if (boundedProgress != null) {
            throw new IllegalArgumentException("Bounded state requires explicitly adopted rules");
        }
    }

    /** The published constructor retains the exact legacy policy until explicit adoption. */
    public NativeGrowthState(UUID hunterId, NpcGrowthProfile growth, Curve curve,
                             long baseAwakeningPower, long basePowerCeiling,
                             int nativeMasteryPotential, long trainingSessions,
                             long raids, long wins, long lastEvaluationCycle, long sequence) {
        this(hunterId, growth, curve, baseAwakeningPower, basePowerCeiling, nativeMasteryPotential,
                trainingSessions, raids, wins, lastEvaluationCycle, sequence, null);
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
        if (sequence != 0 || growth.currentRank() != growth.awakeningRank()
                || growth.trainingProgress() != 0) return this;
        HumanRank start = growth.awakeningRank();
        HumanRank absolute = previous.ordinal() < start.ordinal() ? start : previous;
        HumanRank unlocked = HumanRank.values()[Math.min(start.ordinal() + 1, absolute.ordinal())];
        // Explicit world adoption is not an earned event. A delayed first
        // entity binding can still import its published ceiling at sequence 0;
        // the bounded target remains the unchanged current raw rank.
        return with(NpcGrowthProfile.awaken(start, unlocked, absolute), trainingSessions,
                raids, wins, lastEvaluationCycle, sequence);
    }

    public boolean bounded() { return boundedProgress != null; }

    /**
     * Explicit world-policy adoption. Preserve every earned band, private
     * ceiling, partial award, exact threshold and numerical baseline. Consume
     * already-existing native history once so it cannot earn new-policy rewards.
     * Counter regression postpones adoption without rewriting either record.
     */
    public NativeGrowthState adoptBounded(long sessions, long observedRaids, long observedWins) {
        validateCounters(sessions, observedRaids, observedWins);
        if (bounded()) return this;
        if (!curve.id().equals(LEGACY_RULES)) throw new IllegalArgumentException("Unknown adoption source");
        if (sessions < trainingSessions || observedRaids < raids || observedWins < wins) return this;
        if (observedWins - wins > observedRaids - raids)
            throw new IllegalArgumentException("Native wins exceed new raid outcomes");
        long consumed = saturatedAdd(sessions - trainingSessions, observedRaids - raids);
        return new NativeGrowthState(hunterId, growth,
                new Curve(BOUNDED_RULES, curve.thresholds(), curve.maxTrainingAward()),
                baseAwakeningPower, basePowerCeiling, nativeMasteryPotential,
                sessions, observedRaids, observedWins, lastEvaluationCycle,
                saturatedAdd(sequence, consumed), BoundedNpcProgress.adopt(growth));
    }

    /**
     * Observe native totals on their owning server thread. A rollback is ignored;
     * inconsistent totals fail before any state changes. Up to 64 outcomes earn
     * growth per call. When several outcomes were missed, their historical order
     * is unavailable: consume wins first, then losses, then training. Each win
     * consumes one raid. The supplied gate rank describes only the latest native
     * raid: earlier aggregate raids can earn training but cannot reawaken using
     * that later raid's difficulty. The last raid remains identifiable when a
     * backlog spans several calls. At a locked ceiling, checkpoint an ineligible
     * raid tail immediately so a retry cannot supply a better Gate rank. If
     * reawakening is disabled, the training tail is also ineligible there.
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
        if (bounded()) return observeBounded(sessions, observedRaids, observedWins,
                gateRank, mayGrow, mayReawaken, null);
        validateCounters(sessions, observedRaids, observedWins);
        if (gateRank < 0 || gateRank > 9) throw new IllegalArgumentException("Invalid native gate rank");
        if (sessions < trainingSessions || observedRaids < raids || observedWins < wins) return this;
        long newTraining = sessions - trainingSessions;
        long newRaids = observedRaids - raids;
        long newWins = observedWins - wins;
        if (newWins > newRaids) throw new IllegalArgumentException("Native wins exceed new raid outcomes");
        if (newTraining == 0 && newRaids == 0) return this;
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
                    && challengingGate(nextGrowth, gateRank));
            if (mayReawaken && locked && eligible && awakens(nextSequence, raid)) {
                // A reawakening event unlocks capacity only. Its training award
                // is discarded; later native outcomes must earn the next rank.
                nextGrowth = nextGrowth.unlockCapacity();
            } else {
                nextGrowth = nextGrowth.train(units, curve::threshold);
            }
        }
        var batch = with(nextGrowth, consumedTraining, consumedRaids, consumedWins,
                lastEvaluationCycle, nextSequence);
        if (nextGrowth.currentRank() != nextGrowth.unlockedCeiling()) return batch;
        // No ordinary progress can be banked at the ceiling. Advance only the
        // counters that cannot earn a breakthrough, without rolling more events.
        if (!mayReawaken && (consumedTraining < sessions || consumedRaids < observedRaids))
            return batch.discard(sessions, observedRaids, observedWins);
        if (consumedRaids < observedRaids && !challengingGate(nextGrowth, gateRank))
            return batch.discard(consumedTraining, observedRaids, observedWins);
        return batch;
    }

    private static boolean challengingGate(NpcGrowthProfile profile, int gateRank) {
        return gateRank >= Math.min(profile.currentRank().ordinal() + 1, 6);
    }

    /**
     * New-policy outcomes. Ordinary training retains its native mastery award
     * without routinely raising raw rank. An optional, evidenced exceptional
     * winning raid can authorize one additional band; later outcomes must earn
     * it. Monarch levels require a verified immutable identity on every call.
     */
    public NativeGrowthState observeBounded(long sessions, long observedRaids, long observedWins,
                                            int gateRank, boolean mayGrow, boolean mayReawaken,
                                            String verifiedMonarch) {
        if (!bounded()) throw new IllegalStateException("Bounded rules have not been adopted");
        validateCounters(sessions, observedRaids, observedWins);
        if (gateRank < 0 || gateRank > 9) throw new IllegalArgumentException("Invalid native gate rank");
        if (sessions < trainingSessions || observedRaids < raids || observedWins < wins) return this;
        long newRaids = observedRaids - raids;
        long newWins = observedWins - wins;
        if (newWins > newRaids) throw new IllegalArgumentException("Native wins exceed new raid outcomes");
        // A replay may restrict evidence but cannot improve the same raid's difficulty
        // or permission. A newer raid supersedes it because only the latest can qualify.
        long deferred = boundedProgress.deferredRaid();
        long closedTraining = boundedProgress.closedTrainingThrough();
        if (observedRaids < deferred || sessions < closedTraining) return this;
        int evidenceRank = mayReawaken && newWins == newRaids ? gateRank : 0;
        if (deferred != 0 && deferred == observedRaids)
            evidenceRank = Math.min(evidenceRank, boundedProgress.deferredGateRank());
        var monarch = boundedProgress.monarch();
        if (mayGrow && verifiedMonarch != null && !verifiedMonarch.isEmpty() && !monarch.bound()) {
            // Ascension establishes a new earned track, never a back-payment for
            // previous human activity or the outcome that completed the trial.
            return withBounded(growth, boundedProgress.withMonarch(NpcMonarchProgress.begin(verifiedMonarch)),
                    trainingSessions, raids, wins, sequence).discard(sessions, observedRaids, observedWins);
        }
        if (!mayGrow || sequence == Long.MAX_VALUE
                || monarch.bound() && !monarch.authenticates(verifiedMonarch))
            return discard(sessions, observedRaids, observedWins);
        if (sessions == trainingSessions && newRaids == 0) return this;

        long consumedTraining = trainingSessions;
        long consumedRaids = raids;
        long consumedWins = wins;
        long nextSequence = sequence;
        NpcGrowthProfile nextGrowth = growth;
        BoundedNpcProgress nextProgress = boundedProgress.withDeferredRaid(0, 0).withClosedTrainingThrough(0);
        for (int remaining = OUTCOME_BUDGET; remaining > 0; remaining--) {
            if (nextSequence == Long.MAX_VALUE)
                return withBounded(nextGrowth, nextProgress, consumedTraining, consumedRaids,
                        consumedWins, nextSequence).discard(sessions, observedRaids, observedWins);
            boolean winningRaid = false;
            long units;
            if (consumedWins < observedWins) {
                consumedWins++; consumedRaids++; winningRaid = true; units = 24;
            } else if (consumedRaids < observedRaids) {
                consumedRaids++; units = 16;
            } else if (consumedTraining < sessions) {
                consumedTraining++; units = 4;
            } else break;
            nextSequence++;
            if (units > curve.maxTrainingAward())
                throw new IllegalArgumentException("Native growth award exceeds the frozen curve limit");
            // A newer win is processed ahead of training. Earlier sessions at the
            // closed target still consume their sequence, but cannot pay for that win.
            if (consumedTraining > trainingSessions && consumedTraining <= closedTraining) continue;
            if (monarch.bound()) {
                nextProgress = nextProgress.withMonarch(nextProgress.monarch().earn(units));
                continue;
            }
            if (nextGrowth.currentRank().ordinal() < nextProgress.rawGrowthTarget().ordinal()) {
                // An earned breakthrough authorizes at most one band, even if
                // an older save already had several unlocked bands available.
                long needed = curve.threshold(nextGrowth.currentRank()) - nextGrowth.trainingProgress();
                nextGrowth = nextGrowth.train(Math.min(units, needed), curve::threshold);
                continue;
            }
            boolean evidenced = winningRaid && consumedRaids == observedRaids
                    && challengingGate(nextGrowth, evidenceRank);
            if (evidenced && nextGrowth.currentRank() != nextGrowth.potentialCeiling()
                    && awakens(nextSequence, true)) {
                HumanRank target = HumanRank.values()[nextGrowth.currentRank().ordinal() + 1];
                if (target.ordinal() > nextGrowth.unlockedCeiling().ordinal()) nextGrowth = nextGrowth.unlockCapacity();
                nextProgress = nextProgress.withTarget(target);
            }
        }
        if (!monarch.bound() && consumedRaids < observedRaids)
            nextProgress = nextProgress.withDeferredRaid(observedRaids, evidenceRank);
        // Once all observed raids are processed, remaining training at this target
        // predates any future breakthrough. Keep the old boundary across short passes.
        if (!monarch.bound() && consumedRaids == observedRaids && nextGrowth.currentRank() == nextProgress.rawGrowthTarget())
            closedTraining = sessions;
        if (closedTraining > consumedTraining)
            nextProgress = nextProgress.withClosedTrainingThrough(closedTraining);
        return withBounded(nextGrowth, nextProgress, consumedTraining, consumedRaids, consumedWins, nextSequence);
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
        return scale(baseAwakeningPower);
    }

    public long projectedAwakeningPower(String verifiedMonarch) {
        long human = projectedAwakeningPower();
        return bounded() && boundedProgress.monarch().authenticates(verifiedMonarch)
                ? boundedProgress.monarch().project(human) : human;
    }

    public long projectedPowerCeiling() {
        return scale(basePowerCeiling);
    }

    public long projectedPowerCeiling(String verifiedMonarch) {
        long human = projectedPowerCeiling();
        return bounded() && boundedProgress.monarch().authenticates(verifiedMonarch)
                ? boundedProgress.monarch().project(human) : human;
    }

    /** Native Hunter Society exposes E..S; our private extension retains higher ranks. */
    public String nativeRegisteredRank() {
        HumanRank registered = growth.registeredRank();
        return registered.ordinal() > HumanRank.S.ordinal() ? "S" : registered.name();
    }

    private NativeGrowthState discard(long sessions, long observedRaids, long observedWins) {
        if (sessions == trainingSessions && observedRaids == raids && observedWins == wins) return this;
        long discarded = saturatedAdd(sessions - trainingSessions, observedRaids - raids);
        if (bounded() && (boundedProgress.deferredRaid() != 0 || boundedProgress.closedTrainingThrough() != 0))
            return withBounded(growth, boundedProgress.withDeferredRaid(0, 0).withClosedTrainingThrough(0), sessions, observedRaids,
                    observedWins, saturatedAdd(sequence, discarded));
        return with(growth, sessions, observedRaids, observedWins, lastEvaluationCycle,
                saturatedAdd(sequence, discarded));
    }

    private NativeGrowthState with(NpcGrowthProfile next, long sessions, long raids,
                                    long wins, long cycle, long sequence) {
        return new NativeGrowthState(hunterId, next, curve, baseAwakeningPower,
                basePowerCeiling, nativeMasteryPotential, sessions, raids, wins, cycle, sequence, boundedProgress);
    }

    private NativeGrowthState withBounded(NpcGrowthProfile next, BoundedNpcProgress progress,
                                          long sessions, long raids, long wins, long sequence) {
        return new NativeGrowthState(hunterId, next, curve, baseAwakeningPower,
                basePowerCeiling, nativeMasteryPotential, sessions, raids, wins,
                lastEvaluationCycle, sequence, progress);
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
        return new Curve(LEGACY_RULES, thresholds, 100_000);
    }
}

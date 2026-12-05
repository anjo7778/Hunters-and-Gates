package com.huntersandgates.monster;

import com.huntersandgates.evolution.time.OfflineCalendarMonsterPlanner;
import com.huntersandgates.evolution.time.OfflineCalendarMonsterPlanner.Code;
import com.huntersandgates.evolution.time.OfflineCalendarMonsterPlanner.Request;
import com.huntersandgates.evolution.time.OfflineCalendarMonsterPlanner.Snapshot;
import com.huntersandgates.evolution.time.OfflineProgressionPolicy.Mode;
import com.huntersandgates.test.ExceptionalObjectiveFixture;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class OfflineCalendarMonsterPlannerTest {
    private static final MonsterSocietyState.Region HOME = new MonsterSocietyState.Region(0, 0);
    private static CompoundTag owner(MonsterSocietyState state) {
        var tag = new CompoundTag(); tag.putInt("schema", 1); tag.putByteArray("state", state.encode()); return tag;
    }
    private static MonsterSocietyState state(Snapshot snapshot) {
        return MonsterSocietyState.decode(snapshot.nativeOwner().getByteArray("state"));
    }
    private static Request request(MonsterSocietyState state, long target, boolean growth) {
        return new Request(Mode.LIMITED, true, state.completedDay(), target, growth);
    }
    private static Snapshot finish(CompoundTag original, Request request, int budget) {
        var snapshot = new Snapshot(request, 0, original);
        for (int n = 0; n < 100_000; n++) {
            var work = OfflineCalendarMonsterPlanner.stage(snapshot, budget);
            assertEquals(Code.CLEAR, work.check().code(), work.check().reason());
            assertTrue(work.workUnits() <= budget);
            // A durable wrapper is sufficient to resume every partial native day.
            snapshot = Snapshot.fromTag(work.snapshot().toTag());
            if (work.ready()) return snapshot;
            assertTrue(work.workUnits() > 0);
        }
        throw new AssertionError("Ecology planner did not finish its bounded interval");
    }
    private static MonsterSocietyState mature() { return ExceptionalObjectiveFixture.mature(107, HOME); }

    @Test void detachedBoundedResumptionEqualsTheNativeKernelByteForByte() {
        var nativeState = new MonsterSocietyState(81, 0);
        nativeState.found(HOME, MonsterSocietyState.Species.GOBLIN, 0);
        nativeState.found(new MonsterSocietyState.Region(1, 0), MonsterSocietyState.Species.ORC, 0);
        nativeState.found(new MonsterSocietyState.Region(0, 1), MonsterSocietyState.Species.UNDEAD, 0);
        var original = owner(nativeState); var preserved = original.copy();
        var request = request(nativeState, 98, true);
        var first = OfflineCalendarMonsterPlanner.stage(original, request, 1);
        assertFalse(first.ready()); assertEquals(1, first.workUnits()); assertEquals(0, first.reachedEcologyDay());
        assertTrue(state(first.snapshot()).summary().pending());
        var single = finish(original, request, 1);
        var many = finish(original, request, 32);
        while (nativeState.completedDay() < 98) assertTrue(nativeState.advance(98, 32, true) > 0);
        assertArrayEquals(nativeState.encode(), single.nativeOwner().getByteArray("state"));
        assertEquals(single.nativeOwner(), many.nativeOwner());
        assertEquals(single.totalWorkUnits(), many.totalWorkUnits());
        assertEquals(preserved, original);
        assertEquals(Set.of("schema", "state"), single.nativeOwner().getAllKeys());
    }

    @Test void finitePracticePaysTheSameNativeSupplyAndHasNoReplayAward() {
        var nativeState = mature(); var lease = nativeState.reservePresence(HOME).orElseThrow();
        UUID id = nativeState.presenceVitals(HOME).orElseThrow().individualId();
        assertTrue(nativeState.evolution().observe(nativeState, lease, id, true));
        assertTrue(nativeState.settlePresence(HOME, lease.id(), true));
        var original = owner(nativeState);
        var paidSnapshot = finish(original, request(nativeState, 64, true), 1);
        var unpaid = state(finish(original, request(nativeState, 64, false), 32));
        var paid = state(paidSnapshot); var progress = paid.evolution().individual(id).orElseThrow();
        assertEquals(1, progress.practices()); assertEquals(BigInteger.valueOf(30), progress.progress().xp());
        assertEquals(1, unpaid.colony(HOME).orElseThrow().stock() - paid.colony(HOME).orElseThrow().stock());
        assertEquals(0, unpaid.evolution().individual(id).orElseThrow().practices());
        while (nativeState.completedDay() < 64) nativeState.advance(64, 32, true);
        assertArrayEquals(nativeState.encode(), paid.encode());
        var duplicate = OfflineCalendarMonsterPlanner.stage(Snapshot.fromTag(paidSnapshot.toTag()), 32);
        assertTrue(duplicate.ready()); assertEquals(0, duplicate.workUnits());
        assertEquals(paidSnapshot.nativeOwner(), duplicate.snapshot().nativeOwner());
        assertEquals(paidSnapshot.totalWorkUnits(), duplicate.snapshot().totalWorkUnits());
    }

    @Test void adoptedComponentsUseTheSamePaidKernelAndRetainTheirFrozenPolicyAcrossEveryPartialDay() {
        for (var mode : MonsterDifficultyPolicy.Mode.values()) {
            if (mode == MonsterDifficultyPolicy.Mode.LEGACY) continue;
            var nativeState = mature(); var lease = nativeState.reservePresence(HOME).orElseThrow();
            var id = nativeState.presenceVitals(HOME).orElseThrow().individualId();
            assertTrue(nativeState.evolution().observe(nativeState, lease, id, true));
            assertTrue(nativeState.settlePresence(HOME, lease.id(), true));
            assertTrue(nativeState.selectDifficulty(0, mode, 63));
            var departure = owner(nativeState);
            var eligible = OfflineCalendarMonsterPlanner.stage(departure,
                    new Request(Mode.LIMITED, true, 63, 63, true, nativeState.difficulty()), 0);
            assertEquals(Code.CLEAR, eligible.check().code()); assertTrue(eligible.ready());
            assertEquals(0, eligible.workUnits()); assertEquals(departure, eligible.snapshot().nativeOwner());
            var selected = new Request(Mode.LIMITED, true, 63, 64, true, nativeState.difficulty());
            var first = OfflineCalendarMonsterPlanner.stage(owner(nativeState), selected, 1);
            assertFalse(first.ready()); assertEquals(2, first.snapshot().toTag().getInt("version"));
            assertEquals(nativeState.difficulty(), Snapshot.fromTag(first.snapshot().toTag()).request().difficulty());
            var finished = finish(owner(nativeState), selected, 1);
            while (nativeState.completedDay() < 64) nativeState.advance(64, 32, true);
            assertArrayEquals(nativeState.encode(), finished.nativeOwner().getByteArray("state"));
            var actual = state(finished).evolution().individual(id).orElseThrow();
            assertEquals(mode.natural() ? 1 : 0, actual.practices(), mode.name());
            assertEquals(BigInteger.valueOf(mode.natural() ? 30 : 0), actual.progress().xp(), mode.name());
            assertEquals(nativeState.difficulty(), state(finished).difficulty());
            assertEquals(0, OfflineCalendarMonsterPlanner.stage(finished, 32).workUnits());
        }
    }

    @Test void adoptedWrapperCannotDowngradeWidenOrReplaceTheNativePolicy() {
        var state = mature(); assertTrue(state.selectDifficulty(0, MonsterDifficultyPolicy.Mode.NATURAL_DYNAMIC, 63));
        var request = new Request(Mode.LIMITED, true, 63, 64, true, state.difficulty());
        var snapshot = OfflineCalendarMonsterPlanner.stage(owner(state), request, 1).snapshot();
        var wrapper = snapshot.toTag(); assertEquals(2, wrapper.getInt("version"));
        assertEquals(Code.DIFFICULTY_CHANGED, OfflineCalendarMonsterPlanner.stage(owner(state), request(state, 64, true), 1).check().code());
        var changed = wrapper.copy(); changed.putString("difficultyMode", "STATIC");
        var resumed = OfflineCalendarMonsterPlanner.stage(Snapshot.fromTag(changed), 1);
        assertEquals(Code.DIFFICULTY_CHANGED, resumed.check().code()); assertEquals(snapshot.nativeOwner(), resumed.snapshot().nativeOwner());
        for (String field : new String[]{"difficultyRevision", "difficultyMode", "difficultyAfterDay"}) {
            var missing = wrapper.copy(); missing.remove(field);
            assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(missing));
        }
        var downgraded = wrapper.copy(); downgraded.putInt("version", 1);
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(downgraded));
        var future = wrapper.copy(); future.putLong("difficultyAfterDay", 64);
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(future));
        var legacy = wrapper.copy(); legacy.putString("difficultyMode", "LEGACY"); legacy.putLong("difficultyRevision", 0); legacy.putLong("difficultyAfterDay", -1);
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(legacy));
        var wrongType = wrapper.copy(); wrongType.putInt("difficultyRevision", 1);
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(wrongType));
    }

    @Test void essenceUsesTheSameNativePaidVisitWithEitherLegacyOrAdoptedDifficultyAndNoReplay() {
        for (boolean selectDifficulty : new boolean[]{false, true}) {
            var nativeState = ExceptionalObjectiveFixture.mature(4, HOME);
            var lease = nativeState.reservePresence(HOME).orElseThrow();
            var id = nativeState.presenceVitals(HOME).orElseThrow().individualId();
            assertTrue(nativeState.evolution().observe(nativeState, lease, id, true));
            assertTrue(nativeState.settlePresence(HOME, lease.id(), true));
            if (selectDifficulty) assertTrue(nativeState.selectDifficulty(0, MonsterDifficultyPolicy.Mode.NATURAL, 63));
            assertTrue(nativeState.selectEssenceGrowth(0, true, 63));
            var original = owner(nativeState); var preserved = original.copy(); var request = new Request(Mode.LIMITED, true, 63, 64, true,
                    nativeState.difficulty(), nativeState.essenceGrowth().policy());
            var first = OfflineCalendarMonsterPlanner.stage(original, request, 1);
            assertFalse(first.ready()); assertEquals(3, first.snapshot().toTag().getInt("version"));
            assertEquals(request, Snapshot.fromTag(first.snapshot().toTag()).request());
            var paid = state(first.snapshot()).essenceGrowth().receipt(id).orElseThrow();
            assertEquals(1, paid.sessions()); assertEquals(2, paid.essenceSpent());
            var finished = finish(original, request, 1); var many = finish(original, request, 32);
            while (nativeState.completedDay() < 64) nativeState.advance(64, 32, true);
            assertArrayEquals(nativeState.encode(), finished.nativeOwner().getByteArray("state"));
            assertEquals(finished.nativeOwner(), many.nativeOwner()); assertEquals(preserved, original);
            assertEquals(BigInteger.valueOf(45), nativeState.evolution().individual(id).orElseThrow().progress().xp());
            var repeated = OfflineCalendarMonsterPlanner.stage(Snapshot.fromTag(finished.toTag()), 32);
            assertTrue(repeated.ready()); assertEquals(0, repeated.workUnits());
            assertEquals(finished.nativeOwner(), repeated.snapshot().nativeOwner());
            assertEquals(paid, state(repeated.snapshot()).essenceGrowth().receipt(id).orElseThrow());
        }
    }

    @Test void essenceWrapperBindsEveryExactPolicyFieldAndCannotDowngradeItsNativeOwner() {
        var nativeState = ExceptionalObjectiveFixture.mature(4, HOME);
        assertTrue(nativeState.selectDifficulty(0, MonsterDifficultyPolicy.Mode.NATURAL, 63));
        assertTrue(nativeState.selectEssenceGrowth(0, true, 63));
        var request = new Request(Mode.LIMITED, true, 63, 64, true, nativeState.difficulty(), nativeState.essenceGrowth().policy());
        var snapshot = OfflineCalendarMonsterPlanner.stage(owner(nativeState), request, 1).snapshot();
        var wrapper = snapshot.toTag(); assertEquals(3, wrapper.getInt("version"));
        var omitted = new Request(Mode.LIMITED, true, 63, 64, true, nativeState.difficulty());
        assertEquals(Code.ESSENCE_POLICY_CHANGED, OfflineCalendarMonsterPlanner.stage(owner(nativeState), omitted, 1).check().code());
        for (var changed : new MonsterEssenceGrowth.Policy[]{new MonsterEssenceGrowth.Policy(3, true, 63, 63),
                new MonsterEssenceGrowth.Policy(2, false, 63, 63), new MonsterEssenceGrowth.Policy(1, true, 62, 63),
                new MonsterEssenceGrowth.Policy(1, true, 62, 62)}) {
            var altered = new Snapshot(new Request(Mode.LIMITED, true, 63, 64, true, nativeState.difficulty(), changed),
                    snapshot.totalWorkUnits(), snapshot.nativeOwner());
            var blocked = OfflineCalendarMonsterPlanner.stage(altered, 1);
            assertEquals(Code.ESSENCE_POLICY_CHANGED, blocked.check().code());
            assertEquals(snapshot.nativeOwner(), blocked.snapshot().nativeOwner()); assertEquals(0, blocked.workUnits());
        }
        for (String field : new String[]{"essenceProfile", "essenceRevision", "essenceEnabled", "essenceAdoptedAfterDay", "essenceSelectedAfterDay"}) {
            var missing = wrapper.copy(); missing.remove(field);
            assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(missing));
        }
        var unknown = wrapper.copy(); unknown.putString("essenceProfile", "essence_v2");
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(unknown));
        var malformed = wrapper.copy(); malformed.putByte("essenceEnabled", (byte) 2);
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(malformed));
        var wrongType = wrapper.copy(); wrongType.putInt("essenceRevision", 1);
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(wrongType));
        var future = wrapper.copy(); future.putLong("essenceSelectedAfterDay", 64);
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(future));
        var downgraded = wrapper.copy(); downgraded.putInt("version", 2);
        for (String field : new String[]{"essenceProfile", "essenceRevision", "essenceEnabled", "essenceAdoptedAfterDay", "essenceSelectedAfterDay"}) downgraded.remove(field);
        var blocked = OfflineCalendarMonsterPlanner.stage(Snapshot.fromTag(downgraded), 1);
        assertEquals(Code.ESSENCE_POLICY_CHANGED, blocked.check().code()); assertEquals(snapshot.nativeOwner(), blocked.snapshot().nativeOwner());
    }

    @Test void firstObservationAndWoundsCannotReceiveSyntheticCatchupExperience() {
        var unseen = mature(); var firstLease = unseen.reservePresence(HOME).orElseThrow();
        UUID id = unseen.presenceVitals(HOME).orElseThrow().individualId();
        assertTrue(unseen.settlePresence(HOME, firstLease.id(), true));
        var adopted = state(finish(owner(unseen), request(unseen, 64, true), 32));
        var progress = adopted.evolution().individual(id).orElseThrow();
        assertEquals(0, progress.practices()); assertEquals(BigInteger.ZERO, progress.progress().xp());

        var wounded = mature(); var woundedLease = wounded.reservePresence(HOME).orElseThrow();
        UUID woundedId = wounded.presenceVitals(HOME).orElseThrow().individualId();
        assertTrue(wounded.evolution().observe(wounded, woundedLease, woundedId, true));
        assertTrue(wounded.updatePresenceHealth(HOME, woundedLease.id(), .2F));
        assertTrue(wounded.settlePresence(HOME, woundedLease.id(), true));
        var after = state(finish(owner(wounded), request(wounded, 64, true), 32));
        assertEquals(0, after.evolution().individual(woundedId).orElseThrow().practices());
        assertEquals(BigInteger.ZERO, after.evolution().individual(woundedId).orElseThrow().progress().xp());
    }

    @Test void passiveDisabledAndUnselectedPoliciesAreTypedBlockers() {
        var state = mature(); var original = owner(state);
        for (var mode : new Mode[]{Mode.PASSIVE, Mode.DISABLED}) {
            var work = OfflineCalendarMonsterPlanner.stage(original, new Request(mode, true, 63, 64, true), 32);
            assertEquals(mode == Mode.PASSIVE ? Code.PASSIVE_KERNEL_UNSUPPORTED : Code.POLICY_DISABLED, work.check().code());
            assertEquals(original, work.snapshot().nativeOwner()); assertFalse(work.ready()); assertEquals(0, work.workUnits());
        }
        for (var mode : new Mode[]{Mode.LIMITED, Mode.FULL}) {
            var unselected = OfflineCalendarMonsterPlanner.stage(original, new Request(mode, false, 63, 64, false), 32);
            assertEquals(Code.DOMAIN_NOT_SELECTED, unselected.check().code());
            assertTrue(OfflineCalendarMonsterPlanner.stage(original, new Request(mode, true, 63, 64, false), 32).ready());
        }
    }

    @Test void physicalLeasesAndSuspendedObjectivesRequireTheNativeOwner() {
        var state = mature(); var lease = state.reservePresence(HOME).orElseThrow();
        var physical = OfflineCalendarMonsterPlanner.stage(owner(state), request(state, 64, true), 32);
        assertEquals(Code.PHYSICAL_LEASE, physical.check().code()); assertEquals(0, physical.workUnits());
        UUID id = state.elite(HOME).orElseThrow().id();
        assertTrue(state.objectives().observe(state, lease, id, new EliteObjectives.Observation(
                new UUID(4, 5), new EliteObjectives.Point(8, 70, 8), 25), 100));
        assertTrue(state.settlePresence(HOME, lease.id(), true));
        var original = owner(state);
        var objective = OfflineCalendarMonsterPlanner.stage(original, request(state, 64, true), 32);
        assertEquals(Code.ACTIVE_NATIVE_OBJECTIVE, objective.check().code());
        assertEquals(original, objective.snapshot().nativeOwner());
        assertEquals(EliteObjectives.Status.SUSPENDED, state.objectives().current(id).orElseThrow().status());
    }

    @Test void observedNativeCrisesCannotBeResolvedByTheEcologyPlannerAlone() {
        var state = new MonsterSocietyState(5, 0);
        assertTrue(state.disasters().observeEscape(new UUID(1, 2), new UUID(3, 4), MonsterSocietyState.Species.GOBLIN,
                1, "Existing gate", new MonsterDisasters.BlockAnchor(0, 70, 0), 0));
        var original = owner(state);
        var work = OfflineCalendarMonsterPlanner.stage(original, request(state, 100, true), 32);
        assertEquals(Code.UNRESOLVED_NATIVE_CRISIS, work.check().code());
        assertEquals(0, work.workUnits()); assertEquals(original, work.snapshot().nativeOwner());
    }

    @Test void preexistingNativePartialDaysAndUnboundWorkReceiptsFailClosed() {
        var state = new MonsterSocietyState(81, 0); state.found(HOME, MonsterSocietyState.Species.UNDEAD, 0);
        state.advance(1, 1);
        assertEquals(Code.NATIVE_WORK_PENDING,
                OfflineCalendarMonsterPlanner.stage(owner(state), request(state, 1, false), 1).check().code());
        assertEquals(Code.BASE_DAY_MISMATCH, OfflineCalendarMonsterPlanner.stage(owner(state),
                new Request(Mode.LIMITED, true, 1, 2, false), 1).check().code());
        state.advance(1, 1);
        assertEquals(Code.BASE_DAY_MISMATCH, OfflineCalendarMonsterPlanner.stage(new Snapshot(
                new Request(Mode.LIMITED, true, 0, 2, false), 1, owner(state)), 1).check().code());
    }

    @Test void ownerSchemaAndCorruptStateAreRejectedWithoutChangingInput() {
        var state = mature(); var request = request(state, 64, false);
        var unknown = owner(state); unknown.putInt("future", 1);
        assertEquals(Code.INVALID_NATIVE_SNAPSHOT, OfflineCalendarMonsterPlanner.stage(unknown, request, 32).check().code());
        var wrongType = owner(state); wrongType.putLong("schema", 1);
        assertEquals(Code.INVALID_NATIVE_SNAPSHOT, OfflineCalendarMonsterPlanner.stage(wrongType, request, 32).check().code());
        var corrupt = owner(state); byte[] bytes = corrupt.getByteArray("state");
        corrupt.putByteArray("state", Arrays.copyOf(bytes, bytes.length - 1)); var before = corrupt.copy();
        var work = OfflineCalendarMonsterPlanner.stage(corrupt, request, 32);
        assertEquals(Code.INVALID_NATIVE_SNAPSHOT, work.check().code()); assertEquals(before, corrupt);
        var oversized = owner(state); oversized.putByteArray("state", new byte[MonsterSocietyState.MAX_BYTES + 1]);
        assertEquals(Code.SNAPSHOT_CAPACITY, OfflineCalendarMonsterPlanner.stage(oversized, request, 32).check().code());
    }

    @Test void wrappersFreezeRequestFieldsAndDefensivelyCopyTheNativePayload() {
        var state = mature(); var input = owner(state); var expected = input.copy();
        var snapshot = new Snapshot(request(state, 64, true), 0, input);
        input.putInt("schema", 2); snapshot.nativeOwner().putInt("schema", 3);
        assertEquals(expected, snapshot.nativeOwner());
        var restored = Snapshot.fromTag(snapshot.toTag());
        assertEquals(snapshot, restored); assertEquals(63, restored.request().baseEcologyDay());
        assertEquals(64, restored.request().targetEcologyDay()); assertTrue(restored.request().growthEnabled());
        for (String field : new String[]{"version", "mode", "targetEcologyDay", "nativeOwner"}) {
            var missing = snapshot.toTag(); missing.remove(field);
            assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(missing));
        }
        var future = snapshot.toTag(); future.putInt("version", 2);
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(future));
        var extra = snapshot.toTag(); extra.putLong("futureOwner", 1);
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(extra));
        var malformedBoolean = snapshot.toTag(); malformedBoolean.putByte("growthEnabled", (byte) 2);
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(malformedBoolean));
        var negativeWork = snapshot.toTag(); negativeWork.putLong("totalWorkUnits", -1);
        assertThrows(IllegalArgumentException.class, () -> Snapshot.fromTag(negativeWork));
    }

    @Test void emptyOwnerUsesConstantWorkAndCreatesNoPopulationOrExperience() {
        var state = new MonsterSocietyState(9, 12);
        var work = OfflineCalendarMonsterPlanner.stage(owner(state), request(state, 1_000_000_012L, true), 1);
        assertEquals(Code.CLEAR, work.check().code()); assertTrue(work.ready()); assertEquals(1, work.workUnits());
        assertEquals(1_000_000_012L, work.reachedEcologyDay());
        assertEquals(0, state(work.snapshot()).summary().population()); assertEquals(0, state(work.snapshot()).evolution().size());
        var duplicate = OfflineCalendarMonsterPlanner.stage(Snapshot.fromTag(work.snapshot().toTag()), 1);
        assertTrue(duplicate.ready()); assertEquals(0, duplicate.workUnits());
    }

    @Test void archiveCapacityStopsBeforeAnyNativeWork() {
        var state = new MonsterSocietyState(32, 0);
        for (int n = 0; n < MonsterSocietyState.MAX_COLONIES; n++)
            state.found(new MonsterSocietyState.Region(n * 4, 0), MonsterSocietyState.Species.FUNGAL, 0);
        var original = owner(state); var work = OfflineCalendarMonsterPlanner.stage(original, request(state, 1, false), 32);
        assertEquals(Code.COLONY_CAPACITY, work.check().code()); assertEquals(0, work.workUnits());
        assertEquals(original, work.snapshot().nativeOwner());
        var other = mature();
        var exhausted = new Snapshot(request(other, 64, true), Long.MAX_VALUE - 1, owner(other));
        assertEquals(Code.COUNTER_CAPACITY, OfflineCalendarMonsterPlanner.stage(exhausted, 2).check().code());
    }

    @Test void workBudgetAndExplicitDayRangeAreValidated() {
        var state = mature(); var snapshot = new Snapshot(request(state, 64, false), 0, owner(state));
        var waiting = OfflineCalendarMonsterPlanner.stage(snapshot, 0);
        assertEquals(Code.CLEAR, waiting.check().code()); assertFalse(waiting.ready()); assertEquals(0, waiting.workUnits());
        assertEquals(snapshot, waiting.snapshot());
        assertThrows(IllegalArgumentException.class, () -> OfflineCalendarMonsterPlanner.stage(snapshot, -1));
        assertThrows(IllegalArgumentException.class, () -> OfflineCalendarMonsterPlanner.stage(snapshot, 33));
        assertThrows(IllegalArgumentException.class, () -> new Request(Mode.FULL, true, -1, 2, false));
        assertThrows(IllegalArgumentException.class, () -> new Request(Mode.FULL, true, 3, 2, false));
    }
}

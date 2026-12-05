package com.huntersandgates.society;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.E;
import static org.junit.jupiter.api.Assertions.*;

final class NativeNpcSystemStateTest {
    static final long SEED = 7_731;
    static UUID owner() {
        for (long id = 1; id <= 65_536; id++) {
            var candidate = new UUID(111, id);
            if (NativeNpcSystemState.cohort(SEED, candidate)) return candidate;
        }
        throw new AssertionError("The deterministic controlled cohort fixture exists");
    }
    static NativeMedicalSupportReceipt source(long cycle, long patient, long wound, int restored) {
        return new NativeMedicalSupportReceipt(owner(), new UUID(333, wound), new UUID(222, patient),
                new UUID(444, wound), cycle, restored);
    }
    static NativeNpcSystemState acquired() { return NativeNpcSystemState.acquire(SEED, source(12, 1, 1, 2_000)); }

    @Test void rareIdentityIsStableAndCannotRerollFromRepeatedWork() {
        var id = owner();
        for (int attempt = 0; attempt < 100; attempt++) assertTrue(NativeNpcSystemState.cohort(SEED, id));
        int selected = 0;
        for (long n = 1; n <= 4_096; n++) if (NativeNpcSystemState.cohort(SEED, new UUID(111, n))) selected++;
        assertTrue(selected > 0 && selected < 64, "The fixed identity fixture remains rare without a rank or morality input");
        assertEquals(256, NativeNpcSystemState.COHORT_DENOMINATOR);
    }
    @Test void acquisitionRequiresTheFullActualAppointmentAndDoesNotCompleteItsQuest() {
        assertTrue(acquired().active()); assertNull(acquired().completion());
        assertEquals(acquired().acquisition(), acquired().observed());
        assertFalse(acquired().completes(acquired().acquisition()));
        assertThrows(IllegalArgumentException.class, () -> NativeNpcSystemState.acquire(SEED, source(12, 1, 1, 1_000)));
    }
    @Test void onlyANewFullAppointmentForADistinctLaterPatientCompletes() {
        var state = acquired();
        assertFalse(state.completes(source(12, 2, 2, 2_000)));
        assertFalse(state.completes(source(11, 2, 2, 2_000)));
        assertFalse(state.completes(source(13, 1, 2, 2_000)));
        assertFalse(state.completes(source(13, 2, 2, 1_000)));
        assertFalse(state.completes(source(13, 2, 1, 2_000)));
        assertTrue(state.completes(source(13, 2, 2, 2_000)));
    }
    @Test void observedWorkCannotBeReplayedOrConvertedIntoADeferredReward() {
        var work = source(13, 1, 2, 2_000); var state = acquired().observe(work);
        assertSame(state, state.observe(work)); assertFalse(state.newSource(work));
        assertFalse(state.completes(source(13, 2, 3, 2_000)));
        assertTrue(state.completes(source(14, 2, 3, 2_000)));
    }
    @Test void disabledCompletionIsTerminalWithNoReplayAfterReEnable() {
        var work = source(13, 2, 2, 2_000);
        var state = acquired().finish(work, NativeNpcSystemState.Settlement.DISABLED);
        assertFalse(state.active()); assertEquals(work, state.completion());
        assertSame(state, state.finish(work, NativeNpcSystemState.Settlement.REWARDED));
        assertSame(state, state.observe(source(99, 3, 3, 2_000)));
    }
    @Test void terminalReceiptsRejectForeignAndAcquisitionPatientSources() {
        var first = acquired().acquisition(); var samePatient = source(14, 1, 2, 2_000);
        assertThrows(IllegalArgumentException.class, () -> new NativeNpcSystemState(owner(), SEED, first, samePatient,
                samePatient, NativeNpcSystemState.Settlement.REWARDED));
        assertThrows(IllegalArgumentException.class, () -> acquired().observe(new NativeMedicalSupportReceipt(
                new UUID(999, 1), new UUID(333, 5), new UUID(222, 2), new UUID(444, 5), 15, 2_000)));
    }
    @Test void dedicatedCanonicalRewardPreservesNativeActivityAdmissionAndMedicalReceipt() {
        var before = NativeGrowthState.enroll(owner(), E, 100, 200, 50, 10, 4, 2, 0)
                .enableEvolution(100, 23, 105, 10, 4, 2).medicalSupport(source(12, 1, 1, 2_000), true);
        assertSame(before, before.awardEvolution(28, 10, 4, 2, true), "An ordinary native award still needs a new real activity counter");
        var after = before.completedSystemQuest();
        assertEquals(before.evolution().progress().award(28, 1_050), after.evolution().progress());
        assertEquals(before.evolution().medicalSupport(), after.evolution().medicalSupport());
        assertEquals(before.trainingSessions(), after.trainingSessions()); assertEquals(before.raids(), after.raids());
        assertEquals(before.wins(), after.wins()); assertEquals(before.sequence(), after.sequence());
        assertEquals(before.growth(), after.growth()); assertEquals(before.curve(), after.curve());
    }
    @Test void questArithmeticCannotAdoptAnUnmigratedNativeActor() {
        var ordinary = NativeGrowthState.enroll(owner(), E, 100, 200, 50, 0, 0, 0, 0);
        assertThrows(IllegalStateException.class, ordinary::completedSystemQuest);
        assertNull(ordinary.evolution());
    }
}

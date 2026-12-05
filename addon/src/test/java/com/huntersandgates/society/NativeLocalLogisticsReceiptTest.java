package com.huntersandgates.society;

import java.math.BigInteger;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.E;
import static org.junit.jupiter.api.Assertions.*;

final class NativeLocalLogisticsReceiptTest {
    static UUID id(long n) { return new UUID(0, n); }
    static NativeGrowthState legacy() { return NativeGrowthState.enroll(id(1), E, 100, 200, 50, 10, 4, 2, 0); }
    static NativeGrowthState adopted() { return legacy().enableEvolution(100, 23, 105, 10, 4, 2); }
    static NativeLocalLogisticsReceipt receipt(long cycle, long previous, long tick, int quantity) {
        return new NativeLocalLogisticsReceipt(id(1), id(2), id(3), id(4), 99, 0, 6099, tick,
                cycle, previous, 3, 3, NativeLocalLogisticsReceipt.crystalForRank(3),
                quantity, quantity, quantity, 0, 20, 20 + quantity, 71, 1, 999075);
    }

    @Test void provisionalCalibrationCountsOnlyBoundedPositiveDeliveredQuantity() {
        assertEquals(1, receipt(5, -1, 6100, 1).rawXp());
        assertEquals(7, receipt(5, -1, 6100, 7).rawXp());
        assertEquals(7, receipt(5, -1, 6100, 64).rawXp());
        assertThrows(IllegalArgumentException.class, () -> receipt(5, -1, 6100, 0));
        assertThrows(IllegalArgumentException.class, () -> receipt(5, -1, 6100, 65));
    }

    @Test void sourceIdentityBindsTheOriginalBodyGateClockAndNativeWorkCheckpoint() {
        var p = receipt(5, -1, 6100, 1);
        assertEquals(p.event(), receipt(5, -1, 6100, 1).event());
        assertNotEquals(p.event(), receipt(6, 5, 6100, 1).event());
        assertNotEquals(p.event(), receipt(5, -1, 6101, 1).event());
        assertNotEquals(p.event(), receipt(5, -1, 6100, 2).event());
        assertThrows(IllegalArgumentException.class, () -> receipt(5, 5, 6100, 1));
        assertThrows(IllegalArgumentException.class, () -> receipt(5, -2, 6100, 1));
        assertThrows(IllegalArgumentException.class, () -> receipt(5, -1, 6098, 1));
    }

    @Test void nativeConservationRejectsMismatchedCreditAndOverflow() {
        assertThrows(IllegalArgumentException.class, () -> custom(3, "sololeveling:mana_crystal_c", 2, 2, 3, 0, 20, 22, 0));
        assertThrows(IllegalArgumentException.class, () -> custom(3, "sololeveling:mana_crystal_c", 2, 2, 3, 1, 20, 23, 0));
        assertThrows(IllegalArgumentException.class, () -> custom(3, "sololeveling:mana_crystal_c", 2, 2, 3, 1, Integer.MAX_VALUE, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> custom(3, "sololeveling:mana_crystal_c", 1, 2, 3, 1, 20, 22, 0));
        var partial = custom(3, "sololeveling:mana_crystal_c", 3, 2, 3, 1, 20, 22, 0);
        assertEquals(2, partial.rawXp());
    }

    @Test void exceptionalRankClampWrongItemAndFabricatedSessionAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> custom(7, "sololeveling:mana_crystal_s", 1, 1, 1, 0, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> custom(3, "sololeveling:mana_crystal_s", 1, 1, 1, 0, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> custom(3, "minecraft:diamond", 1, 1, 1, 0, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> custom(3, "sololeveling:mana_crystal_c", 1, 1, 1, 0, 0, 1, 6));
        assertEquals(-1, custom(3, "sololeveling:mana_crystal_c", 1, 1, 1, 0, 0, 1, -1).sessionCycle());
    }

    @Test void oneDeliveryUsesTheExistingFractionalCurveAndKeepsAllNativeActivityCounters() {
        var before = adopted(); var proof = receipt(5, -1, 6100, 1);
        var after = before.localLogistics(proof, true);
        assertEquals(BigInteger.valueOf(24), after.evolution().progress().xp());
        assertEquals(50, after.evolution().progress().fractionalXp());
        assertEquals(before.evolution().progress().award(1, 1050), after.evolution().progress());
        assertEquals(before.growth(), after.growth()); assertEquals(before.curve(), after.curve());
        assertEquals(before.trainingSessions(), after.trainingSessions()); assertEquals(before.raids(), after.raids());
        assertEquals(before.wins(), after.wins()); assertEquals(before.sequence(), after.sequence());
        assertEquals(before.nativeMasteryPotential(), after.nativeMasteryPotential());
        assertEquals(proof, after.evolution().localLogistics());
    }

    @Test void aFractionBelowOneXpStillBelongsToTheSameOwner() {
        var low = NativeGrowthState.enroll(id(1), E, 100, 200, 1, 0, 0, 0, 0).enableEvolution(1, 0, 100, 0, 0, 0);
        var after = low.localLogistics(receipt(1, -1, 6100, 1), true);
        assertEquals(BigInteger.ZERO, after.evolution().progress().xp());
        assertEquals(854, after.evolution().progress().fractionalXp());
        assertEquals(BigInteger.ONE, after.evolution().progress().level());
    }

    @Test void duplicateWorkOlderClockAndOriginalWorkRollbackCannotReplay() {
        var once = adopted().localLogistics(receipt(5, -1, 6100, 1), true);
        assertSame(once, once.localLogistics(receipt(5, -1, 6100, 1), true));
        assertSame(once, once.localLogistics(receipt(5, -1, 6200, 2), true));
        assertSame(once, once.localLogistics(receipt(4, -1, 6200, 1), true));
        assertSame(once, once.localLogistics(receipt(6, 4, 6200, 1), true));
        assertSame(once, once.localLogistics(receipt(6, 5, 6099, 1), true));
        assertNotEquals(once.evolution().progress(), once.localLogistics(receipt(6, 5, 6200, 1), true).evolution().progress());
    }

    @Test void pausedWorkIsConsumedAndOnlyARealNewCheckpointCanEarnLater() {
        var before = adopted(); var proof = receipt(5, -1, 6100, 7);
        var paused = before.localLogistics(proof, false);
        assertEquals(before.evolution().progress(), paused.evolution().progress());
        assertEquals(proof, paused.evolution().localLogistics());
        assertSame(paused, paused.localLogistics(proof, true));
        assertSame(paused, paused.localLogistics(receipt(5, -1, 6200, 7), true));
        var next = paused.localLogistics(receipt(6, 5, 12100, 1), true);
        assertEquals(before.evolution().progress().award(1, 1050), next.evolution().progress());
    }

    @Test void noContinuationAdoptionOrForeignIdentityIsPermitted() {
        var legacy = legacy();
        assertSame(legacy, legacy.localLogistics(receipt(5, -1, 6100, 1), true));
        assertNull(legacy.evolution());
        var other = NativeGrowthState.enroll(id(50), E, 100, 200, 50, 0, 0, 0, 0).enableEvolution(1, 0, 100, 0, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> other.localLogistics(receipt(5, -1, 6100, 1), true));
    }

    @Test void MedicalTalentTrainingAndSystemOwnersRetainTheConsumedLocalSource() {
        var medical = new NativeMedicalSupportReceipt(id(1), id(20), id(21), id(22), 4, 2000);
        var before = adopted().medicalSupport(medical, true, true);
        var proof = receipt(5, 4, 6100, 1);
        var delivery = before.localLogistics(proof, true);
        assertEquals(before.evolution().talents(), delivery.evolution().talents());
        assertEquals(medical, delivery.evolution().medicalSupport());
        var trained = delivery.awardEvolution(28, 11, 4, 2, true);
        var quest = trained.completedSystemQuest();
        assertEquals(proof, quest.evolution().localLogistics());
        assertEquals(before.evolution().talents(), quest.evolution().talents());
        assertEquals(medical, quest.evolution().medicalSupport());
        assertSame(quest, quest.localLogistics(proof, true));
    }

    private static NativeLocalLogisticsReceipt custom(int rank, String item, int offered, int delivered,
                                                      int before, int after, int inventoryBefore, int inventoryAfter, long session) {
        return new NativeLocalLogisticsReceipt(id(1), id(2), id(3), id(4), 99, session, 6099, 6100,
                5, -1, 3, rank, item, offered, delivered, before, after, inventoryBefore, inventoryAfter, 71, 1, 999075);
    }
}

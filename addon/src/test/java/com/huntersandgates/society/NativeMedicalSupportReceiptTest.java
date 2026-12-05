package com.huntersandgates.society;

import java.math.BigInteger;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.E;
import static org.junit.jupiter.api.Assertions.*;

final class NativeMedicalSupportReceiptTest {
    private static UUID id(long value) { return new UUID(0, value); }
    private static NativeGrowthState legacy() {
        return NativeGrowthState.enroll(id(1), E, 100, 200, 50, 10, 4, 2, 0);
    }
    private static NativeGrowthState adopted() { return legacy().enableEvolution(100, 23, 105, 10, 4, 2); }
    private static NativeMedicalSupportReceipt receipt(long cycle, long wound, int healed) {
        return new NativeMedicalSupportReceipt(id(1), id(wound), id(2), id(3), cycle, healed);
    }

    @Test void authoredCalibrationIsBoundedAndPartialWorkRoundsDownBeforeNativeEfficiency() {
        assertEquals(7, receipt(5, 10, 2_000).rawXp());
        assertEquals(3, receipt(5, 10, 1_000).rawXp());
        assertEquals(0, receipt(5, 10, 100).rawXp());
        assertThrows(IllegalArgumentException.class, () -> receipt(5, 10, 2_001));
        assertThrows(IllegalArgumentException.class, () -> receipt(5, 10, 0));
        assertThrows(IllegalArgumentException.class, () -> receipt(-1, 10, 2_000));
    }

    @Test void genuineSupportUsesTheExistingExactXpOwnerWithoutInventingNativeActivities() {
        var before = adopted(); var proof = receipt(5, 10, 2_000);
        var after = before.medicalSupport(proof, true);
        assertEquals(before.evolution().progress().award(7, 1_050), after.evolution().progress());
        assertEquals(BigInteger.valueOf(30), after.evolution().progress().xp());
        assertEquals(350, after.evolution().progress().fractionalXp());
        assertEquals(before.growth(), after.growth());
        assertEquals(before.trainingSessions(), after.trainingSessions());
        assertEquals(before.raids(), after.raids());
        assertEquals(before.wins(), after.wins());
        assertEquals(before.sequence(), after.sequence());
        assertEquals(before.curve(), after.curve());
        assertEquals(before.nativeMasteryPotential(), after.nativeMasteryPotential());
        assertEquals(proof, after.evolution().medicalSupport());
    }

    @Test void duplicateChangedIdentityRollbackAndRepeatedWoundCannotReplayAnAppointment() {
        var proof = receipt(5, 10, 2_000); var once = adopted().medicalSupport(proof, true);
        assertSame(once, once.medicalSupport(proof, true));
        assertSame(once, once.medicalSupport(receipt(5, 11, 2_000), true));
        assertSame(once, once.medicalSupport(receipt(4, 12, 2_000), true));
        assertSame(once, once.medicalSupport(receipt(6, 10, 2_000), true));
        var fresh = once.medicalSupport(receipt(6, 13, 1_000), true);
        assertEquals(once.evolution().progress().award(3, 1_050), fresh.evolution().progress());
    }

    @Test void disabledAppointmentsAreConsumedAndCannotBeBankedForReenable() {
        var before = adopted(); var proof = receipt(5, 10, 2_000);
        var disabled = before.medicalSupport(proof, false);
        assertEquals(before.evolution().progress(), disabled.evolution().progress());
        assertEquals(proof, disabled.evolution().medicalSupport());
        assertSame(disabled, disabled.medicalSupport(proof, true));
        assertSame(disabled, disabled.medicalSupport(receipt(5, 11, 2_000), true));
        assertNotEquals(disabled.evolution().progress(), disabled.medicalSupport(receipt(6, 12, 2_000), true).evolution().progress());
    }

    @Test void untouchedActorsRemainAbsentAndForeignOrSelfSupportCannotEnterAnotherOwner() {
        var original = legacy();
        assertSame(original, original.medicalSupport(receipt(5, 10, 2_000), true));
        assertNull(original.evolution());
        var foreign = new NativeMedicalSupportReceipt(id(4), id(10), id(2), id(3), 5, 2_000);
        assertThrows(IllegalArgumentException.class, () -> adopted().medicalSupport(foreign, true));
        assertThrows(IllegalArgumentException.class, () -> new NativeMedicalSupportReceipt(id(1), id(10), id(1), id(3), 5, 2_000));
        assertThrows(IllegalArgumentException.class, () -> new NativeMedicalSupportReceipt(id(1), id(10), id(2), id(1), 5, 2_000));
    }

    @Test void nativeTrainingRetainsConsumedSupportAndEventIdentityBindsTheOriginalOutcome() {
        var proof = receipt(5, 10, 2_000); var before = adopted().medicalSupport(proof, true);
        var trained = before.awardEvolution(30, 11, 4, 2, true);
        assertEquals(proof, trained.evolution().medicalSupport());
        assertSame(trained, trained.medicalSupport(proof, true));
        assertEquals(proof.event(), receipt(5, 10, 2_000).event());
        assertNotEquals(proof.event(), receipt(6, 10, 2_000).event());
        assertNotEquals(proof.event(), receipt(5, 11, 2_000).event());
    }
}

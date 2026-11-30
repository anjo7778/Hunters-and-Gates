package com.huntersandgates.power;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AwakeningRulesTest {
    @Test
    void familyIdsRoundTripAndUnknownSavedIdsAreNotRerolled() {
        for (PowerFamily family : PowerFamily.values()) {
            assertEquals(family, PowerFamily.fromId(family.id()).orElseThrow());
            assertFalse(family.displayName().isBlank());
        }
        assertTrue(PowerFamily.fromId("future_family").isEmpty());
        assertTrue(PowerFamily.fromId("SANS").isEmpty());
        assertTrue(PowerFamily.fromId(null).isEmpty());
    }

    @Test
    void unrelatedAssignmentsDoNotChangeAnExistingIdentity() {
        UUID hunter = UUID.fromString("16540a20-9882-4c61-8252-54ea98138c13");
        PowerFamily first = AwakeningRules.assign(hunter, 918273645L);
        for (int index = 0; index < 1_000; index++) {
            AwakeningRules.assign(new UUID(index, index * 97L), -index);
            assertEquals(first, AwakeningRules.assign(hunter, 918273645L));
        }
    }

    @Test
    void versionOneAssignmentMatchesSavedReferenceVectors() {
        UUID hunter = UUID.fromString("16540a20-9882-4c61-8252-54ea98138c13");
        assertEquals(PowerFamily.SPIRIT_ARSENAL, AwakeningRules.assign(hunter, 0));
        assertEquals(PowerFamily.SANS, AwakeningRules.assign(hunter, 1));
        assertEquals(PowerFamily.LIGHTNING, AwakeningRules.assign(hunter, -20261130));
        assertEquals(PowerFamily.KINETIC,
                AwakeningRules.assign(UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff"), 918273645));
    }

    @Test
    void bothIdentityHalvesAndTheWorldSeedAffectTheAssignment() {
        var mostSignificantChanges = EnumSet.noneOf(PowerFamily.class);
        var leastSignificantChanges = EnumSet.noneOf(PowerFamily.class);
        var seedChanges = EnumSet.noneOf(PowerFamily.class);
        for (long value = 0; value < 256; value++) {
            mostSignificantChanges.add(AwakeningRules.assign(new UUID(value, 42), 99));
            leastSignificantChanges.add(AwakeningRules.assign(new UUID(42, value), 99));
            seedChanges.add(AwakeningRules.assign(new UUID(42, 99), value));
        }
        assertEquals(EnumSet.allOf(PowerFamily.class), mostSignificantChanges);
        assertEquals(EnumSet.allOf(PowerFamily.class), leastSignificantChanges);
        assertEquals(EnumSet.allOf(PowerFamily.class), seedChanges);
    }

    @Test
    void fixedPopulationReflectsRareSansAndTheConfiguredFamilyWeights() {
        var counts = new EnumMap<PowerFamily, Integer>(PowerFamily.class);
        for (int index = 0; index < 24_000; index++) {
            PowerFamily family = AwakeningRules.assign(new UUID(0x12345678L, index), -20261130L);
            counts.merge(family, 1, Integer::sum);
        }
        assertInRange(counts.get(PowerFamily.SANS), 1_700, 2_300);
        assertInRange(counts.get(PowerFamily.LIGHTNING), 7_500, 8_500);
        assertInRange(counts.get(PowerFamily.SPIRIT_ARSENAL), 5_500, 6_500);
        assertInRange(counts.get(PowerFamily.KINETIC), 7_500, 8_500);
    }

    @Test
    void missingIdentityCannotProduceAProfile() {
        assertThrows(NullPointerException.class, () -> AwakeningRules.assign(null, 0));
    }

    private static void assertInRange(int count, int minimum, int maximum) {
        assertTrue(count >= minimum && count <= maximum,
                () -> "Population count " + count + " is outside [" + minimum + ", " + maximum + "]");
    }
}

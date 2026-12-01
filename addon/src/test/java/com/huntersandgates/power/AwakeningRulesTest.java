package com.huntersandgates.power;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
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
        var legacy=com.huntersandgates.platform.PowerCatalog.get().enabledFamilies().stream().filter(f->Set.of("sans","lightning","spirit_arsenal","kinetic").contains(f.id())).toList();
        UUID hunter = UUID.fromString("16540a20-9882-4c61-8252-54ea98138c13");
        assertEquals(PowerFamily.SPIRIT_ARSENAL, AwakeningRules.assign(hunter, 0,legacy));
        assertEquals(PowerFamily.SANS, AwakeningRules.assign(hunter, 1,legacy));
        assertEquals(PowerFamily.LIGHTNING, AwakeningRules.assign(hunter, -20261130,legacy));
        assertEquals(PowerFamily.KINETIC,
                AwakeningRules.assign(UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff"), 918273645,legacy));
    }

    @Test
    void bothIdentityHalvesAndTheWorldSeedAffectTheAssignment() {
        var families=com.huntersandgates.platform.PowerCatalog.get().enabledFamilies();
        var mostSignificantChanges = new HashSet<PowerFamily>();
        var leastSignificantChanges = new HashSet<PowerFamily>();
        var seedChanges = new HashSet<PowerFamily>();
        for (long value = 0; value < 4096; value++) {
            mostSignificantChanges.add(AwakeningRules.assign(new UUID(value, 42), 99,families));
            leastSignificantChanges.add(AwakeningRules.assign(new UUID(42, value), 99,families));
            seedChanges.add(AwakeningRules.assign(new UUID(42, 99), value,families));
        }
        assertEquals(Set.of(PowerFamily.values()), mostSignificantChanges);
        assertEquals(Set.of(PowerFamily.values()), leastSignificantChanges);
        assertEquals(Set.of(PowerFamily.values()), seedChanges);
    }

    @Test
    void fixedPopulationReflectsRareSansAndTheConfiguredFamilyWeights() {
        var counts = new HashMap<PowerFamily, Integer>();
        var families=com.huntersandgates.platform.PowerCatalog.get().enabledFamilies();
        for (int index = 0; index < 48_000; index++) {
            PowerFamily family = AwakeningRules.assign(new UUID(0x12345678L, index), -20261130L,families);
            counts.merge(family, 1, Integer::sum);
        }
        double total=families.stream().mapToInt(f->f.weight()).sum();
        for(var f:families){double expected=48000*f.weight()/total;assertInRange(counts.get(PowerFamily.fromId(f.id()).orElseThrow()),(int)(expected*.8),(int)(expected*1.2));}
    }

    @Test void automaticPoolStaysOriginalWhileEveryKitRemainsAssignable(){
        var catalog=com.huntersandgates.platform.PowerCatalog.get();
        assertEquals(Set.of("sans","lightning","spirit_arsenal","kinetic"),catalog.awakeningFamilies().stream().map(f->f.id()).collect(java.util.stream.Collectors.toSet()));
        assertEquals(74,PowerFamily.values().length);
        for(int i=0;i<4096;i++){
            var assigned=AwakeningRules.assign(new UUID(i,~i),17);
            assertTrue(catalog.awakeningFamilies().stream().anyMatch(f->f.id().equals(assigned.id())));
        }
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

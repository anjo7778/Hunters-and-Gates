package com.huntersandgates.worldgen;

import com.huntersandgates.worldgen.CityStructureReferenceFacts.Configuration;
import com.huntersandgates.worldgen.CityStructureReferenceFacts.Decision;
import com.huntersandgates.worldgen.CityStructureReferenceFacts.Footprint;
import com.huntersandgates.worldgen.CityStructureReferenceFacts.Rules;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.worldgen.CityStructureReferenceFacts.CONFIGURED_STRUCTURE;
import static com.huntersandgates.worldgen.CityStructureReferenceFacts.VILLAGE;
import static com.huntersandgates.worldgen.CityStructureReferenceFacts.key;
import static org.junit.jupiter.api.Assertions.*;

class CityStructureReferenceFactsTest {
    private static final Rules TRANSITION = new Rules(true, false, false, true, true);

    @Test
    void distantVillageRejectsAllNineMultiSectionsWhileDirectRemainsLocal() {
        Map<Long, Integer> facts = empty(0, -167, 4, -163);
        facts.put(key(3, -165), VILLAGE);
        for (int z = -166; z <= -164; z++) for (int x = 1; x <= 3; x++) {
            var footprint = Footprint.of(x, z, x - 1, z + 166, 3, 3, true);
            assertEquals(x == 3 && z == -165 ? Decision.DIRECT : Decision.ADJACENT,
                    CityStructureReferenceFacts.classify(facts, TRANSITION, footprint));
        }
    }

    @Test
    void visibleDirectOrEmptyReferencesCannotAuthorizeAPartiallyPreparedFootprint() {
        var footprint = Footprint.of(1, -166, 0, 0, 3, 3, true);
        Map<Long, Integer> facts = empty(0, -167, 4, -163);
        assertEquals(Decision.NONE, CityStructureReferenceFacts.classify(facts, TRANSITION, footprint));
        facts.remove(key(4, -163));
        assertEquals(Decision.UNKNOWN, CityStructureReferenceFacts.classify(facts, TRANSITION, footprint));
        facts.put(key(1, -166), VILLAGE);
        assertEquals(Decision.UNKNOWN, CityStructureReferenceFacts.classify(facts, TRANSITION, footprint));
        facts.put(key(4, -163), 0);
        assertEquals(Decision.DIRECT, CityStructureReferenceFacts.classify(facts, TRANSITION, footprint));
    }

    @Test
    void flatteningAndBothIndependentAdjacentSwitchesRetainNativeMeaning() {
        var footprint = Footprint.of(0, 0, -1, -1, 1, 1, false);
        Map<Long, Integer> facts = empty(-1, -1, 1, 1);
        facts.put(key(-1, 0), VILLAGE);
        assertEquals(Decision.NONE, CityStructureReferenceFacts.classify(facts,
                new Rules(true, false, false, false, true), footprint));
        assertEquals(Decision.ADJACENT, CityStructureReferenceFacts.classify(facts,
                new Rules(true, true, false, false, true), footprint));
        assertEquals(Decision.NONE, CityStructureReferenceFacts.classify(facts,
                new Rules(true, false, true, false, true), footprint));
        assertEquals(Decision.NONE, CityStructureReferenceFacts.classify(facts,
                new Rules(false, true, true, true, true), footprint));
        facts.put(key(-1, 0), CONFIGURED_STRUCTURE);
        assertEquals(Decision.NONE, CityStructureReferenceFacts.classify(facts,
                new Rules(true, true, false, false, true), footprint));
        assertEquals(Decision.ADJACENT, CityStructureReferenceFacts.classify(facts,
                new Rules(false, false, true, false, true), footprint));
        assertEquals(Decision.ADJACENT, CityStructureReferenceFacts.classify(facts, TRANSITION, footprint));
        facts.put(key(0, 0), CONFIGURED_STRUCTURE);
        assertEquals(Decision.DIRECT, CityStructureReferenceFacts.classify(facts,
                new Rules(false, false, false, false, true), footprint));
    }

    @Test
    void singleMarkerIsNotOffsetAndDisabledAvoidanceNeedsNoReferences() {
        var footprint = Footprint.of(-21, 13, -1, -1, 1, 1, false);
        assertEquals(new Footprint(-21, 13, -21, 13, -21, 13), footprint);
        assertEquals(Decision.NONE, CityStructureReferenceFacts.classify(Map.of(),
                new Rules(false, false, false, true, false), footprint));
        assertEquals(Decision.UNKNOWN, CityStructureReferenceFacts.classify(Map.of(), TRANSITION, footprint));
        assertThrows(IllegalArgumentException.class, () -> Footprint.of(0, 0, -1, 0, 3, 3, true));
        assertThrows(IllegalArgumentException.class, () -> Footprint.of(0, 0, 0, 0, 8_192, 2, true));
        assertThrows(ArithmeticException.class, () -> Footprint.of(Integer.MAX_VALUE, 0, 0, 0, 2, 1, true));
        assertEquals(Decision.UNKNOWN, CityStructureReferenceFacts.classify(Map.of(), TRANSITION,
                Footprint.of(Integer.MIN_VALUE, 0, -1, -1, 1, 1, false)));
    }

    @Test
    void configurationFingerprintIncludesActualRegistryTagsAndAvoidanceSemantics() {
        Map<String, Integer> first = new LinkedHashMap<>();
        first.put("minecraft:village_plains", VILLAGE); first.put("minecraft:mansion", CONFIGURED_STRUCTURE);
        Map<String, Integer> reversed = new LinkedHashMap<>();
        reversed.put("minecraft:mansion", CONFIGURED_STRUCTURE); reversed.put("minecraft:village_plains", VILLAGE);
        Configuration original = Configuration.of(TRANSITION, first);
        assertEquals(original, Configuration.of(TRANSITION, reversed));
        first.put("minecraft:mansion", 0);
        assertNotEquals(original.signature(), Configuration.of(TRANSITION, first).signature());
        assertNotEquals(original.signature(), Configuration.of(new Rules(true, false, false, false, true), reversed).signature());
        assertThrows(UnsupportedOperationException.class, () -> original.structures().clear());
        assertThrows(IllegalArgumentException.class, () -> new Configuration(TRANSITION, reversed, "a".repeat(64)));
        assertThrows(IllegalArgumentException.class, () -> Configuration.of(TRANSITION, Map.of("Bad ID", VILLAGE)));
        assertThrows(IllegalArgumentException.class, () -> Configuration.of(TRANSITION, Map.of("minecraft:wrong", 4)));
    }

    @Test
    void compactFactIdentityPreservesSignedCoordinatesOrderAndAllZeroCoverage() {
        Map<Long, Integer> facts = empty(-2, -3, 1, -1);
        String fingerprint = CityStructureReferenceFacts.factsFingerprint("a".repeat(64), "b".repeat(64), facts);
        Map<Long, Integer> reverse = new LinkedHashMap<>();
        facts.keySet().stream().sorted(CityStructureReferenceFacts::compareKeys).toList().reversed()
                .forEach(k -> reverse.put(k, facts.get(k)));
        assertEquals(fingerprint, CityStructureReferenceFacts.factsFingerprint("a".repeat(64), "b".repeat(64), reverse));
        reverse.remove(key(-2, -3));
        assertNotEquals(fingerprint, CityStructureReferenceFacts.factsFingerprint("a".repeat(64), "b".repeat(64), reverse));
        assertEquals(-2, CityStructureReferenceFacts.x(key(-2, -3)));
        assertEquals(-3, CityStructureReferenceFacts.z(key(-2, -3)));
    }

    private static Map<Long, Integer> empty(int minX, int minZ, int maxX, int maxZ) {
        Map<Long, Integer> facts = new HashMap<>();
        for (int z = minZ; z <= maxZ; z++) for (int x = minX; x <= maxX; x++) facts.put(key(x, z), 0);
        return facts;
    }
}

package com.huntersandgates.dungeon.suppression;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SuppressionGateRuleTest {
    @Test void finiteAuthoredFamiliesDoNotBecomeABlanketMagicOrWeaponRule() {
        assertTrue(SuppressionGateRule.blockedFamily("fire")); assertTrue(SuppressionGateRule.blockedFamily("lightning"));
        for (var other : new String[]{"ice", "shadow", "spirit_arsenal", "sans", "healing", "Fire", "storm", ""})
            assertFalse(SuppressionGateRule.blockedFamily(other));
        assertFalse(SuppressionGateRule.blockedFamily(null));
    }
    @Test void actualInclusiveNativeBoundsUseTheWholeBlockButNotItsOutsideNeighbor() {
        var room = new SuppressionGateRule.Room(-10, 63, -20, 10, 70, 2); assertTrue(room.valid());
        assertTrue(room.contains(-10, 63, -20)); assertTrue(room.contains(10.999, 70.999, 2.999));
        assertFalse(room.contains(11, 64, 0)); assertFalse(room.contains(0, 71, 0));
        assertFalse(room.contains(0, 64, 3)); assertFalse(room.contains(-10.001, 64, 0));
        assertFalse(room.contains(Double.NaN, 64, 0)); assertFalse(room.contains(0, Double.POSITIVE_INFINITY, 0));
    }
    @Test void malformedShapeOverflowAndForeignCoordinateBoundsDoNotOwnAnArea() {
        for (var room : new SuppressionGateRule.Room[]{
                new SuppressionGateRule.Room(0, 0, 0, 19, 7, 22),
                new SuppressionGateRule.Room(0, 0, 0, 20, 8, 22),
                new SuppressionGateRule.Room(0, 0, 0, 20, 7, 23),
                new SuppressionGateRule.Room(Integer.MAX_VALUE, 0, 0, Integer.MIN_VALUE + 19, 7, 22),
                new SuppressionGateRule.Room(29_999_990, 0, 0, 30_000_010, 7, 22),
                new SuppressionGateRule.Room(0, -2049, 0, 20, -2042, 22)}) {
            assertFalse(room.valid()); assertFalse(room.contains(1, 1, 1));
        }
    }
    @Test void observedRoomDenialIsOneWayForTheSharedSourceButFreshSourcesRemainAvailable() {
        var original = new SuppressionGateRule.ObservedDenial(); var narrowed = original;
        assertTrue(original.observe(true)); assertFalse(narrowed.observe(false));
        assertFalse(original.observe(true)); assertTrue(original.denied());
        assertTrue(new SuppressionGateRule.ObservedDenial().observe(true));
    }
}

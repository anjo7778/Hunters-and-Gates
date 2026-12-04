package com.huntersandgates.evolution.combat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SupernaturalCombatRulesTest {
    @Test void contactConsumesFinitePaidOutputWithoutAmplifyingEitherAttack() {
        var equal = SupernaturalCombatRules.clash("fire", "ice", 8, 8).orElseThrow();
        assertEquals(0, equal.firstRemaining()); assertEquals(0, equal.secondRemaining());
        var uneven = SupernaturalCombatRules.clash("crystal", "wind", 12, 3).orElseThrow();
        assertEquals(9, uneven.firstRemaining()); assertEquals(0, uneven.secondRemaining());
        assertEquals(15, uneven.firstRemaining() + uneven.secondRemaining() + 2 * uneven.spentFromEach());
        assertTrue(uneven.shockImpulse() > 0 && uneven.shockImpulse() <= .6);
        assertTrue(SupernaturalCombatRules.clash("sans", "fire", 10, 10).isEmpty());
        assertTrue(SupernaturalCombatRules.clash("fire", "reality", 10, 10).isEmpty());
        assertTrue(SupernaturalCombatRules.clash("fire", "ice", Float.NaN, 10).isEmpty());
        assertTrue(SupernaturalCombatRules.clash("fire", "ice", 1025, 10).isEmpty());
    }
    @Test void simultaneousTrajectoriesRejectCrossingsAtDifferentTimesAndRemoteOrInvalidGeometry() {
        assertEquals(.5, SupernaturalCombatRules.contact(0, 0, -2, 0, 0, 4, .5).orElseThrow(), 1e-9);
        assertTrue(SupernaturalCombatRules.contact(0, 2, -2, 0, 0, 4, .5).isEmpty());
        assertTrue(SupernaturalCombatRules.contact(0, 0, -5, 0, 0, 4, .5).isEmpty());
        assertTrue(SupernaturalCombatRules.contact(0, 0, 0, 0, 0, 0, .5).isEmpty());
        assertTrue(SupernaturalCombatRules.contact(Double.NaN, 0, 0, 1, 0, 0, .5).isEmpty());
        assertTrue(SupernaturalCombatRules.contact(100, 0, 0, -1, 0, 0, .5).isEmpty());
    }
    @Test void domainCompetitionIsSpecificToCompatibleOpposingFamiliesAndLocalOutput() {
        assertTrue(SupernaturalCombatRules.opposingDomains("fire", "ice"));
        assertTrue(SupernaturalCombatRules.opposingDomains("ice", "fire"));
        assertFalse(SupernaturalCombatRules.opposingDomains("gravity", "fire"));
        assertFalse(SupernaturalCombatRules.opposingDomains("sans", "ice"));
        assertEquals(0, SupernaturalCombatRules.domainRemainder(8, 8));
        assertEquals(.75, SupernaturalCombatRules.domainRemainder(8, 2));
        assertEquals(0, SupernaturalCombatRules.domainRemainder(2, 8));
        assertEquals(1, SupernaturalCombatRules.domainRemainder(8, 0));
    }
    @Test void resolveAndNearbyAlliesCanResistPressureDespiteTheSamePowerGap() {
        assertTrue(SupernaturalCombatRules.pressureOvercomes(220, 100, 0, 0));
        assertFalse(SupernaturalCombatRules.pressureOvercomes(220, 100, .5, 0));
        assertFalse(SupernaturalCombatRules.pressureOvercomes(220, 100, 0, 2));
        assertFalse(SupernaturalCombatRules.pressureOvercomes(Double.POSITIVE_INFINITY, 100, 0, 0));
        assertFalse(SupernaturalCombatRules.pressureOvercomes(100, 0, 0, 0));
    }
    @Test void limitBreakingNeedsEarnedMasteryAnActualRecentThreatAndRemainingLife() {
        assertTrue(SupernaturalCombatRules.limitBreak(.25, .25, 40, 3, false));
        assertFalse(SupernaturalCombatRules.limitBreak(0, .25, 40, 3, false));
        assertFalse(SupernaturalCombatRules.limitBreak(.5, .25, 40, 3, false));
        assertFalse(SupernaturalCombatRules.limitBreak(.25, 0, 40, 3, false));
        assertFalse(SupernaturalCombatRules.limitBreak(.25, .25, 101, 3, false));
        assertFalse(SupernaturalCombatRules.limitBreak(.25, .25, 40, 2, false));
        assertFalse(SupernaturalCombatRules.limitBreak(.25, .25, 40, 3, true));
    }
}

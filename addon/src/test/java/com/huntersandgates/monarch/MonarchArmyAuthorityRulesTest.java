package com.huntersandgates.monarch;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonarchArmyAuthorityRulesTest {
    @Test void staggeredMembersKeepExactlyTheOriginalTenPulseOpportunities() {
        for (int admitted = 0; admitted < 20; admitted++) {
            var rules = new MonarchArmyAuthorityRules(true, 3, admitted, 200);
            for (long tick = admitted; tick < admitted + 200; tick++) for (int body = 0; body < 3; body++) {
                if (rules.pulse(body, tick, true, tick % 20 == 0))
                    assertFalse(rules.pulse(body, tick, true, true), "A duplicate callback cannot repeat an admitted strike");
            }
            assertEquals(10, rules.pulseLimit());
            for (int body = 0; body < 3; body++) {
                assertEquals(10, rules.pulseCount(body));
                assertFalse(rules.pulse(body, admitted + 200, true, true));
            }
        }
    }

    @Test void policySuspensionAndBackwardClockCannotAddOrCatchUpAttacks() {
        var rules = new MonarchArmyAuthorityRules(true, 3, 0, 200);
        assertTrue(rules.pulse(1, 6, true, false));
        assertFalse(rules.pulse(1, 0, false, true));
        assertFalse(rules.pulse(1, 20, false, true), "Switching to the ordinary cadence cannot attack again fourteen ticks later");
        assertTrue(rules.pulse(1, 40, false, true));
        assertFalse(rules.pulse(1, 46, true, false));
        assertTrue(rules.pulse(1, 86, true, false));
        assertEquals(3, rules.pulseCount(1), "Missed pulses are lost, not replayed");
        rules.close(); assertFalse(rules.pulse(1, 106, true, false));
    }

    @Test void partialAndCompleteHaveDistinctFiniteAllowances() {
        var partial = new MonarchArmyAuthorityRules(false, 3, 0, 240);
        assertTrue(partial.ownerExchange()); assertFalse(partial.ownerExchange());
        assertFalse(partial.memberExchange()); assertFalse(partial.cleave(0)); assertFalse(partial.interpose());
        var complete = new MonarchArmyAuthorityRules(true, 3, 0, 200);
        assertTrue(complete.ownerExchange()); assertTrue(complete.memberExchange());
        assertFalse(complete.ownerExchange()); assertFalse(complete.memberExchange());
        for (int member = 0; member < 3; member++) { assertTrue(complete.cleave(member)); assertFalse(complete.cleave(member)); }
        assertFalse(complete.cleave(-1)); assertFalse(complete.cleave(3));
        assertTrue(complete.interpose()); assertFalse(complete.interpose());
        complete.close(); assertFalse(complete.ownerExchangeReady()); assertFalse(complete.memberExchangeReady());
        assertFalse(complete.interpositionReady());
    }

    @Test void interpositionPreventsOnlyObservedOriginalBodyLossWithinTheExistingHit() {
        assertEquals(4, MonarchArmyAuthorityRules.redirect(40, 36));
        assertEquals(1, MonarchArmyAuthorityRules.redirect(2, 36));
        assertEquals(.5f, MonarchArmyAuthorityRules.redirect(10, .5f));
        assertEquals(0, MonarchArmyAuthorityRules.redirect(Float.NaN, 36));
        assertEquals(0, MonarchArmyAuthorityRules.confirmed(4, 36, 36));
        assertEquals(2, MonarchArmyAuthorityRules.confirmed(4, 36, 34));
        assertEquals(4, MonarchArmyAuthorityRules.confirmed(4, 36, 12));
        assertEquals(0, MonarchArmyAuthorityRules.confirmed(4, 36, Float.NaN));
    }
}

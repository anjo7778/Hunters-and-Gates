package com.huntersandgates.monarch;

import com.huntersandgates.families.sans.MonarchJudgmentAid;
import com.huntersandgates.families.sans.MonarchJudgmentRules;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonarchJudgmentAidTest {
    @Test void aidRequiresExactFreshWoundAndNeverExceedsMissingHealthOrSharedReserve() {
        var aid = new MonarchJudgmentAid();
        var attacker = UUID.randomUUID();
        var patient = UUID.randomUUID();
        assertEquals(0d, aid.quote(attacker, patient, 100, 10, 32));
        aid.observe(attacker, patient, 4, 100);
        assertEquals(2d, aid.quote(attacker, patient, 140, 10, 32));
        assertEquals(0d, aid.quote(attacker, patient, 141, 10, 32));
        assertEquals(0d, aid.quote(attacker, patient, 99, 10, 32));
        assertEquals(0d, aid.quote(attacker, UUID.randomUUID(), 110, 10, 32));
        assertEquals(.5, aid.quote(attacker, patient, 110, .5, 32));
        assertEquals(.25, aid.quote(attacker, patient, 110, 10, .25));
        assertFalse(aid.commit(attacker, patient, 110, 10, 32, 3));
        assertTrue(aid.commit(attacker, patient, 110, 10, 32, 2));
        aid.observe(attacker, patient, 12, 120);
        assertEquals(0d, aid.quote(attacker, patient, 120, 10, 32));
    }

    @Test void retaliationAndAidSpendOneFiniteReserveWithAtMostThreeAidAttempts() {
        var aid = new MonarchJudgmentAid();
        var debt = new MonarchJudgmentRules(true);
        var patient = UUID.randomUUID();
        for (int i = 0; i < 3; i++) {
            var attacker = UUID.randomUUID();
            debt.observe(attacker, 12);
            assertTrue(debt.commit(attacker, 6));
            aid.observe(attacker, patient, 4, 100);
            assertTrue(aid.commit(attacker, patient, 110, 10, debt.remainingReturn(), 2));
            assertTrue(debt.spendAid(2));
        }
        assertEquals(8d, debt.remainingReturn());
        var fourth = UUID.randomUUID();
        aid.observe(fourth, patient, 4, 100);
        assertEquals(0d, aid.quote(fourth, patient, 110, 10, 32));
        assertFalse(debt.spendAid(3));
        assertFalse(debt.spendAid(Double.NaN));
        assertEquals(8d, debt.remainingReturn());
    }

    @Test void escapedTargetsLoseWoundsAndStorageIsBounded() {
        var aid = new MonarchJudgmentAid();
        var patient = UUID.randomUUID();
        for (int i = 0; i < 100; i++) aid.observe(new UUID(1,i), patient, 6, 100);
        assertEquals(8, aid.attackers().size());
        aid.forget(new UUID(1,0));
        assertEquals(0d, aid.quote(new UUID(1,0), patient, 110, 10, 32));
        aid.observe(new UUID(1,99), patient, 1, 110);
        assertEquals(1d, aid.quote(new UUID(1,99), patient, 110, 10, 32));
    }
}

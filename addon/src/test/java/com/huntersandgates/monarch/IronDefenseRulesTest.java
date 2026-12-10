package com.huntersandgates.monarch;

import java.util.ArrayList;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IronDefenseRulesTest {
    @Test void inspectingCounterReadinessCannotSpendRenewOrRestoreItsOriginalImpact(){
        var state=new IronDefenseRules();var aggressor=UUID.randomUUID();var foreign=UUID.randomUUID();
        assertFalse(state.available(aggressor,10));
        assertEquals(2,state.prevented(aggressor,10,8));
        assertFalse(state.available(foreign,11));assertFalse(state.available(aggressor,9));
        assertTrue(state.available(aggressor,11));assertTrue(state.available(aggressor,11));
        assertEquals(2,state.consume(aggressor,12));assertFalse(state.available(aggressor,12));
        assertEquals(1,state.prevented(aggressor,20,4));assertTrue(state.available(aggressor,79));
        assertFalse(state.available(aggressor,80));assertEquals(0,state.consume(aggressor,80));
        assertFalse(state.available(aggressor,81));assertEquals(3,state.credited());
    }
    @Test void onlyNewPreventedHarmCanFundTheSameAggressorsCounter() {
        var state = new IronDefenseRules();
        var first = UUID.randomUUID();
        var other = UUID.randomUUID();
        assertEquals(0, state.consume(first, 10));
        assertEquals(2, state.prevented(first, 10, 8));
        assertEquals(0, state.consume(other, 11));
        assertEquals(2, state.consume(first, 11));
        assertEquals(0, state.consume(first, 11));
        assertEquals(0, state.consume(first, 12));
        assertEquals(1, state.prevented(first, 13, 4));
        assertEquals(1, state.consume(first, 14));
    }

    @Test void expiryEscapeAndConsumptionNeverRefundTheWholeCastLimit() {
        var state = new IronDefenseRules();
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        assertEquals(6, state.prevented(first, 10, 24));
        state.forget(first);
        assertEquals(0, state.consume(first, 11));
        assertEquals(3, state.prevented(second, 11, 24));
        assertEquals(0, state.consume(second, 71));
        assertEquals(0, state.prevented(first, 72, 36));
        state.clear();
        assertEquals(0, state.prevented(first, 73, 36));
        assertEquals(9, state.credited());
    }

    @Test void distinctAggressorsAndPerTargetEnergyStayFiniteUnderSpam() {
        var state = new IronDefenseRules();
        var ids = new ArrayList<UUID>();
        for (int i = 0; i < 100; i++) {
            var id = UUID.randomUUID(); ids.add(id);
            state.prevented(id, 10, 4);
        }
        assertEquals(4, state.aggressors().size());
        assertEquals(4, state.credited());
        assertEquals(0, state.consume(ids.get(4), 11));
        assertEquals(5, state.prevented(ids.getFirst(), 11, Double.MAX_VALUE));
        assertEquals(6, state.consume(ids.getFirst(), 12));
        assertEquals(0, state.prevented(ids.get(4), 12, 20));
        assertEquals(9, state.credited());
    }

    @Test void rewoundOrInvalidObservationsCannotResurrectOldReceipts() {
        var state = new IronDefenseRules();
        var id = UUID.randomUUID();
        assertEquals(0, state.prevented(null, 10, 8));
        assertEquals(0, state.prevented(id, 10, Double.NaN));
        assertEquals(0, state.prevented(id, 10, Double.POSITIVE_INFINITY));
        assertEquals(0, state.prevented(id, 10, -1));
        assertEquals(2, state.prevented(id, 20, 8));
        assertEquals(0, state.consume(id, 19));
        assertEquals(0, state.consume(id, 20));
        assertEquals(2, state.credited());
        assertEquals(0, state.prevented(id, -1, 8));
    }

    @Test void allyProtectionNeedsActualInterpositionAndSpendsOnlyRemainingDefense() {
        assertTrue(IronDefenseRules.interposed(4, 4, 16, true));
        assertFalse(IronDefenseRules.interposed(4, 36, 16, true));
        assertFalse(IronDefenseRules.interposed(4, 4, 16, false));
        assertFalse(IronDefenseRules.interposed(17, 4, 16, true));
        assertFalse(IronDefenseRules.interposed(0, 4, 16, true));
        assertFalse(IronDefenseRules.interposed(Double.NaN, 4, 16, true));
        assertEquals(7, IronDefenseRules.protection(20, 36), .0001);
        assertEquals(2, IronDefenseRules.protection(20, 2), .0001);
        assertEquals(0, IronDefenseRules.protection(Float.NaN, 36));
        assertEquals(0, IronDefenseRules.protection(20, 0));
        assertEquals(0, IronDefenseRules.protection(20, Double.POSITIVE_INFINITY));
    }

    @Test void counterImpulseAndSecondaryDamageCannotGrowBeyondTheRecordedImpact() {
        assertEquals(0, IronDefenseRules.counterForce(Double.NaN));
        assertEquals(0, IronDefenseRules.breachBudget(-1));
        assertEquals(.4, IronDefenseRules.counterForce(2), .0001);
        assertEquals(.8, IronDefenseRules.counterForce(Double.MAX_VALUE), .0001);
        assertEquals(2, IronDefenseRules.breachBudget(2));
        assertEquals(6, IronDefenseRules.breachBudget(Double.MAX_VALUE));
    }
}

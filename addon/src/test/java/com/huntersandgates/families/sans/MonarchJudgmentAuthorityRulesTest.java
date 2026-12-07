package com.huntersandgates.families.sans;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.families.sans.MonarchJudgmentAuthorityRules.Action.*;
import static org.junit.jupiter.api.Assertions.*;

final class MonarchJudgmentAuthorityRulesTest {
    @Test void bothQualitativeActionsSpendTheSameFiniteOriginalReturnReserveExactlyOnce() {
        var paid = new MonarchJudgmentRules(false); var authority = new MonarchJudgmentAuthorityRules(paid);
        assertTrue(paid.spendAid(2), "Actual original aid is already debited before its positive restoration callback");
        assertTrue(authority.reserve(REPRIEVE, 2)); assertEquals(20, paid.remainingReturn());
        assertTrue(authority.reserve(SENTENCE, 2)); assertEquals(18, paid.remainingReturn());
        for (int i = 0; i < 30; i++) { assertFalse(authority.reserve(REPRIEVE, 2)); assertFalse(authority.reserve(SENTENCE, 2)); }
        assertEquals(18, paid.remainingReturn());
    }
    @Test void damageReturnAidAndAuthorityCannotOverdrawEachOther() {
        var paid = new MonarchJudgmentRules(false); var authority = new MonarchJudgmentAuthorityRules(paid); var attacker = UUID.randomUUID();
        for (int i = 0; i < 3; i++) { paid.observe(attacker, 12); assertTrue(paid.commit(attacker, 6)); }
        assertEquals(6, paid.remainingReturn());
        assertTrue(authority.reserve(REPRIEVE, 1)); assertTrue(paid.spendAid(2)); assertTrue(authority.reserve(SENTENCE, 1));
        assertEquals(0, paid.remainingReturn()); paid.observe(attacker, 12);
        assertEquals(0, paid.quote(attacker)); assertFalse(paid.spendAid(1));
    }
    @Test void failedOrNonfiniteRestorationCannotReserveEitherAction() {
        var paid = new MonarchJudgmentRules(true); var authority = new MonarchJudgmentAuthorityRules(paid);
        for (double value : new double[]{0, -1, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY}) {
            assertFalse(authority.reserve(REPRIEVE, value)); assertFalse(authority.reserve(SENTENCE, value));
        }
        assertFalse(authority.reserve(null, 2)); assertEquals(32, paid.remainingReturn());
        assertFalse(authority.reserved(REPRIEVE)); assertFalse(authority.reserved(SENTENCE));
    }
    @Test void insufficientOriginalReserveDoesNotCreateAFreeActionOrRefill() {
        var paid = new MonarchJudgmentRules(false); var authority = new MonarchJudgmentAuthorityRules(paid);
        for (int i = 0; i < 11; i++) assertTrue(paid.spendAid(2));
        assertTrue(paid.spendAid(1)); assertEquals(1, paid.remainingReturn());
        assertFalse(authority.reserve(REPRIEVE, 2)); assertFalse(authority.reserve(SENTENCE, 2));
        assertEquals(1, paid.remainingReturn()); assertFalse(authority.reserved(REPRIEVE));
        paid.observe(UUID.randomUUID(), 100); assertEquals(1, paid.remainingReturn());
    }
    @Test void nativeEffectVetoCannotReplayAnAlreadyReservedAttempt() {
        var paid = new MonarchJudgmentRules(false); var authority = new MonarchJudgmentAuthorityRules(paid);
        assertTrue(authority.reserve(REPRIEVE, 1));
        // The real native callback can veto or remove the source. It never returns a reservation/refund token.
        assertFalse(authority.reserve(REPRIEVE, 1)); assertEquals(22, paid.remainingReturn());
        authority.close(); assertFalse(authority.reserve(SENTENCE, 1));
        assertEquals(22, paid.remainingReturn()); assertTrue(authority.reserved(REPRIEVE)); assertFalse(authority.reserved(SENTENCE));
    }
    @Test void closureIsPermanentAndTheSentenceRequestIsBounded() {
        var paid = new MonarchJudgmentRules(true); var authority = new MonarchJudgmentAuthorityRules(paid);
        authority.close(); authority.close(); assertFalse(authority.reserve(REPRIEVE, 2)); assertFalse(authority.reserve(SENTENCE, 2));
        assertEquals(32, paid.remainingReturn()); assertEquals(20, MonarchJudgmentAuthorityRules.SENTENCE_TICKS);
        assertEquals(2, MonarchJudgmentAuthorityRules.COST);
    }
}

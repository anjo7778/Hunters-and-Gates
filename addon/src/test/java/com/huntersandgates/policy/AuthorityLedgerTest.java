package com.huntersandgates.policy;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AuthorityLedgerTest {
    private static UUID id(long n) { return new UUID(7, n); }
    private static PowerHolder player(long n) { return PowerHolder.player(id(n)); }
    private static AuthorityLedger issued() {
        var ledger = new AuthorityLedger(); assertTrue(ledger.issue(player(1), id(2), id(3))); return ledger;
    }
    @Test void exceptionalRewardCannotBeFarmedOrReplayedByAnotherHolder() {
        var ledger = issued(); var before = ledger.fragmentRows();
        assertFalse(ledger.issue(player(1), id(4), id(5)));
        assertFalse(ledger.issue(player(6), id(2), id(7)));
        assertFalse(ledger.issue(player(6), id(8), id(3)));
        assertEquals(before, ledger.fragmentRows());
    }
    @Test void possessionNeedsDeliveryCustodyAndOneWayConsumption() {
        var ledger = issued();
        assertFalse(ledger.attune(player(1), id(3), id(9)));
        assertFalse(ledger.delivered(player(2), id(3)));
        assertTrue(ledger.delivered(player(1), id(3)));
        assertFalse(ledger.attune(PowerHolder.nativeHunter(id(1)), id(3), id(9)));
        assertTrue(ledger.attune(player(1), id(3), id(9)));
        assertFalse(ledger.attune(player(1), id(3), id(10)));
        assertFalse(ledger.transfer(player(1), player(2), id(3)));
        assertTrue(ledger.held(player(1)).isEmpty());
    }
    @Test void transferInvalidatesOldCustodyWithoutGrantingRecipientAuthority() {
        var ledger = issued(); ledger.delivered(player(1), id(3));
        assertTrue(ledger.transfer(player(1), player(6), id(3)));
        assertFalse(ledger.attune(player(1), id(3), id(9)));
        assertFalse(ledger.claim(player(6), id(11), false));
        assertTrue(ledger.attune(player(6), id(3), id(9)));
        assertTrue(ledger.reward(player(1)).isPresent());
        assertFalse(ledger.issue(player(1), id(12), id(13)));
    }
    @Test void separateTrialReceiptsCannotSkipOrDuplicateClaims() {
        var ledger = issued(); ledger.delivered(player(1), id(3));
        assertFalse(ledger.claim(player(1), id(11), false));
        ledger.attune(player(1), id(3), id(9));
        assertFalse(ledger.claim(player(1), id(11), true));
        assertFalse(ledger.claim(player(1), id(2), false));
        assertTrue(ledger.claim(player(1), id(11), false));
        assertFalse(ledger.claim(player(1), id(12), false));
        assertFalse(ledger.claim(player(1), id(11), true));
        assertTrue(ledger.claim(player(1), id(12), true));
        assertFalse(ledger.claim(player(1), id(13), true));
    }
    @Test void journalRoundTripPreservesSpentInstancesAndEarnedClaims() {
        var ledger = issued(); ledger.delivered(player(1), id(3)); ledger.attune(player(1), id(3), id(9));
        ledger.claim(player(1), id(11), false); ledger.compareQuest(player(1), "", "a new\nqualified quest");
        var loaded = AuthorityLedger.decode(ledger.fragmentRows(), ledger.questRows());
        assertEquals(ledger.fragmentRows(), loaded.fragmentRows()); assertEquals(ledger.questRows(), loaded.questRows());
        assertFalse(loaded.attune(player(1), id(3), id(10)));
        assertFalse(loaded.compareQuest(player(1), "stale", "replacement"));
        assertEquals("a new\nqualified quest", loaded.quest(player(1)));
    }
    @Test void missingItemRecoveryInvalidatesEveryOldCopyWithoutMintingAnotherReward() {
        var ledger=issued();ledger.delivered(player(1),id(3));
        assertFalse(ledger.recoverItem(player(9),id(3),id(15)));
        assertTrue(ledger.recoverItem(player(1),id(3),id(15)));
        assertTrue(ledger.fragment(id(3)).isEmpty());
        assertEquals(id(15),ledger.reward(player(1)).orElseThrow().instance());
        assertFalse(ledger.attune(player(1),id(3),id(16)));
        assertFalse(ledger.issue(player(1),id(17),id(18)));
        assertTrue(ledger.delivered(player(1),id(15)));assertTrue(ledger.attune(player(1),id(15),id(16)));
        assertFalse(ledger.recoverItem(player(1),id(15),id(19)));
    }
    @Test void corruptOrDuplicateJournalCannotBecomeEmptyFreshProgress() {
        var ledger = issued(); var rows = ledger.fragmentRows();
        assertThrows(IllegalArgumentException.class, () -> AuthorityLedger.decode(List.of(rows.getFirst(), rows.getFirst()), List.of()));
        assertThrows(IllegalArgumentException.class, () -> AuthorityLedger.decode(List.of(rows.getFirst().replace("|0|-|-|-", "|0|-|"+id(11)+"|-")), List.of()));
        assertThrows(IllegalArgumentException.class, () -> AuthorityLedger.decode(rows, List.of(player(1).key()+"|YWJj")));
        assertThrows(IllegalArgumentException.class, () -> AuthorityLedger.decode(List.of("not a fragment"), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new AuthorityLedger.Fragment(id(3),player(1),id(2),player(1),true,id(9),id(9),null));
    }
}

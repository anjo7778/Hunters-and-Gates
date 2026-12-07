package com.huntersandgates.policy;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.AuthorityLedger.*;
import static com.huntersandgates.policy.AuthorityLedgerFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

final class AuthorityLedgerTest {
    @Test void knownNpcDiscoveriesStayWithTheOriginalTypedFinderAcrossTransfersAndSnapshots() {
        var finder = PowerHolder.nativeHunter(id(80));
        var nativeLot = new Custody(CustodyKind.HUNTER_LOT, finder.id(), id(81));
        var pending = AuthorityLedger.empty().prepareDiscovery(PROOF, FRAGMENT, "judgment", nativeLot, ISSUE);
        assertTrue(pending.knownDiscoveries(finder).isEmpty());
        var issued = pending.commit(ISSUE, ISSUE_RECEIPT, 101);
        var expected = java.util.List.of(new KnownDiscovery(PROOF.event(), "judgment", PROOF.tick()));
        assertEquals(expected, issued.knownDiscoveries(finder));
        assertSame(issued.knownDiscoveries(finder), issued.knownDiscoveries(finder));
        assertTrue(pending.knownDiscoveries(finder).isEmpty());
        assertTrue(issued.knownDiscoveries(PowerHolder.player(finder.id())).isEmpty());
        assertTrue(issued.knownDiscoveries(PowerHolder.entityHunter(finder.id())).isEmpty());
        var moved = issued.prepareTransfer(id(82), FRAGMENT, 1, nativeLot, GUILD_LOT, 110)
                .commit(id(82), id(83), 111);
        assertEquals(expected, moved.knownDiscoveries(finder));
        assertTrue(moved.knownDiscoveries(PowerHolder.nativeHunter(GUILD_LOT.owner())).isEmpty());
    }

    @Test void privateDiscoveryResearchRequiresCommittedOriginalIssuance() {
        assertTrue(AuthorityLedger.empty().knownDiscoveries(PLAYER).isEmpty());
        assertTrue(AuthorityLedger.empty().discoverNone(PROOF).knownDiscoveries(PLAYER).isEmpty());
        assertTrue(prepared().knownDiscoveries(PLAYER).isEmpty());
        assertTrue(prepared().cancel(ISSUE, 101).knownDiscoveries(PLAYER).isEmpty());

        var expected = new KnownDiscovery(PROOF.event(), "judgment", PROOF.tick());
        assertEquals(java.util.List.of(expected), issued().knownDiscoveries(PLAYER));
        assertEquals(java.util.List.of(expected), attuned().knownDiscoveries(PLAYER));
        assertEquals(java.util.List.of(expected), complete().knownDiscoveries(PLAYER));
        assertTrue(issued().knownDiscoveries(null).isEmpty());
        assertTrue(issued().knownDiscoveries(PowerHolder.nativeHunter(PLAYER.id())).isEmpty());
        assertTrue(issued().knownDiscoveries(PowerHolder.entityHunter(PLAYER.id())).isEmpty());
        assertTrue(issued().knownDiscoveries(PowerHolder.player(id(99))).isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> issued().knownDiscoveries(PLAYER).clear());

        var buyer = PowerHolder.player(id(90));
        var buyerLot = new Custody(CustodyKind.PLAYER_LOT, buyer.id(), id(91));
        var moved = issued().prepareTransfer(id(92), FRAGMENT, 1, INVENTORY, buyerLot, 110)
                .commit(id(92), id(93), 111);
        assertEquals(java.util.List.of(expected), moved.knownDiscoveries(PLAYER));
        assertTrue(moved.knownDiscoveries(buyer).isEmpty());
    }

    @Test void durableEmptyDiscoveryCannotBeRerolledByRestartSettingsOrAnotherEventId() {
        var none = AuthorityLedger.empty().discoverNone(PROOF);
        assertSame(none, none.discoverNone(PROOF));
        assertFalse(none.discoveries().get(PROOF.event()).found());
        var defaults = none.settings();
        var certain = none.withSettings(new AuthoritySettings(true, true, true, false, 1_000_000, defaults.npcAccess()));
        assertThrows(IllegalArgumentException.class, () -> certain.prepareDiscovery(PROOF, FRAGMENT, "judgment", INVENTORY, ISSUE));
        var changedEvent = new Provenance(id(50), PROOF.source(), PROOF.dimension(), PROOF.encounter(), 200);
        assertThrows(IllegalArgumentException.class, () -> certain.discoverNone(changedEvent));
        assertEquals(1, certain.discoveries().size());
        assertTrue(certain.fragments().isEmpty());
    }

    @Test void preparedIssuanceIsReservedAndCancellationLeavesAnUnusableTombstone() {
        var pending = prepared();
        assertEquals(0, pending.fragment(FRAGMENT).orElseThrow().revision());
        assertFalse(pending.fragment(FRAGMENT).orElseThrow().available());
        assertThrows(IllegalArgumentException.class, () -> pending.beginAttempt(ATTUNE, PLAYER, "judgment", Stage.ATTUNED, FRAGMENT, 110));
        var cancelled = pending.cancel(ISSUE, 101);
        assertSame(cancelled, cancelled.cancel(ISSUE, 101));
        assertSame(cancelled, cancelled.prepareDiscovery(PROOF, FRAGMENT, "judgment", INVENTORY, ISSUE));
        assertFalse(cancelled.fragment(FRAGMENT).orElseThrow().issued());
        assertNull(cancelled.fragment(FRAGMENT).orElseThrow().reservation());
        assertThrows(IllegalArgumentException.class, () -> cancelled.commit(ISSUE, id(50), 102));
        assertThrows(IllegalArgumentException.class, () -> cancelled.prepareTransfer(id(51), FRAGMENT, 0, INVENTORY, PLAYER_LOT, 103));
    }

    @Test void issueAndTransferIncrementPhysicalRevisionOnlyOnCommit() {
        var materialized = issued();
        assertEquals(1, materialized.fragment(FRAGMENT).orElseThrow().revision());
        var reserved = materialized.prepareTransfer(id(50), FRAGMENT, 1, INVENTORY, PLAYER_LOT, 110);
        assertEquals(1, reserved.fragment(FRAGMENT).orElseThrow().revision());
        assertEquals(INVENTORY, reserved.fragment(FRAGMENT).orElseThrow().custody());
        assertFalse(reserved.fragment(FRAGMENT).orElseThrow().available());
        assertThrows(IllegalArgumentException.class, () -> reserved.prepareTransfer(id(51), FRAGMENT, 1, INVENTORY, GUILD_LOT, 110));
        var moved = reserved.commit(id(50), id(52), 111);
        assertEquals(2, moved.fragment(FRAGMENT).orElseThrow().revision());
        assertEquals(PLAYER_LOT, moved.fragment(FRAGMENT).orElseThrow().custody());
        assertSame(moved, moved.commit(id(50), id(52), 111));
        assertSame(moved, moved.prepareTransfer(id(50), FRAGMENT, 1, INVENTORY, PLAYER_LOT, 110));
        assertThrows(IllegalArgumentException.class, () -> moved.commit(id(50), id(53), 111));
        assertThrows(IllegalArgumentException.class, () -> moved.commit(id(50), id(52), 112));
        assertThrows(IllegalArgumentException.class, () -> moved.prepareTransfer(id(54), FRAGMENT, 1, PLAYER_LOT, GUILD_LOT, 112));
        assertThrows(IllegalArgumentException.class, () -> moved.prepareTransfer(id(54), FRAGMENT, 2, INVENTORY, GUILD_LOT, 112));
    }

    @Test void nativeReceiptCannotPayTwoCustodyTransactionsAndFailureLeavesOriginalReservation() {
        var reserved = issued().prepareTransfer(id(50), FRAGMENT, 1, INVENTORY, PLAYER_LOT, 110);
        assertThrows(IllegalArgumentException.class, () -> reserved.commit(id(50), ISSUE_RECEIPT, 111));
        assertEquals(id(50), reserved.fragment(FRAGMENT).orElseThrow().reservation());
        assertEquals(TxStatus.PREPARED, reserved.transactions().get(id(50)).state());
        assertEquals(INVENTORY, reserved.transactions().get(id(50)).source());
        assertEquals(PLAYER_LOT, reserved.transactions().get(id(50)).destination());
        assertEquals(1, reserved.transactions().get(id(50)).expectedFragmentRevision());
    }

    @Test void cancelledTransferPreservesCustodyAndCannotOverlapAReplacement() {
        var cancelled = issued().prepareTransfer(id(50), FRAGMENT, 1, INVENTORY, PLAYER_LOT, 110).cancel(id(50), 112);
        assertEquals(1, cancelled.fragment(FRAGMENT).orElseThrow().revision());
        assertEquals(INVENTORY, cancelled.fragment(FRAGMENT).orElseThrow().custody());
        assertThrows(IllegalArgumentException.class, () -> cancelled.prepareTransfer(id(51), FRAGMENT, 1, INVENTORY, GUILD_LOT, 111));
        var transferred = cancelled.prepareTransfer(id(51), FRAGMENT, 1, INVENTORY, GUILD_LOT, 112).commit(id(51), id(52), 113);
        assertEquals(GUILD_LOT, transferred.fragment(FRAGMENT).orElseThrow().custody());
        assertEquals(2, transferred.fragment(FRAGMENT).orElseThrow().revision());
        assertThrows(IllegalArgumentException.class, () -> transferred.beginAttempt(ATTUNE, PLAYER, "judgment", Stage.ATTUNED, FRAGMENT, 114));
    }

    @Test void attunementRequiresCurrentTypedOwnerAndMaterializedIdentity() {
        var materialized = issued();
        assertThrows(IllegalArgumentException.class, () -> new Custody(CustodyKind.PLAYER_INVENTORY, PLAYER.id(), id(99)));
        assertThrows(IllegalArgumentException.class, () -> materialized.beginAttempt(ATTUNE, PowerHolder.player(id(99)), "judgment", Stage.ATTUNED, FRAGMENT, 110));
        assertThrows(IllegalArgumentException.class, () -> materialized.beginAttempt(ATTUNE, PowerHolder.entityHunter(PLAYER.id()), "judgment", Stage.ATTUNED, FRAGMENT, 110));
        assertThrows(IllegalArgumentException.class, () -> materialized.beginAttempt(ATTUNE, PLAYER, "frost", Stage.ATTUNED, FRAGMENT, 110));
        assertThrows(IllegalArgumentException.class, () -> materialized.beginAttempt(ATTUNE, PLAYER, "judgment", Stage.ATTUNED, FRAGMENT, 100));
        assertThrows(IllegalArgumentException.class, () -> materialized.beginAttempt(ATTUNE, PLAYER, "judgment", Stage.PARTIAL, FRAGMENT, 110));
        assertThrows(IllegalArgumentException.class, () -> materialized.beginAttempt(ATTUNE, PLAYER, "judgment", Stage.COMPLETE, FRAGMENT, 110));
    }

    @Test void activeAttunementOwnsCustodyUntilAbandonedAndHasNoFreeGrant() {
        var active = activeAttunement();
        assertThrows(IllegalArgumentException.class, () -> active.prepareTransfer(id(50), FRAGMENT, 1, INVENTORY, PLAYER_LOT, 111));
        assertThrows(IllegalArgumentException.class, () -> active.prepareConsumption(CONSUME, FRAGMENT, 1, ATTUNE, 111));
        assertTrue(active.progress().isEmpty());
        var abandoned = active.abandonAttempt(ATTUNE, 112);
        assertSame(abandoned, abandoned.abandonAttempt(ATTUNE, 112));
        var moved = abandoned.prepareTransfer(id(50), FRAGMENT, 1, INVENTORY, PLAYER_LOT, 113).commit(id(50), id(51), 114);
        assertEquals(2, moved.fragment(FRAGMENT).orElseThrow().revision());
        assertTrue(moved.progress().isEmpty());
    }

    @Test void originalFactsFreezeBeforePhysicalConsumptionAndCannotBeRetrofitted() {
        var earned = earnedAttunement();
        var pending = earned.prepareConsumption(CONSUME, FRAGMENT, 1, ATTUNE, 112);
        assertSame(pending, pending.recordFact(ATTUNE, ATTUNE_FACT));
        assertThrows(IllegalArgumentException.class, () -> pending.recordFact(ATTUNE, fact(50, "judgment:second_guard", 113)));
        assertThrows(IllegalArgumentException.class, () -> pending.abandonAttempt(ATTUNE, 113));
        var spent = pending.commit(CONSUME, CONSUME_RECEIPT, 113);
        assertEquals(2, spent.fragment(FRAGMENT).orElseThrow().revision());
        assertTrue(spent.fragment(FRAGMENT).orElseThrow().consumed());
        assertTrue(spent.progress().isEmpty(), "Native debit alone is not an attunement award");
        assertThrows(IllegalArgumentException.class, () -> spent.recordFact(ATTUNE, fact(50, "judgment:second_guard", 114)));
        assertThrows(IllegalArgumentException.class, () -> spent.prepareTransfer(id(51), FRAGMENT, 2, INVENTORY, PLAYER_LOT, 114));
    }

    @Test void provenCancelledConsumptionAllowsContinuingTheOriginalAttemptWithoutRefund() {
        var cancelled = earnedAttunement().prepareConsumption(CONSUME, FRAGMENT, 1, ATTUNE, 112).cancel(CONSUME, 113);
        var more = cancelled.recordFact(ATTUNE, fact(50, "judgment:second_guard", 114));
        var completed = more.prepareConsumption(id(51), FRAGMENT, 1, ATTUNE, 115).commit(id(51), id(52), 116)
                .completeAttempt(ATTUNE, Set.of(ATTUNE_FACT.event(), id(50)), id(51), 117);
        assertEquals(Stage.ATTUNED, completed.progress(PLAYER, "judgment").orElseThrow().stage());
        assertEquals(2, completed.fragment(FRAGMENT).orElseThrow().revision());
        assertEquals(TxStatus.CANCELLED, completed.transactions().get(CONSUME).status());
    }

    @Test void laterAuthorityStagesRequireDistinctCompletedAttemptsAndOriginalConsumedFragment() {
        var first = attuned();
        assertEquals(Stage.ATTUNED, first.progress(PLAYER, "judgment").orElseThrow().stage());
        assertThrows(IllegalArgumentException.class, () -> first.beginAttempt(id(50), PLAYER, "judgment", Stage.COMPLETE, FRAGMENT, 120));
        assertThrows(IllegalArgumentException.class, () -> first.beginAttempt(ATTUNE, PLAYER, "judgment", Stage.PARTIAL, FRAGMENT, 120));
        var partial = partial();
        assertEquals(Stage.PARTIAL, partial.progress(PLAYER, "judgment").orElseThrow().stage());
        var full = complete(); var progress = full.progress(PLAYER, "judgment").orElseThrow();
        assertEquals(Stage.COMPLETE, progress.stage());
        assertEquals(Set.of(ATTUNE, PARTIAL, COMPLETE), Set.of(progress.attunement(), progress.partial(), progress.complete()));
        assertEquals(FRAGMENT, progress.fragment());
        assertEquals(2, full.fragment(FRAGMENT).orElseThrow().revision());
        assertEquals(1, full.transactions().values().stream().filter(tx -> tx.kind() == TxKind.CONSUME).count());
        for (var attempt : full.attempts().values()) assertEquals(CONSUME, attempt.consumedBy());
        assertSame(full, full.completeAttempt(COMPLETE, Set.of(COMPLETE_FACT.event()), CONSUME, 132));
    }

    @Test void foreignFactsReceiptsAndConflictingReplaysCannotBecomeQualifications() {
        var earned = earnedAttunement();
        assertThrows(IllegalArgumentException.class, () -> earned.completeAttempt(ATTUNE, Set.of(ATTUNE_FACT.event()), ISSUE, 112));
        var spent = earned.prepareConsumption(CONSUME, FRAGMENT, 1, ATTUNE, 112).commit(CONSUME, CONSUME_RECEIPT, 113);
        assertThrows(IllegalArgumentException.class, () -> spent.completeAttempt(ATTUNE, Set.of(id(99)), CONSUME, 114));
        assertThrows(IllegalArgumentException.class, () -> spent.completeAttempt(ATTUNE, Set.of(), CONSUME, 114));
        var next = attuned().beginAttempt(PARTIAL, PLAYER, "judgment", Stage.PARTIAL, FRAGMENT, 120);
        assertThrows(IllegalArgumentException.class, () -> next.recordFact(PARTIAL, ATTUNE_FACT));
        var forged = new Fact(ATTUNE_FACT.event(), "judgment:fake", ATTUNE_FACT.encounter(), null, null, ATTUNE_FACT.tick());
        assertThrows(IllegalArgumentException.class, () -> earned.recordFact(ATTUNE, forged));
        assertSame(earned, earned.recordFact(ATTUNE, ATTUNE_FACT));
    }

    @Test void nativeHunterCompleteIsOffByDefaultAndIdentityPolicyCanSuspendWithoutErasingProof() {
        var defaults = AuthoritySettings.defaults(); var hunter = PowerHolder.nativeHunter(id(80));
        assertTrue(defaults.permits(hunter, "judgment", Stage.ATTUNED));
        assertTrue(defaults.permits(hunter, "judgment", Stage.PARTIAL));
        assertFalse(defaults.permits(hunter, "judgment", Stage.COMPLETE));
        assertFalse(defaults.permits(PowerHolder.entityHunter(id(80)), "judgment", Stage.PARTIAL));
        assertTrue(defaults.permits(PLAYER, "judgment", Stage.COMPLETE));
        var rules = new LinkedHashMap<>(defaults.npcAccess()); rules.put("judgment", new AuthoritySettings.NpcRule(true, true, false, false));
        var suspended = new AuthoritySettings(true, true, true, true, 100, rules);
        assertFalse(suspended.permits(hunter, "judgment", Stage.PARTIAL));
        assertTrue(suspended.permits(hunter, "frost", Stage.COMPLETE));
        var completed = complete(); var edited = completed.withSettings(suspended);
        assertEquals(completed.progress(), edited.progress());
        assertEquals(completed.attempts(), edited.attempts());
        assertEquals(completed.fragments(), edited.fragments());
    }

    @Test void nativePaymentAndOutcomeCommitInOneRevisionWithoutPartialBatchOrReplay() {
        var active = attuned().beginAttempt(PARTIAL, PLAYER, "judgment", Stage.PARTIAL, FRAGMENT, 120);
        var payment = fact(51, "judgment:paid_source", 121);
        var pair = java.util.List.of(payment, PARTIAL_FACT);
        var next = active.recordFacts(PARTIAL, pair);
        assertEquals(active.revision() + 1, next.revision());
        assertEquals(Set.of(payment.event(), PARTIAL_FACT.event()), next.attempts().get(PARTIAL).facts().keySet());
        assertSame(next, next.recordFacts(PARTIAL, pair));
        assertThrows(IllegalArgumentException.class, () -> active.recordFacts(PARTIAL, java.util.List.of(payment, ATTUNE_FACT)));
        assertTrue(active.attempts().get(PARTIAL).facts().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> active.recordFacts(PARTIAL, java.util.List.of(payment, payment)));
        assertThrows(IllegalArgumentException.class, () -> active.recordFacts(PARTIAL, java.util.List.of()));
    }

    @Test void immutableSnapshotsAndExhaustedRevisionCannotLoseExistingEvidence() {
        var completed = complete();
        assertThrows(UnsupportedOperationException.class, () -> completed.fragments().clear());
        assertThrows(UnsupportedOperationException.class, () -> completed.attempts().get(ATTUNE).facts().clear());
        var exhausted = new AuthorityLedger(Long.MAX_VALUE, completed.settings(), completed.fragments(), completed.transactions(),
                completed.discoveries(), completed.attempts(), completed.progress());
        assertSame(exhausted, exhausted.withSettings(exhausted.settings()));
        assertSame(exhausted, exhausted.completeAttempt(COMPLETE, Set.of(COMPLETE_FACT.event()), CONSUME, 132));
        assertThrows(IllegalStateException.class, () -> exhausted.discoverNone(new Provenance(id(99), "test:boss", "minecraft:overworld", id(98), 200)));
        assertEquals(completed.progress(), exhausted.progress());
    }

    @Test void forgedFinalCustodyAndDuplicateRevisionSpendAreRejectedBeforeBecomingState() {
        var issued = issued(); var source = issued.fragment(FRAGMENT).orElseThrow();
        var forged = new Fragment(source.id(), source.monarch(), source.provenance(), PLAYER_LOT, source.revision(), null, true, false);
        assertThrows(IllegalArgumentException.class, () -> new AuthorityLedger(issued.revision(), issued.settings(), Map.of(FRAGMENT, forged),
                issued.transactions(), issued.discoveries(), issued.attempts(), issued.progress()));
        var moved = issued.prepareTransfer(id(50), FRAGMENT, 1, INVENTORY, PLAYER_LOT, 110).commit(id(50), id(51), 111);
        var transactions = new LinkedHashMap<>(moved.transactions());
        transactions.put(id(52), new Transaction(id(52), TxKind.TRANSFER, FRAGMENT, INVENTORY, GUILD_LOT, 1,
                null, TxStatus.COMMITTED, id(53), 110, 111));
        assertThrows(IllegalArgumentException.class, () -> new AuthorityLedger(moved.revision(), moved.settings(), moved.fragments(),
                transactions, moved.discoveries(), moved.attempts(), moved.progress()));
    }
}

final class AuthorityLedgerFixtures {
    static UUID id(long value) { return new UUID(0x415554484f524954L, value); }
    static final PowerHolder PLAYER = PowerHolder.player(id(1));
    static final UUID FRAGMENT = id(3), ISSUE = id(4), ISSUE_RECEIPT = id(5), ATTUNE = id(10), CONSUME = id(13), CONSUME_RECEIPT = id(14);
    static final UUID PARTIAL = id(20), COMPLETE = id(30);
    static final Custody INVENTORY = new Custody(CustodyKind.PLAYER_INVENTORY, PLAYER.id(), PLAYER.id());
    static final Custody PLAYER_LOT = new Custody(CustodyKind.PLAYER_LOT, PLAYER.id(), id(9));
    static final Custody GUILD_LOT = new Custody(CustodyKind.GUILD_LOT, id(60), id(61));
    static final Provenance PROOF = new Provenance(id(6), "slr_dungeon:exceptional_boss", "minecraft:overworld", id(7), 100);
    static final Fact ATTUNE_FACT = fact(11, "judgment:attunement_melee", 111);
    static final Fact PARTIAL_FACT = new Fact(id(21), "judgment:paid_soul", id(22), id(23), id(24), 121);
    static final Fact COMPLETE_FACT = fact(31, "judgment:linked_trial_clear", 131);
    static Fact fact(long value, String objective, long tick) { return new Fact(id(value), objective, id(value + 1000), id(value + 2000), null, tick); }
    static AuthorityLedger prepared() { return AuthorityLedger.empty().prepareDiscovery(PROOF, FRAGMENT, "judgment", INVENTORY, ISSUE); }
    static AuthorityLedger issued() { return prepared().commit(ISSUE, ISSUE_RECEIPT, 101); }
    static AuthorityLedger activeAttunement() { return issued().beginAttempt(ATTUNE, PLAYER, "judgment", Stage.ATTUNED, FRAGMENT, 110); }
    static AuthorityLedger earnedAttunement() { return activeAttunement().recordFact(ATTUNE, ATTUNE_FACT); }
    static AuthorityLedger attuned() { return earnedAttunement().prepareConsumption(CONSUME, FRAGMENT, 1, ATTUNE, 112)
            .commit(CONSUME, CONSUME_RECEIPT, 113).completeAttempt(ATTUNE, Set.of(ATTUNE_FACT.event()), CONSUME, 114); }
    static AuthorityLedger partial() { return attuned().beginAttempt(PARTIAL, PLAYER, "judgment", Stage.PARTIAL, FRAGMENT, 120)
            .recordFact(PARTIAL, PARTIAL_FACT).completeAttempt(PARTIAL, Set.of(PARTIAL_FACT.event()), CONSUME, 122); }
    static AuthorityLedger complete() { return partial().beginAttempt(COMPLETE, PLAYER, "judgment", Stage.COMPLETE, FRAGMENT, 130)
            .recordFact(COMPLETE, COMPLETE_FACT).completeAttempt(COMPLETE, Set.of(COMPLETE_FACT.event()), CONSUME, 132); }
}

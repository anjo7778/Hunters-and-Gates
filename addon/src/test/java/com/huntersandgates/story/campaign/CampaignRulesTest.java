package com.huntersandgates.story.campaign;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.story.campaign.CampaignState.*;
import static com.huntersandgates.story.campaign.CampaignRules.Choice.*;
import static org.junit.jupiter.api.Assertions.*;

class CampaignRulesTest {
    private static CampaignState started() {
        return CampaignRules.start(CampaignState.empty(), "FIRST_AWAKENING", 0);
    }
    private static CampaignState observe(CampaignState state, Milestone milestone, long day) {
        return CampaignRules.observe(state, new CampaignRules.Observation(
                milestone, "native:player/record", day, Provenance.NATIVE_SNAPSHOT));
    }
    private static CampaignState awakened() { return observe(started(), Milestone.AWAKENED, 1); }

    @Test void everyStartingEraChangesContextWithoutInventingProgress() {
        var sceneIds = new java.util.HashSet<String>();
        for (var era : StartingEra.values()) {
            var state = CampaignRules.start(CampaignState.empty(), era.name(), 12);
            assertEquals(era.name(), state.eraId());
            assertEquals(1, state.revision());
            assertTrue(state.receipts().isEmpty());
            assertEquals(Offer.LOCKED, state.offer());
            assertTrue(sceneIds.add(CampaignCatalog.introduction(era.name()).id()));
            assertEquals(state, CampaignCodec.read(CampaignCodec.write(state)).orElseThrow());
        }
        assertEquals(4, sceneIds.size());
        assertThrows(IllegalArgumentException.class,
                () -> CampaignRules.start(CampaignState.empty(), "DIVINE", 0));
    }

    @Test void authoritativeEraCanBindOnceWithoutRegeneratingTheJournal() {
        var state = CampaignRules.start(CampaignState.empty(), "", 5);
        assertTrue(state.startingEra().isEmpty());
        state = CampaignRules.bindEra(state, "VETERAN", 6);
        assertEquals("VETERAN", state.eraId());
        assertEquals(2, state.journal().size());
        assertSame(state, CampaignRules.bindEra(state, "FIRST_AWAKENING", 7));
        assertSame(state, CampaignRules.start(state, "FIRST_AWAKENING", 8));
        assertTrue(state.receipts().isEmpty());
    }

    @Test void invitationChoicesCannotStandInForSystemSelection() {
        var state = started();
        assertSame(state, CampaignRules.choose(state, ACCEPT, 0));
        state = observe(state, Milestone.AWAKENED, 1);
        state = CampaignRules.choose(state, ACCEPT, 2);
        assertEquals(Offer.ACCEPTED, state.offer());
        state = CampaignRules.choose(state, CAUTIOUS, 2);
        assertEquals(Approach.CAUTIOUS, state.approach());
        assertSame(state, CampaignRules.choose(state, BOLD, 3));
        assertEquals(List.of(Milestone.AWAKENED), state.receipts().stream().map(Receipt::milestone).toList());
        assertFalse(state.has(Milestone.NATIVE_SYSTEM_OBSERVED));
        assertFalse(state.has(Milestone.RETURN_TEMPLE_CLEARED));
    }

    @Test void journalDeferralIsRecoverableButNativeDeclineIsTerminal() {
        var state = CampaignRules.choose(awakened(), DEFER, 2);
        assertEquals(Offer.DEFERRED, state.offer());
        state = CampaignRules.choose(state, REOPEN, 3);
        assertEquals(Offer.AVAILABLE, state.offer());
        state = CampaignRules.choose(state, ACCEPT, 4);
        assertEquals(Offer.ACCEPTED, state.offer());
        state = observe(state, Milestone.NATIVE_SYSTEM_DECLINED, 5);
        assertEquals(Offer.RESOLVED, state.offer());
        assertSame(state, CampaignRules.choose(state, REOPEN, 6));
        assertSame(state, CampaignRules.choose(state, ACCEPT, 6));
        assertEquals("selection_declined", CampaignCatalog.currentScene(state).id());
        assertTrue(CampaignCatalog.nextObjective(state).contains("cannot be reopened"));
    }

    @Test void importedSystemOwnershipDoesNotFabricateTempleOrRaidHistory() {
        var state = observe(started(), Milestone.NATIVE_SYSTEM_OBSERVED, 200);
        assertEquals(1, state.receipts().size());
        assertFalse(state.has(Milestone.AWAKENED));
        assertFalse(state.has(Milestone.CARTENON_TEMPLE_ENTERED));
        assertFalse(state.has(Milestone.ORDINARY_GATE_CLEARED));
        assertFalse(state.has(Milestone.RETURN_TEMPLE_CLEARED));
        assertEquals(Offer.RESOLVED, state.offer());
        var entry = state.journal().getLast();
        assertTrue(CampaignCatalog.journalText(state, entry).contains("current native records"));
        assertTrue(CampaignCatalog.journalText(state, entry).contains("no earlier victory is inferred"));
    }

    @Test void snapshotCannotClaimAnUnobservedOrdinaryRaid() {
        assertThrows(IllegalArgumentException.class, () -> new CampaignRules.Observation(
                Milestone.ORDINARY_GATE_CLEARED, "native:raid/past", 5, Provenance.NATIVE_SNAPSHOT));
        assertThrows(IllegalArgumentException.class, () -> new CampaignRules.Observation(
                Milestone.ORDINARY_GATE_ENTERED, "native:raid/past", 5, Provenance.NATIVE_SNAPSHOT));
        var state = CampaignRules.observe(started(), new CampaignRules.Observation(
                Milestone.ORDINARY_GATE_CLEARED, "native:raid/confirmed", 5, Provenance.LIVE_OBSERVATION));
        assertTrue(state.has(Milestone.ORDINARY_GATE_CLEARED));
        assertFalse(state.has(Milestone.NATIVE_SYSTEM_OBSERVED));
    }

    @Test void nativeReturnTrialIsAnIndependentReceipt() {
        var state = observe(started(), Milestone.NATIVE_SYSTEM_OBSERVED, 2);
        assertEquals("system_confirmed", CampaignCatalog.currentScene(state).id());
        state = observe(state, Milestone.RETURN_TEMPLE_ENTERED, 100);
        assertFalse(state.has(Milestone.RETURN_TEMPLE_CLEARED));
        state = observe(state, Milestone.RETURN_TEMPLE_CLEARED, 101);
        assertEquals("return_confirmed", CampaignCatalog.currentScene(state).id());
        assertEquals(3, state.receipts().size());
        assertFalse(state.has(Milestone.CARTENON_TEMPLE_ENTERED));
    }

    @Test void replayAndReconnectCannotRepeatMilestonesOrOverwriteTheirProvenance() {
        var before = awakened();
        var loaded = CampaignCodec.read(CampaignCodec.write(before)).orElseThrow();
        var replay = CampaignRules.observe(loaded, new CampaignRules.Observation(
                Milestone.AWAKENED, "native:other/newer", 99, Provenance.LIVE_OBSERVATION));
        assertSame(loaded, replay);
        assertEquals(1, replay.receipt(Milestone.AWAKENED).orElseThrow().worldDay());
        assertEquals(Provenance.NATIVE_SNAPSHOT, replay.receipt(Milestone.AWAKENED).orElseThrow().provenance());
    }

    @Test void pausedOrUnstartedJournalDoesNotAccumulateObservations() {
        var observation = new CampaignRules.Observation(
                Milestone.NATIVE_SYSTEM_OBSERVED, "native:player/system", 9, Provenance.NATIVE_SNAPSHOT);
        var empty = CampaignState.empty();
        assertSame(empty, CampaignRules.observe(empty, observation));
        var paused = CampaignRules.setEnabled(awakened(), false, 3);
        assertSame(paused, CampaignRules.observe(paused, observation));
        assertSame(paused, CampaignRules.choose(paused, ACCEPT, 3));
        var resumed = CampaignRules.start(paused, "FIRST_AWAKENING", 10);
        assertTrue(resumed.enabled());
        assertEquals(paused.receipts(), resumed.receipts());
        assertFalse(resumed.has(Milestone.NATIVE_SYSTEM_OBSERVED));
    }

    @Test void manyDeferralsBoundDisplayHistoryWithoutEvictingEvidence() {
        var state = awakened();
        for (int i = 0; i < 100; i++) {
            state = CampaignRules.choose(state, DEFER, 2 + i);
            state = CampaignRules.choose(state, REOPEN, 2 + i);
        }
        assertEquals(MAX_JOURNAL, state.journal().size());
        assertEquals(1, state.receipts().size());
        assertTrue(state.has(Milestone.AWAKENED));
        assertEquals(state, CampaignCodec.read(CampaignCodec.write(state)).orElseThrow());
        assertThrows(UnsupportedOperationException.class, () -> awakened().receipts().clear());
    }

    @Test void invalidEvidenceAndDuplicateMilestonesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Receipt(
                Milestone.AWAKENED, "bad\nsource", 1, Provenance.NATIVE_SNAPSHOT));
        assertThrows(IllegalArgumentException.class, () -> CampaignRules.start(CampaignState.empty(), "", -1));
        var state = awakened();
        var duplicate = new ArrayList<>(state.receipts());
        duplicate.add(duplicate.getFirst());
        assertThrows(IllegalArgumentException.class, () -> new CampaignState(
                SCHEMA, true, true, state.eraId(), state.revision(), state.offer(), state.approach(), duplicate, state.journal()));
    }

    @Test void laterArcCatalogueExplicitlyRetainsItsUnimplementedScope() {
        assertEquals(7, CampaignCatalog.arcs().size());
        assertEquals(7, CampaignCatalog.arcs().stream().map(CampaignCatalog.Arc::id).distinct().count());
        assertEquals(5, CampaignCatalog.arcs().stream()
                .filter(a -> a.delivery() == CampaignCatalog.Delivery.AUTHORED_PENDING_INTEGRATION).count());
        assertTrue(CampaignCatalog.arcs().stream().allMatch(a -> !a.nativeEvidence().isEmpty()));
        assertThrows(UnsupportedOperationException.class, () -> CampaignCatalog.arcs().clear());
    }

    @Test void rememberedGateSightingDoesNotClaimThatTheGateStillExists() {
        var state = observe(awakened(), Milestone.CARTENON_GATE_DISCOVERED, 2);
        assertTrue(CampaignCatalog.nextObjective(state).contains("does not prove it is still present"));
        assertFalse(state.has(Milestone.CARTENON_TEMPLE_ENTERED));
        assertFalse(state.has(Milestone.NATIVE_SYSTEM_OBSERVED));
    }

    @Test void deferringADiscoveredLeadChangesItsGuidanceUntilReopenedOrNativelyResolved() {
        var found = observe(awakened(), Milestone.CARTENON_GATE_DISCOVERED, 2);
        var deferred = CampaignRules.choose(found, DEFER, 3);
        assertEquals("lead_deferred", CampaignCatalog.currentScene(deferred).id());
        assertTrue(CampaignCatalog.nextObjective(deferred).startsWith("Reopen"));
        assertEquals(found.receipts(), deferred.receipts());
        var reopened = CampaignRules.choose(deferred, REOPEN, 4);
        assertEquals("cartenon_gate_sighted", CampaignCatalog.currentScene(reopened).id());
        assertTrue(CampaignCatalog.nextObjective(reopened).contains("current route"));
        var templeSeen = observe(deferred, Milestone.CARTENON_TEMPLE_ENTERED, 5);
        assertEquals("lead_deferred", CampaignCatalog.currentScene(templeSeen).id());
        var declined = observe(templeSeen, Milestone.NATIVE_SYSTEM_DECLINED, 6);
        assertEquals("selection_declined", CampaignCatalog.currentScene(declined).id());
        assertTrue(CampaignCatalog.nextObjective(declined).contains("cannot be reopened"));
        var accepted = observe(deferred, Milestone.NATIVE_SYSTEM_OBSERVED, 6);
        assertEquals("system_confirmed", CampaignCatalog.currentScene(accepted).id());
    }
}

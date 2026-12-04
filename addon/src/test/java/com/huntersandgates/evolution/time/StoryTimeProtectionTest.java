package com.huntersandgates.evolution.time;

import com.huntersandgates.history.StoryDefense;
import com.huntersandgates.history.StoryObjectives;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.history.ChronicleCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StoryTimeProtectionTest {
    private static final UUID REGION = UUID.randomUUID(), PLAYER = UUID.randomUUID();
    private static WorldChronicle history() { return WorldChronicle.existingWorld(42, 100, WorldChronicle.Era.FIRST_AWAKENING, List.of(REGION)); }
    private static UUID root(WorldChronicle history, WorldChronicle.Kind kind) {
        UUID root = UUID.randomUUID(); assertEquals(WorldChronicle.Result.ADDED, history.observe(new WorldChronicle.Event(root, 100,
                REGION, kind, WorldChronicle.Origin.COMMITTED, WorldChronicle.Visibility.PUBLIC, List.of(), List.of()))); return root;
    }
    @Test void AcceptedOfflinePlayerObjectivesAreProtectedUntilTheirRealTerminalRecord() {
        var history = history(); var root = root(history, WorldChronicle.Kind.MONSTER_INCIDENT_OBSERVED);
        assertTrue(StoryTimeProtection.inspect(history).safe());
        assertEquals(StoryDefense.Action.RECORDED, StoryDefense.accept(history, PLAYER, root, 101));
        assertFalse(StoryTimeProtection.inspect(history).safe());
        assertEquals(StoryDefense.Action.RECORDED, StoryDefense.abandon(history, PLAYER, root, 102));
        assertTrue(StoryTimeProtection.inspect(history).safe());
    }
    @Test void AQueuedCompletionCannotHideAnUncommittedDependency() {
        var history = history(); var root = root(history, WorldChronicle.Kind.MONSTER_INCIDENT_OBSERVED);
        StoryDefense.accept(history, PLAYER, root, 101);
        var proof = StoryDefense.prepare(history, PLAYER, root, UUID.randomUUID()).orElseThrow();
        assertEquals(StoryDefense.Action.QUEUED, StoryDefense.complete(history, proof, 102));
        assertFalse(StoryTimeProtection.inspect(history).safe());
        history.drain(32); assertTrue(StoryTimeProtection.inspect(history).safe());
    }
    @Test void FundedInvestigationsAndDispatchedRescuesRetainTheirActualDependencies() {
        var history = history(); var caseId = UUID.randomUUID(); var bounty = UUID.randomUUID();
        StoryObjectives.caseContext(history, PLAYER, caseId, REGION, 100);
        StoryObjectives.accept(history, PLAYER, StoryObjectives.caseRoot(PLAYER, caseId), StoryObjectives.Type.INVESTIGATION, 101);
        StoryObjectives.funded(history, PLAYER, caseId, bounty, 102);
        assertFalse(StoryTimeProtection.inspect(history).safe());
        StoryObjectives.paid(history, PLAYER, caseId, bounty, 103);
        assertTrue(StoryTimeProtection.inspect(history).safe());
        var incident = root(history, WorldChronicle.Kind.CITY_GATE_BREAK_REPORTED);
        StoryObjectives.accept(history, PLAYER, incident, StoryObjectives.Type.CIVILIAN_RESCUE, 104);
        var trip = new StoryObjectives.RescueTicket(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        StoryObjectives.rescueDispatched(history, PLAYER, incident, trip, 105);
        assertFalse(StoryTimeProtection.inspect(history).safe());
        StoryObjectives.rescueArrived(history, PLAYER, incident, trip, 106);
        assertTrue(StoryTimeProtection.inspect(history).safe());
    }
    @Test void ProtectionScansBeyondPlayerFacingJournalPagesAndDoesNotInventMissingHistory() {
        var history = history(); var oldest = root(history, WorldChronicle.Kind.MONSTER_INCIDENT_OBSERVED);
        StoryDefense.accept(history, PLAYER, oldest, 101);
        for (int i = 0; i < 40; i++) {
            var next = root(history, WorldChronicle.Kind.MONSTER_INCIDENT_OBSERVED);
            StoryDefense.accept(history, PLAYER, next, 102);
            StoryDefense.abandon(history, PLAYER, next, 103);
        }
        assertFalse(StoryTimeProtection.inspect(history).safe());
        var empty = history(); empty.noteCaptureFailure(UUID.randomUUID(), 100);
        assertFalse(StoryTimeProtection.inspect(empty).safe());
    }
    @Test void completedRecoveryKeepsBothRealCausesAndRejectsEvidenceFromAnotherIncident() {
        var history = history(); var root = root(history, WorldChronicle.Kind.MONSTER_INCIDENT_OBSERVED);
        var other = root(history, WorldChronicle.Kind.MONSTER_INCIDENT_OBSERVED);
        assertEquals(WorldChronicle.Result.ADDED,
                StoryObjectives.accept(history, PLAYER, root, StoryObjectives.Type.RECOVERY, 101));
        assertFalse(StoryTimeProtection.inspect(history).safe());
        UUID proof = UUID.randomUUID(), unrelatedProof = UUID.randomUUID();
        for (var pair : List.of(java.util.Map.entry(proof, root), java.util.Map.entry(unrelatedProof, other)))
            assertEquals(WorldChronicle.Result.ADDED, history.observe(new WorldChronicle.Event(pair.getKey(), 102,
                    REGION, WorldChronicle.Kind.MONSTER_RESOLUTION_OBSERVED, WorldChronicle.Origin.COMMITTED,
                    WorldChronicle.Visibility.PUBLIC, List.of(), List.of(pair.getValue()))));
        assertEquals(WorldChronicle.Result.ADDED,
                StoryObjectives.surveyed(history, PLAYER, root, StoryObjectives.Type.RECOVERY, proof, 103));
        assertEquals(StoryObjectives.Status.COMPLETED, StoryObjectives.status(history, PLAYER, root, StoryObjectives.Type.RECOVERY));
        assertTrue(StoryTimeProtection.inspect(history).safe());
        assertTrue(StoryTimeProtection.inspect(ChronicleCodec.decode(ChronicleCodec.encode(history))).safe());
        var saved = history.snapshot(); var events = new ArrayList<>(saved.events());
        for (int index = 0; index < events.size(); index++) {
            var event = events.get(index);
            if (event.kind() == WorldChronicle.Kind.STORY_RECOVERY_COMPLETED)
                events.set(index, new WorldChronicle.Event(event.id(), event.cycle(), event.region(), event.kind(), event.origin(),
                        event.visibility(), List.of(PLAYER, unrelatedProof), List.of(event.causes().getFirst(), unrelatedProof)));
        }
        var forged = WorldChronicle.restore(new WorldChronicle.Snapshot(saved.generationVersion(), saved.seed(), saved.startCycle(),
                saved.initialEra(), saved.migrated(), saved.regions(), events, saved.pending(), saved.captureGap(), saved.countryRevisionFloor()));
        assertEquals(StoryObjectives.Status.INCONSISTENT, StoryObjectives.status(forged, PLAYER, root, StoryObjectives.Type.RECOVERY));
        assertFalse(StoryTimeProtection.inspect(forged).safe());
    }
}

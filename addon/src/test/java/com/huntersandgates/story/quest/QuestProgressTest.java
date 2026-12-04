package com.huntersandgates.story.quest;

import static com.huntersandgates.story.quest.QuestProgress.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuestProgressTest {
    @Test void actionsCannotInventObjectivesOrAdvanceUnstartedHistory() {
        var empty = QuestProgress.empty(UUID.randomUUID());
        assertSame(empty, empty.advance(1));
        var ready = empty.start(0);
        assertEquals(0, ready.chapter()); assertTrue(ready.history().isEmpty());
        assertSame(ready, ready.advance(1)); assertSame(ready, ready.choose("GUARDIAN"));
        var active = begin(ready, NativeProof.NONE);
        assertSame(active, active.defeated(UUID.randomUUID()));
        assertSame(active, active.inspect(4)); assertSame(active, active.rescued(UUID.randomUUID()));
        var partial = active.defeated(active.run().enemies().getFirst());
        assertSame(partial, partial.defeated(active.run().enemies().getFirst()));
        assertSame(partial, partial.advance(1));
        assertEquals(Phase.ACTIVE, partial.phase());
    }

    @Test void deathAndDiscoveryAreBothNeededAndButtonOnlyArchivesAlreadyProvedOutcome() {
        var state = begin(QuestProgress.empty(UUID.randomUUID()).start(7), NativeProof.NONE);
        for (UUID enemy : state.run().enemies()) state = state.defeated(enemy);
        assertEquals(Phase.ACTIVE, state.phase());
        assertSame(state, state.advance(1));
        state = state.inspect(0);
        assertEquals(Phase.CLEARED, state.phase());
        var next = state.advance(4);
        assertEquals(1, next.chapter()); assertEquals(1, next.history().size());
        assertEquals(3, next.history().getFirst().defeated());
        assertEquals(4, next.history().getFirst().worldDay());
        assertSame(next, next.advance(5));
    }

    @Test void withdrawingStopsEvidenceAndResumeKeepsTheSameAttempt() {
        var state = begin(QuestProgress.empty(UUID.randomUUID()).start(0), NativeProof.NONE);
        UUID one = state.run().enemies().getFirst(); UUID two = state.run().enemies().get(1);
        state = state.defeated(one); var paused = state.withdraw();
        assertSame(paused, paused.defeated(two)); assertSame(paused, paused.inspect(0));
        assertSame(paused, paused.advance(1));
        var resumed = paused.resume();
        assertEquals(state.run(), resumed.run()); assertEquals(state.run().id(), resumed.run().id());
        assertEquals(1, resumed.run().defeated().size());
    }

    @Test void initialSystemIsEnoughWhileReturnAndDeclineReceiptsRemainDistinct() {
        var architect = finish(begin(QuestProgress.empty(UUID.randomUUID()).start(0), NativeProof.NONE)).advance(1);
        assertThrows(IllegalArgumentException.class, () -> begin(architect, NativeProof.NONE));
        for (var proof : List.of(NativeProof.INITIAL_SYSTEM_RECORD, NativeProof.RETURN_TRIAL_RECORD, NativeProof.DECLINED_SELECTION_RECORD)) {
            var next = finish(begin(architect, proof)).advance(2);
            assertEquals(2, next.chapter()); assertEquals(proof, next.history().get(1).nativeProof());
            assertEquals(Route.UNDECIDED, next.route());
        }
    }

    @Test void escortNeedsActualRegisteredActorAndAnEscortObservationBeforeExtraction() {
        var state = reach(2).choose("RESCUE");
        var missingActor = state;
        assertThrows(IllegalArgumentException.class, () -> missingActor.begin(UUID.randomUUID(), ids(missingActor.requiredEnemies()),
                List.of(), List.of(), NativeProof.NONE));
        state = begin(state, NativeProof.NONE);
        UUID scout = state.actors().getFirst().id();
        assertSame(state, state.rescued(scout));
        assertSame(state, state.escort(UUID.randomUUID()));
        state = state.escort(scout).rescued(scout);
        assertEquals(List.of(scout), state.run().rescued());
        assertEquals(0, state.actors().getFirst().trust(), "Unfinished attempts cannot award trust");
        assertSame(state, state.rescued(scout));
        var finished = finish(state).advance(3);
        assertEquals(2, finished.actors().getFirst().trust());
        assertEquals(List.of(scout), finished.history().get(2).rescued());
    }

    @Test void realLossAndMissingIdentityAreSeparatePersistentBranchesWithoutRespawnOrFakeRescue() {
        for (Status absence : List.of(Status.LOST, Status.MISSING)) {
            var state = begin(reach(2).choose("RESCUE"), NativeProof.NONE);
            var scout = state.actors().getFirst();
            state = state.actorUnavailable(scout.id(), absence);
            assertSame(state, state.escort(scout.id())); assertSame(state, state.rescued(scout.id()));
            var paused = state.withdraw();
            assertThrows(IllegalArgumentException.class, () -> paused.begin(UUID.randomUUID(), ids(paused.requiredEnemies()),
                    List.of(new Actor(Role.SCOUT, scout.id(), Status.PRESENT, 0)), List.of(scout.id()), NativeProof.NONE));
            var retried = begin(paused, NativeProof.NONE);
            assertEquals(scout.id(), retried.actors().getFirst().id()); assertEquals(absence, retried.actors().getFirst().status());
            var completed = finish(retried).advance(4).history().get(2);
            assertTrue(completed.rescued().isEmpty());
            assertEquals(absence == Status.LOST ? List.of(scout.id()) : List.of(), completed.lost());
            assertEquals(absence == Status.MISSING ? List.of(scout.id()) : List.of(), completed.missing());
        }
    }

    @Test void retryCannotFarmTrustOrReusePriorKills() {
        var state = begin(reach(2).choose("RESCUE"), NativeProof.NONE);
        UUID scout = state.actors().getFirst().id(); UUID defeated = state.run().enemies().getFirst();
        state = state.escort(scout).rescued(scout).defeated(defeated).withdraw();
        var retry = begin(state, NativeProof.NONE);
        assertTrue(retry.run().rescued().isEmpty()); assertTrue(retry.run().defeated().isEmpty());
        assertSame(retry, retry.defeated(defeated)); assertEquals(0, retry.actors().getFirst().trust());
        retry = finish(retry).advance(4);
        assertEquals(2, retry.actors().getFirst().trust());
    }

    @Test void choicesAlterActualObjectiveRequirementsAndLockOnCommit() {
        var before = reach(2);
        var rescue = before.choose("RESCUE"); var research = before.choose("RESEARCH");
        assertTrue(research.requiredEnemies() > rescue.requiredEnemies()); assertTrue(research.requiredSites() > rescue.requiredSites());
        assertSame(rescue, rescue.choose("RESEARCH"));
        var active = begin(rescue, NativeProof.NONE); assertSame(active, active.choose("RESEARCH"));
        var war = reach(5); var wardens = war.choose("WARDENS"); var seekers = war.choose("SEEKERS");
        assertTrue(seekers.requiredEnemies() > wardens.requiredEnemies()); assertTrue(seekers.requiredSites() > wardens.requiredSites());
        var finale = reach(6);
        assertEquals(4, finale.choose("SEEKER").requiredSites()); assertEquals(2, finale.choose("VANGUARD").requiredSites());
        assertTrue(finale.choose("VANGUARD").requiredEnemies() > finale.choose("GUARDIAN").requiredEnemies());
    }

    @Test void everyAuthoredRouteCanReachOneRealEndingWithSevenContiguousReceipts() {
        for (String route : List.of("RESCUE", "RESEARCH")) for (String faction : List.of("WARDENS", "SEEKERS"))
            for (String ending : List.of("GUARDIAN", "SEEKER", "VANGUARD")) {
                var state = QuestProgress.empty(UUID.randomUUID()).start(3);
                for (int chapter = 0; chapter < 7; chapter++) {
                    if (chapter == 2) state = state.choose(route);
                    if (chapter == 5) state = state.choose(faction);
                    if (chapter == 6) state = state.choose(ending);
                    state = finish(begin(state, chapter == 1 ? NativeProof.INITIAL_SYSTEM_RECORD : NativeProof.NONE)).advance(chapter + 1);
                }
                assertEquals(Phase.ENDED, state.phase()); assertEquals(7, state.history().size());
                assertEquals(Ending.valueOf(ending), state.ending()); assertEquals(3, state.actors().size());
                assertEquals(7, state.history().stream().map(ChapterRecord::attempt).distinct().count());
                assertSame(state, state.advance(99)); assertSame(state, state.choose("GUARDIAN"));
            }
    }

    @Test void aLaterLossDoesNotRewriteAnAlreadyArchivedRescue() {
        var state = finish(begin(reach(2).choose("RESCUE"), NativeProof.NONE)).advance(4);
        UUID scout = state.actors().getFirst().id();
        state = state.actorUnavailable(scout, Status.LOST);
        assertEquals(List.of(scout), state.history().get(2).rescued());
        assertEquals(Status.LOST, state.actors().getFirst().status());
        assertTrue(state.history().get(2).lost().isEmpty());
    }

    static QuestProgress reach(int chapter) {
        var state = QuestProgress.empty(UUID.randomUUID()).start(0);
        while (state.chapter() < chapter) {
            if (state.chapter() == 2) state = state.choose("RESCUE");
            if (state.chapter() == 5) state = state.choose("WARDENS");
            state = finish(begin(state, state.chapter() == 1 ? NativeProof.INITIAL_SYSTEM_RECORD : NativeProof.NONE)).advance(1);
        }
        return state;
    }
    static QuestProgress begin(QuestProgress state, NativeProof proof) {
        var actors = new ArrayList<>(state.actors());
        if (state.chapter() >= 2 && actors.stream().noneMatch(a -> a.role() == Role.SCOUT)) actors.add(new Actor(Role.SCOUT, UUID.randomUUID(), Status.PRESENT, 0));
        if (state.chapter() >= 3 && actors.stream().noneMatch(a -> a.role() == Role.ARCHIVIST)) actors.add(new Actor(Role.ARCHIVIST, UUID.randomUUID(), Status.PRESENT, 0));
        if (state.chapter() >= 4 && actors.stream().noneMatch(a -> a.role() == Role.WARDEN)) actors.add(new Actor(Role.WARDEN, UUID.randomUUID(), Status.PRESENT, 0));
        return state.begin(UUID.randomUUID(), ids(state.requiredEnemies()), actors, QuestProgress.participantsFor(state.chapter(), actors), proof);
    }
    static QuestProgress finish(QuestProgress state) {
        for (UUID id : state.run().enemies()) state = state.defeated(id);
        for (int i = 0; i < state.requiredSites(); i++) state = state.inspect(i);
        for (UUID id : state.run().participants()) state = state.escort(id).rescued(id);
        assertEquals(Phase.CLEARED, state.phase()); return state;
    }
    static List<UUID> ids(int count) { var ids = new ArrayList<UUID>(); for (int i = 0; i < count; i++) ids.add(UUID.randomUUID()); return List.copyOf(ids); }
}

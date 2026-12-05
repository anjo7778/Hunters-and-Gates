package com.huntersandgates.history;

import com.huntersandgates.evolution.time.StoryTimeProtection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.history.WorldChronicle.*;
import static org.junit.jupiter.api.Assertions.*;

/** Retained personal decisions remain reachable without making a native crisis outcome. */
class RetainedDefenseJournalTest {
    private static final UUID REGION = new UUID(611, 1), OTHER_REGION = new UUID(611, 2);
    private static final UUID OWNER = new UUID(611, 3), OTHER = new UUID(611, 4);

    private static WorldChronicle history() {
        return WorldChronicle.existingWorld(42, 100, Era.ESTABLISHED, List.of(REGION, OTHER_REGION));
    }
    private static UUID root(WorldChronicle history, int id) {
        UUID root = new UUID(612, id);
        assertEquals(Result.ADDED, history.observe(new Event(root, 100, REGION, Kind.MONSTER_INCIDENT_OBSERVED,
                Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of())));
        return root;
    }
    private static void accept(WorldChronicle history, UUID root, long cycle) {
        assertEquals(StoryDefense.Action.RECORDED, StoryDefense.accept(history, OWNER, root, cycle));
    }

    @Test void oldActiveDecisionsStayReachableBehindManyNewerTerminalRecords() {
        var history = history(); var active = new ArrayList<UUID>();
        for (int i = 1; i <= 17; i++) { UUID root = root(history, i); active.add(root); accept(history, root, 101); }
        for (int i = 18; i <= 57; i++) {
            UUID root = root(history, i); accept(history, root, 110);
            assertEquals(StoryDefense.Action.RECORDED, StoryDefense.abandon(history, OWNER, root, 111));
        }
        int originalCount = history.archivedCount();
        while (!active.isEmpty()) {
            assertFalse(StoryTimeProtection.inspect(history).safe());
            var page = StoryDefense.journal(history, OWNER, 8);
            assertEquals(8, page.size());
            var entry = page.getFirst(); assertEquals(StoryDefense.Status.ACCEPTED, entry.status());
            assertTrue(active.remove(entry.root()));
            assertEquals(StoryDefense.Action.RECORDED, StoryDefense.abandon(history, OWNER, entry.root(), 120));
        }
        assertEquals(originalCount + 17, history.archivedCount());
        assertTrue(StoryTimeProtection.inspect(history).safe());
        assertTrue(StoryDefense.journal(history, OWNER, 32).stream().allMatch(e -> e.status() == StoryDefense.Status.ABANDONED));
    }

    @Test void privateBoundedProjectionIsDeterministicAndDoesNotWriteTheArchive() {
        var first = history(); var second = history();
        var ids = new ArrayList<Integer>(); for (int i = 1; i <= 12; i++) ids.add(i);
        for (int i : ids) { UUID root = root(first, i); accept(first, root, 101); }
        Collections.reverse(ids);
        for (int i : ids) { UUID root = root(second, i); accept(second, root, 101); }
        byte[] before = ChronicleCodec.encode(first);
        assertEquals(StoryDefense.journal(first, OWNER, 8), StoryDefense.journal(second, OWNER, 8));
        assertEquals(8, StoryDefense.journal(first, OWNER, 8).size());
        assertTrue(StoryDefense.journal(first, OTHER, 32).isEmpty());
        assertArrayEquals(before, ChronicleCodec.encode(first));
        assertThrows(IllegalArgumentException.class, () -> StoryDefense.journal(first, OWNER, 0));
        assertThrows(IllegalArgumentException.class, () -> StoryDefense.journal(first, OWNER, 33));
    }

    @Test void onlyOwnersOriginalRootCanBeWithdrawnAndEveryDecisionSurvivesReload() {
        var history = history(); UUID retained = root(history, 1), nextEpisode = root(history, 2);
        accept(history, retained, 101);
        byte[] before = ChronicleCodec.encode(history);
        assertEquals(StoryDefense.Action.NOT_ACTIVE, StoryDefense.abandon(history, OTHER, retained, 102));
        assertEquals(StoryDefense.Action.NOT_ACTIVE, StoryDefense.abandon(history, OWNER, nextEpisode, 102));
        assertArrayEquals(before, ChronicleCodec.encode(history));
        history = ChronicleCodec.decode(before);
        assertEquals(StoryDefense.Action.RECORDED, StoryDefense.abandon(history, OWNER, retained, 102));
        var originalAcceptance = history.snapshot().events().stream().filter(e -> e.kind() == Kind.STORY_DEFENSE_ACCEPTED).findFirst().orElseThrow();
        var withdrawal = history.snapshot().events().stream().filter(e -> e.kind() == Kind.STORY_DEFENSE_ABANDONED).findFirst().orElseThrow();
        assertEquals(List.of(retained), originalAcceptance.causes());
        assertEquals(List.of(originalAcceptance.id()), withdrawal.causes());
        assertEquals(List.of(OWNER), withdrawal.subjects());
        assertEquals(Visibility.PRIVATE, withdrawal.visibility());
        assertEquals(StoryDefense.Status.NOT_STARTED, StoryDefense.status(history, OWNER, nextEpisode));
        history = ChronicleCodec.decode(ChronicleCodec.encode(history));
        byte[] terminal = ChronicleCodec.encode(history);
        assertEquals(StoryDefense.Action.NOT_ACTIVE, StoryDefense.abandon(history, OWNER, retained, 103));
        assertEquals(StoryDefense.Action.ALREADY_STARTED, StoryDefense.accept(history, OWNER, retained, 103));
        assertArrayEquals(terminal, ChronicleCodec.encode(history));
        assertTrue(history.publicPage(0, 32).stream().noneMatch(e -> e.kind().name().startsWith("STORY_")));
    }

    @Test void malformedRetainedLinkIsReadOnlyAndCannotReleaseProtectedTime() {
        var history = history(); UUID root = root(history, 1); accept(history, root, 101);
        var saved = history.snapshot(); var events = new ArrayList<>(saved.events());
        for (int index = 0; index < events.size(); index++) {
            var event = events.get(index);
            if (event.kind() == Kind.STORY_DEFENSE_ACCEPTED)
                events.set(index, new Event(event.id(), event.cycle(), OTHER_REGION, event.kind(), event.origin(),
                        event.visibility(), event.subjects(), event.causes()));
        }
        var malformed = WorldChronicle.restore(new Snapshot(saved.generationVersion(), saved.seed(), saved.startCycle(),
                saved.initialEra(), saved.migrated(), saved.regions(), events, saved.pending(), saved.captureGap(), saved.countryRevisionFloor()));
        byte[] before = ChronicleCodec.encode(malformed);
        assertEquals(StoryDefense.Status.INCONSISTENT, StoryDefense.journal(malformed, OWNER, 8).getFirst().status());
        assertEquals(StoryDefense.Action.NOT_ACTIVE, StoryDefense.abandon(malformed, OWNER, root, 102));
        assertFalse(StoryTimeProtection.inspect(malformed).safe());
        assertArrayEquals(before, ChronicleCodec.encode(malformed));
    }

    @Test void queuedActualCompletionCannotAlsoBecomeAnAbandonment() {
        var history = history(); UUID root = root(history, 1); accept(history, root, 101);
        var claim = StoryDefense.prepare(history, OWNER, root, new UUID(613, 1)).orElseThrow();
        assertEquals(StoryDefense.Action.QUEUED, StoryDefense.complete(history, claim, 102));
        byte[] before = ChronicleCodec.encode(history);
        assertEquals(StoryDefense.Status.COMPLETED, StoryDefense.journal(history, OWNER, 8).getFirst().status());
        assertEquals(StoryDefense.Action.NOT_ACTIVE, StoryDefense.abandon(history, OWNER, root, 103));
        assertFalse(StoryTimeProtection.inspect(history).safe());
        assertArrayEquals(before, ChronicleCodec.encode(history));
        history.drain(MAX_DRAIN_BUDGET);
        assertTrue(StoryTimeProtection.inspect(history).safe());
    }

    @Test void fullArchiveCannotEvictOldProofOrSilentlyResolveAnAcceptedDecision() {
        var history = history(); UUID root = root(history, 1); accept(history, root, 101);
        for (int i = 2; history.archivedCount() < MAX_EVENTS; i++) root(history, i);
        byte[] before = ChronicleCodec.encode(history);
        assertEquals(root, StoryDefense.journal(history, OWNER, 8).getFirst().root());
        assertEquals(StoryDefense.Action.FULL, StoryDefense.abandon(history, OWNER, root, 102));
        assertEquals(StoryDefense.Status.ACCEPTED, StoryDefense.status(history, OWNER, root));
        assertFalse(StoryTimeProtection.inspect(history).safe());
        assertArrayEquals(before, ChronicleCodec.encode(history));
    }

    @Test void futureDecisionAndUnrelatedCaptureGapNeverAuthorizeTimeSkipping() {
        var history = history(); UUID root = root(history, 1); accept(history, root, 120);
        byte[] before = ChronicleCodec.encode(history);
        assertEquals(StoryDefense.Action.INVALID, StoryDefense.abandon(history, OWNER, root, 119));
        assertArrayEquals(before, ChronicleCodec.encode(history));
        history.noteCaptureFailure(new UUID(614, 1), 121);
        assertEquals(StoryDefense.Action.RECORDED, StoryDefense.abandon(history, OWNER, root, 122));
        assertEquals(StoryDefense.Status.ABANDONED, StoryDefense.status(history, OWNER, root));
        assertFalse(StoryTimeProtection.inspect(history).safe());
    }
}

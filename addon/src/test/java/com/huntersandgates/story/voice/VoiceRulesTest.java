package com.huntersandgates.story.voice;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.story.voice.VoicePlaybackQueue.Admission.*;

final class VoiceRulesTest {
    private static final UUID OWNER = new UUID(10, 20), OTHER = new UUID(30, 40);
    private static final String PROFILE = "huntersgates:system";

    private static VoiceCue cue(String scene, String line, long revision, long now) {
        return VoiceCue.privateLine(scene, line, revision, OWNER, "System", "An unusual Gate has been reported.",
                "en_us", PROFILE, "huntersgates:voice.test", now);
    }

    private static VoiceCue withTiming(VoiceCue cue, int priority, long expires, int duration, boolean interruptible) {
        return new VoiceCue(cue.identity(), cue.speakerName(), cue.subtitle(), cue.locale(), cue.profileId(),
                cue.soundId(), cue.audience(), cue.recipients(), cue.channel(), priority, expires, duration, interruptible);
    }

    @Test void privateLineCannotBeAdmittedByAnotherListener() {
        var queue = new VoicePlaybackQueue();
        assertEquals(WRONG_AUDIENCE, queue.offer(cue("first", "opening", 1, 0), OTHER, 0));
        assertEquals(0, queue.rememberedCount());
        assertTrue(queue.active(0).isEmpty());
        assertEquals(ACCEPTED, queue.offer(cue("first", "opening", 1, 0), OWNER, 0));
    }

    @Test void systemCannotBePublicAndAudienceIsImmutable() {
        var initial = cue("first", "opening", 1, 0);
        assertThrows(IllegalArgumentException.class, () -> new VoiceCue(initial.identity(), "System", "Message",
                "en-US", PROFILE, "", VoiceCue.Audience.NEARBY, Set.of(OWNER), VoiceCue.Channel.SYSTEM, 50, 300, 100, true));
        var recipients = new HashSet<>(Set.of(OWNER));
        var copied = new VoiceCue(initial.identity(), "Guide", "Message", "en-US", PROFILE, "",
                VoiceCue.Audience.PRIVATE, recipients, VoiceCue.Channel.DIALOGUE, 50, 300, 100, true);
        recipients.add(OTHER);
        assertFalse(copied.permits(OTHER));
        assertThrows(UnsupportedOperationException.class, () -> copied.recipients().add(OTHER));
    }

    @Test void repeatedLineDoesNotReplayDuringOrAfterPlayback() {
        var queue = new VoicePlaybackQueue();
        var line = cue("first", "opening", 1, 0);
        assertEquals(ACCEPTED, queue.offer(line, OWNER, 0));
        assertEquals(line, queue.active(0).orElseThrow().cue());
        assertEquals(DUPLICATE, queue.offer(line, OWNER, 1));
        assertTrue(queue.active(line.durationTicks()).isEmpty());
        assertEquals(DUPLICATE, queue.offer(line, OWNER, line.durationTicks()));
    }

    @Test void closingSceneCancelsPendingAndCurrentButRejectsDelayedDuplicates() {
        var queue = new VoicePlaybackQueue();
        var first = cue("first", "opening", 1, 0);
        var second = cue("first", "followup", 1, 0);
        queue.offer(first, OWNER, 0);
        queue.active(0);
        queue.offer(second, OWNER, 0);
        queue.interruptScene("first");
        assertTrue(queue.active(1).isEmpty());
        assertEquals(0, queue.pendingCount());
        assertEquals(DUPLICATE, queue.offer(first, OWNER, 1));
        assertEquals(DUPLICATE, queue.offer(second, OWNER, 1));
    }

    @Test void newerSceneRevisionReplacesPendingAndPlayingLines() {
        var queue = new VoicePlaybackQueue(1);
        queue.offer(cue("first", "opening", 1, 0), OWNER, 0);
        queue.active(0);
        queue.offer(cue("first", "queued", 1, 0), OWNER, 0);
        var replacement = cue("first", "opening", 2, 1);
        assertEquals(INTERRUPTED, queue.offer(replacement, OWNER, 1));
        assertEquals(replacement, queue.active(1).orElseThrow().cue());
        assertEquals(0, queue.pendingCount());
        assertEquals(STALE, queue.offer(cue("first", "late", 1, 1), OWNER, 1));
    }

    @Test void higherPriorityInterruptsAnInterruptibleLine() {
        var queue = new VoicePlaybackQueue();
        queue.offer(withTiming(cue("ambient", "line", 1, 0), 10, 1000, 500, true), OWNER, 0);
        queue.active(0);
        var urgent = withTiming(cue("emergency", "line", 1, 1), 90, 1000, 200, true);
        assertEquals(INTERRUPTED, queue.offer(urgent, OWNER, 1));
        assertEquals(urgent, queue.active(1).orElseThrow().cue());
    }

    @Test void priorityCannotInterruptProtectedLineButPlaysNext() {
        var queue = new VoicePlaybackQueue();
        var protectedLine = withTiming(cue("scene", "line", 1, 0), 10, 1000, 20, false);
        var urgent = withTiming(cue("emergency", "line", 1, 1), 90, 1000, 200, true);
        queue.offer(protectedLine, OWNER, 0);
        queue.active(0);
        assertEquals(ACCEPTED, queue.offer(urgent, OWNER, 1));
        assertEquals(protectedLine, queue.active(1).orElseThrow().cue());
        assertEquals(urgent, queue.active(20).orElseThrow().cue());
    }

    @Test void overflowAdmissionDoesNotPoisonFutureRetry() {
        var queue = new VoicePlaybackQueue(1);
        queue.offer(cue("first", "one", 1, 0), OWNER, 0);
        var next = cue("second", "two", 1, 0);
        assertEquals(CAPACITY, queue.offer(next, OWNER, 0));
        assertEquals(1, queue.rememberedCount());
        queue.active(0);
        assertEquals(ACCEPTED, queue.offer(next, OWNER, 0));
    }

    @Test void pendingExpiredAudioNeverStarts() {
        var queue = new VoicePlaybackQueue();
        var first = withTiming(cue("one", "line", 1, 0), 50, 1000, 100, true);
        var late = withTiming(cue("two", "line", 1, 0), 50, 50, 20, true);
        queue.offer(first, OWNER, 0);
        queue.active(0);
        queue.offer(late, OWNER, 0);
        assertTrue(queue.active(100).isEmpty());
        assertEquals(EXPIRED, queue.offer(late, OWNER, 100));
    }

    @Test void replayMemoryIsBoundedAndExpires() {
        var queue = new VoicePlaybackQueue();
        for (int i = 0; i < 256; i++) {
            assertEquals(ACCEPTED, queue.offer(cue("scene", "line" + i, 1, 0), OWNER, 0));
            queue.interruptScene("scene");
        }
        assertEquals(CAPACITY, queue.offer(cue("scene", "overflow", 1, 0), OWNER, 0));
        assertEquals(256, queue.rememberedCount());
        queue.active(1200);
        assertEquals(0, queue.rememberedCount());
        assertEquals(ACCEPTED, queue.offer(cue("scene", "overflow", 1, 1200), OWNER, 1200));
    }

    @Test void sceneRevisionMemoryIsAlsoBounded() {
        var queue = new VoicePlaybackQueue();
        for (int i = 0; i < 64; i++) {
            String scene = "scene" + i;
            assertEquals(ACCEPTED, queue.offer(cue(scene, "line", 1, 0), OWNER, 0));
            queue.interruptScene(scene);
        }
        assertEquals(CAPACITY, queue.offer(cue("scene65", "line", 1, 0), OWNER, 0));
    }

    @Test void changedTimeBaseOrClearDropsOldSpeech() {
        var queue = new VoicePlaybackQueue();
        queue.offer(cue("first", "line", 1, 200), OWNER, 200);
        queue.active(200);
        assertTrue(queue.active(100).isEmpty());
        assertEquals(0, queue.rememberedCount());
        queue.offer(cue("first", "line", 1, 100), OWNER, 100);
        queue.clear();
        assertTrue(queue.active(100).isEmpty());
    }

    @Test void clockArithmeticCannotWrap() {
        var line = cue("first", "line", 1, Long.MAX_VALUE - 5);
        assertEquals(Long.MAX_VALUE, line.expiresAtTick());
        var queue = new VoicePlaybackQueue();
        assertEquals(ACCEPTED, queue.offer(line, OWNER, Long.MAX_VALUE - 5));
        assertEquals(Long.MAX_VALUE, queue.active(Long.MAX_VALUE - 5).orElseThrow().endsTick());
        assertTrue(queue.active(Long.MAX_VALUE).isEmpty());
    }

    @Test void npcAssignmentSurvivesCatalogOrderAndSaveRestore() {
        var catalog = VoiceCatalog.storyDefaults().profileIds();
        var assignments = new VoiceAssignments();
        String original = assignments.assign(OWNER, 50, catalog);
        var reordered = new ArrayList<>(catalog);
        java.util.Collections.reverse(reordered);
        assertEquals(original, new VoiceAssignments().assign(OWNER, 50, reordered));
        var restored = VoiceAssignments.restore(assignments.snapshot());
        assertEquals(original, restored.assign(OWNER, 999, List.of("future:replacement")));
        assertThrows(UnsupportedOperationException.class, () -> restored.snapshot().clear());
    }

    @Test void restoredUnknownProfileIsPreservedAndInputSnapshotIsCopied() {
        var source = new HashMap<UUID, String>();
        source.put(OWNER, "old:removed_voice");
        var restored = VoiceAssignments.restore(source);
        source.put(OWNER, "future:new_voice");
        assertEquals("old:removed_voice", restored.find(OWNER).orElseThrow());
        assertEquals("old:removed_voice", restored.assign(OWNER, 5, VoiceCatalog.storyDefaults().profileIds()));
    }

    @Test void cacheKeysNormalizeLocaleAndUnicodeButPreserveSpokenDifferences() {
        var profile = VoiceCatalog.storyDefaults().find(PROFILE).orElseThrow();
        String key = VoiceCacheKey.of(profile, "en_us", "Caf\u00e9\r\nGate");
        assertEquals(key, VoiceCacheKey.of(profile, "en-US", "Cafe\u0301\nGate"));
        assertEquals(64, key.length());
        assertNotEquals(key, VoiceCacheKey.of(profile, "fr-FR", "Caf\u00e9\nGate"));
        assertNotEquals(key, VoiceCacheKey.of(profile, "en-US", "Caf\u00e9\nGate!"));
        assertNotEquals(key, VoiceCacheKey.of(new VoiceProfile(PROFILE, "en-US", "resource_pack", "story", "2"),
                "en-US", "Caf\u00e9\nGate"));
        assertNotEquals(key, VoiceCacheKey.of(new VoiceProfile(PROFILE, "en-US", "future_tts", "story", "1"),
                "en-US", "Caf\u00e9\nGate"));
    }

    @Test void missingRecordingAlwaysRetainsFullSubtitle() {
        var line = cue("first", "line", 1, 0);
        var plan = VoiceResolver.resolve(line, VoiceCatalog.storyDefaults(), true, id -> false);
        assertEquals(VoiceResolver.Status.NO_RECORDING, plan.status());
        assertTrue(plan.soundId().isEmpty());
        assertEquals(line.subtitle(), plan.subtitle());
        assertEquals(line.speakerName(), plan.speaker());
    }

    @Test void mutingDoesNotLookUpAudioOrRemoveSubtitles() {
        var lookedUp = new AtomicBoolean();
        var line = cue("first", "line", 1, 0);
        var plan = VoiceResolver.resolve(line, VoiceCatalog.storyDefaults(), false, id -> { lookedUp.set(true); return true; });
        assertEquals(VoiceResolver.Status.MUTED, plan.status());
        assertFalse(lookedUp.get());
        assertEquals(line.subtitle(), plan.subtitle());
    }

    @Test void optionalResourceClipResolvesOnlyWhenPresent() {
        var line = cue("first", "line", 1, 0);
        var plan = VoiceResolver.resolve(line, VoiceCatalog.storyDefaults(), true,
                id -> id.equals("huntersgates:voice.test"));
        assertEquals(VoiceResolver.Status.RECORDED_AUDIO, plan.status());
        assertEquals(line.soundId(), plan.soundId().orElseThrow());
    }

    @Test void journalNarratorResolvesStableResourcePackId() {
        var line = VoiceCue.privateLine("first_awakening", "opening", 1, OWNER, "Journal", "A new Gate.",
                "en-US", "huntersgates:narrator", "huntersgates:story.first_awakening.opening", 0);
        var plan = VoiceResolver.resolve(line, VoiceCatalog.storyDefaults(), true, id -> id.equals(line.soundId()));
        assertEquals(VoiceCue.Channel.DIALOGUE, line.channel());
        assertEquals(VoiceResolver.Status.RECORDED_AUDIO, plan.status());
        assertEquals(line.soundId(), plan.soundId().orElseThrow());
    }

    @Test void unsupportedTtsIsExplicitlyUnavailable() {
        var line = cue("first", "line", 1, 0);
        var unsupported = new VoiceCatalog(List.of(new VoiceProfile(PROFILE, "en-US", "piper", "uninstalled", "1")));
        var plan = VoiceResolver.resolve(line, unsupported, true, id -> { fail("No provider should be launched"); return true; });
        assertEquals(VoiceResolver.Status.UNSUPPORTED_PROVIDER, plan.status());
        assertTrue(plan.soundId().isEmpty());
        assertEquals(line.subtitle(), plan.subtitle());
    }

    @Test void unsafeIdsAndOversizedLinesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> cue("../escape", "line", 1, 0));
        assertThrows(IllegalArgumentException.class, () -> VoiceCue.privateLine("scene", "line", 1, OWNER,
                "System", "x".repeat(2049), "en-US", PROFILE, "", 0));
        assertThrows(IllegalArgumentException.class, () -> VoiceCue.privateLine("scene", "line", 1, OWNER,
                "System", "Text", "en-US", PROFILE, "https://example.test/clip.ogg", 0));
        var profile = VoiceCatalog.storyDefaults().find(PROFILE).orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> new VoiceCatalog(List.of(profile, profile)));
    }
}

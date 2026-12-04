package com.huntersandgates.story.voice;

import com.google.gson.JsonParser;
import com.huntersandgates.story.campaign.CampaignCatalog;
import com.huntersandgates.story.campaign.CampaignState;
import com.huntersandgates.story.quest.CampaignQuestCatalog;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.story.campaign.CampaignState.*;

final class VoiceAssetsTest {
    private static final String SOUND = "huntersgates:story.test.line", PROFILE = "huntersgates:narrator";
    private static final String TEXT = "Keep the road home open.";
    private static final UUID OWNER = new UUID(7, 9);

    private static String row(int millis) {
        return "{\"sound\":\"" + SOUND + "\",\"profile\":\"" + PROFILE + "\",\"text_sha256\":\""
                + VoiceAssetIndex.textHash(TEXT) + "\",\"sha256\":\"" + "a".repeat(64)
                + "\",\"locale\":\"en-US\",\"duration_ms\":" + millis + "}";
    }
    private static String index(String... rows) { return "{\"schema\":1,\"clips\":[" + String.join(",", rows) + "]}"; }

    @Test void measuredClipOutlastsOldFortySecondLimitAndRequiresExactScript() {
        var index = VoiceAssetIndex.read(index(row(75_001)));
        assertEquals(1521, index.find(SOUND, PROFILE, TEXT).orElseThrow().durationTicks());
        assertTrue(index.find(SOUND, PROFILE, TEXT + "!").isEmpty());
        assertTrue(index.find(SOUND, "huntersgates:system", TEXT).isEmpty());
        assertTrue(index.find(SOUND + "_other", PROFILE, TEXT).isEmpty());
        assertEquals(75_001, index.findByText(SOUND, TEXT).orElseThrow().durationMillis());
        assertNotEquals(VoiceAssetIndex.textHash("Gate."), VoiceAssetIndex.textHash("Gate!"));
    }

    @Test void manifestRejectsAmbiguousOrUnboundedMetadata() {
        assertThrows(IllegalArgumentException.class, () -> VoiceAssetIndex.read(index(row(100), row(100))));
        assertThrows(IllegalArgumentException.class, () -> VoiceAssetIndex.read(index(row(99))));
        assertThrows(IllegalArgumentException.class, () -> VoiceAssetIndex.read(index(row(180_001))));
        assertThrows(IllegalArgumentException.class, () -> VoiceAssetIndex.read(index(row(100)).replace("schema\":1", "schema\":9")));
        assertThrows(IllegalArgumentException.class, () -> VoiceAssetIndex.read(index(row(100)).replace(SOUND, "huntersgates:../escape")));
        assertThrows(IllegalArgumentException.class, () -> VoiceAssetIndex.read(" ".repeat(VoiceAssetIndex.MAX_BYTES + 1)));
        assertEquals(3600, VoiceAssetIndex.read(index(row(180_000))).findByText(SOUND, TEXT).orElseThrow().durationTicks());
    }

    private static VoiceCue shortCue() {
        var cue = VoiceCue.privateLine("scene", "line", 1, OWNER, "Journal", TEXT, "en-US", PROFILE, SOUND, 0);
        return new VoiceCue(cue.identity(), cue.speakerName(), cue.subtitle(), cue.locale(), cue.profileId(), cue.soundId(),
                cue.audience(), cue.recipients(), cue.channel(), cue.priority(), 3600, 120, true);
    }

    @Test void actualOwnedPlaybackCanOutlastReadingEstimateUntilNativeSoundEnds() {
        var queue = new VoicePlaybackQueue();
        var cue = shortCue();
        queue.offer(cue, OWNER, 0); queue.active(0);
        for (int tick = 1; tick <= 1000; tick++) {
            assertTrue(queue.retainPlaying(cue.identity(), tick, 4));
            assertEquals(cue.identity(), queue.active(tick).orElseThrow().cue().identity());
        }
        assertTrue(queue.active(1003).isPresent());
        assertTrue(queue.active(1004).isEmpty(), "Finished native sound no longer extends the cue");
    }

    @Test void playbackWatchdogAndExplicitSkipStillBoundTheOwnedSound() {
        var queue = new VoicePlaybackQueue();
        var cue = shortCue();
        queue.offer(cue, OWNER, 0); queue.active(0);
        assertTrue(queue.retainPlaying(cue.identity(), 3599, 4));
        assertFalse(queue.retainPlaying(cue.identity(), 3600, 4));
        assertTrue(queue.active(3600).isEmpty());
        queue.clear(); queue.offer(cue, OWNER, 0); queue.active(0);
        queue.interruptScene("scene");
        assertFalse(queue.retainPlaying(cue.identity(), 10, 4));
        assertTrue(queue.active(10).isEmpty());
    }

    @Test void absentAudioRetainsFiniteReadableSubtitleLifetime() {
        var queue = new VoicePlaybackQueue();
        var cue = shortCue();
        queue.offer(cue, OWNER, 0); queue.active(0);
        assertTrue(queue.active(119).isPresent());
        assertTrue(queue.active(120).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> queue.retainPlaying(cue.identity(), 120, 41));
    }

    @Test void everyActualAuthoredLineHasMatchingPackagedSpeechAndSoundEvent() throws Exception {
        var expected = authoredLines();
        var manifest = JsonParser.parseString(resource("sounds/story/manifest.json")).getAsJsonObject();
        var index = VoiceAssetIndex.read(manifest.toString());
        var sounds = JsonParser.parseString(resource("sounds.json")).getAsJsonObject();
        assertEquals(expected.size(), index.size(), "No stale or missing authored voice clips");
        for (var element : manifest.getAsJsonArray("clips")) {
            var clip = element.getAsJsonObject();
            String sound = clip.get("sound").getAsString();
            var line = expected.get(sound);
            assertNotNull(line, "Recording has no authored scene: " + sound);
            String profile = line.voiceProfileId().contains(":") ? line.voiceProfileId() : "huntersgates:" + line.voiceProfileId();
            assertTrue(index.find(sound, profile, line.text()).isPresent(), "Mismatched recording: " + sound);
            String audioPath = clip.get("resource").getAsString().split(":", 2)[1];
            byte[] bytes = resourceBytes("sounds/" + audioPath + ".ogg");
            assertTrue(bytes.length > 1024);
            assertEquals("OggS", new String(bytes, 0, 4, StandardCharsets.US_ASCII));
            assertEquals(clip.get("sha256").getAsString(), HexFormat.of().formatHex(VoiceAssignments.sha256(bytes)));
            var entry = sounds.getAsJsonObject(sound.split(":", 2)[1]).getAsJsonArray("sounds");
            assertEquals(1, entry.size());
            assertEquals(clip.get("resource").getAsString(), entry.get(0).getAsJsonObject().get("name").getAsString());
            assertTrue(entry.get(0).getAsJsonObject().get("stream").getAsBoolean());
        }
        assertTrue(sounds.has("gaster_charge") && sounds.has("gaster_fire"), "Existing sound entries survive production");
    }

    private static Map<String, CampaignCatalog.Line> authoredLines() {
        var result = new TreeMap<String, CampaignCatalog.Line>();
        add(result, CampaignCatalog.introduction(""));
        for (var era : StartingEra.values()) add(result, CampaignCatalog.introduction(era.name()));
        for (int mask = 0; mask < 1 << Milestone.values().length; mask++) {
            var receipts = new ArrayList<Receipt>(); boolean resolved = false;
            for (var milestone : Milestone.values()) if ((mask & (1 << milestone.ordinal())) != 0) {
                receipts.add(new Receipt(milestone, "voice-test/" + milestone.name(), 0, Provenance.LIVE_OBSERVATION));
                resolved |= milestone == Milestone.NATIVE_SYSTEM_OBSERVED || milestone == Milestone.NATIVE_SYSTEM_DECLINED;
            }
            for (var offer : Offer.values()) if ((offer == Offer.RESOLVED) == resolved)
                for (var approach : Approach.values()) for (boolean enabled : new boolean[] {false, true})
                    add(result, CampaignCatalog.currentScene(new CampaignState(SCHEMA, true, enabled, "", 1, offer, approach,
                            receipts, List.of(new JournalEntry(1, JournalKind.STARTED, 0)))));
        }
        CampaignQuestCatalog.scenes().forEach(scene -> add(result, scene));
        return result;
    }
    private static void add(Map<String, CampaignCatalog.Line> values, CampaignCatalog.Scene scene) {
        for (var line : scene.lines()) {
            String sound = "huntersgates:story." + scene.id() + "." + line.id();
            var old = values.putIfAbsent(sound, line);
            assertTrue(old == null || old.equals(line), "A choice variant reuses a different spoken line: " + sound);
        }
    }
    private static byte[] resourceBytes(String path) throws IOException {
        try (var stream = VoiceAssetsTest.class.getResourceAsStream("/assets/huntersgates/" + path)) {
            if (stream == null) throw new IOException("Missing packaged recording resource " + path);
            return stream.readAllBytes();
        }
    }
    private static String resource(String path) throws IOException { return new String(resourceBytes(path), StandardCharsets.UTF_8); }
}

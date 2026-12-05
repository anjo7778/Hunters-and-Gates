package com.huntersandgates.story.voice;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Packaged recording identity and measured duration. Never accepts text-mismatched speech. */
public final class VoiceAssetIndex {
    public static final int MAX_BYTES = 2_000_000;
    public record Clip(String sound, String profile, String textSha256, String audioSha256,
                       String locale, int durationMillis) {
        public Clip {
            VoiceProfile.identifier(profile);
            locale = VoiceProfile.languageTag(locale);
            if (sound == null || !sound.matches("[a-z0-9_.-]+:[a-z0-9_][a-z0-9_./-]*") || sound.contains("..")
                    || sound.length() > 256 || textSha256 == null || !textSha256.matches("[a-f0-9]{64}")
                    || audioSha256 == null || !audioSha256.matches("[a-f0-9]{64}")
                    || durationMillis < 100 || durationMillis > 180_000)
                throw new IllegalArgumentException("Invalid recorded voice manifest");
        }
        public int durationTicks() { return Math.min(VoiceCue.MAX_DURATION_TICKS, (durationMillis + 49) / 50 + 20); }
    }
    private final Map<String, Clip> clips;
    private VoiceAssetIndex(Map<String, Clip> clips) { this.clips = Map.copyOf(clips); }
    public static VoiceAssetIndex empty() { return new VoiceAssetIndex(Map.of()); }
    public int size() { return clips.size(); }

    public Optional<Clip> find(String sound, String profile, String text) {
        var clip = clips.get(sound);
        if (clip == null || !clip.profile().equals(profile) || !clip.textSha256().equals(textHash(text)))
            return Optional.empty();
        return Optional.of(clip);
    }

    public Optional<Clip> findByText(String sound, String text) {
        var clip = clips.get(sound);
        return clip != null && clip.textSha256().equals(textHash(text)) ? Optional.of(clip) : Optional.empty();
    }

    /** If an indexed sound has changed text/profile, use subtitles instead of the old recording. */
    public boolean contains(String sound) { return clips.containsKey(sound); }

    public static VoiceAssetIndex read(String json) {
        if (json == null || json.length() > MAX_BYTES) throw new IllegalArgumentException("Oversized voice index");
        var root = JsonParser.parseString(json).getAsJsonObject();
        if (root.get("schema").getAsInt() != 1) throw new IllegalArgumentException("Unknown voice index schema");
        var rows = root.getAsJsonArray("clips");
        if (rows.size() > 4096) throw new IllegalArgumentException("Too many voice clips");
        var clips = new LinkedHashMap<String, Clip>();
        for (var element : rows) {
            var value = element.getAsJsonObject();
            var clip = new Clip(value.get("sound").getAsString(), value.get("profile").getAsString(),
                    value.get("text_sha256").getAsString(), value.get("sha256").getAsString(),
                    value.get("locale").getAsString(), value.get("duration_ms").getAsInt());
            if (clips.putIfAbsent(clip.sound(), clip) != null) throw new IllegalArgumentException("Duplicate voice asset");
        }
        return new VoiceAssetIndex(clips);
    }

    public static String textHash(String text) {
        VoiceProfile.text(text, 2048, false);
        return HexFormat.of().formatHex(VoiceAssignments.sha256(text.getBytes(StandardCharsets.UTF_8)));
    }
}

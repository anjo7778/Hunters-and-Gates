package com.huntersandgates.story.voice;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.Objects;

/** Content identity only. This does not advertise a synthesis engine or a disk cache. */
public final class VoiceCacheKey {
    private VoiceCacheKey() {}

    public static String of(VoiceProfile profile, String locale, String spokenText) {
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(spokenText, "spokenText");
        String text = Normalizer.normalize(VoiceProfile.text(spokenText.replace("\r\n", "\n"), 2048, false),
                Normalizer.Form.NFC);
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                for (String field : new String[] {"hg-voice-cache-v1", profile.id(), profile.provider(),
                        profile.model(), profile.version(), profile.locale(), VoiceProfile.languageTag(locale), text}) {
                    byte[] value = field.getBytes(StandardCharsets.UTF_8);
                    out.writeInt(value.length);
                    out.write(value);
                }
            }
            return HexFormat.of().formatHex(VoiceAssignments.sha256(bytes.toByteArray()));
        } catch (IOException impossible) { throw new IllegalStateException(impossible); }
    }
}

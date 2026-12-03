package com.huntersandgates.story.voice;

import java.util.Locale;
import java.util.Objects;

/** Stable identity and provenance reference, not a claim that audio/TTS exists. */
public record VoiceProfile(String id, String locale, String provider, String model, String version) {
    public VoiceProfile {
        id = identifier(id);
        locale = languageTag(locale);
        provider = identifier(provider);
        model = identifier(model);
        version = identifier(version);
    }

    static String identifier(String value) {
        Objects.requireNonNull(value, "identifier");
        if (!value.matches("[a-z0-9_.:/-]{1,128}") || value.contains(".."))
            throw new IllegalArgumentException("Invalid voice identifier");
        return value;
    }

    public static String languageTag(String value) {
        Objects.requireNonNull(value, "locale");
        if (value.length() > 64) throw new IllegalArgumentException("Oversized language tag");
        var locale = new Locale.Builder().setLanguageTag(value.replace('_', '-')).build();
        if (locale.getLanguage().isEmpty()) throw new IllegalArgumentException("Missing voice language");
        return locale.toLanguageTag();
    }

    static String text(String value, int limit, boolean allowEmpty) {
        Objects.requireNonNull(value, "text");
        if (value.length() > limit || !allowEmpty && value.isBlank()
                || value.codePoints().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\t'))
            throw new IllegalArgumentException("Invalid voice text");
        return value;
    }
}

package com.huntersandgates.story.voice;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Presentation-only line. It contains no quest, reward or world mutation. */
public record VoiceCue(Identity identity, String speakerName, String subtitle, String locale,
                       String profileId, String soundId, Audience audience, Set<UUID> recipients,
                       Channel channel, int priority, long expiresAtTick, int durationTicks,
                       boolean interruptible) {
    public static final int MAX_DURATION_TICKS = 3_600;
    public enum Audience { PRIVATE, PARTY, NEARBY }
    public enum Channel { DIALOGUE, SYSTEM, BROADCAST, COMBAT }
    public record Identity(String sceneId, String lineId, long revision) {
        public Identity {
            sceneId = VoiceProfile.identifier(sceneId);
            lineId = VoiceProfile.identifier(lineId);
            if (revision < 0) throw new IllegalArgumentException("Negative scene revision");
        }
    }

    public VoiceCue {
        Objects.requireNonNull(identity, "identity");
        speakerName = VoiceProfile.text(speakerName, 80, false);
        subtitle = VoiceProfile.text(subtitle, 2048, false);
        locale = VoiceProfile.languageTag(locale);
        profileId = VoiceProfile.identifier(profileId);
        Objects.requireNonNull(soundId, "soundId");
        if (!soundId.isEmpty() && (!soundId.matches("[a-z0-9_.-]+:[a-z0-9_][a-z0-9_./-]*")
                || soundId.length() > 256 || soundId.contains("..") || soundId.contains("//")))
            throw new IllegalArgumentException("Invalid sound resource identifier");
        Objects.requireNonNull(audience, "audience");
        Objects.requireNonNull(channel, "channel");
        recipients = Set.copyOf(recipients);
        if (recipients.isEmpty() || recipients.size() > 64
                || audience == Audience.PRIVATE && recipients.size() != 1
                || channel == Channel.SYSTEM && audience != Audience.PRIVATE)
            throw new IllegalArgumentException("Invalid voice audience");
        if (priority < 0 || priority > 100 || expiresAtTick < 0 || durationTicks < 20 || durationTicks > MAX_DURATION_TICKS)
            throw new IllegalArgumentException("Invalid voice timing or priority");
    }

    public boolean permits(UUID listener) { return listener != null && recipients.contains(listener); }

    public static VoiceCue privateLine(String sceneId, String lineId, long revision, UUID listener,
                                       String speakerName, String subtitle, String locale, String profileId,
                                       String soundId, long nowTick) {
        if (nowTick < 0) throw new IllegalArgumentException("Negative clock");
        return new VoiceCue(new Identity(sceneId, lineId, revision), speakerName, subtitle, locale, profileId,
                soundId, Audience.PRIVATE, Set.of(listener),
                profileId.equals("huntersgates:system") ? Channel.SYSTEM : Channel.DIALOGUE,
                50, addTicks(nowTick, 1200), Math.max(120, Math.min(800, 60 + subtitle.length() * 2)), true);
    }

    static long addTicks(long now, long duration) {
        return now > Long.MAX_VALUE - duration ? Long.MAX_VALUE : now + duration;
    }
}

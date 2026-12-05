package com.huntersandgates.story.voice;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/** A recording is usable only if it exists in the client's currently loaded resources. */
public final class VoiceResolver {
    public enum Status { RECORDED_AUDIO, LOCAL_PREPARING, LOCAL_AUDIO, LOCAL_FAILED, MUTED, UNKNOWN_PROFILE, NO_RECORDING, UNSUPPORTED_PROVIDER }
    public record Plan(String speaker, String subtitle, Optional<String> soundId, Status status) {}
    private VoiceResolver() {}

    public static Plan resolve(VoiceCue cue, VoiceCatalog catalog, boolean audioEnabled,
                               Predicate<String> loadedSound) {
        Objects.requireNonNull(cue); Objects.requireNonNull(catalog); Objects.requireNonNull(loadedSound);
        var profile = catalog.find(cue.profileId());
        Status status;
        if (!audioEnabled) status = Status.MUTED;
        else if (profile.isEmpty()) status = Status.UNKNOWN_PROFILE;
        else if (!profile.orElseThrow().provider().equals("resource_pack")) status = Status.UNSUPPORTED_PROVIDER;
        else if (cue.soundId().isEmpty() || !loadedSound.test(cue.soundId())) status = Status.NO_RECORDING;
        else return new Plan(cue.speakerName(), cue.subtitle(), Optional.of(cue.soundId()), Status.RECORDED_AUDIO);
        return new Plan(cue.speakerName(), cue.subtitle(), Optional.empty(), status);
    }
}

package com.huntersandgates.story.voice;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Provider-neutral catalog; each clip is resolved against current client resources. */
public final class VoiceCatalog {
    private final Map<String, VoiceProfile> profiles;

    public VoiceCatalog(Collection<VoiceProfile> profiles) {
        if (profiles.isEmpty() || profiles.size() > 256) throw new IllegalArgumentException("Invalid voice catalog size");
        var byId = new LinkedHashMap<String, VoiceProfile>();
        for (var profile : profiles)
            if (byId.putIfAbsent(profile.id(), profile) != null) throw new IllegalArgumentException("Duplicate voice profile");
        this.profiles = Map.copyOf(byId);
    }

    public Optional<VoiceProfile> find(String id) { return Optional.ofNullable(profiles.get(id)); }
    public List<String> profileIds() { return profiles.keySet().stream().sorted().toList(); }

    public static VoiceCatalog storyDefaults() {
        return new VoiceCatalog(List.of(
                new VoiceProfile("huntersgates:narrator", "en-US", "resource_pack", "story", "1"),
                new VoiceProfile("huntersgates:system", "en-US", "resource_pack", "story", "1"),
                new VoiceProfile("huntersgates:architect", "en-US", "resource_pack", "story", "1"),
                new VoiceProfile("huntersgates:expedition_lead", "en-US", "resource_pack", "story", "1"),
                new VoiceProfile("huntersgates:association", "en-US", "resource_pack", "story", "1")));
    }
}

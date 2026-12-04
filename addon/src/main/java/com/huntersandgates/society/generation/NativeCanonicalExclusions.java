package com.huntersandgates.society.generation;

import com.nexshey.huntersociety.guild.CanonicalHunterRegistry;
import java.util.HashSet;
import java.util.Set;

/** Read the actual pinned registry instead of maintaining a partial list of canon names. */
public final class NativeCanonicalExclusions {
    public record Names(Set<String> people, Set<String> guilds, Set<String> origins) {
        public Names { people = Set.copyOf(people); guilds = Set.copyOf(guilds); origins = Set.copyOf(origins); }
    }

    private NativeCanonicalExclusions() {}

    public static Names read() {
        var people = new HashSet<String>();
        var guilds = new HashSet<String>();
        var origins = new HashSet<String>();
        for (var definition : CanonicalHunterRegistry.definitions()) {
            add(people, definition.name());
            add(guilds, definition.guildName());
            add(origins, definition.country());
        }
        if (people.isEmpty()) throw new IllegalStateException("Pinned canonical roster is unavailable");
        return new Names(people, guilds, origins);
    }

    private static void add(Set<String> values, String raw) {
        if (raw != null && !raw.isBlank()) values.add(raw.strip());
    }
}

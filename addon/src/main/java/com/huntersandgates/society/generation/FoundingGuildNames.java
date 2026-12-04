package com.huntersandgates.society.generation;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

import static com.huntersandgates.society.generation.OriginalSocietyCandidates.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.Domain;

/** Bounded, globally unique founding names for a fixed set of native definition IDs. */
public final class FoundingGuildNames {
    // One worldwide namespace avoids collisions between native country lists.
    private static final int WORLD_NAMESPACE = 0;
    private static final int MAX_RESERVED_NAMES = 65_536;
    public record Names(String guild, String leader) {}

    private FoundingGuildNames() {}

    /** Input order is immaterial. Version/pinned definition-set changes require migration. */
    public static Map<String, Names> allocate(SocietyGenerationPlan plan, Collection<String> nativeIds,
                                               Collection<String> reservedGuilds, Collection<String> reservedPeople) {
        Objects.requireNonNull(plan);
        Objects.requireNonNull(nativeIds);
        if (plan.mode() != SocietyGenerationPlan.Mode.ORIGINAL)
            throw new IllegalArgumentException("Original founding plan required");
        if (nativeIds.size() > GUILD_NAME_CAPACITY) throw new IllegalArgumentException("Guild naming capacity exceeded");
        var ids = new TreeSet<String>();
        for (String id : nativeIds) {
            if (id == null || id.isBlank() || id.length() > 256 || !ids.add(id))
                throw new IllegalArgumentException("Invalid or duplicate native guild definition ID");
        }
        var guildNames = reserved(reservedGuilds);
        var personNames = reserved(reservedPeople);
        var result = new LinkedHashMap<String, Names>();
        int guildSlot = 0, personSlot = 0;
        for (String id : ids) {
            String guildName = null, leaderName = null;
            while (guildSlot < GUILD_NAME_CAPACITY && guildName == null) {
                String candidate = guild(plan, WORLD_NAMESPACE, guildSlot++);
                if (guildNames.add(normalize(candidate))) guildName = candidate;
            }
            while (personSlot < PERSON_NAME_CAPACITY && leaderName == null) {
                String candidate = person(plan, Domain.HUNTER, WORLD_NAMESPACE, personSlot++).name();
                if (personNames.add(normalize(candidate))) leaderName = candidate;
            }
            if (guildName == null || leaderName == null) throw new IllegalStateException("Founding naming namespace exhausted");
            result.put(id, new Names(guildName, leaderName));
        }
        return Collections.unmodifiableMap(result);
    }

    private static HashSet<String> reserved(Collection<String> names) {
        Objects.requireNonNull(names);
        if (names.size() > MAX_RESERVED_NAMES) throw new IllegalArgumentException("Reserved name budget exceeded");
        var result = new HashSet<String>();
        for (String name : names) if (name != null && !name.isBlank()) result.add(normalize(name));
        return result;
    }

    private static String normalize(String value) { return value.strip().toLowerCase(Locale.ROOT); }
}

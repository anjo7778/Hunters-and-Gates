package com.huntersandgates.society.generation;

import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Native-registry-backed founding candidate preview. The authoritative native
 * factories must assign UUIDs and actual strengths at registration later.
 * This is not an alternative population ledger or a canonical-registry hook.
 */
public final class NativeOriginalEliteRoster {
    private NativeOriginalEliteRoster() {}

    public static List<OriginalEliteCandidates.Candidate> preview(SocietyGenerationPlan plan,
            FoundingGuildManifest guilds, List<NpcGuildDefinition> definitions, Collection<String> otherReservedNames) {
        Objects.requireNonNull(plan); Objects.requireNonNull(guilds);
        Objects.requireNonNull(definitions); Objects.requireNonNull(otherReservedNames);
        if (!guilds.matches(plan)) throw new IllegalArgumentException("Founding manifest seed mismatch");
        var nativeNames = NativeCanonicalExclusions.read();
        var used = new HashSet<>(nativeNames.people());
        used.addAll(otherReservedNames);
        guilds.names().values().forEach(names -> used.add(names.leader()));
        var origins = new HashSet<>(nativeNames.origins());
        var ids = new HashSet<String>();
        for (var definition : definitions) {
            Objects.requireNonNull(definition);
            if (!ids.add(definition.id())) throw new IllegalArgumentException("Duplicate native definition");
            guilds.require(definition.id());
            if (definition.guildMaster() != null && !definition.guildMaster().isBlank())
                used.add(definition.guildMaster());
            if (definition.country() != null && !definition.country().isBlank()) origins.add(definition.country());
        }
        if (!ids.equals(guilds.names().keySet())) throw new IllegalArgumentException("Incomplete founding definition set");
        return OriginalEliteCandidates.plan(plan, origins, used);
    }
}

package com.huntersandgates.society.generation;

import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Adapter for the verified SLHS 1.0.11 immutable definition contract.
 * Only founding names change. No save, roster, canonical registry or guild
 * creation mutation occurs here. Call only with the complete founding list.
 */
public final class NativeOriginalGuildDefinitions {
    private NativeOriginalGuildDefinitions() {}

    /**
     * reservedPeople must include the complete audited canonical name set
     * before activation. The native list, internal IDs, roles and economic
     * fields remain authoritative; history replacement is separate work.
     */
    public static List<NpcGuildDefinition> project(SocietyGenerationPlan plan,
                                                   List<NpcGuildDefinition> definitions,
                                                   Collection<String> reservedPeople) {
        Objects.requireNonNull(plan);
        Objects.requireNonNull(definitions);
        Objects.requireNonNull(reservedPeople);
        if (plan.mode() == SocietyGenerationPlan.Mode.LEGACY) return List.copyOf(definitions);
        var ids = new ArrayList<String>();
        var oldGuildNames = new ArrayList<String>();
        var oldPeople = new ArrayList<>(reservedPeople);
        for (var definition : definitions) {
            Objects.requireNonNull(definition);
            ids.add(definition.id());
            oldGuildNames.add(definition.name());
            oldPeople.add(definition.guildMaster());
        }
        var names = FoundingGuildNames.allocate(plan, ids, oldGuildNames, oldPeople);
        var result = new ArrayList<NpcGuildDefinition>(definitions.size());
        for (var definition : definitions) {
            var candidate = names.get(definition.id());
            String master = definition.guildMaster();
            // Do not manufacture a leadership role when the native template has none.
            if (master != null && !master.isBlank()) master = candidate.leader();
            result.add(new NpcGuildDefinition(definition.id(), candidate.guild(), definition.country(),
                    master, definition.masterRank(), definition.masterClass(),
                    definition.initialLevel(), definition.initialXp(), definition.initialClears(),
                    definition.rosterSize(), definition.targetRosterSize(), definition.initialTreasury(),
                    definition.initialReputation(), definition.strategy(), definition.official(),
                    definition.generationSlot()));
        }
        return List.copyOf(result);
    }
}

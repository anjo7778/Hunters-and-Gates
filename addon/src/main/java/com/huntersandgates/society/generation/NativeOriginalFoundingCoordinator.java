package com.huntersandgates.society.generation;

import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.TreeMap;

/** Prepare the entire original roster before the native bootstrap creates any guild or person. */
public final class NativeOriginalFoundingCoordinator {
    private NativeOriginalFoundingCoordinator() {}

    public record Prepared(SocietyGenerationSettings settings, FoundingGuildManifest guilds,
                           FoundingIndependentRoster independents, FoundingGuildMemberRoster members) {
        public Prepared {
            Objects.requireNonNull(settings); Objects.requireNonNull(guilds);
            Objects.requireNonNull(independents); Objects.requireNonNull(members);
            members.validateAgainst(settings.plan(), guilds, independents);
            if (settings.eraPolicy() == null && (independents.names().size() != IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS
                    || guilds.names().size() != NpcGuildRegistry.TARGET_NPC_GUILDS)
                    || settings.eraPolicy() != null && guilds.names().size() != NativeOriginalGuildDefinitions.scale(
                            NpcGuildRegistry.TARGET_NPC_GUILDS, settings.eraPolicy().guildPresencePercent())
                    || (long) members.total() + guilds.names().size() + independents.names().size()
                    != settings.plan().population().target())
                throw new IllegalArgumentException("Incomplete original founding quota");
            if (members.members().values().stream().anyMatch(names -> names.size() >= FoundingGuildMemberIdentity.MAX_ROSTER))
                throw new IllegalArgumentException("Original guild roster exceeds native roster cap");
        }
        public boolean install(HunterSocietySavedData owner) {
            return ((SocietyGenerationCarrier) (Object) owner).hg$initializeGeneration(settings, guilds, independents, members);
        }
        public boolean installWithHistory(HunterSocietySavedData owner, com.huntersandgates.history.WorldChronicle history) {
            return ((SocietyGenerationCarrier) (Object) owner).hg$initializeGenerationWithHistory(
                    settings, guilds, independents, members, history);
        }
    }

    public static Prepared prepare(SocietyGenerationSettings settings, long worldSeed) {
        return prepare(settings, List.copyOf(NpcGuildRegistry.definitionsFor(worldSeed)));
    }

    /** The full pinned definition list must be present; test subsets are not activation plans. */
    static Prepared prepare(SocietyGenerationSettings settings, List<NpcGuildDefinition> definitions) {
        Objects.requireNonNull(settings); Objects.requireNonNull(definitions);
        if (settings.plan().mode() != SocietyGenerationPlan.Mode.ORIGINAL
                || definitions.size() != NpcGuildRegistry.TARGET_NPC_GUILDS)
            throw new IllegalArgumentException("Original generation requires the complete native guild catalog");
        var proposal = NativeFoundingPopulationBudget.propose(settings, definitions);
        if (!proposal.feasible()) throw new IllegalArgumentException("Original population preset cannot fit the pinned native quotas: "
                + proposal.decision() + " (" + proposal.minimum() + ".." + proposal.maximum() + " template units)");
        var reserved = new ArrayList<String>();
        var ordinarySlots = new TreeMap<String, Integer>();
        var active = NativeOriginalGuildDefinitions.activeDefinitions(settings, definitions);
        definitions.forEach(definition -> reserved.add(definition.guildMaster()));
        for (var definition : active) {
            if (definition.guildMaster() == null || definition.guildMaster().isBlank())
                throw new IllegalArgumentException("Native founding definition has no leader: " + definition.id());
            Integer size = proposal.guildSlots().get(definition.id());
            if (size == null || size < 1 || size > FoundingGuildMemberIdentity.MAX_ROSTER
                    || ordinarySlots.putIfAbsent(definition.id(), size - 1) != null)
                throw new IllegalArgumentException("Invalid original guild quota: " + definition.id());
        }
        var plan = settings.plan();
        var guilds = NativeOriginalGuildDefinitions.prepare(plan, active, List.of(), reserved);
        var independents = NativeOriginalIndependentFactory.prepare(plan, guilds, proposal.independentSlots(), reserved);
        var members = NativeOriginalGuildMembers.prepare(plan, guilds, independents, ordinarySlots, reserved);
        return new Prepared(settings, guilds, independents, members);
    }
}

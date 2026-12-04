package com.huntersandgates.society.generation;

import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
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
     * Additional reservedPeople are combined with the pinned canonical name set. The native list, internal IDs, roles and economic
     * fields remain authoritative; history replacement is separate work.
     */
    public static List<NpcGuildDefinition> project(SocietyGenerationPlan plan,
                                                   List<NpcGuildDefinition> definitions,
                                                   Collection<String> reservedPeople) {
        Objects.requireNonNull(plan);
        Objects.requireNonNull(definitions);
        Objects.requireNonNull(reservedPeople);
        if (plan.mode() == SocietyGenerationPlan.Mode.LEGACY) return List.copyOf(definitions);
        var manifest = prepare(plan, definitions, List.of(), reservedPeople);
        return definitions.stream().map(definition -> projectDefinition(manifest, definition)).toList();
    }

    /** Founding-only allocation against the complete original definition set. */
    public static FoundingGuildManifest prepare(SocietyGenerationPlan plan, List<NpcGuildDefinition> definitions,
                                                Collection<String> reservedGuilds, Collection<String> reservedPeople) {
        Objects.requireNonNull(plan);
        Objects.requireNonNull(definitions);
        var ids = new ArrayList<String>();
        var exclusions = NativeCanonicalExclusions.read();
        var oldGuildNames = new ArrayList<>(reservedGuilds);
        oldGuildNames.addAll(exclusions.guilds());
        var oldPeople = new ArrayList<>(reservedPeople);
        oldPeople.addAll(exclusions.people());
        for (var definition : definitions) {
            Objects.requireNonNull(definition);
            ids.add(definition.id());
            oldGuildNames.add(definition.name());
            oldPeople.add(definition.guildMaster());
        }
        return FoundingGuildManifest.from(plan, FoundingGuildNames.allocate(plan, ids, oldGuildNames, oldPeople));
    }

    /** Used by the native ensureDefinition path for both first creation and repair. */
    public static NpcGuildDefinition projectSaved(HunterSocietySavedData owner, NpcGuildDefinition definition) {
        Objects.requireNonNull(owner);
        Objects.requireNonNull(definition);
        var snapshot = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
        // All published worlds and settings-only drafts remain native. No implicit allocation.
        if (snapshot.guilds() == null || NativeOriginalPopulationGuard.blockGuildDefinition(owner, definition.id()))
            return definition; // The native entry hook cancels blocked creation before any mutation.
        var named = projectDefinition(snapshot.guilds(), definition);
        if (snapshot.guildMembers() == null) return named;
        int size = snapshot.guildMembers().require(definition.id()).size() + 1;
        if (size < 1 || size > FoundingGuildMemberIdentity.MAX_ROSTER)
            throw new IllegalStateException("Invalid reserved native guild size: " + definition.id());
        // The saved founding manifest is the source of both initialization and
        // repair quota metadata. No independently recalculated target can
        // silently add initial members after a save/rejoin.
        return new NpcGuildDefinition(named.id(), named.name(), named.country(),
                named.guildMaster(), named.masterRank(), named.masterClass(), named.initialLevel(), named.initialXp(),
                named.initialClears(), size, size, named.initialTreasury(), named.initialReputation(),
                named.strategy(), named.official(), named.generationSlot());
    }

    public static NpcGuildDefinition projectDefinition(FoundingGuildManifest manifest, NpcGuildDefinition definition) {
        var candidate = manifest.require(definition.id());
        String master = definition.guildMaster();
        // Do not manufacture a leadership role when the native template has none.
        if (master != null && !master.isBlank()) master = candidate.leader();
        return new NpcGuildDefinition(definition.id(), candidate.guild(), definition.country(),
                master, definition.masterRank(), definition.masterClass(),
                definition.initialLevel(), definition.initialXp(), definition.initialClears(),
                definition.rosterSize(), definition.targetRosterSize(), definition.initialTreasury(),
                definition.initialReputation(), definition.strategy(), definition.official(),
                definition.generationSlot());
    }
}

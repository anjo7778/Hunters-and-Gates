package com.huntersandgates.society.generation;

import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import net.minecraft.server.MinecraftServer;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.solocraft.guild.GuildData;

/**
 * Adapter for the verified SLHS 1.0.11 immutable definition contract.
 * Saved policy selects new-world institutions and starting resources. Old saves
 * without that policy keep their exact names-only projection.
 */
public final class NativeOriginalGuildDefinitions {
    private NativeOriginalGuildDefinitions() {}

    /** New-world selection only. Runtime repair consults the saved manifest instead. */
    public static List<NpcGuildDefinition> activeDefinitions(SocietyGenerationSettings settings,
                                                            List<NpcGuildDefinition> definitions) {
        Objects.requireNonNull(settings); Objects.requireNonNull(definitions);
        var policy = settings.eraPolicy();
        if (policy == null) return List.copyOf(definitions);
        int count = (int) scale(definitions.size(), policy.guildPresencePercent());
        var plan = settings.plan();
        return definitions.stream().sorted(Comparator
                .comparingInt((NpcGuildDefinition definition) -> plan.draw(SocietyGenerationPlan.Domain.GUILD,
                        0, 0, "era-guild-presence/" + definition.id(), Integer.MAX_VALUE))
                .thenComparing(NpcGuildDefinition::id)).limit(count).toList();
    }

    /** Exact integer scaling without overflowing large native treasury values. */
    static long scale(long value, int percent) {
        if (value < 0 || percent < 0 || percent > 100) throw new IllegalArgumentException("Invalid starting value");
        return value / 100 * percent + value % 100 * percent / 100;
    }

    public static NpcGuildDefinition projectEra(EraFoundingPolicy policy, NpcGuildDefinition definition) {
        if (policy == null) return definition;
        int level = 1 + (int) scale(Math.max(0, definition.initialLevel() - 1), policy.guildExperiencePercent());
        long xp = Math.min(scale(definition.initialXp(), policy.guildExperiencePercent()),
                Math.max(0, GuildData.xpForLevel(level) - 1));
        return new NpcGuildDefinition(definition.id(), definition.name(), definition.country(),
                definition.guildMaster(), definition.masterRank(), definition.masterClass(), level, xp,
                0, definition.rosterSize(), definition.targetRosterSize(),
                scale(definition.initialTreasury(), policy.guildTreasuryPercent()),
                (int) scale(definition.initialReputation(), policy.guildReputationPercent()),
                definition.strategy(), definition.official(), definition.generationSlot());
    }

    /** All bootstrap queues use the persisted active set; repair never recomputes era defaults. */
    public static List<NpcGuildDefinition> bootstrapDefinitions(MinecraftServer server, long seed) {
        var definitions = NpcGuildRegistry.definitionsFor(seed);
        var owner = SocietyServices.nativeData(server);
        var saved = NativeOriginalPopulationGuard.snapshot(owner);
        if (saved.status() == SocietyGenerationStorage.Status.QUARANTINED) return List.of();
        if (saved.settings() == null || saved.settings().eraPolicy() == null) return definitions;
        if (saved.guilds() == null) return List.of();
        return definitions.stream().filter(definition -> saved.guilds().names().containsKey(definition.id())).toList();
    }

    /** Canonical template floors are not earned progress in a frozen original-era guild. */
    public static boolean suppressCanonicalBaseline(HunterSocietySavedData owner, GuildData guild,
                                                     SocietyGuildProfile profile) {
        if (owner == null || guild == null || profile == null || !guild.id.equals(profile.slrGuildId)
                || owner.getProfile(guild.id) != profile) return false;
        var saved = NativeOriginalPopulationGuard.snapshot(owner);
        return saved.settings() != null && saved.settings().eraPolicy() != null && saved.guilds() != null
                && saved.guilds().names().containsKey(profile.definitionId);
    }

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
        var named = projectEra(snapshot.settings().eraPolicy(), projectDefinition(snapshot.guilds(), definition));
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

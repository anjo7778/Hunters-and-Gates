package com.huntersandgates.society.generation;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildSavedData;

/**
 * Generated history links actual saved founding identities to their native owner.
 * No population, institution, family, live achievement, or reward is created here.
 */
public final class NativeEraFoundingHistory {
    public static final int REPRESENTATIVE_INDEPENDENTS = 128;
    public enum Institution { ASSOCIATION, ACADEMY }
    // A transient lookup, not another saved population or era owner. Keys retain no server.
    private static final Map<HunterSocietySavedData, Index> INDEX = new WeakHashMap<>();
    private record Slot(String definition, int slot) {
        boolean independent() { return definition == null; }
        boolean leader() { return definition != null && slot < 0; }
        UUID id(SocietyGenerationPlan plan) {
            if (independent()) return FoundingEliteIdentity.id(plan, slot);
            if (!leader()) return FoundingGuildMemberIdentity.id(plan, definition, slot);
            // Exact pinned SLHS 1.0.11 NpcGuildBootstrap stableUuid("hunter/<id>/master").
            return UUID.nameUUIDFromBytes(("hunter_society:hunter/" + definition + "/master")
                    .toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
        }
    }
    private record Index(FoundingIndependentRoster independents, FoundingGuildManifest guilds,
                         FoundingGuildMemberRoster members, Map<String, Slot> names) {}
    private NativeEraFoundingHistory() {}

    /**
     * Exact saved founder membership, including a founder who later joins another guild.
     * Name is only an index key: native UUID and native registered-object identity must match.
     * Server-thread use; no scanning of all live NPCs and no changes to the native profile.
     */
    public static boolean isFounder(HunterSocietySavedData owner, SocietyHunterProfile profile) {
        return founderSlot(owner, profile) != null;
    }

    public static boolean isFounder(MinecraftServer server, HunterSocietySavedData owner,
                                    SocietyHunterProfile profile) {
        return actualOwner(server, owner) && isFounder(owner, profile);
    }

    private static Slot founderSlot(HunterSocietySavedData owner, SocietyHunterProfile profile) {
        if (owner == null || profile == null || profile.hunterId == null || profile.name == null
                || profile.canonical || profile.createdCycle != 0
                || owner.getHunterProfile(profile.hunterId) != profile) return null;
        var saved = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
        if (saved.status() != SocietyGenerationStorage.Status.CONFIGURED || saved.settings().eraPolicy() == null
                || saved.independents() == null || saved.guilds() == null || saved.guildMembers() == null) return null;
        var index = INDEX.get(owner);
        if (index == null || index.independents() != saved.independents().roster()
                || index.guilds() != saved.guilds() || index.members() != saved.guildMembers()) {
            // Bounded once by the already validated saved population, not once per NPC.
            var names = new HashMap<String, Slot>();
            var independentNames = saved.independents().roster().names();
            for (int slot = 0; slot < independentNames.size(); slot++)
                names.put(independentNames.get(slot), new Slot(null, slot));
            for (var guild : saved.guilds().names().entrySet()) {
                names.put(guild.getValue().leader(), new Slot(guild.getKey(), -1));
                var members = saved.guildMembers().require(guild.getKey());
                for (int slot = 0; slot < members.size(); slot++)
                    names.put(members.get(slot), new Slot(guild.getKey(), slot));
            }
            index = new Index(saved.independents().roster(), saved.guilds(), saved.guildMembers(), Map.copyOf(names));
            INDEX.put(owner, index);
        }
        Slot slot = index.names().get(profile.name);
        if (slot == null || !slot.id(saved.settings().plan()).equals(profile.hunterId)) return null;
        // An uncommitted independent reservation cannot become historical evidence.
        if (slot.independent() && slot.slot() >= saved.independents().cursor()) return null;
        return slot;
    }

    /** Called after real country enrollment; late registration/reload is an idempotent retry. */
    public static void hunterEnrolled(MinecraftServer server, HunterSocietySavedData owner,
                                      SocietyHunterProfile profile) {
        if (!actualOwner(server, owner)) return;
        Slot slot = founderSlot(owner, profile);
        if (slot == null) return;
        var saved = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
        if (saved.settings().eraPolicy().backstoryYears() == 0) return;
        if (slot.leader() && profile.slrGuildId != null) {
            var guild = GuildSavedData.get(server.overworld()).getGuild(profile.slrGuildId);
            guildRegistered(server, owner, guild, slot.definition());
        }
        if (!slot.independent() || slot.slot() >= REPRESENTATIVE_INDEPENDENTS) return;
        var countries = CountryServer.data(server);
        if (!countries.healthy()) return;
        var citizen = countries.state().citizen(profile.hunterId);
        if (citizen == null || citizen.player()) return;
        var services = (SocietyServicesCarrier) (Object) owner;
        if (services.hg$getQuarantinedServices() != null || services.hg$getServices() == null
                || services.hg$getServices().life().person(profile.hunterId) == null) return;
        int age = services.hg$getServices().life().ageYears(profile.hunterId, 0);
        int years = Math.min(saved.settings().eraPolicy().backstoryYears(), Math.max(0, age - 18));
        attach(server, owner, WorldChronicle.Kind.GENERATED_HUNTER_BACKGROUND,
                citizen.residence(), List.of(profile.hunterId), years);
    }

    /** Post native guild/profile registration only; detached owners and absent geography are ignored. */
    public static void guildRegistered(MinecraftServer server, HunterSocietySavedData owner,
                                       GuildData guild, String definitionId) {
        if (!actualOwner(server, owner) || guild == null || guild.id == null || definitionId == null
                || GuildSavedData.get(server.overworld()).getGuild(guild.id) != guild) return;
        var saved = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
        if (saved.status() != SocietyGenerationStorage.Status.CONFIGURED || saved.settings().eraPolicy() == null
                || saved.settings().eraPolicy().backstoryYears() == 0 || saved.guilds() == null) return;
        var names = saved.guilds().names().get(definitionId);
        if (names == null || !names.guild().equals(guild.name)) return;
        UUID leaderId = new Slot(definitionId, -1).id(saved.settings().plan());
        var leader = owner.getHunterProfile(leaderId);
        var recruit = guild.getHunter(leaderId);
        if (leader == null || recruit == null || !names.leader().equals(leader.name)
                || !names.leader().equals(recruit.name) || !guild.id.equals(leader.slrGuildId)
                || !isFounder(owner, leader)) return;
        var countries = CountryServer.data(server);
        if (!countries.healthy()) return;
        Integer country = countries.state().guildCountry(guild.id);
        if (country == null) return;
        attach(server, owner, WorldChronicle.Kind.GENERATED_GUILD_BACKGROUND, country,
                List.of(guild.id, leaderId), saved.settings().eraPolicy().backstoryYears());
    }

    /**
     * Existing service records have country keys, not UUID fields. This reference
     * is a stable encoding of that real owner key and is never called a native actor UUID.
     */
    public static UUID institutionReference(UUID region, Institution institution) {
        return UUID.nameUUIDFromBytes(("huntersgates:civic-service-key:v1:" + region + ":" + institution)
                .getBytes(StandardCharsets.UTF_8));
    }

    public static void institutionRegistered(MinecraftServer server, HunterSocietySavedData owner,
                                             Institution institution, int country) {
        if (!actualOwner(server, owner) || institution == null) return;
        var saved = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
        if (saved.status() != SocietyGenerationStorage.Status.CONFIGURED || saved.settings().eraPolicy() == null)
            return;
        var policy = saved.settings().eraPolicy();
        if (policy.backstoryYears() == 0 || (institution == Institution.ASSOCIATION
                ? !policy.licensingAvailable() : !policy.academyAvailable())) return;
        var services = (SocietyServicesCarrier) (Object) owner;
        if (services.hg$getQuarantinedServices() != null || services.hg$getServices() == null) return;
        var state = services.hg$getServices();
        boolean exists = institution == Institution.ASSOCIATION
                ? state.civic().offices().stream().anyMatch(office -> office.country() == country && !office.staff().isEmpty())
                : state.life().academies().stream().anyMatch(academy -> academy.country() == country && !academy.instructors().isEmpty());
        if (!exists) return;
        var countries = CountryServer.data(server);
        if (!countries.healthy() || country < 0 || country >= countries.state().config().countryCount()) return;
        UUID region = CivicChronicleSource.countryRegion(countries.state().seed(), country);
        attach(server, owner, WorldChronicle.Kind.GENERATED_INSTITUTION_BACKGROUND, country,
                List.of(institutionReference(region, institution)), policy.backstoryYears());
    }

    private static boolean actualOwner(MinecraftServer server, HunterSocietySavedData owner) {
        if (server == null || owner == null || !server.isSameThread()) return false;
        return SocietyServices.nativeData(server) == owner;
    }

    private static void attach(MinecraftServer server, HunterSocietySavedData owner,
            WorldChronicle.Kind kind, int country, List<UUID> subjects, int years) {
        var saved = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
        var archive = ((ChronicleCarrier) (Object) owner).hg$getChronicleSnapshot();
        if (archive.status() != ChronicleStorage.Status.CONFIGURED || saved.settings().eraPolicy() == null) return;
        var history = archive.chronicle();
        var policy = saved.settings().eraPolicy();
        var countries = CountryServer.data(server);
        if (!countries.healthy() || countries.state().seed() != history.seed() || history.migrated()
                || !history.initialEra().name().equals(policy.era().name()) || country < 0
                || country >= countries.state().config().countryCount()) return;
        UUID region = CivicChronicleSource.countryRegion(history.seed(), country);
        if (!history.containsRegion(region)) return;
        UUID id = UUID.nameUUIDFromBytes(("huntersgates:history:generated-founding:v" + policy.version()
                + ":" + saved.settings().plan().seed() + ":" + kind + ":" + subjects.getFirst())
                .getBytes(StandardCharsets.UTF_8));
        if (history.retainedEvent(id).isPresent()) return;
        var event = new WorldChronicle.Event(id, history.startCycle() - Math.max(1, years * 365L),
                region, kind, WorldChronicle.Origin.BACKSTORY, WorldChronicle.Visibility.PUBLIC,
                subjects, List.of());
        if (history.attachGeneratedFoundingContext(event) == WorldChronicle.Result.ADDED) owner.setDirty();
    }
}

package com.huntersandgates.evolution.faction;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicCrimeState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.CivicUndergroundService;
import com.huntersandgates.society.commerce.GuildOrganizationService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SplittableRandom;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.solocraft.guild.GuildSavedData;

/**
 * Opt-in motive-aware use of the existing underground owner. All effects still
 * go through its original native money/item transactions, civic evidence and
 * LifeState relationships. No new actors, guilds, levels or casualties are made.
 */
public final class NativeFactionRuntime {
    private static final int CANDIDATE_BUDGET = 128;
    private static final List<String> PUBLIC_RANKS = List.of("E", "D", "C", "B", "A", "S", "SS", "SSS", "EX", "X", "OMEGA", "GOD");
    private record Resident(SocietyHunterProfile nativeProfile, FactionDecisionRules.Actor actor) {}

    private NativeFactionRuntime() {}

    public static int advance(MinecraftServer server, HunterSocietySavedData data, CivicState state,
                              CountryState countries, long cycle, int budget) {
        thread(server);
        if (!EvolutionPolicyServer.factionsEnabled(server) || budget < 1 || cycle < 0
                || data != SocietyServices.nativeData(server) || state == null || state.crimeIntensity() == 0)
            return 0;
        SocietyServicesState services = SocietyServices.state(server);
        var countrySave = CountryServer.data(server);
        if (services == null || services.civic() != state || !countrySave.healthy()
                || countries != countrySave.state() || state.workCycle() != cycle) return 0;

        // Native registration is bounded already. A larger/unknown roster is not
        // silently truncated into a permanently favoured replacement population.
        if (data.allHunterProfiles().size() > CivicState.MAX_PEOPLE) return 0;
        List<Resident> residents = data.allHunterProfiles().stream()
                .filter(p -> eligible(p, services, state, countries))
                .sorted(Comparator.comparing(p -> p.hunterId))
                .map(p -> resident(server, p, state)).filter(Objects::nonNull).toList();
        if (residents.isEmpty()) return 0;
        Map<UUID, Resident> byId = new HashMap<>();
        for (Resident resident : residents) {
            if (byId.put(resident.actor().id(), resident) != null) return 0;
        }
        List<Resident> window = window(residents, cycle);
        long before = state.underground().changes();
        formExistingGroup(server, state, countries, services, byId, window, cycle);

        var cells = state.underground().cells();
        int completed = 0;
        for (int offset = 0; offset < Math.min(cells.size(), Math.min(2, budget)); offset++) {
            int index = (int) ((cycle % cells.size() + offset) % cells.size());
            var cell = cells.get(index);
            List<Resident> participants = cell.members().stream().map(byId::get).filter(Objects::nonNull)
                    .filter(p -> p.actor().traits().criminalIntent()
                            && inCity(countries, p.actor().id(), cell.country(), cell.city())).toList();
            if (participants.size() < 2 || !state.underground().attempt(cell.id(), cycle)) continue;
            var random = new SplittableRandom(cell.id().getMostSignificantBits() ^ Long.rotateLeft(cycle, 17));
            if (random.nextInt(100) >= state.crimeIntensity() * 3) continue;
            Resident actor = participants.getFirst();
            var intent = guildIntent(server, actor.actor().guild(), byId);
            if (intent.disposition() == FactionDecisionRules.GuildDisposition.CRIMINAL_LEADERSHIP) {
                Resident leader = byId.get(intent.leader());
                if (leader != null && participants.contains(leader)) actor = leader;
            }

            if (CivicUndergroundService.workExistingCell(server, data, state, countries,
                    cell.id(), actor.actor().id(), cycle)) {
                completed++;
                continue;
            }
            // Preserve the existing research group's change in behavior after it
            // completes a real study. Motives do not erase those native receipts.
            if (cell.purpose() == CivicCrimeState.Purpose.SECRET_RESEARCH && cell.studies() > 0) continue;
            var opportunities = new ArrayList<FactionDecisionRules.Opportunity>();
            for (Resident candidate : window) {
                if (!sameCity(countries, actor.actor().id(), candidate.actor().id())) continue;
                opportunities.add(new FactionDecisionRules.Opportunity(candidate.actor(),
                        relationship(services, actor.actor().id(), candidate.actor().id()),
                        cell.members().contains(candidate.actor().id())));
            }
            var plan = FactionDecisionRules.chooseTheft(actor.actor(), opportunities, state.crimeIntensity(),
                    intent.disposition() == FactionDecisionRules.GuildDisposition.CRIMINAL_LEADERSHIP);
            if (plan.isEmpty()) continue;
            boolean noticed = random.nextInt(100) < 35;
            UUID witness = null;
            if (noticed) {
                final Resident perpetrator = actor;
                var observers = window.stream().filter(p -> !cell.members().contains(p.actor().id())
                        && !p.actor().id().equals(plan.get().target())
                        && (perpetrator.actor().guild() == null || !perpetrator.actor().guild().equals(p.actor().guild()))
                        && p.actor().traits().morality() >= 50
                        && sameCity(countries, perpetrator.actor().id(), p.actor().id())).toList();
                if (!observers.isEmpty()) witness = observers.get(random.nextInt(observers.size())).actor().id();
            }
            var decision = plan.get();
            // This existing transaction rechecks current membership, life state,
            // city, funds, receipt capacity and replay before debiting either wallet.
            if (CivicUndergroundService.steal(server, data, state, countries, cell.id(), decision.actor(),
                    decision.target(), witness, decision.amount(), cycle, noticed)) completed++;
        }
        if (before != state.underground().changes()) data.setDirty();
        return completed;
    }

    private static void formExistingGroup(MinecraftServer server, CivicState state, CountryState countries,
                                          SocietyServicesState services, Map<UUID, Resident> residents,
                                          List<Resident> candidates, long cycle) {
        var book = state.underground();
        if (book.cells().size() >= CivicCrimeState.MAX_CELLS) return;
        for (Resident proposed : candidates) {
            if (!proposed.actor().traits().criminalIntent() || book.member(proposed.actor().id())) continue;
            var intent = guildIntent(server, proposed.actor().guild(), residents);
            if (intent.disposition() == FactionDecisionRules.GuildDisposition.CRIMINAL_LEADERSHIP
                    && !proposed.actor().id().equals(intent.leader())) continue;
            var members = new ArrayList<UUID>();
            members.add(proposed.actor().id());
            for (Resident other : candidates) {
                if (members.size() == 4) break;
                if (other.actor().id().equals(proposed.actor().id()) || book.member(other.actor().id())
                        || !other.actor().traits().criminalIntent()
                        || !sameCity(countries, proposed.actor().id(), other.actor().id())) continue;
                if (intent.disposition() == FactionDecisionRules.GuildDisposition.CRIMINAL_LEADERSHIP
                        && !Objects.equals(proposed.actor().guild(), other.actor().guild())) continue;
                var bond = relationship(services, proposed.actor().id(), other.actor().id());
                if (bond.rivalry() >= 70 || bond.trust() < -25) continue;
                members.add(other.actor().id());
            }
            if (members.size() < 2) continue;
            var home = countries.citizen(proposed.actor().id());
            var purpose = intent.disposition() == FactionDecisionRules.GuildDisposition.CRIMINAL_LEADERSHIP
                    ? intent.purpose() : FactionDecisionRules.purpose(proposed.actor().traits());
            UUID id = CivicState.derived(proposed.actor().id(), "local_cell", cycle);
            if (book.form(id, home.residence(), home.city(), CivicCrimeState.Purpose.valueOf(purpose.name()), members, cycle)) return;
        }
    }

    private static FactionDecisionRules.GuildIntent guildIntent(MinecraftServer server, UUID guild,
                                                                Map<UUID, Resident> residents) {
        if (guild == null) return FactionDecisionRules.guildIntent(null, null, List.of());
        UUID leader = GuildOrganizationService.leaderId(server, guild);
        var members = residents.values().stream().map(Resident::actor).filter(p -> guild.equals(p.guild()))
                .sorted(Comparator.comparing(FactionDecisionRules.Actor::id)).toList();
        // The adapter rejects oversized native rosters before exposing membership.
        return FactionDecisionRules.guildIntent(guild, leader, members);
    }

    private static Resident resident(MinecraftServer server, SocietyHunterProfile profile, CivicState civic) {
        var actor = assessedActor(server, profile, civic);
        return actor == null ? null : new Resident(profile, actor);
    }

    /** The same current native membership and disclosed assessment serve both encounter adapters. */
    static FactionDecisionRules.Actor assessedActor(MinecraftServer server, SocietyHunterProfile profile, CivicState civic) {
        UUID guild = profile.slrGuildId;
        if (guild != null) {
            var nativeGuild = GuildSavedData.get(server.overworld()).getGuild(guild);
            if (nativeGuild == null || nativeGuild.hunters.size() > 50
                    || nativeGuild.hunters.stream().anyMatch(p -> p == null || p.id == null)
                    || nativeGuild.hunters.stream().map(p -> p.id).distinct().count() != nativeGuild.hunters.size()
                    || nativeGuild.hunters.stream().filter(p -> p != null && profile.hunterId.equals(p.id)).count() != 1)
                return null;
        }
        var registration = civic.registration(profile.hunterId);
        if (registration == null) return null;
        int rank = registration.concealed() ? -1 : PUBLIC_RANKS.indexOf(registration.rank());
        try {
            return new FactionDecisionRules.Actor(profile.hunterId, guild, rank, profile.marketGold,
                    new FactionDecisionRules.Traits(profile.morality, profile.greed, profile.ambition,
                            profile.discipline, profile.bravery, profile.loyalty));
        } catch (IllegalArgumentException malformedNativeState) {
            // Invalid existing data stays owned by its native subsystem; no reroll
            // or synthetic temperament is used to keep the crime opportunity alive.
            return null;
        }
    }

    private static boolean eligible(SocietyHunterProfile profile, SocietyServicesState services,
                                     CivicState civic, CountryState countries) {
        if (profile == null || profile.hunterId == null || profile.canonical
                || profile.status != HunterLifeStatus.ACTIVE || !profile.isOperationallyIdle()
                || profile.retirementRequested || profile.injuryDaysRemaining > 0 || profile.presenceEntityId != null
                || profile.marketGold < 0 || countries.citizen(profile.hunterId) == null) return false;
        var registration = civic.registration(profile.hunterId);
        var life = services.life().person(profile.hunterId);
        return registration != null && !registration.player() && registration.status() == CivicState.LicenseStatus.ACTIVE
                && life != null && life.active() && life.career() == LifeState.Career.HUNTER;
    }

    private static List<Resident> window(List<Resident> residents, long cycle) {
        int width = Math.min(CANDIDATE_BUDGET, residents.size());
        int start = FactionDecisionRules.windowStart(cycle, residents.size(), width);
        var result = new ArrayList<Resident>(width);
        for (int i = 0; i < width; i++) result.add(residents.get((start + i) % residents.size()));
        return List.copyOf(result);
    }

    static FactionDecisionRules.Relationship relationship(SocietyServicesState services, UUID first, UUID second) {
        if (first.equals(second)) return FactionDecisionRules.Relationship.UNKNOWN;
        var bond = services.life().relationship(first, second);
        return bond == null ? FactionDecisionRules.Relationship.UNKNOWN
                : new FactionDecisionRules.Relationship(bond.trust(), bond.rivalry(), bond.bond() == LifeState.Bond.PARTNER);
    }
    private static boolean sameCity(CountryState countries, UUID first, UUID second) {
        var a = countries.citizen(first); var b = countries.citizen(second);
        return a != null && b != null && a.residence() == b.residence() && a.city() == b.city();
    }
    private static boolean inCity(CountryState countries, UUID id, int country, int city) {
        var value = countries.citizen(id);
        return value != null && value.residence() == country && value.city() == city;
    }
    private static void thread(MinecraftServer server) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Faction decisions require the server thread");
    }
}

package com.huntersandgates.society.raid;

import com.huntersandgates.country.CountryState;
import com.huntersandgates.monster.NativeWithdrawalService;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.HunterMortality;
import com.huntersandgates.society.life.LifeService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import static com.huntersandgates.society.raid.GateRaidRoster.*;
import static com.huntersandgates.society.raid.RaidRecruitment.*;

/** Synchronous NPC proposals from the real native owners. No enrollment, reservation or dispatch. */
public final class NativeRaidRecruitment {
    private NativeRaidRecruitment() {}

    /**
     * SLHS 1.0.11 independent selector limits. Neither a larger invitation budget nor a lawful
     * headcount establishes native capacity. No ordinary independent S route has been verified.
     * This is not a limit on guild, lobby, helper or exceptional solo routes.
     */
    public static int independentSlots(Gate gate, int offered) {
        int nativeLimit = switch (gate) {
            // Review 46 measured the actual SLHS selector. Never infer capacity from the lobby.
            case E -> RankOneParty.SLOTS;
            case D -> 3;
            case C, B -> 4;
            case A -> 6;
            case S -> 0;
        };
        return Math.max(0, Math.min(offered, nativeLimit));
    }

    /**
     * A null guild selects independents. Supply the native ordered shortlist and fixed members
     * separately. The permission check owns native suitability, real team membership, destination
     * and license recognition. The encounter check supplies equipment, healing, abilities and
     * composition needs, including UNVERIFIED for any missing assessment. Both must be read-only.
     */
    public static Plan propose(int assessedRank, int capacity, UUID guild, List<SocietyHunterProfile> fixed,
                               List<SocietyHunterProfile> candidates, Set<UUID> assigned,
                               Predicate<List<SocietyHunterProfile>> permitted,
                               Function<List<SocietyHunterProfile>, Set<Need>> encounter) {
        Gate gate = Gate.assessed(assessedRank);
        var data = currentData();
        Objects.requireNonNull(assigned);
        Objects.requireNonNull(permitted);
        Objects.requireNonNull(encounter);
        var busy = guild == null ? commitments(data, assigned) : assigned;
        var base = fixed.stream().map(p -> snapshot(data, p, guild, busy)).toList();
        var pool = candidates.stream().map(p -> snapshot(data, p, guild, busy)).toList();
        int slots = guild == null ? independentSlots(gate, capacity) : capacity;
        return RaidRecruitment.plan(gate, slots, base, pool,
                reviewer(data, assessedRank, guild, busy, permitted, encounter));
    }

    /**
     * Before booking only. Pass the current published country state and the native ordered seekers
     * for this Gate. The server owner must check each Hunter's actual choice and reachable origin
     * for this request, plus the exact party's permissions, route, cost and encounter requirements.
     * All callbacks must be read-only. Repeat after any change. A proposal grants no travel or entry.
     */
    public static Optional<Plan> inviteNeighborE(RegionalERequest request, int assessedRank, CountryState region,
            List<SocietyHunterProfile> seekers, Set<UUID> assigned,
            BiPredicate<RegionalERequest, SocietyHunterProfile> willing,
            BiPredicate<RegionalERequest, List<SocietyHunterProfile>> permitted,
            Function<List<SocietyHunterProfile>, Set<Need>> encounter) {
        if (assessedRank != 1 || request == null || region == null || !bounded(seekers.size())) return Optional.empty();
        var data = currentData();
        var carrier = (SocietyServicesCarrier)(Object)data;
        var services = carrier.hg$getServices();
        if (services == null || carrier.hg$getQuarantinedServices() != null) return Optional.empty();
        var busy = commitments(data, assigned);
        var pool = seekers.stream().map(p -> snapshot(data, p, null, busy)).toList();
        long now = ServerLifecycleHooks.getCurrentServer().overworld().getGameTime();
        return request.plan(region, services.civic(), data.getSimulationCycle(), pool,
                id -> NativeTacticalReadiness.candidate(data.getHunterProfile(id)),
                HunterProgressionRules.gateTeamPower(1), id -> {
                    var person = data.getHunterProfile(id);
                    var state = person.operationalState;
                    return (state == null || state == HunterOperationalState.IDLE
                            || state == HunterOperationalState.SEEKING_CONTRACT)
                            && person.isAvailableForPublicContract(now) && willing.test(request, person);
                },
                reviewer(data, 1, null, busy, members -> permitted.test(request, members), encounter));
    }

    private static Function<List<Hunter>, Review> reviewer(HunterSocietySavedData data, int assessedRank,
            UUID guild, Set<UUID> busy, Predicate<List<SocietyHunterProfile>> permitted,
            Function<List<SocietyHunterProfile>, Set<Need>> encounter) {
        boolean nativeE = guild == null && assessedRank == 1;
        return party -> {
            var members = party.stream().map(h -> data.getHunterProfile(h.id())).toList();
            boolean current = guild != null || NativeTacticalReadiness.currentIndependentParty(members, busy);
            boolean fits = !nativeE || members.isEmpty() || NativeTacticalReadiness.fitsRankOneParty(members);
            boolean allowed = current && fits && permitted.test(members);
            boolean compatible = LifeService.partyCompatible(members);
            long gap = HunterProgressionRules.gateTeamPower(assessedRank);
            var needs = EnumSet.noneOf(Need.class);
            for (var p : members) {
                gap = Math.max(0, gap - Math.max(0L, p.power));
                if (p.combatFatigue >= 95 || NativeRaidDebriefs.resting(data, p)) needs.add(Need.CONDITION);
            }
            if (!members.isEmpty() && !NativeTacticalReadiness.approveIndependent(members, assessedRank))
                needs.add(Need.TACTICS);
            if (allowed && compatible) needs.addAll(encounter.apply(members));
            else needs.add(Need.UNVERIFIED);
            return new Review(allowed, compatible, new Combat(gap, needs));
        };
    }

    /**
     * Refresh on the server thread before each independent E invitation cycle. Supply the native
     * shortlist after local, willingness and destination filtering, with no fixed members. Even
     * zero deficits require propose() and the normal permission, encounter and dispatch reviews.
     */
    public static RankOneParty.Shortage independentEShortage(List<SocietyHunterProfile> candidates,
                                                            Set<UUID> assigned) {
        var data = currentData();
        var busy = commitments(data, assigned);
        var pool = candidates.stream().map(p -> snapshot(data, p, null, busy)).toList();
        return RankOneParty.shortage(pool, id -> NativeTacticalReadiness.candidate(data.getHunterProfile(id)),
                HunterProgressionRules.gateTeamPower(1));
    }

    public static Report inspectIndependent(int rank, List<SocietyHunterProfile> party, Set<UUID> assigned) {
        var data = currentData();
        var busy = commitments(data, assigned);
        return inspect(Gate.assessed(rank), party.stream().map(p -> snapshot(data, p, null, busy)).toList());
    }

    // Native activity can lag behind saved travel after reload. Read once per independent review.
    private static Set<UUID> commitments(HunterSocietySavedData data, Set<UUID> assigned) {
        var busy = new HashSet<>(assigned);
        busy.addAll(NativeEmergencyTactics.travelling(data));
        return busy;
    }

    // Nonterminal city journeys and reserved transit survive profile reload independently.
    // The live selector must check them too, not just the invitation preview.
    static boolean uncommitted(HunterSocietySavedData data,List<SocietyHunterProfile> party) {
        var carrier=(SocietyServicesCarrier)(Object)data;
        var services=carrier.hg$getServices();
        if(services==null || carrier.hg$getQuarantinedServices()!=null)return false;
        var transit=NativeEmergencyTactics.travelling(data);
        for(var p:party) {
            var j=services.cityLife().hunterJourney(p.hunterId);
            if(transit.contains(p.hunterId) || NativeWithdrawalService.held(p) || j!=null && !j.terminal())return false;
        }
        return true;
    }

    /** A timed-out or cancelled city trip is terminal but never evidence of arrival.
     * A world without the city travel owner still uses the original SLHS approach. */
    static boolean arrived(net.minecraft.server.MinecraftServer server,HunterSocietySavedData data,
                           List<SocietyHunterProfile> party,UUID group) {
        var carrier=(SocietyServicesCarrier)(Object)data;
        var services=carrier.hg$getServices();
        if(services==null || carrier.hg$getQuarantinedServices()!=null)return false;
        boolean city=com.huntersandgates.city.infrastructure.InfrastructureServer.planFor(server.overworld()).isPresent();
        var transit=NativeEmergencyTactics.travelling(data);
        for(var p:party) {
            if(p==null || p.hunterId==null || transit.contains(p.hunterId) || NativeWithdrawalService.held(p))return false;
            var j=services.cityLife().hunterJourney(p.hunterId);
            if(!com.huntersandgates.citylife.IndependentArrival.confirmed(city,p.hunterId,group,j))return false;
        }
        return true;
    }

    /** The original Gate may have been unloaded during abort. No chunk loads, inferred timeouts or new bookings. */
    public static boolean cancelledIndependent(HunterSocietySavedData data, UUID group, List<UUID> roster) {
        if (data==null || group==null || roster==null || roster.size()!=3 || new HashSet<>(roster).size()!=3
                || data!=currentData()) return false;
        var carrier=(SocietyServicesCarrier)(Object)data;
        var services=carrier.hg$getServices();
        if (services==null || carrier.hg$getQuarantinedServices()!=null) return false;
        var busy=NativeEmergencyTactics.travelling(data);
        for (UUID id:roster) {
            var p=data.getHunterProfile(id);
            if (p==null || !id.equals(p.hunterId) || p.independentActivityGroupId!=null
                    || p.independentActivityGateId!=null || busy.contains(id) || NativeWithdrawalService.held(p)
                    || !com.huntersandgates.citylife.IndependentArrival.cancelled(id,group,
                            services.cityLife().hunterJourney(id),services.transport())) return false;
        }
        return true;
    }

    private static HunterSocietySavedData currentData() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || server.overworld() == null)
            throw new IllegalStateException("Raid recruitment requires the server thread");
        return HunterSocietySavedData.get(server.overworld());
    }

    private static Hunter snapshot(HunterSocietySavedData data, SocietyHunterProfile p,
                                   UUID guild, Set<UUID> assigned) {
        var carrier = (SocietyServicesCarrier)(Object)data;
        var services = carrier.hg$getQuarantinedServices() == null ? carrier.hg$getServices() : null;
        var license = services == null ? null : services.civic().registration(p.hunterId);
        var rank = license == null ? Rank.UNKNOWN : Rank.registered(license.rank());
        boolean licensed = license != null && !license.player() && license.status() == CivicState.LicenseStatus.ACTIVE;
        boolean alive = p.status != HunterLifeStatus.DEAD && !HunterMortality.recorded(data, p.hunterId)
                && (license == null || license.status() != CivicState.LicenseStatus.DECEASED);
        boolean current = services != null && data.getHunterProfile(p.hunterId) == p && Objects.equals(guild, p.slrGuildId)
                && (guild != null || p.isIndependent()) && p.status == HunterLifeStatus.ACTIVE
                && !p.retirementRequested && p.injuryDaysRemaining <= 0 && p.isAvailable() && LifeService.permitsCombat(p);
        long now = ServerLifecycleHooks.getCurrentServer().overworld().getGameTime();
        boolean reserved = assigned.contains(p.hunterId) || p.independentActivityGroupId != null
                || p.hasIndependentWorldActivity() || p.hasActivePublicContractReservation(now);
        if (guild == null && services != null) {
            var journey = services.cityLife().hunterJourney(p.hunterId);
            reserved |= (journey != null && !journey.terminal()) || NativeWithdrawalService.held(p);
        }
        return new Hunter(p.hunterId, rank, alive, licensed, current, reserved);
    }
}

package com.huntersandgates.society.raid;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.life.HunterMortality;
import com.huntersandgates.society.life.LifeService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.guild.GuildData;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;

/** Applies readiness to real uncommitted native autonomous choices, not active deployments. */
public final class NativeTacticalReadiness {
    private NativeTacticalReadiness() {}

    public static boolean enabled(MinecraftServer server, HunterSocietySavedData data) {
        if (server == null || !server.isSameThread() || server.overworld() == null || data == null
                || !data.isWorldAgeInitialized() || data != HunterSocietySavedData.get(server.overworld())) return false;
        var carrier = (SocietyServicesCarrier) (Object) data;
        return carrier.hg$getQuarantinedServices() == null && carrier.hg$getServices() != null
                && carrier.hg$getServices().autonomousTactics();
    }

    private static List<List<Member>> squads(GuildData guild, HunterSocietySavedData data) {
        return squads(guild,data,null);
    }

    private static List<List<Member>> squads(GuildData guild, HunterSocietySavedData data,
                                             Set<net.solocraft.guild.GuildTeam> eligible) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (!enabled(server,data) || guild == null || guild.ownerUUID == null
                || GuildTreasuryManager.isPlayerOwned(guild.id,data)
                || data.getPlayerProfile(guild.ownerUUID) != null
                || server.getPlayerList().getPlayer(guild.ownerUUID) != null
                || !guild.deployments.isEmpty() || guild.teams.isEmpty()
                || guild.teams.size() > 50 || guild.hunters.size() > 50) return List.of();
        var members = new HashMap<UUID,Member>();
        var profiles = new HashMap<UUID,SocietyHunterProfile>();
        for (var entry : guild.hunters) {
            if (entry == null || entry.id == null) return List.of();
            var profile = data.getHunterProfile(entry.id);
            if (profile == null || !guild.id.equals(profile.slrGuildId)
                    || !entry.id.equals(profile.hunterId)
                    || members.putIfAbsent(entry.id,member(data,profile)) != null) return List.of();
            profiles.put(entry.id,profile);
        }
        var result = new ArrayList<List<Member>>();
        for (var squad : guild.teams) {
            if (squad == null || squad.memberIds == null || squad.memberIds.size() > 50) return List.of();
            if (squad.memberIds.isEmpty() || eligible!=null && !eligible.contains(squad)) continue;
            var ids = new HashSet<UUID>();
            var team = new ArrayList<Member>();
            var available = new ArrayList<SocietyHunterProfile>();
            for (UUID id : squad.memberIds) {
                var member = members.get(id);
                if (member == null || !ids.add(id)) return List.of();
                team.add(member);
                if (member.ready()) available.add(profiles.get(id));
            }
            if (!LifeService.partyCompatible(available)) {
                // A known incompatible squad is not another ready team.
                result.add(List.of());
            } else result.add(List.copyOf(team));
        }
        return List.copyOf(result);
    }

    public static double startChance(GuildData guild,HunterSocietySavedData data,double nativeChance) {
        if (!Double.isFinite(nativeChance) || nativeChance <= 0 || nativeChance > 1) return nativeChance;
        var teams = squads(guild,data);
        if (teams.isEmpty()) return nativeChance;
        return TacticalRaidReadiness.startChance(nativeChance,
                TacticalRaidReadiness.bestRisk(teams,HunterProgressionRules.gateTeamPower(1)));
    }

    public static int prepareThreat(GuildData guild,HunterSocietySavedData data,int nativeThreat) {
        if (nativeThreat < 1 || nativeThreat > 9) return nativeThreat;
        var teams = squads(guild,data);
        if (teams.isEmpty()) return nativeThreat;
        return TacticalRaidReadiness.prepareThreat(teams,nativeThreat,HunterProgressionRules::gateTeamPower);
    }

    /**
     * Review only the actual saved squad of a lawful potential responder.
     * Current capacity is independent of optional tactics. Unknown tactical
     * readiness remains subject to the original emergency manager's eligibility.
     * A ready alternative needs a fully available, compatible native squad.
     */
    public static EmergencyResponderPolicy.Readiness emergencyReadiness(GuildData guild,HunterSocietySavedData data,int threat) {
        return emergencyReadiness(guild, data, threat, null);
    }

    static EmergencyResponderPolicy.Readiness emergencyReadiness(GuildData guild, HunterSocietySavedData data,
                                                                 int threat, Set<UUID> occupied) {
        if(guild==null||guild.id==null||data==null||threat<1||threat>9)return EmergencyResponderPolicy.Readiness.UNKNOWN;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || server.overworld() == null
                || data != HunterSocietySavedData.get(server.overworld())) return EmergencyResponderPolicy.Readiness.UNKNOWN;
        if (occupied == null) occupied = NativeEmergencyTactics.travelling(data);
        if (NativeEmergencyTactics.blocked(server, data, guild, occupied)) return EmergencyResponderPolicy.Readiness.BLOCKED;
        return exactEmergency(guild,data,threat,null);
    }

    static EmergencyResponderPolicy.Readiness exactEmergency(GuildData guild, HunterSocietySavedData data,
            int threat, Set<net.solocraft.guild.GuildTeam> eligible) {
        var server=ServerLifecycleHooks.getCurrentServer();
        if (!enabled(server, data)) return EmergencyResponderPolicy.Readiness.UNKNOWN;
        var profile=data.getProfile(guild.id);
        if(profile==null||profile.recoveryDaysRemaining>0
                ||com.nexshey.huntersociety.economy.GuildEconomyRules.isFinancialEmergency(guild,profile,data))
            return EmergencyResponderPolicy.Readiness.UNKNOWN;
        var teams=squads(guild,data,eligible);
        if(teams.isEmpty())return EmergencyResponderPolicy.Readiness.UNKNOWN;
        long required=HunterProgressionRules.gateTeamPower(threat);
        Risk best=Risk.UNAVAILABLE;
        for(var squad:teams){
            if(squad.isEmpty())continue;
            var report=assess(squad,required,Context.UNKNOWN);
            if(report.ready()==report.rosterSize()&&report.risk().ordinal()<=Risk.GUARDED.ordinal())
                return EmergencyResponderPolicy.Readiness.READY;
            if(report.risk().ordinal()<best.ordinal())best=report.risk();
        }
        // A partial but otherwise strong squad is not a confirmed ready
        // alternative; leave it to native selection rather than rejecting it.
        if(best.ordinal()<=Risk.GUARDED.ordinal())return EmergencyResponderPolicy.Readiness.UNKNOWN;
        return best==Risk.UNAVAILABLE?EmergencyResponderPolicy.Readiness.UNAVAILABLE:EmergencyResponderPolicy.Readiness.HIGH_RISK;
    }

    /** Recheck the proposed party before the native runtime reserves it, even with optional tactics off.
     * The selector has no Gate argument. Destination and claim permissions stay with the Gate owner. */
    public static boolean currentIndependentParty(List<SocietyHunterProfile> selected, Set<UUID> assigned) {
        return currentIndependentParty(selected, assigned, false);
    }

    // A due applicant is available only to the owner's E matcher, never to general recruitment.
    static boolean dueSeeker(SocietyHunterProfile p,long now) {
        return p!=null && p.hunterId!=null && p.isIndependent() && p.slrGuildId==null
                && p.status==HunterLifeStatus.ACTIVE && !p.retirementRequested && p.injuryDaysRemaining<=0
                && p.operationalState==HunterOperationalState.SEEKING_CONTRACT
                && p.independentActivityStartedTick>=0 && p.independentActivityDueTick>p.independentActivityStartedTick
                && p.independentActivityDueTick<=now && p.independentActivityGateId==null
                && p.independentActivityGroupId==null && p.independentActivityGateRank==0
                && p.combatFatigue<95 && !p.hasActivePublicContractReservation(now);
    }

    private static boolean currentIndependentParty(List<SocietyHunterProfile> selected,Set<UUID> assigned,boolean seeking) {
        if (selected == null || selected.isEmpty()) return !seeking;
        if (assigned == null) return false;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || server.overworld() == null) return false;
        var data = HunterSocietySavedData.get(server.overworld());
        var carrier = (SocietyServicesCarrier)(Object)data;
        if (carrier.hg$getQuarantinedServices() != null) return false;
        var services = carrier.hg$getServices();
        if(seeking && (services==null))return false;
        long now = server.overworld().getGameTime();
        var seen = new HashSet<UUID>();
        for (var profile : selected) {
            if (profile == null || profile.hunterId == null || !seen.add(profile.hunterId)
                    || assigned.contains(profile.hunterId) || data.getHunterProfile(profile.hunterId) != profile
                    || !profile.isIndependent() || profile.slrGuildId != null
                    || profile.status != HunterLifeStatus.ACTIVE || profile.retirementRequested
                    || profile.injuryDaysRemaining > 0 || HunterMortality.recorded(data, profile.hunterId)
                    || profile.independentActivityGroupId != null || profile.hasActivePublicContractReservation(now)
                    || (seeking ? !dueSeeker(profile,now) || NativeRaidDebriefs.resting(data,profile)
                                : profile.hasIndependentWorldActivity() || !profile.isAvailable())) return false;
            var license = services == null ? null : services.civic().registration(profile.hunterId);
            if (license != null && switch (license.status()) {
                case DECEASED, RETIRED, SUSPENDED -> true;
                default -> false;
            }) return false;
        }
        return true;
    }

    /** A pair can be a selector result but never a cleared roster. The Gate owner verifies
     * the actual licenses, rights and complete headcount before any native reservation. */
    public static boolean reviewSeekers(List<SocietyHunterProfile> party,Set<UUID> assigned) {
        if(party==null || party.size()<2 || !fitsRankOneParty(party)
                || !currentIndependentParty(party,assigned,true) || !LifeService.partyCompatible(party))return false;
        var server=ServerLifecycleHooks.getCurrentServer();
        var data=HunterSocietySavedData.get(server.overworld());
        if(!NativeRaidRecruitment.uncommitted(data,party))return false;
        return !enabled(server,data) || TacticalRaidReadiness.approveSelected(
                party.stream().map(p->currentMember(p,true)).toList(),HunterProgressionRules.gateTeamPower(1));
    }

    public static boolean meetsIndependentERequirement(List<SocietyHunterProfile> party,long required) {
        return party!=null && party.size()==3 && fitsRankOneParty(party)
                && RankOneParty.completes(List.of(candidate(party.getFirst()),candidate(party.get(1))),
                        candidate(party.getLast()),required);
    }

    static RankOneParty.Candidate candidate(SocietyHunterProfile p) {
        int score = p.rank == null || p.rank.isBlank() ? 0 : HunterProgressionRules.rankScore(p.rank);
        return new RankOneParty.Candidate(p.hunterId, score, p.power);
    }

    public static boolean fitsRankOneParty(List<SocietyHunterProfile> party) {
        return party != null && party.size() <= RankOneParty.SLOTS && party.stream().noneMatch(Objects::isNull)
                && RankOneParty.fits(party.stream().map(NativeTacticalReadiness::candidate).toList());
    }

    /** Keep the same vetoes for an original proposal and a possible final slot. */
    public static boolean reviewIndependent(List<SocietyHunterProfile> party, Set<UUID> assigned, int rank) {
        return currentIndependentParty(party, assigned) && LifeService.partyCompatible(party)
                && approveIndependent(party, rank);
    }

    /**
     * One pre-reservation check for the native chooser. Pass only its next eligible candidate,
     * in native order, after native rank, slot, destination and assignment checks. The return
     * hook sees the raw pool and cannot infer these permissions. Never reroll or replace a pair.
     */
    public static boolean canCompleteIndependentPair(List<SocietyHunterProfile> pair, SocietyHunterProfile next,
                                                     Set<UUID> assigned, int rank) {
        if (rank != 1 || pair == null || pair.size() != 2 || next == null || assigned == null
                || pair.getFirst() == null || pair.getLast() == null) return false;
        var first = pair.getFirst();
        var second = pair.getLast();
        if (!RankOneParty.completes(List.of(candidate(first), candidate(second)), candidate(next),
                HunterProgressionRules.gateTeamPower(rank))) return false;
        var full = List.of(first, second, next);
        return reviewIndependent(pair, assigned, rank) && reviewIndependent(full, assigned, rank)
                && NativeRaidRecruitment.inspectIndependent(rank, full, assigned).rosterMet();
    }

    /** Tactical review never reserves members or changes the proposed roster. */
    public static boolean approveIndependent(List<SocietyHunterProfile> selected,int threat) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || server.overworld() == null || selected == null
                || selected.isEmpty() || selected.size() > 50 || threat < 1 || threat > 9) return true;
        var data = HunterSocietySavedData.get(server.overworld());
        if (!enabled(server,data)) return true;
        var seen = new HashSet<UUID>();
        var members = new ArrayList<Member>();
        for (var profile : selected) {
            if (profile == null || profile.hunterId == null || !seen.add(profile.hunterId)
                    || data.getHunterProfile(profile.hunterId) != profile) return false;
            members.add(member(data,profile));
        }
        return TacticalRaidReadiness.approveSelected(members,HunterProgressionRules.gateTeamPower(threat));
    }

    /** A traveling Hunter is busy to every new selector. Only the matching journey can assess that Hunter. */
    public static boolean approveArrival(MinecraftServer server,HunterSocietySavedData data,
                                         List<SocietyHunterProfile> party,UUID group,UUID gate,int rank) {
        if(server==null || !server.isSameThread() || server.overworld()==null
                || data==null || data!=HunterSocietySavedData.get(server.overworld())
                || party==null || party.isEmpty() || party.size()>50 || group==null || gate==null
                || rank<1 || rank>9)return false;
        var seen=new HashSet<UUID>();
        if(!NativeRaidRecruitment.arrived(server,data,party,group))return false;
        var crew=new ArrayList<Member>(party.size());
        for(var p:party) {
            if(!atGate(p,group,gate,rank) || p.operationalState!=party.getFirst().operationalState || !seen.add(p.hunterId)
                    || data.getHunterProfile(p.hunterId)!=p || HunterMortality.recorded(data,p.hunterId)
                    || p.hasActivePublicContractReservation(server.overworld().getGameTime())
                    || NativeRaidDebriefs.resting(data,p))return false;
            crew.add(currentMember(p,true));
        }
        return !enabled(server,data) || TacticalRaidReadiness.approveSelected(crew,HunterProgressionRules.gateTeamPower(rank));
    }

    static boolean ownsTrip(SocietyHunterProfile p,UUID group,UUID gate,int rank) {
        return bound(p,group,gate,rank) && p.operationalState==HunterOperationalState.TRAVELING_TO_GATE;
    }

    // advanceGroups transitions every traveler to RAID_PREP before canClaimForIndependentRaid.
    // The native maxDue test still owns the preparation delay and the occupation decision.
    static boolean atGate(SocietyHunterProfile p,UUID group,UUID gate,int rank) {
        return bound(p,group,gate,rank) && (p.operationalState==HunterOperationalState.RAID_PREP
                || p.operationalState==HunterOperationalState.WAITING_FOR_RAID);
    }

    private static boolean bound(SocietyHunterProfile p,UUID group,UUID gate,int rank) {
        return p!=null && p.hunterId!=null && p.isIndependent() && p.slrGuildId==null
                && p.status==HunterLifeStatus.ACTIVE && !p.retirementRequested && p.injuryDaysRemaining<=0
                && p.combatFatigue<95
                && group!=null && group.equals(p.independentActivityGroupId)
                && gate!=null && gate.equals(p.independentActivityGateId) && rank==p.independentActivityGateRank;
    }

    private static Member member(HunterSocietySavedData data,SocietyHunterProfile profile) {
        // A stale ACTIVE profile cannot outlast a recorded death when the debrief rest window ends.
        return currentMember(profile,profile.isAvailable() && !HunterMortality.recorded(data,profile.hunterId)
                && !NativeRaidDebriefs.resting(data,profile));
    }

    static Member currentMember(SocietyHunterProfile profile,boolean available) {
        int fatigue = Math.clamp(profile.combatFatigue,0,100);
        boolean ready = profile.status == HunterLifeStatus.ACTIVE && !profile.retirementRequested
                && profile.injuryDaysRemaining <= 0 && available && fatigue < 95;
        return new Member(profile.hunterId,role(profile.hunterClass),Math.max(0L,profile.power),fatigue,ready);
    }

    private static Role role(String raw) {
        if (raw == null || raw.isBlank()) return Role.UNKNOWN;
        return switch (raw.toUpperCase(Locale.ROOT)) {
            case "FIGHTER" -> Role.FIGHTER;
            case "TANK","TANKER" -> Role.TANKER;
            case "ASSASSIN" -> Role.ASSASSIN;
            case "MAGE" -> Role.MAGE;
            case "RANGER","ARCHER" -> Role.RANGER;
            case "HEALER" -> Role.HEALER;
            default -> Role.UNKNOWN;
        };
    }
}

package com.huntersandgates.society.raid;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.life.LifeService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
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
            if (squad.memberIds.isEmpty()) continue;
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
     * Unknown, player-managed, financially distressed and active-deployment
     * candidates stay subject to the original emergency manager's eligibility.
     * A ready alternative needs a fully available, compatible native squad.
     */
    public static EmergencyResponderPolicy.Readiness emergencyReadiness(GuildData guild,HunterSocietySavedData data,int threat) {
        if(guild==null||data==null||threat<1||threat>9)return EmergencyResponderPolicy.Readiness.UNKNOWN;
        var profile=data.getProfile(guild.id);
        if(profile==null||profile.recoveryDaysRemaining>0
                ||com.nexshey.huntersociety.economy.GuildEconomyRules.isFinancialEmergency(guild,profile,data))
            return EmergencyResponderPolicy.Readiness.UNKNOWN;
        var teams=squads(guild,data);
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

    /** Only the same native selector's returned party is reviewed. No substitute IDs are inserted. */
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

    private static Member member(HunterSocietySavedData data,SocietyHunterProfile profile) {
        int fatigue = Math.clamp(profile.combatFatigue,0,100);
        boolean ready = profile.status == HunterLifeStatus.ACTIVE && !profile.retirementRequested
                && profile.injuryDaysRemaining <= 0 && profile.isAvailable() && fatigue < 95
                && !NativeRaidDebriefs.resting(data,profile);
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

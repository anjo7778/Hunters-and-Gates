package com.huntersandgates.society.raid;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.GateRightsState;
import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.power.PowerCombat;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.solocraft.guild.GuildGateHelper;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.guild.GuildSavedData;

/** Read-only native guild-master planning view; never exports individual private power or starts a raid. */
public final class NativeTacticalRaidAdviser {
    private NativeTacticalRaidAdviser() {}

    public static List<String> describe(ServerPlayer viewer, int threat) {
        if (viewer == null || viewer.getServer() == null || !viewer.getServer().isSameThread()
                || threat < 1 || threat > 9) throw new IllegalArgumentException("Invalid native threat or viewer");
        var server = viewer.getServer();
        var guild = GuildSavedData.get(server.overworld()).getGuildForPlayer(viewer.getUUID());
        if (guild == null || !guild.canOperate(viewer.getUUID()))
            throw new IllegalArgumentException("Only the native guild master may inspect their registered NPC roster's raid plan.");
        var data = SocietyServices.nativeData(server);
        var members = new ArrayList<TacticalRaidAssessment.Member>();
        var seen = new HashSet<UUID>();
        for (var entry : guild.hunters) {
            if (members.size() >= 50) break;
            if (entry == null || entry.id == null || !seen.add(entry.id)) continue;
            var profile = data.getHunterProfile(entry.id);
            if (profile == null || !guild.id.equals(profile.slrGuildId)) continue;
            boolean ready = profile.status == HunterLifeStatus.ACTIVE && !profile.retirementRequested
                    && profile.injuryDaysRemaining <= 0 && profile.isAvailable() && profile.combatFatigue < 95;
            members.add(new TacticalRaidAssessment.Member(profile.hunterId, role(profile.hunterClass),
                    Math.max(0L, profile.power), Math.clamp(profile.combatFatigue, 0, 100), ready));
        }
        var contingency = RaidContingency.assessUnscouted(members, HunterProgressionRules.gateTeamPower(threat));
        var report = contingency.baseline();
        var lines = new ArrayList<String>();
        lines.add("NPC roster planning estimate for native threat " + threat + ": " + report.risk().name());
        lines.add(report.ready() + " ready of " + report.rosterSize() + " registered NPCs considered; not a formed or reserved party.");
        lines.addAll(report.cautions());
        appendContingency(lines,contingency);
        lines.add("No scouting, entry permit, resource reservation, clear chance or raid outcome is certified by this estimate.");
        return List.copyOf(lines);
    }

    /** An exterior observation of the live gate, not interior scouting or an entry action. */
    public static List<String> describeNearby(ServerPlayer viewer,Entity gate){
        if(viewer==null||viewer.getServer()==null||!viewer.getServer().isSameThread()
                ||!viewer.isAlive()||viewer.isRemoved()||viewer.isSpectator()
                ||!(gate instanceof LivingEntity living)||!gate.isAlive()||gate.isRemoved()
                ||viewer.level()!=gate.level()||!viewer.level().dimension().equals(Level.OVERWORLD)
                ||viewer.distanceToSqr(gate)>256||!GuildGateHelper.isDeployableGate(gate)
                ||!PowerCombat.hasLoadedLineOfSight(viewer,living))
            throw new IllegalArgumentException("Stand within 16 blocks of a visible, loaded Gate in the Overworld.");
        var server=viewer.getServer();
        var guild=GuildSavedData.get(server.overworld()).getGuildForPlayer(viewer.getUUID());
        if(guild==null||!guild.canOperate(viewer.getUUID()))
            throw new IllegalArgumentException("Only the native guild master may inspect their registered NPC squads.");
        var permit=GateAccessService.authorize(viewer,gate,GateRightsState.Mode.PARTY);
        if(!permit.allowed())throw new IllegalArgumentException(permit.reason());
        int threat=DungeonExpansionCompatibility.gateRank(gate);
        if(threat<1||threat>9)throw new IllegalArgumentException("The native Gate threat could not be verified.");
        var data=SocietyServices.nativeData(server);
        var lines=new ArrayList<String>();
        lines.add("Observed exterior Gate threat: "+DungeonExpansionCompatibility.rankLabel(threat)+" ("+threat+"). Interior unscouted.");
        if(guild.hunters.size()>50||guild.teams.size()>50)
            throw new IllegalArgumentException("The native roster exceeds the reviewed planning limit.");
        RaidContingency.Report best=null;
        int considered=0;
        for(var squad:guild.teams){
            if(squad==null||squad.memberIds==null||squad.memberIds.size()>50)
                throw new IllegalArgumentException("The native squad roster could not be verified.");
            if(squad.memberIds.isEmpty())continue;
            var seen=new HashSet<UUID>();
            var members=new ArrayList<TacticalRaidAssessment.Member>();
            for(UUID id:squad.memberIds){
                var profile=id==null?null:data.getHunterProfile(id);
                if(profile==null||!id.equals(profile.hunterId)||!seen.add(id)||!guild.id.equals(profile.slrGuildId)
                        ||guild.getHunter(id)==null||data.getPlayerProfile(id)!=null)
                    throw new IllegalArgumentException("The native squad roster could not be verified.");
                members.add(NativeTacticalReadiness.member(data,profile));
            }
            var report=RaidContingency.assessUnscouted(members,HunterProgressionRules.gateTeamPower(threat));
            considered++;
            // Keep a fully available roster ahead of an otherwise comparable partial one.
            if(best==null||report.allReady()&&!best.allReady()
                    ||report.allReady()==best.allReady()&&report.worst().ordinal()<best.worst().ordinal())best=report;
        }
        if(best==null)lines.add("No registered NPC squad is available for assessment.");
        else{
            lines.add("Best assessed saved squad: "+best.baseline().ready()+" ready of "+best.baseline().rosterSize()
                    +" registered Hunters; "+considered+" squads considered separately.");
            lines.add("Baseline risk: "+best.baseline().risk()+".");
            appendContingency(lines,best);
            if(!best.allReady())lines.add("The assessed squad is not fully available.");
            lines.addAll(best.baseline().cautions());
        }
        lines.add("Exterior rank only. Enemy types, boss mechanics, layout and exits are not observed; no raid or permit is created.");
        return List.copyOf(lines);
    }

    private static void appendContingency(List<String> lines,RaidContingency.Report report){
        lines.add("Conservative hypothetical risk: "+report.worst()+".");
        for(var scenario:report.scenarios())lines.add("  Assumed "+scenario.context().name().toLowerCase(Locale.ROOT).replace('_',' ')+": "+scenario.risk());
    }

    private static TacticalRaidAssessment.Role role(String raw) {
        if (raw == null || raw.isBlank()) return TacticalRaidAssessment.Role.UNKNOWN;
        return switch (raw.toUpperCase(Locale.ROOT)) {
            case "FIGHTER" -> TacticalRaidAssessment.Role.FIGHTER;
            case "TANK", "TANKER" -> TacticalRaidAssessment.Role.TANKER;
            case "ASSASSIN" -> TacticalRaidAssessment.Role.ASSASSIN;
            case "MAGE" -> TacticalRaidAssessment.Role.MAGE;
            case "RANGER", "ARCHER" -> TacticalRaidAssessment.Role.RANGER;
            case "HEALER" -> TacticalRaidAssessment.Role.HEALER;
            default -> TacticalRaidAssessment.Role.UNKNOWN;
        };
    }
}

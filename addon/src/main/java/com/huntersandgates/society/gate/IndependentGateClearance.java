package com.huntersandgates.society.gate;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState.Mode;
import com.huntersandgates.society.life.HunterMortality;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.raid.GateRaidRoster.*;
import com.huntersandgates.society.raid.NativeRaidDebriefs;
import com.huntersandgates.society.raid.NativeTacticalReadiness;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.data.*;
import net.solocraft.guild.*;
import java.util.*;
import net.minecraft.world.entity.Entity;
import static com.huntersandgates.society.gate.GateClearance.*;

/** Uses the original seeker pool, native rank predicate and native slot limit.
 * No replacement of selected Hunters. The native owner still allocates the party and performs travel. */
public final class IndependentGateClearance {
    private static final String PENDING="huntersgates:independent_application_v1";
    private IndependentGateClearance() {}
    public static List<SocietyHunterProfile> select(Entity gate,int rank,int limit,
            List<SocietyHunterProfile> original,List<SocietyHunterProfile> eligible,Set<UUID> assigned) {
        if(rank!=1 || limit!=3 || original==null || original.size()>limit || eligible==null
                || !NativeTacticalReadiness.reviewSeekers(original,assigned))
            return List.of();
        if(review(gate,original,limit,null)!=null) return original;
        if(rank==1 && limit==3 && original.size()==2) {
            for(var next:eligible) {
                if(next==null || next.hunterId==null || assigned.contains(next.hunterId))continue;
                var team=List.of(original.getFirst(),original.getLast(),next);
                if(review(gate,team,limit,null)!=null)return team;
            }
        }
        return List.of();
    }

    // Pin after the native power and size tests. The same group ID must still own every travel record.
    public static void departing(Entity gate,List<SocietyHunterProfile> members,int limit,UUID group) {
        var tag=gate.getPersistentData();
        var plan=review(gate,members,limit,null);
        if(plan!=null && group!=null)tag.putString(PENDING,group+"/"+plan.identity());
    }

    // Release only this group's claim. A delayed cancellation cannot erase a later application.
    static boolean release(net.minecraft.nbt.CompoundTag tag,UUID group) {
        if(group==null || !tag.getString(PENDING).startsWith(group+"/"))return false;
        tag.remove(PENDING);
        return true;
    }

    public static void release(Entity gate,List<SocietyHunterProfile> members) {
        if(gate==null || members==null || members.isEmpty())return;
        var first=members.getFirst();
        if(first!=null && gate.getUUID().equals(first.independentActivityGateId))
            release(gate.getPersistentData(),first.independentActivityGroupId);
    }
    public static boolean arrive(Entity gate,List<SocietyHunterProfile> members,int limit) {
        if(members.isEmpty() || members.getFirst()==null)return false;
        UUID group=members.getFirst().independentActivityGroupId;
        if(group==null)return false;
        var plan=review(gate,members,limit,group);
        return plan!=null && (group+"/"+plan.identity()).equals(gate.getPersistentData().getString(PENDING));
    }
    private static Plan review(Entity gate,List<SocietyHunterProfile> members,int limit,UUID travel) {
        return review(gate,members,limit,travel,null);
    }

    /** Review the actual SLHS RaidTeam before its economy owner calculates and spends operating cost. */
    public static boolean guild(Entity gate,GuildData guild,List<GuildHunter> selected) {
        if(guild==null || guild.id==null || selected==null || selected.isEmpty() || gate.getServer()==null
                || GuildSavedData.get(gate.getServer().overworld()).getGuild(guild.id)!=guild)return false;
        var data=SocietyServices.nativeData(gate.getServer());
        var members=new ArrayList<SocietyHunterProfile>();
        for(var row:selected) {
            if(row==null || row.id==null || guild.hunters.stream().noneMatch(h->h==row))return false;
            var p=data.getHunterProfile(row.id);
            if(p==null || !row.id.equals(p.hunterId) || !p.isAvailable()
                    || p.independentActivityGroupId!=null || p.hasIndependentWorldActivity())return false;
            members.add(p);
        }
        return review(gate,members,selected.size(),null,guild.id)!=null;
    }

    private static Plan review(Entity gate,List<SocietyHunterProfile> members,int limit,UUID travel,UUID guild) {
        var server=gate.getServer();
        if(server==null || !server.isSameThread() || gate.isRemoved() || members.isEmpty() || members.size()>limit
                || !GateAccessService.autonomousAccess(server,gate))return null;
        var services=SocietyServices.state(server);
        var assessed=NativeGateClearance.assessed(gate);
        var authority=GateAccessService.authority(gate);
        if(services==null || assessed==null || authority==null)return null;
        int threat=DungeonExpansionCompatibility.gateRank(gate);
        if(guild==null && (limit!=3 || threat!=1 || assessed!=Gate.E
                || !NativeTacticalReadiness.meetsIndependentERequirement(members,
                        com.nexshey.huntersociety.hunter.HunterProgressionRules.gateTeamPower(threat))))return null;
        var data=SocietyServices.nativeData(server);
        var team=new ArrayList<Member>();
        for(var p:members) {
            if(p==null || p.hunterId==null || data.getHunterProfile(p.hunterId)!=p || guild==null && !p.isIndependent()
                    || !Objects.equals(guild,p.slrGuildId) || p.status!=HunterLifeStatus.ACTIVE || p.retirementRequested
                    || p.injuryDaysRemaining>0 || HunterMortality.recorded(data,p.hunterId)
                    || p.hasActivePublicContractReservation(server.overworld().getGameTime())
                    || p.combatFatigue>=95 || NativeRaidDebriefs.resting(data,p) || !LifeService.permitsCombat(p))return null;
            var license=services.civic().registration(p.hunterId);
            if(license==null || license.player() || license.status()!=CivicState.LicenseStatus.ACTIVE
                    || !GateAccessService.memberRights(gate,p.hunterId,guild,Mode.PARTY).allowed())return null;
            var hunter=new Hunter(p.hunterId,Rank.registered(license.rank()),true,true,true,false);
            team.add(new Member(hunter,false,license.registeredCycle(),license.evaluatedCycle(),guild));
        }
        // Independent teams have no separate leader. Use a stable member as the application identity.
        var id=team.stream().map(m->m.hunter().id()).min(UUID::compareTo).orElseThrow();
        var plan=new Plan(gate.getUUID(),gate.level().dimension().location().toString(),
                assessed,id,Route.AUTONOMOUS,guild,authority,team);
        if(!LifeService.partyCompatible(members) || !inspect(plan,limit,"","",null,null).cleared())return null;
        if(travel==null) {
            if(!(guild==null ? NativeTacticalReadiness.reviewSeekers(members,Set.of())
                             : NativeTacticalReadiness.approveIndependent(members,threat)))return null;
        } else if(!NativeTacticalReadiness.approveArrival(server,data,members,travel,gate.getUUID(),threat))return null;
        return plan;
    }
}

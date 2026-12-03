package com.huntersandgates.society.raid;

import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.solocraft.guild.GuildSavedData;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;

/** Read-only opt-in priority for the existing native international gate-break reinforcement path.
 * The supplied candidates have already passed its lawful-candidate filter. This is not a
 * permission check or a new interior rescue operation. The original anchor transaction is required. */
public final class NativeReinforcementTactics {
    private NativeReinforcementTactics(){}

    private static boolean registeredNpc(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile p){
        return p!=null&&p.hunterId!=null&&data.getHunterProfile(p.hunterId)==p
                &&data.getPlayerProfile(p.hunterId)==null&&server.getPlayerList().getPlayer(p.hunterId)==null
                &&p.power>=0&&p.combatFatigue>=0&&p.combatFatigue<=100&&p.injuryDaysRemaining>=0;
    }

    /** Rechecked immediately before an optional new coalition assignment. */
    public static boolean mayRecruit(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile p){
        if(!NativeTacticalReadiness.enabled(server,data)||!registeredNpc(server,data,p)||p.slrGuildId==null
                ||p.hasIndependentWorldActivity()||p.publicContractOwnerId!=null)return false;
        var guild=GuildSavedData.get(server.overworld()).getGuild(p.slrGuildId);
        if(guild==null||guild.ownerUUID==null||guild.getHunter(p.hunterId)==null
                ||GuildTreasuryManager.isPlayerOwned(guild.id,data)||data.getPlayerProfile(guild.ownerUUID)!=null
                ||server.getPlayerList().getPlayer(guild.ownerUUID)!=null||!guild.deployments.isEmpty())return false;
        var gp=data.getProfile(guild.id);
        if(gp==null||gp.recoveryDaysRemaining>0)return false;
        var m=NativeTacticalReadiness.member(data,p);
        return m.ready()&&m.role()!=Role.UNKNOWN&&m.nativePower()>0;
    }

    public static List<SocietyHunterProfile> order(MinecraftServer server,HunterSocietySavedData data,
            List<UUID> responders,List<SocietyHunterProfile> candidates){
        if(!NativeTacticalReadiness.enabled(server,data)||responders==null||candidates==null
                ||responders.size()>ReinforcementPriority.MAX_RESPONDERS
                ||candidates.size()>ReinforcementPriority.MAX_CANDIDATES)return List.of();
        var existing=new ArrayList<Member>();var eligible=new ArrayList<Member>();
        var profiles=new HashMap<UUID,SocietyHunterProfile>();var seen=new HashSet<UUID>();
        for(UUID id:responders){
            if(id==null||!seen.add(id))return List.of();
            var p=data.getHunterProfile(id);
            // An unavailable native response identity is not a usable tactical
            // contribution. Do not substitute a different identity.
            if(!registeredNpc(server,data,p)||!id.equals(p.hunterId))return List.of();
            boolean ready=p.status==HunterLifeStatus.ACTIVE&&!p.retirementRequested&&p.injuryDaysRemaining==0;
            existing.add(new Member(id,NativeTacticalReadiness.role(p.hunterClass),p.power,p.combatFatigue,ready));
        }
        for(var p:candidates){
            if(p==null||p.hunterId==null||!seen.add(p.hunterId))return List.of();
            if(!mayRecruit(server,data,p))continue;
            profiles.put(p.hunterId,p);eligible.add(NativeTacticalReadiness.member(data,p));
        }
        try{return ReinforcementPriority.rank(existing,eligible).stream().map(profiles::get).toList();}
        catch(IllegalArgumentException invalid){return List.of();}
    }
}

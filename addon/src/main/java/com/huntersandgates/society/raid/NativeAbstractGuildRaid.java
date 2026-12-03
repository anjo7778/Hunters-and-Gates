package com.huntersandgates.society.raid;

import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GateWorldRuntime;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildSavedData;

/** Exact native guild occupancy token; legacy and physically observed operations remain native. */
public final class NativeAbstractGuildRaid {
    private static final String TOKEN="huntersgates_abstract_guild_raid";
    private static final String STARTED="hs_live_npc_raid_started";
    private static final String RANK="hs_live_npc_raid_rank";
    private static final String RED="hs_live_npc_raid_red_gate";
    private static final String DUE="hs_live_npc_raid_due";
    private static final int FORECAST_INTERVAL=400;
    private static final ThreadLocal<RaidAdmissionScope<Entity>> SCOPE=new ThreadLocal<>();
    private record Occupation(CompoundTag token,List<SocietyHunterProfile> profiles,int rank,boolean red,long due,RaidDungeonProfile content) {}
    private NativeAbstractGuildRaid() {}

    /** Only a fresh native invocation may create a new optional ownership snapshot. */
    public static boolean begin(ServerLevel level,Entity gate,HunterSocietySavedData data,boolean observed){
        var previous=SCOPE.get();
        if(previous!=null){previous.invalidateAll();return false;}
        if(!validLevel(level,gate)||observed||NativeRaidContent.hasGeneratedBinding(gate)||!NativeTacticalReadiness.enabled(level.getServer(),data)
                ||GateWorldRuntime.isLiveNpcRaid(gate)
                ||com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime.isLiveIndependentRaid(gate))return false;
        var scope=new RaidAdmissionScope<Entity>();scope.offer(gate);SCOPE.set(scope);return true;
    }
    public static void end(){SCOPE.remove();}
    private static boolean validLevel(ServerLevel level,Entity gate){
        return level!=null&&gate!=null&&gate.level()==level&&!gate.isRemoved()&&level.getServer().isSameThread();
    }

    /** Called after the actual native successful start. Never create or reserve a raid here. */
    public static void started(ServerLevel level,Entity gate,GuildSavedData guilds,HunterSocietySavedData data,
                               boolean observed) {
        var scope=SCOPE.get();
        if(scope==null||!validLevel(level,gate)||!scope.take(gate)||!GateWorldRuntime.isLiveNpcRaid(gate))return;
        clear(gate);
        if(observed)return;
        var current=capture(level,gate,guilds,data);
        if(current!=null){
            gate.getPersistentData().put(TOKEN,current.token());
            NativeRaidForecast.begin(level,gate,NativeRaidForecast.GUILD,current.token(),data,roster(level,current),
                    current.due(),current.rank(),current.red(),FORECAST_INTERVAL,current.content());
        }
    }

    /** Once any physical observer enters, the current occupation loses abstract eligibility permanently. */
    public static void observed(Entity gate,boolean observing) {
        if(observing)clear(gate);
    }

    public static void clear(Entity gate) {
        if(gate!=null&&gate.level() instanceof ServerLevel level&&level.getServer().isSameThread()){
            var scope=SCOPE.get();if(scope!=null)scope.invalidate(gate);
            gate.getPersistentData().remove(TOKEN);
            NativeRaidForecast.clear(gate,NativeRaidForecast.GUILD);
        }
    }

    /**
     * Called only at the native unobserved resolver's gateTeamPower input.
     * Keep the original requirement if a native body exists in any loaded
     * dimension, an observer has entered, the occupation is stale or untrusted,
     * or the policy is disabled. Never touch the native outcome comparison.
     */
    public static long requiredPower(ServerLevel level,Entity gate,GuildSavedData guilds,HunterSocietySavedData data,
                                     int rank,long now,long nativeRequirement,boolean observed) {
        if(!validLevel(level,gate)||nativeRequirement<1||nativeRequirement>AbstractRaidPressure.MAX_NATIVE_POWER)return nativeRequirement;
        if(observed){clear(gate);return nativeRequirement;}
        if(!gate.getPersistentData().contains(TOKEN))return nativeRequirement;
        var current=capture(level,gate,guilds,data);
        if(current==null||!current.token().equals(gate.getPersistentData().getCompound(TOKEN))){
            revoke(gate);return nativeRequirement;
        }
        if(rank!=current.rank()||now<current.due())return nativeRequirement;
        var roster=roster(level,current);
        return roster==null?nativeRequirement:AbstractRaidPressure.assess(roster,nativeRequirement,current.red()).adjustedRequirement();
    }

    /** Read only the forecast still owned by this exact unobserved native settlement. */
    public static ExpeditionProgress.State settlementForecast(ServerLevel level,Entity gate,GuildSavedData guilds,
            HunterSocietySavedData data,int rank,long now,boolean observed){
        if(!validLevel(level,gate)||observed)return null;
        if(NativeRaidContent.hasGeneratedBinding(gate)){revoke(gate);return null;}
        if(!gate.getPersistentData().contains(TOKEN,Tag.TAG_COMPOUND))return null;
        var current=capture(level,gate,guilds,data);
        if(current==null||rank!=current.rank()||now<current.due()
                ||!current.token().equals(gate.getPersistentData().getCompound(TOKEN)))return null;
        return NativeRaidForecast.settlementState(level,gate,NativeRaidForecast.GUILD,current.token(),roster(level,current),
                current.due(),current.rank(),current.red(),FORECAST_INTERVAL,current.content(),now);
    }

    private static void revoke(Entity gate){
        var scope=SCOPE.get();if(scope!=null)scope.invalidate(gate);
        gate.getPersistentData().remove(TOKEN);
        NativeRaidForecast.block(gate,NativeRaidForecast.GUILD);
    }
    public static boolean tracksForecast(Entity gate){
        return NativeRaidForecast.validAccess(gate)&&(gate.getPersistentData().contains(TOKEN)||NativeRaidForecast.tracked(gate,NativeRaidForecast.GUILD));
    }

    /** Called on the native loaded-gates observation only; forecasts never settle an operation. */
    public static void observeForecast(ServerLevel level,Entity gate,GuildSavedData guilds,HunterSocietySavedData data,
                                       long now,boolean observed){
        if(!validLevel(level,gate)||!tracksForecast(gate))return;
        if(observed){clear(gate);return;}
        var current=capture(level,gate,guilds,data);
        if(current==null||!current.token().equals(gate.getPersistentData().getCompound(TOKEN))){
            revoke(gate);return;
        }
        var roster=roster(level,current);
        if(roster==null){NativeRaidForecast.block(gate,NativeRaidForecast.GUILD);return;}
        NativeRaidForecast.observe(level,gate,NativeRaidForecast.GUILD,current.token(),roster,current.due(),
                current.rank(),current.red(),FORECAST_INTERVAL,current.content(),now);
    }

    private static List<AbstractRaidPressure.Member> roster(ServerLevel level,Occupation current){
        var roster=new ArrayList<AbstractRaidPressure.Member>();
        for(var profile:current.profiles()){
            var role=NativeTacticalReadiness.role(profile.hunterClass);
            if(role==TacticalRaidAssessment.Role.UNKNOWN||profile.power<0
                    ||profile.power>AbstractRaidPressure.MAX_NATIVE_POWER||profile.combatFatigue<0||profile.combatFatigue>100
                    ||profile.discipline<0||profile.discipline>100||profile.reliability<0||profile.reliability>100
                    ||profile.injuryDaysRemaining<0)return null;
            roster.add(new AbstractRaidPressure.Member(profile.hunterId,profile.power,role.offense,role.endurance,role.reach,
                    profile.combatFatigue,profile.discipline,profile.reliability,
                    profile.status==HunterLifeStatus.INJURED||profile.injuryDaysRemaining>0));
        }
        return List.copyOf(roster);
    }

    private static Occupation capture(ServerLevel level,Entity gate,GuildSavedData guilds,HunterSocietySavedData data) {
        if(level==null||gate==null||gate.level()!=level||gate.isRemoved()||guilds==null
                ||!NativeTacticalReadiness.enabled(level.getServer(),data)||!GateWorldRuntime.isLiveNpcRaid(gate))return null;
        if(NativeRaidContent.hasGeneratedBinding(gate))return null;
        var tags=gate.getPersistentData();
        if(!tags.contains(STARTED,Tag.TAG_LONG)||!tags.contains(RANK,Tag.TAG_INT)||!tags.contains(DUE,Tag.TAG_LONG)
                ||tags.contains(RED)&&!tags.contains(RED,Tag.TAG_BYTE))return null;
        long started=tags.getLong(STARTED),due=tags.getLong(DUE);int rank=tags.getInt(RANK);
        if(started<0||due<started||rank<1||rank>9)return null;
        UUID guildId=GateEntryManager.occupiedGuildId(gate);
        if(guildId==null)return null;
        var guild=guilds.getGuild(guildId);
        if(guild==null||guild.ownerUUID==null||data.getProfile(guildId)==null
                ||GuildSavedData.get(level.getServer().overworld()).getGuild(guildId)!=guild
                ||GuildTreasuryManager.isPlayerOwned(guildId,data)||data.getPlayerProfile(guild.ownerUUID)!=null
                ||level.getServer().getPlayerList().getPlayer(guild.ownerUUID)!=null||!guild.deployments.isEmpty())return null;
        var ids=GateEntryManager.occupiedHunterIds(gate);
        if(ids==null||ids.isEmpty()||ids.size()>AbstractRaidPressure.MAX_MEMBERS)return null;
        var sorted=new TreeSet<UUID>();var profiles=new ArrayList<SocietyHunterProfile>();
        for(UUID id:ids)if(id==null||!sorted.add(id))return null;
        for(UUID id:sorted){
            var profile=data.getHunterProfile(id);
            if(profile==null||!id.equals(profile.hunterId)||!guildId.equals(profile.slrGuildId)
                    ||guild.getHunter(id)==null||profile.retirementRequested||profile.status==null
                    ||data.getPlayerProfile(id)!=null||level.getServer().getPlayerList().getPlayer(id)!=null
                    ||profile.status!=HunterLifeStatus.ACTIVE&&profile.status!=HunterLifeStatus.INJURED
                    ||profile.operationalState!=HunterOperationalState.RAIDING
                    ||profile.hasIndependentWorldActivity())return null;
            profiles.add(profile);
        }
        boolean red=tags.getBoolean(RED);
        var content=NativeRaidContent.snapshot(gate,rank);
        if(content==null||content.reviewed()&&content.red()!=red)return null;
        var token=new CompoundTag();token.putInt("schema",4);token.putUUID("gate",gate.getUUID());
        token.put("content",NativeRaidContent.identity(content));
        token.putUUID("guild",guildId);token.putLong("started",started);token.putLong("due",due);
        token.putInt("rank",rank);token.putBoolean("red",red);
        var members=new ListTag();
        for(var profile:profiles){
            var row=new CompoundTag();row.putUUID("id",profile.hunterId);
            if(!NativeRaidPresence.capture(level.getServer(),profile,row))return null;
            members.add(row);
        }
        token.put("members",members);
        return new Occupation(token,List.copyOf(profiles),rank,red,due,content);
    }
}

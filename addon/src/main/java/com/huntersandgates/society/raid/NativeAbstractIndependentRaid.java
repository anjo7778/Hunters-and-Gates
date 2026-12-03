package com.huntersandgates.society.raid;

import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** Independent live gate occupations have a different native owner from guild raids. */
public final class NativeAbstractIndependentRaid {
    private static final String TOKEN="huntersgates_abstract_independent_raid";
    private static final String GROUP="hs_live_independent_group";
    private static final String DUE="hs_live_independent_due";
    private static final String RANK="hs_live_independent_rank";
    private static final int FORECAST_INTERVAL=100;
    private static final ThreadLocal<Scope> SCOPE=new ThreadLocal<>();
    private static final class Scope {
        final ServerLevel level;
        final RaidAdmissionScope<Entity> evidence=new RaidAdmissionScope<>();
        Scope(ServerLevel level){this.level=level;}
    }
    private record Occupation(CompoundTag token,List<AbstractRaidPressure.Member> members,int rank,long due,RaidDungeonProfile content) {}
    private NativeAbstractIndependentRaid(){}

    /** Record only the gate candidates actually checked by this native invocation. */
    public static boolean begin(ServerLevel level,HunterSocietySavedData data){
        var existing=SCOPE.get();
        if(existing!=null){existing.evidence.invalidateAll();return false;}
        if(level==null||!NativeTacticalReadiness.enabled(level.getServer(),data))return false;
        SCOPE.set(new Scope(level));return true;
    }

    public static void eligible(Entity gate,boolean observed){
        var scope=SCOPE.get();
        if(scope==null||gate==null||gate.level()!=scope.level||gate.isRemoved())return;
        if(observed){observed(gate,true);return;}
        if(NativeRaidContent.hasGeneratedBinding(gate)){scope.evidence.invalidate(gate);return;}
        if(IndependentHunterWorldRuntime.isLiveIndependentRaid(gate)
                ||com.nexshey.huntersociety.gate.GateWorldRuntime.isLiveNpcRaid(gate))return;
        scope.evidence.offer(gate);
    }

    public static List<Entity> candidates(){
        var scope=SCOPE.get();return scope==null?List.of():scope.evidence.candidates();
    }

    public static void end(){SCOPE.remove();}

    /** Called only after the native advance pass returns and actually owns a new live raid. */
    public static void started(ServerLevel level,Entity gate,HunterSocietySavedData data,boolean observed){
        var scope=SCOPE.get();
        if(scope==null||scope.level!=level||gate==null||!scope.evidence.take(gate)
                ||!IndependentHunterWorldRuntime.isLiveIndependentRaid(gate))return;
        gate.getPersistentData().remove(TOKEN);
        NativeRaidForecast.clear(gate,NativeRaidForecast.INDEPENDENT);
        if(observed)return;
        var current=capture(level,gate,data);
        if(current!=null){
            gate.getPersistentData().put(TOKEN,current.token());
            NativeRaidForecast.begin(level,gate,NativeRaidForecast.INDEPENDENT,current.token(),data,current.members(),
                    current.due(),current.rank(),false,FORECAST_INTERVAL,current.content());
        }
    }

    public static void observed(Entity gate,boolean observing){
        if(!observing||gate==null||!(gate.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        clear(gate);
    }

    public static void clear(Entity gate){
        if(gate==null||!(gate.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var scope=SCOPE.get();
        // Both native clear and observer entry can precede the first
        // eligibility callback. Do not adopt this gate later in the same pass.
        if(scope!=null&&scope.level==level)scope.evidence.invalidate(gate);
        gate.getPersistentData().remove(TOKEN);
        NativeRaidForecast.clear(gate,NativeRaidForecast.INDEPENDENT);
    }

    private static boolean validLevel(ServerLevel level,Entity gate){
        return level!=null&&gate!=null&&gate.level()==level&&!gate.isRemoved()&&level.getServer().isSameThread();
    }
    /** Read only the forecast still owned by this exact unobserved native settlement. */
    public static ExpeditionProgress.State settlementForecast(ServerLevel level,Entity gate,HunterSocietySavedData data,
            UUID gateId,int rank,long now,boolean observed){
        // The third native finishRaid argument is the GATE UUID, not the group UUID.
        // capture() already proves the exact group and each native participant's activity.
        if(!validLevel(level,gate)||observed||!gate.getUUID().equals(gateId))return null;
        if(NativeRaidContent.hasGeneratedBinding(gate)){revoke(gate);return null;}
        if(!gate.getPersistentData().contains(TOKEN,Tag.TAG_COMPOUND))return null;
        var current=capture(level,gate,data);
        if(current==null||rank!=current.rank()||now<current.due()
                ||!current.token().equals(gate.getPersistentData().getCompound(TOKEN)))return null;
        return NativeRaidForecast.settlementState(level,gate,NativeRaidForecast.INDEPENDENT,current.token(),current.members(),
                current.due(),current.rank(),false,FORECAST_INTERVAL,current.content(),now);
    }

    private static void revoke(Entity gate){
        var scope=SCOPE.get();
        if(scope!=null&&scope.level==gate.level())scope.evidence.invalidate(gate);
        gate.getPersistentData().remove(TOKEN);
        NativeRaidForecast.block(gate,NativeRaidForecast.INDEPENDENT);
    }
    public static boolean tracksForecast(Entity gate){
        return NativeRaidForecast.validAccess(gate)&&(gate.getPersistentData().contains(TOKEN)||NativeRaidForecast.tracked(gate,NativeRaidForecast.INDEPENDENT));
    }

    public static void observeForecast(ServerLevel level,Entity gate,HunterSocietySavedData data,long now,boolean observed){
        if(!validLevel(level,gate)||!tracksForecast(gate))return;
        if(observed){clear(gate);return;}
        var current=capture(level,gate,data);
        if(current==null||!current.token().equals(gate.getPersistentData().getCompound(TOKEN))){
            revoke(gate);return;
        }
        NativeRaidForecast.observe(level,gate,NativeRaidForecast.INDEPENDENT,current.token(),current.members(),
                current.due(),current.rank(),false,FORECAST_INTERVAL,current.content(),now);
    }

    /** Change only the original resolver's required power, never its success roll or settlement. */
    public static long requiredPower(ServerLevel level,Entity gate,HunterSocietySavedData data,int rank,
                                     long now,long nativeRequirement,boolean observed){
        if(!validLevel(level,gate)||nativeRequirement<1||nativeRequirement>AbstractRaidPressure.MAX_NATIVE_POWER)return nativeRequirement;
        if(observed){clear(gate);return nativeRequirement;}
        if(!gate.getPersistentData().contains(TOKEN))return nativeRequirement;
        var current=capture(level,gate,data);
        if(current==null||!current.token().equals(gate.getPersistentData().getCompound(TOKEN))){
            revoke(gate);return nativeRequirement;
        }
        if(rank!=current.rank()||now<current.due())return nativeRequirement;
        // This independent native resolver does not expose the guild red-gate flag.
        // Do not invent a red-gate multiplier or replace any native threat modifier.
        return AbstractRaidPressure.assess(current.members(),nativeRequirement,false).adjustedRequirement();
    }

    private static Occupation capture(ServerLevel level,Entity gate,HunterSocietySavedData data){
        if(level==null||gate==null||gate.level()!=level||gate.isRemoved()
                ||!NativeTacticalReadiness.enabled(level.getServer(),data)
                ||!IndependentHunterWorldRuntime.isLiveIndependentRaid(gate)
                ||GateEntryManager.occupiedGuildId(gate)!=null)return null;
        if(NativeRaidContent.hasGeneratedBinding(gate))return null;
        var tags=gate.getPersistentData();
        if(!tags.hasUUID(GROUP)||!tags.contains(DUE,Tag.TAG_LONG)||!tags.contains(RANK,Tag.TAG_INT))return null;
        UUID group=tags.getUUID(GROUP);long due=tags.getLong(DUE);int rank=tags.getInt(RANK);
        if(due<0||rank<1||rank>9)return null;
        var ids=GateEntryManager.occupiedHunterIds(gate);
        if(ids==null||ids.isEmpty()||ids.size()>AbstractRaidPressure.MAX_MEMBERS)return null;
        var sorted=new TreeSet<UUID>();
        for(UUID id:ids)if(id==null||!sorted.add(id))return null;
        var roster=new ArrayList<AbstractRaidPressure.Member>();
        var members=new ListTag();
        for(UUID id:sorted){
            var p=data.getHunterProfile(id);
            if(p==null||!id.equals(p.hunterId)||!p.isIndependent()||!p.hasIndependentWorldActivity()
                    ||p.publicContractOwnerId!=null||p.retirementRequested
                    ||p.status!=HunterLifeStatus.ACTIVE&&p.status!=HunterLifeStatus.INJURED
                    ||!group.equals(p.independentActivityGroupId)||!gate.getUUID().equals(p.independentActivityGateId)
                    ||p.independentActivityGateRank!=rank||p.independentActivityStartedTick<0
                    ||p.independentActivityStartedTick>due||data.getPlayerProfile(id)!=null
                    ||level.getServer().getPlayerList().getPlayer(id)!=null)return null;
            var role=NativeTacticalReadiness.role(p.hunterClass);
            if(role==TacticalRaidAssessment.Role.UNKNOWN||p.power<0||p.power>AbstractRaidPressure.MAX_NATIVE_POWER
                    ||p.combatFatigue<0||p.combatFatigue>100||p.discipline<0||p.discipline>100
                    ||p.reliability<0||p.reliability>100||p.injuryDaysRemaining<0)return null;
            roster.add(new AbstractRaidPressure.Member(id,p.power,role.offense,role.endurance,role.reach,
                    p.combatFatigue,p.discipline,p.reliability,p.status==HunterLifeStatus.INJURED||p.injuryDaysRemaining>0));
            var row=new CompoundTag();row.putUUID("id",id);row.putLong("started",p.independentActivityStartedTick);
            if(!NativeRaidPresence.capture(level.getServer(),p,row))return null;
            members.add(row);
        }
        var content=NativeRaidContent.snapshot(gate,rank);
        if(content==null)return null;
        var token=new CompoundTag();token.putInt("schema",3);token.putUUID("gate",gate.getUUID());
        token.put("content",NativeRaidContent.identity(content));
        token.putUUID("group",group);token.putLong("due",due);token.putInt("rank",rank);token.put("members",members);
        return new Occupation(token,List.copyOf(roster),rank,due,content);
    }
}

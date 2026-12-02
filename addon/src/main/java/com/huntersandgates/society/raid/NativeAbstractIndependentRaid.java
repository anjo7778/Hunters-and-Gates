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
    private static final int MAX_CANDIDATES=64;
    private static final ThreadLocal<Scope> SCOPE=new ThreadLocal<>();
    private static final class Scope {
        final ServerLevel level;
        final Set<Entity> candidates=Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<Entity> invalidated=Collections.newSetFromMap(new IdentityHashMap<>());
        boolean invalid;
        Scope(ServerLevel level){this.level=level;}
    }
    private record Occupation(CompoundTag token,List<AbstractRaidPressure.Member> members,int rank,long due) {}
    private NativeAbstractIndependentRaid(){}

    /** Record only the gate candidates actually checked by this native invocation. */
    public static boolean begin(ServerLevel level,HunterSocietySavedData data){
        var existing=SCOPE.get();
        if(existing!=null){existing.invalid=true;existing.candidates.clear();return false;}
        if(level==null||!NativeTacticalReadiness.enabled(level.getServer(),data))return false;
        SCOPE.set(new Scope(level));return true;
    }

    public static void eligible(Entity gate,boolean observed){
        var scope=SCOPE.get();
        if(scope==null||scope.invalid||gate==null||gate.level()!=scope.level||gate.isRemoved())return;
        if(observed){observed(gate,true);return;}
        if(scope.invalidated.contains(gate)||IndependentHunterWorldRuntime.isLiveIndependentRaid(gate)
                ||scope.candidates.size()+scope.invalidated.size()>=MAX_CANDIDATES)return;
        scope.candidates.add(gate);
    }

    public static List<Entity> candidates(){
        var scope=SCOPE.get();return scope==null||scope.invalid?List.of():List.copyOf(scope.candidates);
    }

    public static void end(){SCOPE.remove();}

    /** Called only after the native advance pass returns and actually owns a new live raid. */
    public static void started(ServerLevel level,Entity gate,HunterSocietySavedData data,boolean observed){
        var scope=SCOPE.get();
        if(scope==null||scope.invalid||scope.level!=level||gate==null||!scope.candidates.remove(gate)
                ||!IndependentHunterWorldRuntime.isLiveIndependentRaid(gate))return;
        gate.getPersistentData().remove(TOKEN);
        if(observed)return;
        var current=capture(level,gate,data);
        if(current!=null)gate.getPersistentData().put(TOKEN,current.token());
    }

    public static void observed(Entity gate,boolean observing){
        if(!observing||gate==null||!(gate.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var scope=SCOPE.get();
        if(scope!=null&&scope.level==level&&!scope.invalid){
            // Observation can precede the admission callback. Remember that
            // fact for this invocation, rather than adopting the gate later.
            scope.candidates.remove(gate);
            if(!scope.invalidated.contains(gate)&&scope.candidates.size()+scope.invalidated.size()>=MAX_CANDIDATES){
                scope.invalid=true;scope.candidates.clear();scope.invalidated.clear();
            }else scope.invalidated.add(gate);
        }
        clear(gate);
    }

    public static void clear(Entity gate){
        if(gate==null||!(gate.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var scope=SCOPE.get();
        if(scope!=null&&scope.candidates.remove(gate))scope.invalidated.add(gate);
        gate.getPersistentData().remove(TOKEN);
    }

    /** Change only the original resolver's required power, never its success roll or settlement. */
    public static long requiredPower(ServerLevel level,Entity gate,HunterSocietySavedData data,int rank,
                                     long now,long nativeRequirement,boolean observed){
        if(observed||gate==null||nativeRequirement<1||nativeRequirement>AbstractRaidPressure.MAX_NATIVE_POWER
                ||!gate.getPersistentData().contains(TOKEN,Tag.TAG_COMPOUND))return nativeRequirement;
        var current=capture(level,gate,data);
        if(current==null||rank!=current.rank()||now<current.due()
                ||!current.token().equals(gate.getPersistentData().getCompound(TOKEN)))return nativeRequirement;
        // This independent native resolver does not expose the guild red-gate flag.
        // Do not invent a red-gate multiplier or replace any native threat modifier.
        return AbstractRaidPressure.assess(current.members(),nativeRequirement,false).adjustedRequirement();
    }

    private static Occupation capture(ServerLevel level,Entity gate,HunterSocietySavedData data){
        if(level==null||gate==null||gate.level()!=level||gate.isRemoved()
                ||!NativeTacticalReadiness.enabled(level.getServer(),data)
                ||!IndependentHunterWorldRuntime.isLiveIndependentRaid(gate)
                ||GateEntryManager.occupiedGuildId(gate)!=null)return null;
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
            if(p.presenceEntityId!=null)for(var dimension:level.getServer().getAllLevels())
                if(dimension.getEntity(p.presenceEntityId)!=null)return null;
            var role=NativeTacticalReadiness.role(p.hunterClass);
            if(role==TacticalRaidAssessment.Role.UNKNOWN||p.power<0||p.power>AbstractRaidPressure.MAX_NATIVE_POWER
                    ||p.combatFatigue<0||p.combatFatigue>100||p.discipline<0||p.discipline>100
                    ||p.reliability<0||p.reliability>100||p.injuryDaysRemaining<0)return null;
            roster.add(new AbstractRaidPressure.Member(id,p.power,role.offense,role.endurance,role.reach,
                    p.combatFatigue,p.discipline,p.reliability,p.status==HunterLifeStatus.INJURED||p.injuryDaysRemaining>0));
            var row=new CompoundTag();row.putUUID("id",id);row.putLong("started",p.independentActivityStartedTick);
            members.add(row);
        }
        var token=new CompoundTag();token.putInt("schema",1);token.putUUID("gate",gate.getUUID());
        token.putUUID("group",group);token.putLong("due",due);token.putInt("rank",rank);token.put("members",members);
        return new Occupation(token,List.copyOf(roster),rank,due);
    }
}

package com.huntersandgates.society.raid;

import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** Optional forecast stored on the actual gate's existing persisted entity data.
 * No separate gate registry, chunk loading, native schedule, settlement or resource writes. */
final class NativeRaidForecast {
    static final String GUILD="huntersgates_guild_raid_forecast";
    static final String INDEPENDENT="huntersgates_independent_raid_forecast";
    private NativeRaidForecast(){}

    static boolean validAccess(Entity gate){
        return gate!=null&&gate.level() instanceof ServerLevel level&&level.getServer().isSameThread();
    }

    private static boolean validKey(String key){return GUILD.equals(key)||INDEPENDENT.equals(key);}

    static boolean tracked(Entity gate,String key){
        return validAccess(gate)&&validKey(key)&&gate.getPersistentData().contains(key)
                &&!gate.getPersistentData().contains(key+"_blocked");
    }

    static void clear(Entity gate,String key){
        if(!validAccess(gate)||!validKey(key))return;
        gate.getPersistentData().remove(key);
        gate.getPersistentData().remove(key+"_blocked");
    }

    /** Keep malformed/stale forecast bytes until native occupation cleanup. */
    static void block(Entity gate,String key){
        if(!validAccess(gate)||!validKey(key))return;
        if(gate.getPersistentData().contains(key))gate.getPersistentData().putBoolean(key+"_blocked",true);
    }

    static void begin(ServerLevel level,Entity gate,String key,CompoundTag token,HunterSocietySavedData data,
            List<AbstractRaidPressure.Member> roster,long due,int rank,boolean red,int interval,RaidDungeonProfile content){
        if(roster==null||token==null||data==null||!validAccess(gate)||gate.level()!=level
                ||!validKey(key)||gate.isRemoved())return;
        // Only invoked by the successful native admission callback, not by a load or tick.
        if(gate.getPersistentData().contains(key)||gate.getPersistentData().contains(key+"_blocked"))return;
        try{
            var state=RaidEncounterForecast.begin(gate.getUUID(),level.getSeed(),level.getGameTime(),due,rank,
                    HunterProgressionRules.gateTeamPower(rank),red,interval,roster,content);
            // Snapshot only actual already-bound native powers. Never enroll,
            // pay, cast or alter cooldowns on a native Hunter here.
            var members=state.members().stream().map(m->new ExpeditionProgress.Member(m.id(),m.offense(),m.guard(),
                    m.reach(),m.condition(),m.fatigue(),NativeSocietyPowerBridge.raidForecastLoadout(
                            level.getServer(),data.getHunterProfile(m.id())))).toList();
            state=ExpeditionProgress.start(state.plan(),members);
            var envelope=new CompoundTag();envelope.putInt("schema",2);
            envelope.put("occupation",token.copy());envelope.putByteArray("state",ExpeditionProgress.save(state));
            gate.getPersistentData().put(key,envelope);
        }catch(IllegalArgumentException unsupported){
            // Short or unmeasurable operations retain ordinary native behavior.
        }
    }

    /** Do not advance or settle at this boundary; retain only the last valid observed state. */
    static ExpeditionProgress.State settlementState(ServerLevel level,Entity gate,String key,CompoundTag token,
            List<AbstractRaidPressure.Member> roster,long due,int rank,boolean red,int interval,RaidDungeonProfile content,long now){
        if(roster==null||token==null||now<due||!tracked(gate,key)||gate.level()!=level||gate.isRemoved())return null;
        var tags=gate.getPersistentData();
        if(!tags.contains(key,Tag.TAG_COMPOUND))return null;
        var envelope=tags.getCompound(key);int schema=envelope.getInt("schema");
        if(!envelope.contains("schema",Tag.TAG_INT)||(schema!=1&&schema!=2)
                ||!envelope.contains("occupation",Tag.TAG_COMPOUND)||!token.equals(envelope.getCompound("occupation"))
                ||!envelope.contains("state",Tag.TAG_BYTE_ARRAY))return null;
        try{
            var state=ExpeditionProgress.load(envelope.getByteArray("state"));
            if(state.turn()<1||state.tick()>now||!RaidEncounterForecast.matches(state,gate.getUUID(),level.getSeed(),due,rank,red,interval,roster,content)
                    ||schema==2&&!validWithdrawalMetadata(envelope,state))return null;
            return state;
        }catch(IllegalArgumentException invalid){return null;}
    }

    static void observe(ServerLevel level,Entity gate,String key,CompoundTag token,
            List<AbstractRaidPressure.Member> roster,long due,int rank,boolean red,int interval,RaidDungeonProfile content,long now){
        if(token==null||roster==null||!tracked(gate,key)||gate.level()!=level||gate.isRemoved())return;
        var tags=gate.getPersistentData();
        if(!tags.contains(key,Tag.TAG_COMPOUND)){block(gate,key);return;}
        var envelope=tags.getCompound(key);
        int schema=envelope.getInt("schema");
        if(!envelope.contains("schema",Tag.TAG_INT)||(schema!=1&&schema!=2)
                ||!envelope.contains("occupation",Tag.TAG_COMPOUND)||!token.equals(envelope.getCompound("occupation"))
                ||!envelope.contains("state",Tag.TAG_BYTE_ARRAY)){block(gate,key);return;}
        try{
            var state=ExpeditionProgress.load(envelope.getByteArray("state"));
            if(!RaidEncounterForecast.matches(state,gate.getUUID(),level.getSeed(),due,rank,red,interval,roster,content)
                    ||now<state.tick()&&now<state.plan().deadline()){
                block(gate,key);return;
            }
            // Legacy admitted forecasts retain their original policy. New
            // occupations can predict a coordinated withdrawal; no native
            // deployment, casualty or outcome is actually changed.
            if(schema==1){
                var next=ExpeditionProgress.advance(state,now,ExpeditionProgress.Order.CONTINUE).state();
                if(!next.equals(state))envelope.putByteArray("state",ExpeditionProgress.save(next));
                return;
            }
            if(!validWithdrawalMetadata(envelope,state)){block(gate,key);return;}
            var result=ForecastWithdrawal.advance(state,now);
            var next=result.step().state();
            if(!next.equals(state)){
                byte[] encoded=ExpeditionProgress.save(next);
                if(!result.step().decisions().isEmpty()&&result.reason()!=ForecastWithdrawal.Reason.CONTINUE){
                    if(result.reason()!=ForecastWithdrawal.Reason.ALREADY_WITHDRAWING)
                        envelope.putString("withdrawal_reason",result.reason().name());
                    envelope.putBoolean("rescue_needed",result.rescueNeeded());
                }
                envelope.putByteArray("state",encoded);
            }
        }catch(IllegalArgumentException unsupported){block(gate,key);}
    }

    private static boolean validWithdrawalMetadata(CompoundTag envelope,ExpeditionProgress.State state){
        if(!envelope.contains("withdrawal_reason"))
            return !envelope.contains("rescue_needed")
                    &&state.phase()!=ExpeditionProgress.Phase.WITHDRAWING&&state.phase()!=ExpeditionProgress.Phase.WITHDRAWN;
        if(!envelope.contains("withdrawal_reason",Tag.TAG_STRING)||!envelope.contains("rescue_needed",Tag.TAG_BYTE)
                ||state.phase()==ExpeditionProgress.Phase.ACTIVE||state.phase()==ExpeditionProgress.Phase.OBJECTIVES_COMPLETE)
            return false;
        var reason=ForecastWithdrawal.Reason.valueOf(envelope.getString("withdrawal_reason"));
        return reason!=ForecastWithdrawal.Reason.CONTINUE&&reason!=ForecastWithdrawal.Reason.ALREADY_WITHDRAWING
                &&(state.phase()!=ExpeditionProgress.Phase.WITHDRAWN||!envelope.getBoolean("rescue_needed"));
    }
}

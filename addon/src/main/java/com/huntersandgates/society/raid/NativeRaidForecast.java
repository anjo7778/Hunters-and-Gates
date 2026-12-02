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

    static boolean tracked(Entity gate,String key){
        return gate!=null&&gate.getPersistentData().contains(key)
                &&!gate.getPersistentData().contains(key+"_blocked");
    }

    static void clear(Entity gate,String key){
        gate.getPersistentData().remove(key);
        gate.getPersistentData().remove(key+"_blocked");
    }

    /** Keep malformed/stale forecast bytes until native occupation cleanup. */
    static void block(Entity gate,String key){
        if(gate.getPersistentData().contains(key))gate.getPersistentData().putBoolean(key+"_blocked",true);
    }

    static void begin(ServerLevel level,Entity gate,String key,CompoundTag token,HunterSocietySavedData data,
            List<AbstractRaidPressure.Member> roster,long due,int rank,boolean red,int interval){
        if(roster==null||!level.getServer().isSameThread())return;
        // Only invoked by the successful native admission callback, not by a load or tick.
        if(gate.getPersistentData().contains(key)||gate.getPersistentData().contains(key+"_blocked"))return;
        try{
            var state=RaidEncounterForecast.begin(gate.getUUID(),level.getSeed(),level.getGameTime(),due,rank,
                    HunterProgressionRules.gateTeamPower(rank),red,interval,roster);
            // Snapshot only actual already-bound native powers. Never enroll,
            // pay, cast or alter cooldowns on a native Hunter here.
            var members=state.members().stream().map(m->new ExpeditionProgress.Member(m.id(),m.offense(),m.guard(),
                    m.reach(),m.condition(),m.fatigue(),NativeSocietyPowerBridge.raidForecastLoadout(
                            level.getServer(),data.getHunterProfile(m.id())))).toList();
            state=ExpeditionProgress.start(state.plan(),members);
            var envelope=new CompoundTag();envelope.putInt("schema",1);
            envelope.put("occupation",token.copy());envelope.putByteArray("state",ExpeditionProgress.save(state));
            gate.getPersistentData().put(key,envelope);
        }catch(IllegalArgumentException unsupported){
            // Short or unmeasurable operations retain ordinary native behavior.
        }
    }

    static void observe(ServerLevel level,Entity gate,String key,CompoundTag token,
            List<AbstractRaidPressure.Member> roster,long due,int rank,boolean red,int interval,long now){
        if(!tracked(gate,key)||!level.getServer().isSameThread())return;
        var tags=gate.getPersistentData();
        if(!tags.contains(key,Tag.TAG_COMPOUND)){block(gate,key);return;}
        var envelope=tags.getCompound(key);
        if(!envelope.contains("schema",Tag.TAG_INT)||envelope.getInt("schema")!=1
                ||!envelope.contains("occupation",Tag.TAG_COMPOUND)||!token.equals(envelope.getCompound("occupation"))
                ||!envelope.contains("state",Tag.TAG_BYTE_ARRAY)){block(gate,key);return;}
        try{
            var state=ExpeditionProgress.load(envelope.getByteArray("state"));
            if(!RaidEncounterForecast.matches(state,gate.getUUID(),level.getSeed(),due,rank,red,interval,roster)
                    ||now<state.tick()&&now<state.plan().deadline()){
                block(gate,key);return;
            }
            var next=ExpeditionProgress.advance(state,now,ExpeditionProgress.Order.CONTINUE).state();
            if(!next.equals(state))envelope.putByteArray("state",ExpeditionProgress.save(next));
        }catch(IllegalArgumentException unsupported){block(gate,key);}
    }
}

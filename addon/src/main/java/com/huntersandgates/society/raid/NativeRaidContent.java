package com.huntersandgates.society.raid;

import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** Read the native public GateInfo bridge, not a hidden mob list or an instance-generation API.
 * The exact returned definition fields are part of the optional gate occupation identity. */
public final class NativeRaidContent {
    private NativeRaidContent(){}

    // Pinned native entryProgress and DatapackDungeonGateHandler bind this
    // gate to a generated physical instance. Even malformed/stale binding
    // evidence cannot establish that an occupation was never physical.
    public static final String GENERATED_INSTANCE_KEY="slr_datapack_gate_instance";
    static boolean hasGeneratedBinding(Entity gate){
        return gate!=null&&gate.getPersistentData().contains(GENERATED_INSTANCE_KEY);
    }

    public static RaidDungeonProfile snapshot(Entity gate,int expectedRank){
        if(gate==null||gate.isRemoved()||!(gate.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread())return null;
        try{
            var info=DungeonExpansionCompatibility.gateInfo(gate);
            if(info==null||info.rank()!=expectedRank)return null;
            return fromInfo(info,DungeonExpansionCompatibility.apiReady());
        }catch(IllegalArgumentException unsupported){
            return null;
        }
    }

    /** The pinned native bridge returns zero levels/pool size if its content API is unavailable.
     * A binding alone is not a successfully resolved definition. */
    public static RaidDungeonProfile fromInfo(DungeonExpansionCompatibility.GateInfo info,boolean apiReady){
        if(info==null)throw new IllegalArgumentException("Missing native gate metadata");
        if(!info.dungeonExpansion())return RaidDungeonProfile.unknown(info.rank());
        var bound=RaidDungeonProfile.bound(info.rank(),info.dungeonId());
        if(!apiReady||info.minLevel()==0||info.maxLevel()==0||info.creatureTypes()==0)return bound;
        return new RaidDungeonProfile(RaidDungeonProfile.Source.DEFINITION,info.dungeonId(),info.rank(),
                info.redGate(),info.minLevel(),info.maxLevel(),info.creatureTypes(),info.bossTranslationKey());
    }

    /** Persist exact metadata, not just a hash. Unknown bindings remain explicitly unreviewed. */
    public static CompoundTag identity(RaidDungeonProfile profile){
        var tag=new CompoundTag();
        tag.putString("source",profile.source().name());
        tag.putString("binding",profile.binding());
        tag.putInt("rank",profile.rank());
        if(profile.reviewed()){
            tag.putBoolean("red",profile.red());
            tag.putInt("min_level",profile.minLevel());
            tag.putInt("max_level",profile.maxLevel());
            tag.putInt("creature_types",profile.creatureTypes());
            tag.putString("boss_key",profile.bossKey());
        }
        return tag;
    }
}

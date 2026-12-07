package com.huntersandgates.monster.intelligence.hunter;

import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Strict optional profile extension; unreadable bytes survive unchanged and cannot be overwritten by new learning. */
public final class NativeHunterKnowledgeStorage {
    public static final String KEY="huntersgates_monster_knowledge_v1";
    private NativeHunterKnowledgeStorage(){}
    public static HunterKnowledge find(SocietyHunterProfile profile){
        if(profile==null||!((Object)profile instanceof NativeHunterKnowledgeCarrier carrier)
                ||carrier.hg$getQuarantinedMonsterKnowledge()!=null)return null;
        var known=carrier.hg$getMonsterKnowledge();return known!=null&&known.hunter().equals(profile.hunterId)?known:null;
    }
    public static HunterKnowledge getOrCreate(SocietyHunterProfile profile){
        if(profile==null||profile.hunterId==null||!((Object)profile instanceof NativeHunterKnowledgeCarrier carrier)
                ||carrier.hg$getQuarantinedMonsterKnowledge()!=null)return null;
        var known=find(profile);if(known!=null)return known;
        if(carrier.hg$getMonsterKnowledge()!=null)return null;
        known=new HunterKnowledge(profile.hunterId);carrier.hg$setMonsterKnowledge(known);return known;
    }
    public static void read(SocietyHunterProfile profile,CompoundTag nativeTag){
        if(!((Object)profile instanceof NativeHunterKnowledgeCarrier carrier))return;
        carrier.hg$setMonsterKnowledge(null);carrier.hg$setQuarantinedMonsterKnowledge(null);
        Tag original=nativeTag.get(KEY);if(original==null)return;
        try{
            if(!nativeTag.contains(KEY,Tag.TAG_BYTE_ARRAY))throw new IllegalArgumentException("Invalid Hunter knowledge tag");
            carrier.hg$setMonsterKnowledge(HunterKnowledge.decode(nativeTag.getByteArray(KEY),profile.hunterId));
        }catch(RuntimeException invalid){carrier.hg$setQuarantinedMonsterKnowledge(original.copy());}
    }
    public static void write(SocietyHunterProfile profile,CompoundTag nativeTag){
        if(!((Object)profile instanceof NativeHunterKnowledgeCarrier carrier))return;
        if(carrier.hg$getQuarantinedMonsterKnowledge()!=null){nativeTag.put(KEY,carrier.hg$getQuarantinedMonsterKnowledge().copy());return;}
        var known=find(profile);if(known!=null)nativeTag.putByteArray(KEY,known.encode());
    }
    public static void preserveIdentity(SocietyHunterProfile existing,SocietyHunterProfile incoming){
        if(existing==null||incoming==null||!existing.hunterId.equals(incoming.hunterId)
                ||!((Object)existing instanceof NativeHunterKnowledgeCarrier source)
                ||!((Object)incoming instanceof NativeHunterKnowledgeCarrier target))return;
        if(source.hg$getQuarantinedMonsterKnowledge()!=null){
            target.hg$setMonsterKnowledge(null);target.hg$setQuarantinedMonsterKnowledge(source.hg$getQuarantinedMonsterKnowledge().copy());
        }else if(source.hg$getMonsterKnowledge()!=null){
            target.hg$setMonsterKnowledge(HunterKnowledge.decode(source.hg$getMonsterKnowledge().encode(),incoming.hunterId));
            target.hg$setQuarantinedMonsterKnowledge(null);
        }
    }
}

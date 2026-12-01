package com.huntersandgates.progression;

import com.huntersandgates.policy.PowerMastery;
import java.util.*;
import net.minecraft.nbt.*;

/** Versioned bounded native tags; unknown/malformed data must be retained by its existing owner. */
public final class PowerPortfolioNbt{
    public static final int SCHEMA=1;
    private PowerPortfolioNbt(){}
    public static CompoundTag write(PowerPortfolio portfolio){
        var tag=new CompoundTag();tag.putInt("schema",SCHEMA);tag.putString("primary",portfolio.primary());tag.putLong("revision",portfolio.revision());
        tag.put("families",families(portfolio.families()));tag.put("fusions",families(portfolio.fusions()));return tag;
    }
    public static PowerPortfolio read(CompoundTag tag){
        fields(tag,Set.of("schema","primary","revision","families","fusions"));require(tag,"schema",Tag.TAG_INT);
        if(tag.getInt("schema")!=SCHEMA)throw new IllegalArgumentException("Unknown family progression schema");
        require(tag,"primary",Tag.TAG_STRING);require(tag,"revision",Tag.TAG_LONG);
        require(tag,"families",Tag.TAG_COMPOUND);require(tag,"fusions",Tag.TAG_COMPOUND);
        return new PowerPortfolio(tag.getString("primary"),readFamilies(tag.getCompound("families"),PowerPortfolio.MAX_FAMILIES),
                readFamilies(tag.getCompound("fusions"),PowerPortfolio.MAX_FUSIONS),tag.getLong("revision"));
    }
    private static CompoundTag families(Map<String,FamilyProgress> values){
        var result=new CompoundTag();new TreeMap<>(values).forEach((id,progress)->result.put(id,writeProgress(progress)));return result;
    }
    private static Map<String,FamilyProgress> readFamilies(CompoundTag tag,int maximum){
        if(tag.size()>maximum)throw new IllegalArgumentException("Too many saved powers");
        var result=new LinkedHashMap<String,FamilyProgress>();
        for(String id:new TreeSet<>(tag.getAllKeys())){MasteryEvidence.requireId(id);require(tag,id,Tag.TAG_COMPOUND);result.put(id,readProgress(tag.getCompound(id)));}
        return Map.copyOf(result);
    }
    private static CompoundTag writeProgress(FamilyProgress progress){
        var tag=new CompoundTag();tag.putString("earned",progress.earned().name());tag.putLong("last_outcome",progress.lastOutcomeTick());
        tag.put("completed",strings(progress.completed()));tag.put("legacy_abilities",strings(progress.legacyAbilities()));
        var evidence=new CompoundTag();new TreeMap<>(progress.evidence()).forEach((id,value)->{
            var saved=new CompoundTag();saved.putInt("outcomes",value.outcomes());saved.putLong("last_tick",value.lastTick());
            saved.put("events",strings(value.events().stream().map(UUID::toString).toList()));
            saved.put("targets",strings(value.targets().stream().map(UUID::toString).toList()));
            saved.put("encounters",strings(value.encounters().stream().map(UUID::toString).toList()));
            saved.put("pairs",strings(value.pairs()));evidence.put(id,saved);
        });tag.put("evidence",evidence);return tag;
    }
    private static FamilyProgress readProgress(CompoundTag tag){
        fields(tag,Set.of("earned","last_outcome","completed","legacy_abilities","evidence"));
        require(tag,"earned",Tag.TAG_STRING);require(tag,"last_outcome",Tag.TAG_LONG);require(tag,"evidence",Tag.TAG_COMPOUND);
        var progress=new LinkedHashMap<String,ChallengeProgress>();var evidence=tag.getCompound("evidence");
        if(evidence.size()>64)throw new IllegalArgumentException("Too many unfinished mastery challenges");
        for(String id:evidence.getAllKeys()){
            MasteryEvidence.requireId(id);require(evidence,id,Tag.TAG_COMPOUND);var saved=evidence.getCompound(id);
            fields(saved,Set.of("outcomes","last_tick","events","targets","encounters","pairs"));
            require(saved,"outcomes",Tag.TAG_INT);require(saved,"last_tick",Tag.TAG_LONG);
            progress.put(id,new ChallengeProgress(saved.getInt("outcomes"),saved.getLong("last_tick"),
                    uuids(readStrings(saved,"events",64)),uuids(readStrings(saved,"targets",16)),
                    uuids(readStrings(saved,"encounters",16)),readStrings(saved,"pairs",64)));
        }
        return new FamilyProgress(PowerMastery.valueOf(tag.getString("earned")),readStrings(tag,"completed",128),
                progress,readStrings(tag,"legacy_abilities",128),tag.getLong("last_outcome"));
    }
    private static Set<UUID> uuids(Set<String> values){
        var result=new HashSet<UUID>();for(String value:values){UUID id=UUID.fromString(value);if(!id.toString().equals(value))throw new IllegalArgumentException("Noncanonical mastery witness");result.add(id);}return Set.copyOf(result);
    }
    private static ListTag strings(Collection<String> values){var result=new ListTag();new TreeSet<>(values).forEach(value->result.add(StringTag.valueOf(value)));return result;}
    private static Set<String> readStrings(CompoundTag tag,String key,int limit){
        require(tag,key,Tag.TAG_LIST);var list=(ListTag)tag.get(key);
        if(list.size()>limit||!list.isEmpty()&&list.getElementType()!=Tag.TAG_STRING)throw new IllegalArgumentException("Invalid mastery witness list");
        var result=new LinkedHashSet<String>();for(int i=0;i<list.size();i++){String value=list.getString(i);if(value.length()>160||!result.add(value))throw new IllegalArgumentException("Duplicate or oversized mastery witness");}return Set.copyOf(result);
    }
    private static void fields(CompoundTag tag,Set<String> expected){if(!tag.getAllKeys().equals(expected))throw new IllegalArgumentException("Unknown or missing family progression fields");}
    private static void require(CompoundTag tag,String key,int type){if(!tag.contains(key,type))throw new IllegalArgumentException("Invalid family progression field: "+key);}
}

package com.huntersandgates.monarch.input;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import static com.huntersandgates.monarch.input.MonarchControlProfile.Field;

/** Exact per-identity choices. Unknown schemas, types or ability identities
 * are preserved unreadable; a corrupt choice is never silently reset. */
public record MonarchControlPreferences(String identity,long revision,Map<Field,String> choices) {
    private static final Set<String> KEYS=Set.of("schema","identity","revision","choices");
    public MonarchControlPreferences {
        var profile=MonarchControlProfile.byId(identity).orElseThrow(()->new IllegalArgumentException("Unknown Monarch identity"));
        if(profile.ranged()||revision<0||choices==null||!choices.keySet().equals(EnumSet.allOf(Field.class)))
            throw new IllegalArgumentException("Exact shared choices required");
        choices=Map.copyOf(choices);
        for(var field:Field.values()){
            String selected=choices.get(field);
            if(profile.choices(field).stream().noneMatch(o->o.savedId().equals(selected)))
                throw new IllegalArgumentException("Choice does not belong to this identity and field");
        }
    }
    public static MonarchControlPreferences defaults(MonarchControlProfile profile){
        var choices=new EnumMap<Field,String>(Field.class);
        for(var field:Field.values())choices.put(field,profile.choices(field).getFirst().savedId());
        return new MonarchControlPreferences(profile.id(),0,choices);
    }
    public MonarchControlProfile profile(){return MonarchControlProfile.byId(identity).orElseThrow();}
    public MonarchControlProfile.Option option(Field field){
        return profile().choices(field).stream().filter(o->o.savedId().equals(choices.get(field))).findFirst().orElseThrow();
    }
    public int selected(Field field){return profile().choices(field).indexOf(option(field));}
    public MonarchControlPreferences apply(Field field,long value){
        var options=profile().choices(field);
        if(value<0||value>=options.size())throw new IllegalArgumentException("Exact bounded choice required");
        var next=new EnumMap<Field,String>(Field.class);next.putAll(choices);next.put(field,options.get((int)value).savedId());
        return new MonarchControlPreferences(identity,revision,next);
    }
    public MonarchControlPreferences nextRevision(){
        if(revision==Long.MAX_VALUE)throw new IllegalStateException("Settings revision exhausted");
        return new MonarchControlPreferences(identity,revision+1,choices);
    }
    public CompoundTag encode(){
        var result=new CompoundTag();result.putInt("schema",1);result.putString("identity",identity);result.putLong("revision",revision);
        var fields=new CompoundTag();for(var field:Field.values())fields.putString(field.name().toLowerCase(Locale.ROOT),choices.get(field));
        result.put("choices",fields);return result;
    }
    public static Optional<MonarchControlPreferences> decode(CompoundTag saved){
        if(saved==null||!saved.getAllKeys().equals(KEYS)||!saved.contains("schema",Tag.TAG_INT)||saved.getInt("schema")!=1
                ||!saved.contains("identity",Tag.TAG_STRING)||!saved.contains("revision",Tag.TAG_LONG)||!saved.contains("choices",Tag.TAG_COMPOUND))return Optional.empty();
        var fields=saved.getCompound("choices");
        if(fields.size()!=Field.values().length)return Optional.empty();
        var choices=new EnumMap<Field,String>(Field.class);
        for(var field:Field.values()){
            String name=field.name().toLowerCase(Locale.ROOT);if(!fields.contains(name,Tag.TAG_STRING))return Optional.empty();
            choices.put(field,fields.getString(name));
        }
        try{return Optional.of(new MonarchControlPreferences(saved.getString("identity"),saved.getLong("revision"),choices));}
        catch(IllegalArgumentException invalid){return Optional.empty();}
    }
}

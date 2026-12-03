package com.huntersandgates.progression;

import com.google.gson.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Bounded authored challenge contracts; no native XP or resource balance is stored here. */
public final class PowerMasteryCatalog {
    public record Entry(MasteryChallenge challenge,String name,String objective){}
    private static final Map<String,List<Entry>> BUNDLED=load();
    private PowerMasteryCatalog(){}
    public static List<Entry> entries(String family){return BUNDLED.getOrDefault(family,List.of());}
    public static List<MasteryChallenge> challenges(String family){return entries(family).stream().map(Entry::challenge).toList();}
    private static Map<String,List<Entry>> load(){
        try(var stream=PowerMasteryCatalog.class.getResourceAsStream("/data/huntersgates/powers/mastery_challenges.json")){
            if(stream==null)throw new IllegalStateException("Missing family mastery challenges");
            return parse(JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject());
        }catch(IOException e){throw new IllegalStateException("Cannot read family mastery challenges",e);}
    }
    public static Map<String,List<Entry>> parse(JsonObject root){
        if(root.get("schema").getAsInt()!=1)throw new IllegalArgumentException("Unknown mastery challenge schema");
        var rows=root.getAsJsonObject("families");if(rows.size()>256)throw new IllegalArgumentException("Too many mastery families");
        var result=new LinkedHashMap<String,List<Entry>>();
        for(var family:rows.entrySet()){
            MasteryEvidence.requireId(family.getKey());var entries=new ArrayList<Entry>();var ids=new HashSet<String>();
            var definitions=family.getValue().getAsJsonArray();if(definitions.size()>64)throw new IllegalArgumentException("Too many family challenges");
            for(var value:definitions){
                var c=value.getAsJsonObject();var id=c.get("id").getAsString();if(!ids.add(id))throw new IllegalArgumentException("Duplicate family challenge");
                Set<MasteryEvidence.Kind> kinds=EnumSet.noneOf(MasteryEvidence.Kind.class);
                for(var kind:c.getAsJsonArray("kinds"))kinds.add(MasteryEvidence.Kind.valueOf(kind.getAsString().toUpperCase(Locale.ROOT)));
                Set<MasteryEvidence.Tactic> tactics=EnumSet.noneOf(MasteryEvidence.Tactic.class);
                if(c.has("tactics"))for(var tactic:c.getAsJsonArray("tactics"))tactics.add(MasteryEvidence.Tactic.valueOf(tactic.getAsString().toUpperCase(Locale.ROOT)));
                Set<String> abilities=new LinkedHashSet<>();if(c.has("abilities"))for(var a:c.getAsJsonArray("abilities")){
                    String ability=a.getAsString();var registered=PowerCatalog.get().abilities().get(ability);
                    if(registered==null||!registered.family().equals(family.getKey()))throw new IllegalArgumentException("Challenge refers to an unavailable or foreign ability");
                    abilities.add(ability);
                }
                var challenge=new MasteryChallenge(id,PowerMastery.valueOf(c.get("unlocks").getAsString().toUpperCase(Locale.ROOT)),kinds,abilities,
                        c.get("outcomes").getAsInt(),c.get("targets").getAsInt(),c.get("encounters").getAsInt(),c.get("minimum_interval").getAsInt(),
                        c.get("minimum_magnitude").getAsDouble(),c.has("allows_training")&&c.get("allows_training").getAsBoolean(),tactics);
                String name=c.get("name").getAsString(),objective=c.get("objective").getAsString();
                if(name.isBlank()||name.length()>100||objective.isBlank()||objective.length()>600)throw new IllegalArgumentException("Invalid mastery objective");
                entries.add(new Entry(challenge,name,objective));
            }
            for(var stage:PowerMastery.values())if(stage!=PowerMastery.BEGINNER&&entries.stream().noneMatch(e->e.challenge().unlocks()==stage))throw new IllegalArgumentException("Missing mastery stage for "+family.getKey());
            result.put(family.getKey(),List.copyOf(entries));
        }
        if(!result.keySet().equals(PowerCatalog.get().families().keySet()))throw new IllegalArgumentException("Mastery definitions must cover the complete catalog");
        return Collections.unmodifiableMap(result);
    }
}

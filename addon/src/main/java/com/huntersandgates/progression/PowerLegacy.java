package com.huntersandgates.progression;

import com.google.gson.*;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Immutable historical ID boundary: future abilities can never be grandfathered accidentally. */
public final class PowerLegacy{
    private static final Map<String,Set<String>> STARTERS=load();
    private PowerLegacy(){}
    public static Set<String> starterIds(String family){return STARTERS.getOrDefault(family,Set.of());}
    private static Map<String,Set<String>> load(){
        try(var stream=PowerLegacy.class.getResourceAsStream("/data/huntersgates/powers/legacy_0_4.json")){
            if(stream==null)throw new IllegalStateException("Missing historical ability IDs");
            var root=JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
            if(root.get("schema").getAsInt()!=1||root.getAsJsonArray("abilities").size()!=223)throw new IllegalStateException("Invalid historical ability boundary");
            var result=new HashMap<String,Set<String>>();
            for(var entry:root.getAsJsonArray("abilities")){
                var a=entry.getAsJsonObject();if(!a.get("tier").getAsString().equals("awakening"))continue;
                String id=a.get("id").getAsString(),family=a.get("family").getAsString();MasteryEvidence.requireId(id);MasteryEvidence.requireId(family);
                if(!result.computeIfAbsent(family,k->new HashSet<>()).add(id))throw new IllegalStateException("Duplicate historical ability ID");
            }
            var immutable=new HashMap<String,Set<String>>();result.forEach((k,v)->immutable.put(k,Set.copyOf(v)));return Map.copyOf(immutable);
        }catch(java.io.IOException e){throw new IllegalStateException(e);}
    }
}

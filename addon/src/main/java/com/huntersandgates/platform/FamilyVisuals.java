package com.huntersandgates.platform;

import com.google.gson.*;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Shared server/client visual vocabulary. Art is independent from damage and progression. */
public final class FamilyVisuals {
    public record Theme(String family,int primary,int secondary,String shape,String glyph,String form) {}
    private static final Map<String,Theme> THEMES=load();
    private FamilyVisuals() {}
    public static Theme get(String family){
        Theme theme=THEMES.get(family);
        if(theme==null)throw new IllegalArgumentException("Missing reviewed family visual: "+family);
        return theme;
    }
    public static Map<String,Theme> all(){return THEMES;}
    private static Map<String,Theme> load(){
        try(var input=FamilyVisuals.class.getResourceAsStream("/data/huntersgates/powers/visuals.json")){
            if(input==null)throw new IllegalStateException("Missing family visuals");
            var data=JsonParser.parseReader(new InputStreamReader(input,StandardCharsets.UTF_8)).getAsJsonObject();
            if(data.get("schema").getAsInt()!=1)throw new IllegalArgumentException("Unknown visual schema");
            Map<String,Theme> themes=new LinkedHashMap<>();
            for(var item:data.getAsJsonArray("families")){
                var f=item.getAsJsonObject();String id=f.get("family").getAsString();
                String shape=f.get("shape").getAsString(),glyph=f.get("glyph").getAsString(),form=f.get("form").getAsString();
                if(!Set.of("flame","water","rock","wind","crystal","leaf","storm","energy","void","metal","spatial","soul","slash","blood","venom","rune").contains(shape))throw new IllegalArgumentException("Unknown mesh style");
                if(!Set.of("magic_01","magic_02","star_01","spark_01","circle_03","flame_01","smoke_07","slash_01","twirl_01","dirt_01","light_01","trace_01").contains(glyph))throw new IllegalArgumentException("Unreviewed texture");
                if(!Set.of("none","saiyan","phoenix","dragon","devil","angel","titan","elemental","beast").contains(form))throw new IllegalArgumentException("Unknown transformation model");
                Theme theme=new Theme(id,color(f,"primary"),color(f,"secondary"),shape,glyph,form);
                if(themes.put(id,theme)!=null)throw new IllegalArgumentException("Duplicate family art");
            }
            for(String id:PowerCatalog.get().families().keySet())if(!themes.containsKey(id))throw new IllegalArgumentException("Family has no visual definition: "+id);
            return Collections.unmodifiableMap(themes);
        }catch(java.io.IOException e){throw new IllegalStateException("Cannot read family visuals",e);}
    }
    private static int color(JsonObject f,String field){String value=f.get(field).getAsString();if(!value.matches("#[0-9a-fA-F]{6}"))throw new IllegalArgumentException("Invalid family color");return Integer.parseInt(value.substring(1),16);}
}

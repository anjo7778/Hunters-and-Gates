package com.huntersandgates.platform.extensions;

import com.google.gson.JsonElement;
import com.huntersandgates.platform.PowerCatalog;
import java.util.regex.Pattern;

/** Pure bounded schema validation; loading a catalogue never boots Minecraft registries. */
public final class FamilyExtensionData {
    private static final Pattern ID=Pattern.compile("[a-z][a-z0-9_]{0,79}");
    private FamilyExtensionData() {}
    public static void validate(String family,PowerCatalog.Step step){
        var key=step.parameters().get("handler");
        if(key==null||!key.isJsonPrimitive()||!key.getAsJsonPrimitive().isString())throw new IllegalArgumentException("Missing family extension handler");
        String handler=key.getAsString(),prefix=family+":";
        if(!handler.startsWith(prefix)||!ID.matcher(handler.substring(prefix.length())).matches())throw new IllegalArgumentException("Foreign or invalid family extension namespace");
        if(step.parameters().size()>33)throw new IllegalArgumentException("Extension parameter budget exceeded");
        int[] budget={0};
        step.parameters().forEach((name,value)->{if(!ID.matcher(name).matches())throw new IllegalArgumentException("Invalid extension parameter key");bounded(value,0,budget);});
    }
    private static void bounded(JsonElement value,int depth,int[] budget){
        if(value==null||value.isJsonNull()||depth>4||++budget[0]>512)throw new IllegalArgumentException("Extension data exceeds structural bounds");
        if(value.isJsonArray()){
            if(value.getAsJsonArray().size()>64)throw new IllegalArgumentException("Extension array exceeds node budget");
            value.getAsJsonArray().forEach(v->bounded(v,depth+1,budget));
        }else if(value.isJsonObject()){
            if(value.getAsJsonObject().size()>32)throw new IllegalArgumentException("Extension object exceeds field budget");
            value.getAsJsonObject().entrySet().forEach(e->{if(!ID.matcher(e.getKey()).matches())throw new IllegalArgumentException("Invalid extension data key");bounded(e.getValue(),depth+1,budget);});
        }else{
            var primitive=value.getAsJsonPrimitive();
            if(primitive.isString()&&primitive.getAsString().length()>256||primitive.isNumber()&&(!Double.isFinite(primitive.getAsDouble())||Math.abs(primitive.getAsDouble())>72000))
                throw new IllegalArgumentException("Extension scalar exceeds safe data bounds");
        }
    }
}

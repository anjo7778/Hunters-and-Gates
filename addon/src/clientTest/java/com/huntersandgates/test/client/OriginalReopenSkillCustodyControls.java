package com.huntersandgates.test.client;

import com.google.gson.*;
import java.util.*;

/** Pure copies of diagnostic JSON only. No real body, tag, save, formatter,
 * source, capability, native clock or gameplay permission is mutated. */
final class OriginalReopenSkillCustodyControls {
    private OriginalReopenSkillCustodyControls(){}
    private interface Mutation {void apply(JsonObject old,JsonObject current,JsonArray boundaries,JsonArray oldFormats,JsonArray newFormats);}
    private static void refusal(String name,Mutation mutation,JsonObject old,JsonObject current,JsonArray boundaries,JsonArray oldFormats,JsonArray newFormats,List<String> result){
        var a=old.deepCopy();var b=current.deepCopy();var c=boundaries.deepCopy();var d=oldFormats.deepCopy();var e=newFormats.deepCopy();mutation.apply(a,b,c,d,e);
        try{OriginalReopenSkillCustody.explain(a,b,c,d,e);}catch(IllegalArgumentException invalid){result.add(name);return;}
        throw new IllegalStateException("Original raw custody negative control accepted: "+name);
    }
    static List<String> verify(JsonObject old,JsonObject current,JsonArray boundaries,JsonArray oldFormats,JsonArray newFormats){
        var result=new ArrayList<String>();String original=old.toString()+current+boundaries+oldFormats+newFormats;
        refusal("same_body",(a,b,c,d,e)->b.add("body",a.get("body")),old,current,boundaries,oldFormats,newFormats,result);
        refusal("foreign_owner",(a,b,c,d,e)->b.addProperty("owner",new UUID(0,1).toString()),old,current,boundaries,oldFormats,newFormats,result);
        refusal("inherited_source",(a,b,c,d,e)->b.addProperty("sources",1),old,current,boundaries,oldFormats,newFormats,result);
        refusal("changed_skill_bytes",(a,b,c,d,e)->b.addProperty("learned",b.get("learned").getAsString()+"Granted,"),old,current,boundaries,oldFormats,newFormats,result);
        refusal("changed_points",(a,b,c,d,e)->b.addProperty("points",b.get("points").getAsDouble()+1),old,current,boundaries,oldFormats,newFormats,result);
        refusal("changed_preferences",(a,b,c,d,e)->b.addProperty("revision",b.get("revision").getAsLong()+1),old,current,boundaries,oldFormats,newFormats,result);
        refusal("missing_save_load",(a,b,c,d,e)->c.asList().clear(),old,current,boundaries,oldFormats,newFormats,result);
        refusal("missing_load_return",(a,b,c,d,e)->c.asList().removeIf(x->x.getAsJsonObject().get("boundary").getAsString().equals("load_return")),old,current,boundaries,oldFormats,newFormats,result);
        refusal("reordered_boundaries",(a,b,c,d,e)->Collections.reverse(c.asList()),old,current,boundaries,oldFormats,newFormats,result);
        refusal("changed_whole_load_tag",(a,b,c,d,e)->{for(var x:c)if(x.getAsJsonObject().get("boundary").getAsString().equals("load_head"))x.getAsJsonObject().addProperty("original_native_tag_snbt","{}");},old,current,boundaries,oldFormats,newFormats,result);
        refusal("changed_loaded_capability",(a,b,c,d,e)->{for(var x:c)if(x.getAsJsonObject().get("boundary").getAsString().equals("load_return"))x.getAsJsonObject().addProperty("actual_raw_learned","Different,");},old,current,boundaries,oldFormats,newFormats,result);
        refusal("missing_native_tag_projection",(a,b,c,d,e)->{for(var x:c)x.getAsJsonObject().remove("original_tag_fields");},old,current,boundaries,oldFormats,newFormats,result);
        refusal("forged_native_tag_projection",(a,b,c,d,e)->{for(var x:c)x.getAsJsonObject().getAsJsonObject("original_tag_fields").addProperty("MP",1);},old,current,boundaries,oldFormats,newFormats,result);
        if(OriginalReopenSkillCustody.explain(old,current,boundaries,oldFormats,newFormats).get("mode").getAsString().equals("original_saved_raw_then_owned_formatter")){
            refusal("foreign_new_formatter",(a,b,c,d,e)->{for(var x:e)x.getAsJsonObject().addProperty("originalOwner","addon.fake");},old,current,boundaries,oldFormats,newFormats,result);
            refusal("extra_formatter_sentinel",(a,b,c,d,e)->{for(var x:e){var body=x.getAsJsonObject().getAsJsonObject("before");body.addProperty("learned","."+body.get("learned").getAsString());}},old,current,boundaries,oldFormats,newFormats,result);
        }else{
            refusal("missing_old_formatter",(a,b,c,d,e)->d.asList().clear(),old,current,boundaries,oldFormats,newFormats,result);
            refusal("foreign_old_formatter",(a,b,c,d,e)->{for(var x:d)x.getAsJsonObject().addProperty("originalOwner","addon.fake");},old,current,boundaries,oldFormats,newFormats,result);
        }
        refusal("formatter_changed_mana",(a,b,c,d,e)->{for(var rows:List.of(d,e))for(var x:rows){var body=x.getAsJsonObject().getAsJsonObject("after");body.addProperty("mana",body.get("mana").getAsDouble()+1);}},old,current,boundaries,oldFormats,newFormats,result);
        refusal("missing_new_formatter",(a,b,c,d,e)->e.asList().clear(),old,current,boundaries,oldFormats,newFormats,result);
        refusal("future_body_formatter",(a,b,c,d,e)->{for(var x:e)for(var side:List.of("before","after"))x.getAsJsonObject().getAsJsonObject(side).addProperty("nativeTick",b.get("nativeTick").getAsLong()+1);},old,current,boundaries,oldFormats,newFormats,result);
        if(!original.equals(old.toString()+current+boundaries+oldFormats+newFormats))throw new IllegalStateException("Original diagnostic custody inputs were mutated");return List.copyOf(result);
    }
}

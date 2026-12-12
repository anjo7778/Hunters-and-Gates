package com.huntersandgates.test.client;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.nbt.*;

/** Test-only exact original saved/load tag and formatter bridge. Never
 * normalizes/replaces a raw skill value, invokes native save/load/learning,
 * changes the owner, or supplies gameplay/source/progression authority. */
final class OriginalReopenSkillCustody {
    private static final String FORMATTER="net.solocraft.util.JobSkillManager.syncJobSkills";
    private OriginalReopenSkillCustody(){}
    private static void need(boolean value,String reason){if(!value)throw new IllegalArgumentException("Original raw reopen custody: "+reason);}
    private static String text(JsonObject o,String key){need(o.has(key)&&o.get(key).isJsonPrimitive()&&o.get(key).getAsJsonPrimitive().isString(),key+" string required");return o.get(key).getAsString();}
    private static double number(JsonObject o,String key){need(o.has(key)&&o.get(key).isJsonPrimitive()&&o.get(key).getAsJsonPrimitive().isNumber(),key+" number required");double n=o.get(key).getAsDouble();need(Double.isFinite(n),key+" finite required");return n;}
    private static long integer(JsonObject o,String key){double n=number(o,key);need(n==Math.rint(n)&&Math.abs(n)<=9_007_199_254_740_991d,key+" exact integer required");return (long)n;}
    private static boolean flag(JsonObject o,String key){need(o.has(key)&&o.get(key).isJsonPrimitive()&&o.get(key).getAsJsonPrimitive().isBoolean(),key+" bool required");return o.get(key).getAsBoolean();}
    private static UUID uuid(String value){var id=UUID.fromString(value);need(id.toString().equals(value),"Canonical original UUID required");return id;}
    private static boolean sameFormatterState(JsonObject a,JsonObject b){var x=a.deepCopy();var y=b.deepCopy();x.remove("learned");y.remove("learned");x.remove("observation");y.remove("observation");return x.equals(y);}
    private static JsonObject formatter(JsonArray rows,JsonObject original,String from,String to,long after,long before){
        need(rows.size()<=64,"Bounded actual formatter rows required");JsonObject selected=null;long selectedAt=-1;
        for(var item:rows){var row=item.getAsJsonObject();var a=row.getAsJsonObject("before");var b=row.getAsJsonObject("after");
            if(integer(a,"body")!=integer(original,"body")||integer(a,"observation")<=after||integer(b,"observation")>=before)continue;
            if(!text(a,"learned").equals(from)||!text(b,"learned").equals(to))continue;
            need(text(row,"originalOwner").equals(FORMATTER)&&sameFormatterState(a,b)&&integer(a,"observation")<integer(b,"observation")
                    &&text(a,"owner").equals(text(original,"owner"))&&text(a,"world").equals(text(original,"world"))
                    &&integer(a,"playerTick")%40==0&&!to.startsWith(".")&&from.equals("."+to),"Only actual unchanged-custody original formatter may remove exactly its own one sentinel");
            for(var key:List.of("level","job","points"))need(number(a,key)==number(original,key),"Formatter original progression must match");
            if(integer(b,"observation")>selectedAt){selected=row;selectedAt=integer(b,"observation");}
        }
        need(selected!=null,"Actual matching original formatter pair required");return selected;
    }
    private static JsonObject nativeTag(JsonObject row,String owner){
        try{
            String snbt=text(row,"original_native_tag_snbt");need(!snbt.isEmpty()&&snbt.length()<=1024*1024,"Bounded actual original SNBT required");
            var tag=TagParser.parseTag(snbt);need(tag.hasUUID("UUID")&&tag.getUUID("UUID").equals(uuid(owner))&&tag.sizeInBytes()==integer(row,"actual_tag_bytes")&&tag.sizeInBytes()<=1024*1024,"Exact original full native owner tag required");
            var vars=tag.getCompound("neoforge:attachments").getCompound("sololeveling:player_variables");
            need(vars.contains("Plist",Tag.TAG_STRING),"Original native learned field required");var result=new JsonObject();result.addProperty("owner",tag.getUUID("UUID").toString());result.addProperty("learned",vars.getString("Plist"));
            for(var key:List.of("Level","JOB","SkillPoints","MP")){need(vars.contains(key,Tag.TAG_DOUBLE)&&Double.isFinite(vars.getDouble(key)),"Typed original native "+key+" required");result.addProperty(key,vars.getDouble(key));}
            need(number(result,"MP")>=0&&row.has("original_tag_fields")&&row.getAsJsonObject("original_tag_fields").equals(result),"Original direct tag projection must equal the whole tag parsed by pinned native NBT");return result;
        }catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){throw new IllegalArgumentException("Original saved native tag cannot be parsed",invalid);}
    }
    private static void actualBoundary(JsonObject row,JsonObject body,JsonObject tag,String kind,boolean listed){
        need(text(row,"boundary").equals(kind)&&text(row,"owner").equals(text(body,"owner"))&&integer(row,"body")==integer(body,"body")
                &&text(row,"world").equals(text(body,"world"))&&flag(row,"actual_current_player_list_body")==listed,"Exact original native boundary/body/world required");
        var stack=row.getAsJsonArray("original_stack");need(stack!=null&&stack.size()<=16,"Actual bounded original call stack required");
        String entity=kind.equals("save_return")?"net.minecraft.world.entity.Entity.saveWithoutId(":"net.minecraft.world.entity.Entity.load(";
        need(stack.asList().stream().anyMatch(x->x.getAsString().contains(entity))&&stack.asList().stream().anyMatch(x->x.getAsString().contains(kind.equals("save_return")?"net.minecraft.server.players.PlayerList.":"net.minecraft.server.players.PlayerList.load(")),"Original Entity and PlayerList boundary owners required");
        if(!kind.equals("load_head")){
            need(flag(row,"original_native_state_available")&&text(row,"actual_raw_learned").equals(text(tag,"learned")),"Actual native save/load-return capability must equal its original tag bytes");
            for(var key:List.of(new String[]{"actual_level","Level"},new String[]{"actual_job","JOB"},new String[]{"actual_points","SkillPoints"}))need(number(row,key[0])==number(tag,key[1]),"Original actual native boundary progression must equal its tag");
        }
    }
    static JsonObject explain(JsonObject old,JsonObject current,JsonArray boundaries,JsonArray oldFormatting,JsonArray newFormatting){
        var result=new JsonObject();
        if(text(old,"learned").equals(text(current,"learned"))){result.addProperty("mode","exact_original_logout_raw_bytes");return result;}
        String from=text(old,"learned"),to=text(current,"learned"),owner=text(old,"owner");uuid(owner);
        need(!to.startsWith(".")&&from.equals("."+to),"No generic raw normalization or skill/order replacement allowed");
        need(text(current,"owner").equals(owner)&&integer(old,"body")!=integer(current,"body")&&text(old,"world").equals(text(current,"world"))
                &&integer(old,"sources")==1&&integer(current,"sources")==0&&old.has("paidSource")&&!old.get("paidSource").isJsonNull()
                &&(!current.has("paidSource")||current.get("paidSource").isJsonNull()),"Distinct original bodies and original active-logout/clean-reopen source custody required");
        for(var key:List.of("level","job","points","revision"))need(number(old,key)==number(current,key),"Original progression/settings must persist");
        for(var key:List.of("utility","preferenceStatus"))need(text(old,key).equals(text(current,key)),"Original available settings custody required");
        need(text(old,"preferenceStatus").equals("HEALTHY")&&boundaries.size()>=3&&boundaries.size()<=32,"Bounded real native load/save evidence and available preferences required");
        JsonObject head=null,loaded=null,saved=null;
        long previous=-1;
        for(var item:boundaries){var row=item.getAsJsonObject();long at=integer(row,"observation");need(at>previous,"No reordered/replayed native boundary observations");previous=at;
            if(integer(row,"body")==integer(current,"body")&&text(row,"boundary").equals("load_head")){need(head==null,"Unique original new-body load required");head=row;}
            if(integer(row,"body")==integer(current,"body")&&text(row,"boundary").equals("load_return")){need(loaded==null,"Unique original new-body load return required");loaded=row;}
        }
        need(head!=null&&loaded!=null&&integer(head,"observation")<integer(loaded,"observation")&&integer(loaded,"observation")<integer(current,"observation")
                &&integer(head,"native_tick")==integer(loaded,"native_tick")&&integer(head,"player_tick")==0&&integer(loaded,"player_tick")==0,"Same exact actual new-body native load pair required");
        for(var item:boundaries){var row=item.getAsJsonObject();if(integer(row,"body")==integer(old,"body")&&text(row,"boundary").equals("save_return")
                &&integer(row,"observation")>integer(old,"observation")&&integer(row,"observation")<integer(head,"observation"))saved=row;}
        need(saved!=null,"Actual old-body final save after immutable logout snapshot required");
        need(integer(saved,"native_tick")>=integer(old,"nativeTick")&&integer(saved,"player_tick")>=integer(old,"playerTick"),"Original old-body save cannot precede logout baseline");
        var tag=nativeTag(saved,owner);var input=nativeTag(head,owner);var output=nativeTag(loaded,owner);
        need(text(saved,"original_native_tag_snbt").equals(text(head,"original_native_tag_snbt"))&&text(head,"original_native_tag_snbt").equals(text(loaded,"original_native_tag_snbt"))
                &&tag.equals(input)&&input.equals(output)&&(text(tag,"learned").equals(from)||text(tag,"learned").equals(to)),"EXACT complete original saved tag must be supplied unchanged to actual native load with the original raw skills");
        for(var pair:List.of(new String[]{"level","Level"},new String[]{"job","JOB"},new String[]{"points","SkillPoints"}))need(number(old,pair[0])==number(tag,pair[1]),"Original saved native progression must equal immutable logout snapshot");
        actualBoundary(saved,old,tag,"save_return",true);actualBoundary(head,current,input,"load_head",false);actualBoundary(loaded,current,output,"load_return",false);
        boolean formattedBeforeSave=text(tag,"learned").equals(to);
        var before=formattedBeforeSave?formatter(oldFormatting,old,from,to,integer(old,"observation"),integer(saved,"observation")):null;
        var after=formatter(newFormatting,current,from,to,integer(loaded,"observation"),integer(current,"observation"));
        need((before==null||integer(before.getAsJsonObject("after"),"nativeTick")<=integer(saved,"native_tick")&&integer(before.getAsJsonObject("after"),"playerTick")<=integer(saved,"player_tick"))
                &&integer(after.getAsJsonObject("after"),"nativeTick")<=integer(current,"nativeTick")&&integer(after.getAsJsonObject("after"),"playerTick")<=integer(current,"playerTick"),"Original formatter cannot claim a future body clock");
        result.addProperty("mode",formattedBeforeSave?"original_saved_load_tag_and_owned_formatter":"original_saved_raw_then_owned_formatter");result.addProperty("saved_observation",integer(saved,"observation"));result.addProperty("load_head_observation",integer(head,"observation"));result.addProperty("load_return_observation",integer(loaded,"observation"));
        result.addProperty("old_formatter_after",before==null?-1:integer(before.getAsJsonObject("after"),"observation"));result.addProperty("new_formatter_after",integer(after.getAsJsonObject("after"),"observation"));result.add("original_tag",tag);
        try{result.addProperty("original_snbt_sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text(saved,"original_native_tag_snbt").getBytes(StandardCharsets.UTF_8))));}catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
        return result;
    }
}

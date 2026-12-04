package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.solocraft.entity.HunterEntity;

/** Observes existing production calls only; never re-runs an admission or collection predicate. */
public final class NpcCoreCollectionObservation implements AutoCloseable {
    private static final int SAMPLE_LIMIT=16,CALL_LIMIT=32,BYTE_LIMIT=65_536;
    private static NpcCoreCollectionObservation current;
    private final HunterEntity hunter;
    private final ItemEntity drop;
    private final UUID finder;
    private final Thread thread=Thread.currentThread();
    private final List<Map<String,Object>> first=new ArrayList<>();
    private final Map<String,Long> counts=new LinkedHashMap<>();
    private Map<String,Object> row,last;
    private List<Map<String,Object>> calls;
    private long hooks,ticks,droppedCalls,errors;
    private boolean closed,collected;
    private NpcCoreCollectionObservation(HunterEntity hunter,ItemEntity drop,UUID finder){
        this.hunter=hunter;this.drop=drop;this.finder=finder;
    }
    public static NpcCoreCollectionObservation watch(HunterEntity hunter,ItemEntity drop,UUID finder){
        var observation=new NpcCoreCollectionObservation(hunter,drop,finder);
        if(current==null)current=observation;else observation.errors++;
        return observation;
    }
    private static NpcCoreCollectionObservation active(){
        var value=current;
        return value!=null&&!value.closed&&!value.collected&&value.thread==Thread.currentThread()?value:null;
    }
    public static void hook(Entity entity){var value=active();if(value!=null&&value.hunter==entity)value.hooks++;}
    public static void begin(HunterEntity hunter){
        var value=active();if(value==null||value.hunter!=hunter)return;
        try{
            value.ticks++;value.row=new LinkedHashMap<>();value.calls=new ArrayList<>();
            value.row.put("native_tick",hunter.tickCount);value.row.put("game_time",hunter.level().getGameTime());
            value.row.put("body_position",position(hunter));value.row.put("drop_position",position(value.drop));
            value.row.put("drop_age",value.drop.tickCount);value.row.put("drop_removed",value.drop.isRemoved());
            var tags=hunter.getPersistentData();
            value.row.put("managed_presence",tags.getBoolean("hs_managed_presence"));
            value.row.put("raid_helper",tags.getBoolean("hs_raid_helper"));value.row.put("support_helper",tags.getBoolean("hs_support_helper"));
            String profile=tags.getString("hs_profile_id");value.row.put("profile_tag",profile.substring(0,Math.min(profile.length(),128)));
            value.row.put("calls",value.calls);
        }catch(Throwable failure){value.errors++;value.row=null;value.calls=null;}
    }
    public static void value(String name,Object result){
        var value=active();if(value==null||value.row==null)return;
        try{
            String outcome=result==null?"null":result instanceof Boolean?result.toString():"value";
            value.counts.merge(name+":"+outcome,1L,Long::sum);
            if(value.calls.size()<CALL_LIMIT){var call=new LinkedHashMap<String,Object>();call.put("call",name);call.put("result",result);value.calls.add(call);}
            else value.droppedCalls++;
        }catch(Throwable failure){value.errors++;}
    }
    public static void profile(SocietyHunterProfile profile){
        try{value("profileFor",profile==null||profile.hunterId==null?null:profile.hunterId.toString());}
        catch(Throwable failure){error();}
    }
    public static void target(LivingEntity target){
        try{value("getTarget",target==null?null:Map.of("id",target.getStringUUID(),"alive",target.isAlive(),
            "removed",target.isRemoved(),"type",target.getType().toString(),"position",position(target)));}
        catch(Throwable failure){error();}
    }
    public static void owner(HunterEntity hunter,ItemEntity drop,UUID owner){
        var value=active();if(value!=null&&value.hunter==hunter&&value.drop==drop)value("npcCoreOwner",owner==null?null:owner.toString());
    }
    public static void admission(HunterEntity hunter,String branch,boolean accepted){
        var value=active();if(value!=null&&value.hunter==hunter)value(branch,accepted);
    }
    public static void end(HunterEntity hunter){
        var value=active();if(value==null||value.hunter!=hunter||value.row==null)return;
        try{
            value.last=value.row;if(value.first.size()<SAMPLE_LIMIT-1)value.first.add(value.row);
            value.collected=value.calls.stream().anyMatch(call->"collectCore".equals(call.get("call"))&&Boolean.TRUE.equals(call.get("result")));
        }catch(Throwable failure){value.errors++;}
        finally{value.row=null;value.calls=null;}
    }
    private static List<Double> position(Entity entity){return List.of(entity.getX(),entity.getY(),entity.getZ());}
    private static void error(){var value=active();if(value!=null)value.errors++;}
    @Override public void close(){
        if(closed)return;closed=true;if(current==this)current=null;
        try{
            var samples=new ArrayList<>(first);if(last!=null&&(samples.isEmpty()||samples.getLast()!=last))samples.add(last);
            var document=new LinkedHashMap<String,Object>();document.put("schema",1);document.put("body",hunter.getStringUUID());
            document.put("original_drop",drop.getStringUUID());document.put("finder",finder.toString());
            document.put("source_commit",System.getenv("GITHUB_SHA")==null?"local":System.getenv("GITHUB_SHA"));
            document.put("scope","original-native-npc-aegis-phase0-collection");
            document.put("sample_limit",SAMPLE_LIMIT);document.put("calls_per_sample_limit",CALL_LIMIT);document.put("byte_limit",BYTE_LIMIT);
            document.put("native_post_hook_calls",hooks);document.put("original_escrow_tick_calls",ticks);document.put("call_counts",counts);
            document.put("dropped_call_rows",droppedCalls);document.put("observation_errors",errors);document.put("collected",collected);
            document.put("samples",samples);int removed=0;var gson=new GsonBuilder().setPrettyPrinting().create();String json;
            do{document.put("file_samples_dropped",removed);json=gson.toJson(document);
                if(json.getBytes(StandardCharsets.UTF_8).length+1<=BYTE_LIMIT)break;
                if(samples.isEmpty())throw new IllegalStateException("Bounded collection observation exceeded its byte limit");
                samples.removeFirst();removed++;
            }while(true);
            Files.writeString(Path.of("npc-core-collection-observation.json"),json+"\n");
            LogUtils.getLogger().info("HG_NPC_CORE_COLLECTION_OBSERVATION {}",json);
        }catch(Throwable failure){LogUtils.getLogger().warn("HG_NPC_CORE_COLLECTION_OBSERVATION_UNAVAILABLE cause={}",failure.getClass().getName());}
    }
}

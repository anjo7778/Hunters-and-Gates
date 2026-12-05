package com.huntersandgates.test;

import com.google.gson.Gson;
import com.huntersandgates.families.gate_of_babylon.TreasuryAllocation;
import com.huntersandgates.families.gate_of_babylon.TreasuryController;
import com.huntersandgates.test.extensions.FamilyGameTestProbe.Context;
import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Test-only observation of one original Rain cast; never calls an admission, hit or retirement operation. */
public final class TreasuryRainObservation implements AutoCloseable {
    private static final int MAX_BYTES=64*1024,FIRST_ROWS=16,LAST_ROWS=48;
    private static final Map<TreasuryController,TreasuryRainObservation> ACTIVE=new IdentityHashMap<>();
    private final Context context;
    private final long started;
    private final float initialHealth;
    private final List<Map<String,Object>> first=new ArrayList<>();
    private final ArrayDeque<Map<String,Object>> last=new ArrayDeque<>();
    private final Map<String,Integer> counts=new LinkedHashMap<>();
    private final Map<TreasuryAllocation.Channel,Integer> channels=new IdentityHashMap<>();
    private final Consumer<LivingIncomingDamageEvent> incoming=this::incoming;
    private final Consumer<LivingDamageEvent.Pre> pre=this::pre;
    private final Consumer<LivingDamageEvent.Post> post=this::post;
    private TreasuryController controller;
    private boolean incomingRegistered,preRegistered,postRegistered,closed;
    private int eventsSeen,errors;
    private long hitCalls,activeHit;

    private TreasuryRainObservation(Context context){
        this.context=context;started=context.helper().getLevel().getGameTime();initialHealth=context.target().getHealth();
    }
    public static TreasuryRainObservation start(Context context){
        var value=new TreasuryRainObservation(context);
        try{
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,value.incoming);value.incomingRegistered=true;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Pre.class,value.pre);value.preRegistered=true;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,value.post);value.postRegistered=true;
        }catch(RuntimeException|LinkageError failure){value.errors++;}
        return value;
    }
    public void controller(TreasuryController actual){
        try{
            if(closed||actual==null||controller!=null&&controller!=actual){errors++;return;}
            controller=actual;ACTIVE.put(actual,this);
        }catch(RuntimeException|LinkageError failure){errors++;}
    }
    public record HitCall(TreasuryRainObservation observation,long id,long previous){}
    public static HitCall beginHit(TreasuryController controller,LivingEntity target,double damage){
        var value=ACTIVE.get(controller);if(value==null||value.closed)return null;
        var call=new HitCall(value,++value.hitCalls,value.activeHit);value.activeHit=call.id();
        try{var row=value.row("hit_enter");row.put("requested_damage",damage);row.put("passed_target",target.getStringUUID());
            row.put("passed_target_is_original",target==value.context.target());value.retain(row);
        }catch(RuntimeException|LinkageError failure){value.errors++;}
        return call;
    }
    public static void endHit(HitCall call,boolean returned,boolean result){
        if(call==null)return;var value=call.observation();
        try{var row=value.row("hit_return");row.put("original_call_returned",returned);row.put("original_result",returned?result:null);value.retain(row);
        }catch(RuntimeException|LinkageError failure){value.errors++;}
        finally{value.activeHit=call.previous();}
    }
    public static void retired(TreasuryController controller,TreasuryAllocation.Channel channel,int site,boolean result){
        var value=ACTIVE.get(controller);if(value==null||value.closed)return;
        try{
            Integer id=value.channels.get(channel);
            if(id==null){if(value.channels.size()>=64){value.errors++;return;}id=value.channels.size()+1;value.channels.put(channel,id);}
            var row=value.row("retire_site_"+site);row.put("channel_observation_id",id);
            row.put("channel_id_scope","Identity of the original channel, numbered on its first observed retirement call; not its allocation index.");
            row.put("retire_site",site);row.put("branch",branch(site));row.put("original_result",result);
            row.put("role_after_original_call",channel.role().name());value.retain(row);
        }catch(RuntimeException|LinkageError failure){value.errors++;}
    }
    public static void discarded(TreasuryController controller,boolean returned){
        var value=ACTIVE.get(controller);if(value==null||value.closed)return;
        try{var row=value.row("discard_all_channels_retired");row.put("original_call_returned",returned);value.retain(row);
        }catch(RuntimeException|LinkageError failure){value.errors++;}
    }
    private static String branch(int site){return switch(site){
        case 0->"opening_launchable_scan_node_not_clear";
        case 1->"paid_opening_node_not_clear";
        case 2->"moving_aperture_node_not_clear_or_segment_blocked";
        case 3->"pinning_lifetime_exceeded";
        case 4->"flight_target_missing_invalid_or_lifetime_exceeded_non_dominion";
        case 5->"flight_segment_blocked_or_end_not_clear";
        case 6->"accepted_hit_without_pin_or_dominion_recall";
        case 7->"rejected_hit_without_dominion_recall";
        default->"unrecognized_site";
    };}
    private void incoming(LivingIncomingDamageEvent event){
        if(closed||event.getEntity()!=context.target())return;
        try{var row=damage("incoming_lowest",event.getSource());row.put("original_amount",event.getOriginalAmount());
            row.put("amount",event.getAmount());row.put("cancelled",event.isCanceled());
            row.put("post_attack_iframes",event.getContainer().getPostAttackInvulnerabilityTicks());retain(row);
        }catch(RuntimeException|LinkageError failure){errors++;}
    }
    private void pre(LivingDamageEvent.Pre event){
        if(closed||event.getEntity()!=context.target())return;
        try{var row=damage("pre_lowest",event.getSource());row.put("new_damage",event.getNewDamage());retain(row);
        }catch(RuntimeException|LinkageError failure){errors++;}
    }
    private void post(LivingDamageEvent.Post event){
        if(closed||event.getEntity()!=context.target())return;
        try{var row=damage("post_lowest",event.getSource());row.put("original_damage",event.getOriginalDamage());
            row.put("new_damage",event.getNewDamage());row.put("post_attack_iframes",event.getPostAttackInvulnerabilityTicks());retain(row);
        }catch(RuntimeException|LinkageError failure){errors++;}
    }
    private Map<String,Object> damage(String point,DamageSource source){
        var row=row(point);var owner=source.getEntity();var direct=source.getDirectEntity();
        row.put("damage_type",source.typeHolder().unwrapKey().map(key->key.location().toString()).orElse("unregistered"));
        row.put("bypasses_cooldown",source.is(DamageTypeTags.BYPASSES_COOLDOWN));
        row.put("source_owner",identity(owner));row.put("source_owner_is_original_actor",owner==context.actor());
        row.put("direct_entity",identity(direct));row.put("direct_entity_is_original_actor",direct==context.actor());return row;
    }
    private Map<String,Object> row(String point){
        eventsSeen++;counts.merge(point,1,Integer::sum);var row=new LinkedHashMap<String,Object>();
        row.put("sequence",eventsSeen);row.put("point",point);row.put("native_game_time",context.helper().getLevel().getGameTime());
        row.put("elapsed_ticks",context.helper().getLevel().getGameTime()-started);row.put("active_original_hit_call",activeHit);
        row.put("actor_position",coordinates(context.actor().position()));row.put("target_position",coordinates(context.target().position()));
        row.put("target_health",context.target().getHealth());row.put("target_absorption",context.target().getAbsorptionAmount());
        row.put("target_iframes",context.target().invulnerableTime);row.put("controller_present",controller!=null);
        if(controller!=null){row.put("controller",controller.getStringUUID());row.put("controller_age",controller.controllerAge());
            row.put("controller_hits",controller.hits());row.put("controller_removed",controller.isRemoved());}
        return row;
    }
    private static Map<String,Object> identity(Entity entity){
        if(entity==null)return Map.of("present",false);
        return Map.of("present",true,"uuid",entity.getStringUUID(),"type",BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
    }
    private static List<Double> coordinates(Vec3 point){return List.of(point.x,point.y,point.z);}
    private void retain(Map<String,Object> row){
        if(first.size()<FIRST_ROWS)first.add(row);else{if(last.size()==LAST_ROWS)last.removeFirst();last.addLast(row);}
    }
    @Override public void close(){
        if(closed)return;closed=true;if(controller!=null)ACTIVE.remove(controller,this);
        try{if(incomingRegistered)NeoForge.EVENT_BUS.unregister(incoming);}catch(RuntimeException|LinkageError failure){errors++;}
        try{if(preRegistered)NeoForge.EVENT_BUS.unregister(pre);}catch(RuntimeException|LinkageError failure){errors++;}
        try{if(postRegistered)NeoForge.EVENT_BUS.unregister(post);}catch(RuntimeException|LinkageError failure){errors++;}
        try{
            var result=new LinkedHashMap<String,Object>();result.put("schema",1);result.put("kind","native_treasury_rain_observation");
            result.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));result.put("ability",context.ability().id());
            result.put("scope","Original Rain target damage and single-delegation controller calls; no replayed guards, lease queries, movement or native actions.");
            result.put("actor",context.actor().getStringUUID());result.put("target",context.target().getStringUUID());
            result.put("controller",controller==null?null:controller.getStringUUID());result.put("start_native_game_time",started);
            result.put("end_native_game_time",context.helper().getLevel().getGameTime());result.put("observation_limit",85);
            result.put("first_row_limit",FIRST_ROWS);result.put("last_row_limit",LAST_ROWS);result.put("events_seen",eventsSeen);
            result.put("actual_call_counts",counts);result.put("original_hit_calls",hitCalls);result.put("observer_errors",errors);
            result.put("initial_target_health",initialHealth);result.put("final_target_health",context.target().getHealth());
            result.put("final_controller_hits",controller==null?null:controller.hits());
            result.put("final_controller_age",controller==null?null:controller.controllerAge());
            result.put("final_controller_removed",controller==null?null:controller.isRemoved());
            result.put("final_controller_removal_reason",controller==null?null:String.valueOf(controller.getRemovalReason()));
            result.put("branch_sites",List.of(branch(0),branch(1),branch(2),branch(3),branch(4),branch(5),branch(6),branch(7)));
            byte[] bytes;
            while(true){
                var rows=new ArrayList<>(first);rows.addAll(last);result.put("events",rows);result.put("retained_events",rows.size());
                result.put("dropped_events",eventsSeen-rows.size());bytes=(new Gson().toJson(result)+"\n").getBytes(StandardCharsets.UTF_8);
                if(bytes.length<=MAX_BYTES)break;
                if(!last.isEmpty())last.removeFirst();else if(!first.isEmpty())first.remove(first.size()-1);
                else throw new IllegalStateException("Bounded Rain metadata exceeds byte limit");
            }
            String folder=Path.of("").toAbsolutePath().normalize().getFileName().toString();
            String profile=switch(folder){case "gametest-world"->"full";case "gametest-without-society"->"without-society";default->"other";};
            Path output=Path.of("..","modern-native-evidence",profile+"-treasury-npc-rain-observation.json");
            Files.createDirectories(output.getParent());Files.write(output,bytes);
            LogUtils.getLogger().warn("HG_NATIVE_TREASURY_RAIN_OBSERVATION {}",new String(bytes,StandardCharsets.UTF_8).stripTrailing());
        }catch(java.io.IOException|RuntimeException|LinkageError failure){
            LogUtils.getLogger().warn("HG_NATIVE_TREASURY_RAIN_OBSERVATION_UNAVAILABLE reason={}",failure.getClass().getSimpleName());
        }
    }
}

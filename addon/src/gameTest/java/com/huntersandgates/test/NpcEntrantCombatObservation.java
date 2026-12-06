package com.huntersandgates.test;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Read-only evidence of the existing entrant's ordinary post-boss attacks. */
final class NpcEntrantCombatObservation implements AutoCloseable {
    static final int BYTE_LIMIT=32*1024,ROW_LIMIT=16;
    private final ServerPlayer player;
    private final Thread thread=Thread.currentThread();
    private final Map<String,Object> context;
    private final List<Map<String,Object>> first=new ArrayList<>();
    private final Map<String,Long> waits=new LinkedHashMap<>();
    private final Consumer<LivingIncomingDamageEvent> incoming=this::incoming;
    private final Consumer<LivingDamageEvent.Post> post=this::post;
    private Map<String,Object> initial,row,last,firstIneligible,lastIneligible;
    private LivingEntity target;
    private long attempts,hits,incomingEvents,cancelledIncoming,playerDamageEvents,moves,errors,ineligibleTargets;
    private long shortestCadence=Long.MAX_VALUE,firstAttackTick=-1,lastObservedAttackTick=-1;
    private long fullyChargedAttempts,invalidChargeAttempts,nonIncreasingTickAttempts,tickMismatches,intervalMismatches;
    private double minimumNativeCharge=Double.POSITIVE_INFINITY,maximumNativeCharge=Double.NEGATIVE_INFINITY;
    private double outgoingDamage,playerDamage,largestStep;
    private long rowHits;private double rowDamage;
    private boolean closed;

    private NpcEntrantCombatObservation(ServerPlayer player,Map<String,Object> context){this.player=player;this.context=context;}
    static NpcEntrantCombatObservation watch(ServerPlayer player,Map<String,Object> context){
        var value=new NpcEntrantCombatObservation(player,Map.copyOf(context));
        try{
            value.initial=value.playerFacts();
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,value.incoming);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,value.post);
        }catch(Throwable failure){value.errors++;}
        return value;
    }
    private boolean active(){return !closed&&Thread.currentThread()==thread;}
    void waiting(String reason){if(active())waits.merge(reason,1L,Long::sum);}
    void moved(double distance){if(active()){moves++;largestStep=Math.max(largestStep,distance);}}
    void ineligible(Map<String,Object> facts){
        if(!active())return;
        try{ineligibleTargets++;var copy=new LinkedHashMap<String,Object>(facts);copy.put("game_time",player.level().getGameTime());
            if(firstIneligible==null)firstIneligible=copy;lastIneligible=copy;
        }catch(Throwable failure){errors++;}
    }
    void begin(LivingEntity target,long elapsed,long sincePrevious,float nativeCharge,long admittedTick,
            Map<String,Object> guard,boolean coreClear){
        if(!active())return;
        this.target=target;attempts++;rowHits=0;rowDamage=0;
        try{
            long observedTick=player.level().getGameTime();
            if(admittedTick!=observedTick)tickMismatches++;
            long actualInterval=lastObservedAttackTick<0?-1:observedTick-lastObservedAttackTick;
            if(sincePrevious!=actualInterval)intervalMismatches++;
            if(lastObservedAttackTick>=0){
                shortestCadence=Math.min(shortestCadence,actualInterval);
                if(actualInterval<=0)nonIncreasingTickAttempts++;
            }
            if(firstAttackTick<0)firstAttackTick=observedTick;
            lastObservedAttackTick=observedTick;
            if(Float.isFinite(nativeCharge)){
                minimumNativeCharge=Math.min(minimumNativeCharge,nativeCharge);
                maximumNativeCharge=Math.max(maximumNativeCharge,nativeCharge);
                if(nativeCharge>=1)fullyChargedAttempts++;else invalidChargeAttempts++;
            }else invalidChargeAttempts++;
            row=new LinkedHashMap<>();row.put("attempt",attempts);row.put("game_time",observedTick);
            row.put("admitted_game_time",admittedTick);row.put("admitted_native_attack_strength",nativeCharge);
            row.put("custody_elapsed_ticks",elapsed);row.put("ticks_since_previous_attempt",sincePrevious);
            row.put("player_before",playerFacts());row.put("target",target.getStringUUID());
            row.put("target_type",BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());row.put("native_target_guard",guard);
            row.put("target_position",position(target));row.put("target_health_before",target.getHealth());
            row.put("target_invulnerable_ticks_before",target.invulnerableTime);
            row.put("core_horizontal_clear",coreClear);
            row.put("native_reach",player.canInteractWithEntity(target,0));row.put("line_of_sight",player.hasLineOfSight(target));
        }catch(Throwable failure){errors++;}
    }
    void end(){
        if(!active())return;
        try{if(row!=null){
            row.put("player_after",playerFacts());row.put("target_health_after",target.getHealth());
            row.put("native_player_attack_post_events",rowHits);row.put("native_player_attack_damage",rowDamage);
            last=row;if(first.size()<ROW_LIMIT-1)first.add(row);
        }}catch(Throwable failure){errors++;}finally{target=null;row=null;}
    }
    private void incoming(LivingIncomingDamageEvent event){
        if(!active()||event.getEntity()!=player)return;
        try{incomingEvents++;if(event.isCanceled())cancelledIncoming++;}catch(Throwable failure){errors++;}
        // Observe existing survival behavior; never cancel or alter damage.
    }
    private void post(LivingDamageEvent.Post event){
        if(!active())return;
        try{
            if(event.getEntity()==player){playerDamageEvents++;playerDamage+=event.getNewDamage();}
            if(target!=null&&event.getEntity()==target&&event.getSource().getEntity()==player
                    &&event.getSource().getDirectEntity()==player&&event.getSource().is(DamageTypes.PLAYER_ATTACK)){
                hits++;rowHits++;outgoingDamage+=event.getNewDamage();rowDamage+=event.getNewDamage();
            }
        }catch(Throwable failure){errors++;}
    }
    private Map<String,Object> playerFacts(){
        var facts=new LinkedHashMap<String,Object>();facts.put("position",position(player));facts.put("health",player.getHealth());
        facts.put("maximum_health",player.getMaxHealth());facts.put("invulnerable_ability",player.getAbilities().invulnerable);
        facts.put("creative",player.isCreative());facts.put("spectator",player.isSpectator());
        facts.put("attack_damage",player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        facts.put("attack_speed",player.getAttributeValue(Attributes.ATTACK_SPEED));facts.put("interaction_range",player.entityInteractionRange());
        facts.put("attack_strength",player.getAttackStrengthScale(.5F));
        facts.put("main_hand",item(player.getMainHandItem()));facts.put("off_hand",item(player.getOffhandItem()));return facts;
    }
    private static Map<String,Object> item(ItemStack value){return Map.of("item",BuiltInRegistries.ITEM.getKey(value.getItem()).toString(),
        "count",value.getCount(),"damage",value.getDamageValue(),"maximum_damage",value.getMaxDamage());}
    private static List<Double> position(Entity value){return List.of(value.getX(),value.getY(),value.getZ());}
    @Override public void close(){
        if(closed)return;closed=true;
        for(Object listener:List.of(incoming,post))try{NeoForge.EVENT_BUS.unregister(listener);}catch(Throwable failure){errors++;}
        try{
            var rows=new ArrayList<>(first);if(last!=null&&(rows.isEmpty()||rows.getLast()!=last))rows.add(last);
            var data=new LinkedHashMap<String,Object>(context);data.put("schema",1);
            data.put("scope","original_native_entrant_post_boss_assistance");
            data.put("source_commit",System.getenv().getOrDefault("EXACT_SOURCE",System.getenv().getOrDefault("GITHUB_SHA","local")));
            data.put("full_acceptance",false);data.put("autonomous_npc_raid_claim",false);
            data.put("byte_limit",BYTE_LIMIT);data.put("row_limit",ROW_LIMIT);
            data.put("attack_cadence_policy","native_full_charge_once_per_server_tick");
            data.put("fixture_minimum_attack_interval_ticks",1);
            data.put("fully_charged_attempts",fullyChargedAttempts);data.put("invalid_native_charge_attempts",invalidChargeAttempts);
            data.put("non_increasing_native_tick_attempts",nonIncreasingTickAttempts);
            data.put("admitted_tick_mismatches",tickMismatches);data.put("previous_interval_mismatches",intervalMismatches);
            data.put("first_attack_game_time",firstAttackTick);data.put("last_attack_game_time",lastObservedAttackTick);
            data.put("minimum_admitted_native_charge",attempts==0?null:minimumNativeCharge);
            data.put("maximum_admitted_native_charge",attempts==0?null:maximumNativeCharge);
            data.put("initial_player",initial);data.put("final_player",playerFacts());data.put("attempts",attempts);
            data.put("native_player_attack_post_events",hits);data.put("native_player_attack_damage",outgoingDamage);
            data.put("player_incoming_events",incomingEvents);data.put("player_incoming_cancelled_observed",cancelledIncoming);
            data.put("player_damage_post_events",playerDamageEvents);data.put("player_damage",playerDamage);
            data.put("player_only_steps",moves);data.put("maximum_player_only_step",largestStep);data.put("wait_counts",waits);
            data.put("minimum_observed_attack_interval",shortestCadence==Long.MAX_VALUE?-1:shortestCadence);
            data.put("ineligible_current_target_observations",ineligibleTargets);
            data.put("first_ineligible_current_target",firstIneligible);data.put("last_ineligible_current_target",lastIneligible);
            data.put("observation_errors",errors);data.put("rows",rows);int removed=0;byte[] bytes;
            do{data.put("file_rows_dropped",removed);data.put("rows_omitted_by_cap",Math.max(0,attempts-rows.size()));
                bytes=(new Gson().toJson(data)+"\n").getBytes(StandardCharsets.UTF_8);
                if(bytes.length<=BYTE_LIMIT)break;
                if(rows.size()<=1)throw new IllegalStateException("Bounded entrant observation exceeds its byte limit");
                rows.removeFirst();removed++;
            }while(true);
            Files.write(Path.of("npc-entrant-combat-observation.json"),bytes);
            LogUtils.getLogger().info("HG_NPC_ENTRANT_COMBAT_OBSERVATION attempts={} native_hits={} damage={} errors={}",attempts,hits,outgoingDamage,errors);
        }catch(Throwable failure){LogUtils.getLogger().warn("HG_NPC_ENTRANT_COMBAT_OBSERVATION_UNAVAILABLE cause={}",failure.getClass().getName());}
    }
}

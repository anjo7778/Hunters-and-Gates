package com.huntersandgates.families.sans.gametest;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Bounded observations of original room decisions; no native readiness, animation or attack operation is replayed. */
final class FirstTrialArsenalObservation implements AutoCloseable {
    private static final int BYTE_LIMIT=64*1024,FIRST=16,LAST=48;
    private final GameTestHelper helper;
    private final ServerPlayer player;
    private final List<Mob> originals;
    private final long started;
    private final int dependencies;
    private final List<Map<String,Object>> first=new ArrayList<>();
    private final Deque<Map<String,Object>> last=new ArrayDeque<>();
    private final Map<String,Integer> counts=new LinkedHashMap<>();
    private final Consumer<LivingIncomingDamageEvent> incoming=this::incoming;
    private final Consumer<LivingDamageEvent.Post> post=this::post;
    private boolean incomingRegistered,postRegistered,closed;
    private int events,errors,callbacks,readyCallbacks,ownerWaitCallbacks,mobWaitCallbacks;
    private int switchCalls,switchReady,comboCalls,comboAccepted,incomingEvents,cancelledIncoming,postEvents;
    private double acceptedDamage;
    private Map<String,Object> firstCallback,firstReady,firstPost,lastPost;
    private String lastStatus="before original readiness callback";
    private ServerPlayerPatch lastPatch;

    private FirstTrialArsenalObservation(GameTestHelper helper,ServerPlayer player,Collection<Mob> originals,long started,int dependencies){
        this.helper=helper;this.player=player;this.originals=List.copyOf(originals);this.started=started;this.dependencies=dependencies;
    }
    static FirstTrialArsenalObservation start(GameTestHelper helper,ServerPlayer player,Collection<Mob> originals,long started,int dependencies){
        var value=new FirstTrialArsenalObservation(helper,player,originals,started,dependencies);
        try{
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,value.incoming);value.incomingRegistered=true;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,value.post);value.postRegistered=true;
        }catch(RuntimeException|LinkageError failure){value.errors++;}
        return value;
    }
    void readiness(boolean ownerTicking,Boolean actualAnyZeroTickMob,String status){
        if(closed)return;
        try{
            callbacks++;lastStatus=bounded(status);
            boolean ready=ownerTicking&&Boolean.FALSE.equals(actualAnyZeroTickMob);
            if(ready)readyCallbacks++;else if(!ownerTicking)ownerWaitCallbacks++;else mobWaitCallbacks++;
            var row=row("original_readiness");row.put("callback",callbacks);row.put("actual_owner_ticking",ownerTicking);
            row.put("original_mob_stream_evaluated",actualAnyZeroTickMob!=null);
            row.put("actual_any_zero_tick_mob",actualAnyZeroTickMob);row.put("original_ready",ready);
            if(firstCallback==null)firstCallback=new LinkedHashMap<>(row);
            if(ready&&firstReady==null)firstReady=new LinkedHashMap<>(row);retain(row);
        }catch(RuntimeException|LinkageError failure){errors++;}
    }
    void switchWindow(Mob target,ServerPlayerPatch patch,boolean actualResult){
        if(closed)return;
        try{switchCalls++;if(actualResult)switchReady++;lastPatch=patch;
            var row=row("original_switch_window_return");row.put("actual_result",actualResult);target(row,target);
            row.put("cached_native_state_after_original_call",nativeState(patch));retain(row);
        }catch(RuntimeException|LinkageError failure){errors++;}
    }
    void comboRequest(Mob target,ServerPlayerPatch patch,boolean actualResult){
        if(closed)return;
        try{comboCalls++;if(actualResult)comboAccepted++;lastPatch=patch;
            var row=row("original_combo_request_return");row.put("actual_result",actualResult);target(row,target);
            row.put("cached_native_state_after_original_call",nativeState(patch));retain(row);
        }catch(RuntimeException|LinkageError failure){errors++;}
    }
    private void incoming(LivingIncomingDamageEvent event){
        if(closed||originals.stream().noneMatch(m->m==event.getEntity()))return;
        try{incomingEvents++;if(event.isCanceled())cancelledIncoming++;
            var row=damage("original_duelist_incoming",event.getEntity(),event.getSource());
            row.put("original_amount",event.getOriginalAmount());row.put("amount",event.getAmount());row.put("cancelled",event.isCanceled());retain(row);
        }catch(RuntimeException|LinkageError failure){errors++;}
    }
    private void post(LivingDamageEvent.Post event){
        if(closed||originals.stream().noneMatch(m->m==event.getEntity()))return;
        try{postEvents++;acceptedDamage+=event.getNewDamage();
            var row=damage("original_duelist_post",event.getEntity(),event.getSource());
            row.put("original_damage",event.getOriginalDamage());row.put("new_damage",event.getNewDamage());
            if(firstPost==null)firstPost=new LinkedHashMap<>(row);lastPost=new LinkedHashMap<>(row);retain(row);
        }catch(RuntimeException|LinkageError failure){errors++;}
    }
    private Map<String,Object> damage(String point,Entity target,DamageSource source){
        var row=row(point);row.put("damaged_original_body",target.getStringUUID());
        row.put("damage_type",source.typeHolder().unwrapKey().map(k->k.location().toString()).orElse("unregistered"));
        row.put("source_owner",identity(source.getEntity()));row.put("source_owner_is_original_player",source.getEntity()==player);
        row.put("direct_entity",identity(source.getDirectEntity()));row.put("direct_entity_is_original_player",source.getDirectEntity()==player);
        return row;
    }
    private void target(Map<String,Object> row,Mob target){
        row.put("passed_target",target.getStringUUID());row.put("passed_target_is_original",originals.stream().anyMatch(m->m==target));
    }
    private Map<String,Object> row(String point){
        events++;counts.merge(point,1,Integer::sum);var row=new LinkedHashMap<String,Object>();
        row.put("sequence",events);row.put("point",point);row.put("game_test_tick",helper.getTick());
        row.put("native_game_time",player.level().getGameTime());row.put("native_elapsed_ticks",player.level().getGameTime()-started);
        row.put("last_existing_status_read",lastStatus);row.put("original_combo_requests_so_far",comboCalls);
        row.put("player",body(player));row.put("duelists",originals.stream().limit(4).map(FirstTrialArsenalObservation::body).toList());return row;
    }
    private static Map<String,Object> body(Entity entity){
        var row=new LinkedHashMap<String,Object>();row.put("uuid",entity.getStringUUID());row.put("entity_id",entity.getId());
        row.put("type",BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());row.put("ticks",entity.tickCount);
        row.put("dimension",entity.level().dimension().location().toString());
        row.put("position",List.of(entity.getX(),entity.getY(),entity.getZ()));row.put("removed",entity.isRemoved());
        row.put("removal_reason",String.valueOf(entity.getRemovalReason()));
        if(entity instanceof net.minecraft.world.entity.LivingEntity living){
            row.put("health",living.getHealth());row.put("maximum_health",living.getMaxHealth());row.put("alive",living.isAlive());
            row.put("iframes",living.invulnerableTime);row.put("hurt_time",living.hurtTime);row.put("death_time",living.deathTime);
        }
        if(entity instanceof Mob mob)row.put("no_ai",mob.isNoAi());
        if(entity.level() instanceof ServerLevel level){
            row.put("exact_loaded",level.getEntity(entity.getUUID())==entity);
            row.put("entities_loaded",level.areEntitiesLoaded(entity.chunkPosition().toLong()));
            row.put("position_entity_ticking_observation",level.isPositionEntityTicking(entity.blockPosition()));
        }
        return row;
    }
    private Map<String,Object> nativeState(ServerPlayerPatch patch){
        if(patch==null)return Map.of("present",false);
        var row=new LinkedHashMap<String,Object>();row.put("present",true);row.put("vanilla_mode",patch.isVanillaMode());
        row.put("stunned",patch.isStunned());row.put("holding",patch.isHoldingAny());
        row.put("player_swinging",player.swinging);row.put("player_using_item",player.isUsingItem());row.put("player_passenger",player.isPassenger());
        var state=patch.getEntityState();row.put("entity_state_present",state!=null);
        if(state!=null){row.put("can_switch_holding_item",state.canSwitchHoldingItem());row.put("attacking",state.attacking());
            row.put("inaction",state.inaction());row.put("hurt",state.hurt());row.put("knock_down",state.knockDown());row.put("can_use_skill",state.canUseSkill());}
        return row;
    }
    private static Map<String,Object> identity(Entity entity){return entity==null?Map.of("present",false):
        Map.of("present",true,"uuid",entity.getStringUUID(),"type",BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());}
    private static String bounded(String value){return value==null?"null":value.substring(0,Math.min(600,value.length()));}
    private void retain(Map<String,Object> row){if(first.size()<FIRST)first.add(row);else{if(last.size()==LAST)last.removeFirst();last.addLast(row);}}
    void close(String status){lastStatus=bounded(status);close();}
    @Override public void close(){
        if(closed)return;closed=true;
        try{if(incomingRegistered)NeoForge.EVENT_BUS.unregister(incoming);}catch(RuntimeException|LinkageError failure){errors++;}
        try{if(postRegistered)NeoForge.EVENT_BUS.unregister(post);}catch(RuntimeException|LinkageError failure){errors++;}
        try{
            String folder=Path.of("").toAbsolutePath().normalize().getFileName().toString();
            String profile=switch(folder){case "gametest-world"->"full";case "gametest-without-society"->"without-society";default->"other";};
            var result=new LinkedHashMap<String,Object>();result.put("schema",1);result.put("kind","native_first_trial_arsenal_observation");
            result.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));
            result.put("native_run_directory",folder);result.put("profile",profile);
            result.put("test","firstTrialArsenalAcceptsTwelveNativeMeleeHitsAndThreeActualGuards");
            result.put("scope","Original room1 readiness and actual native switch/combo returns; no replayed gate, animation update, attack or tick.");
            result.put("full_acceptance",false);result.put("room",1);result.put("advanced",false);
            result.put("original_game_test_timeout",1000);result.put("original_scheduled_failure_delay",990);
            result.put("native_full_dependency_chunks",dependencies);result.put("player",player.getStringUUID());
            result.put("original_duelists",originals.stream().map(Entity::getStringUUID).toList());result.put("original_duelist_count",originals.size());
            result.put("start_native_game_time",started);result.put("end_native_game_time",player.level().getGameTime());
            result.put("readiness_callbacks",callbacks);result.put("ready_callbacks",readyCallbacks);
            result.put("owner_wait_callbacks",ownerWaitCallbacks);result.put("zero_tick_mob_wait_callbacks",mobWaitCallbacks);
            result.put("first_readiness_callback",firstCallback);result.put("first_ready_callback",firstReady);
            result.put("switch_window_calls",switchCalls);result.put("switch_window_ready",switchReady);
            result.put("combo_requests",comboCalls);result.put("combo_accepted",comboAccepted);
            result.put("duelist_incoming_events",incomingEvents);result.put("duelist_cancelled_incoming",cancelledIncoming);
            result.put("duelist_post_events",postEvents);result.put("duelist_accepted_damage",acceptedDamage);
            result.put("first_duelist_post",firstPost);result.put("last_duelist_post",lastPost);
            result.put("last_existing_status_read",lastStatus);result.put("final_player",body(player));
            result.put("final_original_duelists",originals.stream().limit(4).map(FirstTrialArsenalObservation::body).toList());
            result.put("final_cached_native_state",nativeState(lastPatch));result.put("observer_errors",errors);
            result.put("events_seen",events);result.put("event_counts",counts);result.put("first_row_limit",FIRST);result.put("last_row_limit",LAST);
            byte[] bytes;
            while(true){var rows=new ArrayList<>(first);rows.addAll(last);result.put("events",rows);result.put("retained_events",rows.size());
                result.put("dropped_events",events-rows.size());bytes=(new Gson().toJson(result)+"\n").getBytes(StandardCharsets.UTF_8);
                if(bytes.length<=BYTE_LIMIT)break;if(!last.isEmpty())last.removeFirst();else if(!first.isEmpty())first.remove(first.size()-1);
                else throw new IllegalStateException("Bounded room observation metadata exceeds limit");}
            Path output=Path.of("..","modern-native-evidence",profile+"-first-trial-arsenal-observation.json");
            Files.createDirectories(output.getParent());Files.write(output,bytes);
            LogUtils.getLogger().info("HG_FIRST_TRIAL_ARSENAL_OBSERVATION callbacks={} ready={} requests={} accepted={} post={} errors={}",
                callbacks,readyCallbacks,comboCalls,comboAccepted,postEvents,errors);
        }catch(java.io.IOException|RuntimeException|LinkageError failure){
            LogUtils.getLogger().warn("HG_FIRST_TRIAL_ARSENAL_OBSERVATION_UNAVAILABLE reason={}",failure.getClass().getSimpleName());}
    }
}

package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Read-only evidence of the existing entrant's ordinary post-boss attacks. */
final class NpcEntrantCombatObservation implements AutoCloseable {
    static final int BYTE_LIMIT=32*1024,ROW_LIMIT=16;
    static final double STANCE_EPS=1.0E-9;
    private final ServerPlayer player;
    private final Mob finder;
    private final ItemEntity core;
    private final ServerLevel level;
    private final Thread thread=Thread.currentThread();
    private final Map<String,Object> context;
    private final List<Map<String,Object>> first=new ArrayList<>();
    private final Map<String,Long> waits=new LinkedHashMap<>();
    private final Map<String,Long> stanceOutcomes=new LinkedHashMap<>(),motionOutcomes=new LinkedHashMap<>();
    private final Consumer<LivingIncomingDamageEvent> incoming=this::incoming;
    private final Consumer<LivingDamageEvent.Post> post=this::post;
    private Map<String,Object> initial,row,last,firstIneligible,lastIneligible;
    private Map<String,Object> stance,firstStance,lastStance,correction,firstMechanism,lastMechanism;
    private LivingEntity target;
    private LivingEntity stanceTarget,correctionTarget;
    private Vec3 stanceBefore,stanceTargetPosition,stanceCorePosition,correctionCorePosition;
    private Vec3 attackTargetPosition,attackCorePosition,attackMotion;
    private PendingMotion pendingMotion;
    private long attempts,hits,incomingEvents,cancelledIncoming,playerDamageEvents,moves,errors,ineligibleTargets;
    private long shortestCadence=Long.MAX_VALUE,firstAttackTick=-1,lastObservedAttackTick=-1;
    private long fullyChargedAttempts,invalidChargeAttempts,nonIncreasingTickAttempts,tickMismatches,intervalMismatches;
    private double minimumNativeCharge=Double.POSITIVE_INFINITY,maximumNativeCharge=Double.NEGATIVE_INFINITY;
    private double outgoingDamage,playerDamage,largestStep;
    private long stanceDecisions,stanceScans,stanceScanTickViolations,stanceDecisionTickViolations,inwardCorrections,correlatedAttempts;
    private long lastStanceTick=-1,lastStanceScanTick=-1,motionSamples,mechanismCount;
    private long rowHits;private double rowDamage;
    private boolean closed;

    private record PendingMotion(Map<String,Object> facts,LivingEntity target,long tick,Vec3 corePosition,Vec3 targetAfter){}
    private NpcEntrantCombatObservation(ServerPlayer player,Mob finder,ItemEntity core,Map<String,Object> context){
        this.player=player;this.finder=finder;this.core=core;this.level=player.serverLevel();this.context=context;
    }
    static NpcEntrantCombatObservation watch(ServerPlayer player,Mob finder,ItemEntity core,Map<String,Object> context){
        var value=new NpcEntrantCombatObservation(player,finder,core,Map.copyOf(context));
        try{
            value.initial=value.playerFacts();
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,value.incoming);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,value.post);
        }catch(Throwable failure){value.errors++;}
        return value;
    }
    private boolean active(){return !closed&&Thread.currentThread()==thread;}
    /** Direction only: never treats a farther diagonal endpoint as a stronger native impulse. */
    static Double inwardProjection(Vec3 player,Vec3 target,Vec3 core){
        double ax=target.x-player.x,az=target.z-player.z,cx=core.x-target.x,cz=core.z-target.z;
        double a=Math.hypot(ax,az),c=Math.hypot(cx,cz);
        if(!Double.isFinite(a)||!Double.isFinite(c)||a<=STANCE_EPS||c<=STANCE_EPS)return null;
        return (ax/a)*(cx/c)+(az/a)*(cz/c);
    }
    private boolean present(Entity entity){return entity.level()==level&&entity.isAlive()&&!entity.isRemoved()
        &&level.getEntity(entity.getUUID())==entity;}
    private boolean sameLevel(LivingEntity observed){return player.level()==level&&finder.level()==level
        &&core.level()==level&&observed.level()==level;}
    private boolean sameFinderTarget(LivingEntity observed){return present(finder)&&finder.getTarget()==observed;}
    void beginStance(LivingEntity observed,long elapsed,boolean geometryReady,long navigationTickBefore){
        if(!active())return;
        try{
            if(stance!=null)throw new IllegalStateException("Unfinished entrant stance observation");
            long tick=player.level().getGameTime();if(lastStanceTick>=0&&tick<=lastStanceTick)stanceDecisionTickViolations++;
            lastStanceTick=tick;stanceDecisions++;stanceTarget=observed;
            stanceBefore=player.position();stanceTargetPosition=observed.position();stanceCorePosition=core.position();
            stance=new LinkedHashMap<>();stance.put("decision",stanceDecisions);stance.put("game_time",tick);
            stance.put("navigation_tick_before",navigationTickBefore);
            stance.put("custody_elapsed_ticks",elapsed);stance.put("target",observed.getStringUUID());stance.put("original_drop",core.getStringUUID());
            stance.put("target_position",coordinates(stanceTargetPosition));stance.put("core_position",coordinates(stanceCorePosition));
            stance.put("player_before",coordinates(stanceBefore));stance.put("geometry_ready_before",geometryReady);
            stance.put("player_bounds_before",bounds(player.getBoundingBox()));stance.put("core_bounds",bounds(core.getBoundingBox()));
            stance.put("projection_before",inwardProjection(stanceBefore,stanceTargetPosition,stanceCorePosition));
            stance.put("scan_performed",false);stance.put("eligible_candidates",0);stance.put("inward_candidates",0);
            stance.put("selected_position",List.of());stance.put("selected_projection",null);
        }catch(Throwable failure){errors++;}
    }
    void stanceScan(int eligible,int inward,Vec3 selected){
        if(!active()||stance==null)return;
        try{
            long tick=player.level().getGameTime();if(lastStanceScanTick>=0&&tick<=lastStanceScanTick)stanceScanTickViolations++;
            lastStanceScanTick=tick;stanceScans++;stance.put("scan_performed",true);
            stance.put("eligible_candidates",eligible);stance.put("inward_candidates",inward);
            stance.put("selected_position",selected==null?List.of():coordinates(selected));
            stance.put("selected_projection",selected==null?null:inwardProjection(selected,stanceTargetPosition,stanceCorePosition));
        }catch(Throwable failure){errors++;}
    }
    void endStance(String outcome){
        if(!active()||stance==null)return;
        try{
            var after=player.position();Double before=(Double)stance.get("projection_before");
            Double projection=inwardProjection(after,stanceTargetPosition,stanceCorePosition);double step=after.distanceTo(stanceBefore);
            stance.put("player_after",coordinates(after));stance.put("projection_after",projection);
            stance.put("player_bounds_after",bounds(player.getBoundingBox()));
            stance.put("outcome",outcome);stance.put("actual_step",step);stanceOutcomes.merge(outcome,1L,Long::sum);
            if(firstStance==null)firstStance=stance;lastStance=stance;
            if(outcome.equals("approach_inward")&&step>0&&before!=null&&before<=STANCE_EPS&&projection!=null&&projection>STANCE_EPS){
                inwardCorrections++;correction=stance;correctionTarget=stanceTarget;correctionCorePosition=stanceCorePosition;
            }
            if(correction!=null&&(correctionTarget!=stanceTarget||!present(stanceTarget)||!sameFinderTarget(stanceTarget)
                    ||!sameLevel(stanceTarget)||!present(core)||!core.position().equals(correctionCorePosition)
                    ||projection==null||projection<=STANCE_EPS))clearCorrection();
            if(outcome.equals("aborted"))errors++;
        }catch(Throwable failure){errors++;}finally{stance=null;stanceTarget=null;}
    }
    private void clearCorrection(){correction=null;correctionTarget=null;correctionCorePosition=null;}
    /** Called at the next ordinary fixture tick, before this post-boss player-controller action. */
    void observeNativeTick(){
        if(!active())return;
        try{
            if(correction!=null){
                var projection=inwardProjection(player.position(),correctionTarget.position(),core.position());
                if(!present(correctionTarget)||!present(core)||!sameFinderTarget(correctionTarget)||!sameLevel(correctionTarget)
                        ||!core.position().equals(correctionCorePosition)||projection==null||projection<=STANCE_EPS)clearCorrection();
            }
            if(pendingMotion!=null&&player.level().getGameTime()>pendingMotion.tick())finishMotion(null);
        }catch(Throwable failure){errors++;}
    }
    private void finishMotion(String forcedStatus){
        var pending=pendingMotion;if(pending==null)return;pendingMotion=null;
        try{
            var facts=pending.facts();var observed=pending.target();long tick=player.level().getGameTime();
            var next=new LinkedHashMap<String,Object>();next.put("game_time",tick);next.put("target",observed.getStringUUID());
            next.put("original_drop",core.getStringUUID());next.put("target_position",position(observed));next.put("core_position",position(core));
            next.put("finder_position",position(finder));boolean targetPresent=present(observed),corePresent=present(core);
            boolean targetSame=sameFinderTarget(observed),nativeLevel=sameLevel(observed);
            next.put("target_present",targetPresent);next.put("original_core_present",corePresent);
            next.put("finder_target_same",targetSame);next.put("same_native_level",nativeLevel);
            String status=forcedStatus;
            if(status==null){
                if(tick!=pending.tick()+1)status="not_next_tick";
                else if(!targetPresent||!nativeLevel||!Boolean.TRUE.equals(facts.get("target_present_before"))
                        ||!Boolean.TRUE.equals(facts.get("target_present_after"))
                        ||!Boolean.TRUE.equals(facts.get("same_native_level_before"))||!Boolean.TRUE.equals(facts.get("same_native_level_after")))status="target_unavailable";
                else if(!targetSame||!Boolean.TRUE.equals(facts.get("finder_target_same_before"))
                        ||!Boolean.TRUE.equals(facts.get("finder_target_same_after")))status="finder_target_changed";
                else if(!corePresent||!Boolean.TRUE.equals(facts.get("original_core_present_before"))
                        ||!Boolean.TRUE.equals(facts.get("original_core_present_after")))status="core_unavailable";
                else if(!core.position().equals(pending.corePosition())||!facts.get("core_position").equals(facts.get("core_position_after")))status="core_moved";
                else status="observed";
            }
            Double reduction=status.equals("observed")?Math.hypot(pending.targetAfter().x-pending.corePosition().x,pending.targetAfter().z-pending.corePosition().z)
                -Math.hypot(observed.getX()-pending.corePosition().x,observed.getZ()-pending.corePosition().z):null;
            next.put("status",status);next.put("horizontal_distance_reduction",reduction);facts.put("next_native_tick",next);
            motionSamples++;motionOutcomes.merge(status,1L,Long::sum);
            boolean corrected=facts.get("stance_correction") instanceof Map<?,?> value&&!value.isEmpty();
            var impulse=(Double)facts.get("inward_velocity_change");var projection=(Double)facts.get("attack_inward_projection");
            boolean mechanism=corrected&&status.equals("observed")&&projection!=null&&projection>STANCE_EPS
                &&((Number)facts.get("admitted_native_attack_strength")).doubleValue()>=1
                &&((Number)facts.get("native_player_attack_post_events")).longValue()>0
                &&((Number)facts.get("native_player_attack_damage")).doubleValue()>0
                &&impulse!=null&&impulse>STANCE_EPS&&reduction!=null&&reduction>STANCE_EPS;
            facts.put("policy_mechanism",mechanism);
            if(mechanism){mechanismCount++;if(firstMechanism==null)firstMechanism=facts;lastMechanism=facts;}
        }catch(Throwable failure){errors++;}
    }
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
            attackTargetPosition=target.position();attackCorePosition=core.position();attackMotion=target.getDeltaMovement();
            row.put("core_position",coordinates(attackCorePosition));row.put("target_motion_before",coordinates(attackMotion));
            row.put("player_bounds_before",bounds(player.getBoundingBox()));row.put("core_bounds_before",bounds(core.getBoundingBox()));
            row.put("target_present_before",present(target));row.put("original_core_present_before",present(core));
            row.put("finder_target_same_before",sameFinderTarget(target));row.put("same_native_level_before",sameLevel(target));
            Double projection=inwardProjection(player.position(),attackTargetPosition,attackCorePosition);
            row.put("attack_inward_projection",projection);
            if(correction!=null&&(correctionTarget!=target||!attackCorePosition.equals(correctionCorePosition)
                    ||projection==null||projection<=STANCE_EPS||!sameFinderTarget(target)||!present(target)||!present(core)||!sameLevel(target)))clearCorrection();
            row.put("stance_correction",correction==null?Map.of():new LinkedHashMap<>(correction));
            if(correction!=null)correlatedAttempts++;
            row.put("next_native_tick",Map.of());row.put("policy_mechanism",false);
        }catch(Throwable failure){errors++;}
    }
    void end(){
        if(!active())return;
        try{if(row!=null){
            row.put("player_after",playerFacts());row.put("target_health_after",target.getHealth());
            row.put("native_player_attack_post_events",rowHits);row.put("native_player_attack_damage",rowDamage);
            var afterMotion=target.getDeltaMovement();row.put("target_motion_after",coordinates(afterMotion));
            row.put("target_position_after",position(target));row.put("core_position_after",position(core));
            row.put("player_bounds_after",bounds(player.getBoundingBox()));row.put("core_bounds_after",bounds(core.getBoundingBox()));
            row.put("target_present_after",present(target));row.put("original_core_present_after",present(core));
            row.put("finder_target_same_after",sameFinderTarget(target));row.put("same_native_level_after",sameLevel(target));
            double cx=attackCorePosition.x-attackTargetPosition.x,cz=attackCorePosition.z-attackTargetPosition.z,length=Math.hypot(cx,cz);
            row.put("inward_velocity_change",length<=STANCE_EPS?null:
                (afterMotion.x-attackMotion.x)*(cx/length)+(afterMotion.z-attackMotion.z)*(cz/length));
            if(pendingMotion!=null){errors++;finishMotion("superseded_before_native_tick");}
            pendingMotion=new PendingMotion(row,target,((Number)row.get("game_time")).longValue(),attackCorePosition,target.position());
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
    private static List<Double> coordinates(Vec3 value){return List.of(value.x,value.y,value.z);}
    private static List<Double> bounds(AABB value){return List.of(value.minX,value.minY,value.minZ,value.maxX,value.maxY,value.maxZ);}
    @Override public void close(){
        if(closed)return;finishMotion("closed_before_next_tick");closed=true;
        for(Object listener:List.of(incoming,post))try{NeoForge.EVENT_BUS.unregister(listener);}catch(Throwable failure){errors++;}
        try{
            var rows=new ArrayList<>(first);
            for(var retained:java.util.Arrays.asList(firstMechanism,lastMechanism,last))if(retained!=null&&!rows.contains(retained))rows.add(retained);
            rows.sort(java.util.Comparator.comparingLong(value->((Number)value.get("attempt")).longValue()));
            int removed=0;
            while(rows.size()>ROW_LIMIT){removeOrdinaryRow(rows);removed++;}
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
            var policy=new LinkedHashMap<String,Object>();policy.put("policy","prefer_inward_native_impulse_with_original_fallback");
            policy.put("projection_epsilon",STANCE_EPS);policy.put("candidate_limit",24);policy.put("max_scans_per_tick",1);
            policy.put("decisions",stanceDecisions);policy.put("scans",stanceScans);policy.put("scan_tick_violations",stanceScanTickViolations);
            policy.put("decision_tick_violations",stanceDecisionTickViolations);policy.put("outcomes",stanceOutcomes);
            policy.put("inward_corrections",inwardCorrections);policy.put("correlated_attack_attempts",correlatedAttempts);
            policy.put("motion_samples",motionSamples);policy.put("motion_outcomes",motionOutcomes);policy.put("mechanism_count",mechanismCount);
            policy.put("first_mechanism_attempt",firstMechanism==null?-1:firstMechanism.get("attempt"));
            policy.put("last_mechanism_attempt",lastMechanism==null?-1:lastMechanism.get("attempt"));
            policy.put("first_decision",firstStance==null?Map.of():firstStance);policy.put("last_decision",lastStance==null?Map.of():lastStance);
            data.put("core_relative_stance",policy);data.put("observation_errors",errors);data.put("rows",rows);byte[] bytes;
            do{data.put("file_rows_dropped",removed);data.put("rows_omitted_by_cap",Math.max(0,attempts-rows.size()));
                bytes=(new GsonBuilder().serializeNulls().create().toJson(data)+"\n").getBytes(StandardCharsets.UTF_8);
                if(bytes.length<=BYTE_LIMIT)break;
                removeOrdinaryRow(rows);removed++;
            }while(true);
            Files.write(Path.of("npc-entrant-combat-observation.json"),bytes);
            LogUtils.getLogger().info("HG_NPC_ENTRANT_COMBAT_OBSERVATION attempts={} native_hits={} damage={} errors={}",attempts,hits,outgoingDamage,errors);
        }catch(Throwable failure){LogUtils.getLogger().warn("HG_NPC_ENTRANT_COMBAT_OBSERVATION_UNAVAILABLE cause={}",failure.getClass().getName());}
    }
    private void removeOrdinaryRow(List<Map<String,Object>> rows){
        for(int i=0;i<rows.size();i++){var value=rows.get(i);
            if(value!=firstMechanism&&value!=lastMechanism&&value!=last){rows.remove(i);return;}}
        throw new IllegalStateException("Required first/last motion evidence exceeds original entrant observation bounds");
    }
}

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
import java.util.function.Consumer;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.solocraft.entity.HunterEntity;

/**
 * Wraps production returns and records separate read-only native state snapshots.
 * One explicit refusal check uses only the already removed empty original; live
 * admission predicates and successful collection are never replayed.
 */
public final class NpcCoreCollectionObservation implements AutoCloseable {
    private static final int SAMPLE_LIMIT=16,CALL_LIMIT=32,BYTE_LIMIT=65_536,DAMAGE_LIMIT=32,TARGET_LIMIT=16;
    private static NpcCoreCollectionObservation current;
    private final HunterEntity hunter;
    private final ItemEntity drop;
    private final UUID finder;
    private final Thread thread=Thread.currentThread();
    private final List<Map<String,Object>> first=new ArrayList<>();
    private final Map<String,Long> counts=new LinkedHashMap<>();
    private Map<String,Object> row,last;
    private List<Map<String,Object>> calls;
    private long hooks,ticks,droppedCalls,errors,damageEvents,untrackedTargetObservations;
    private boolean closed,collected;
    private boolean checkingRemovedReplay;
    private NpcCorePickupCheck.Body tickBody;
    private NpcCorePickupCheck collectionCheck;
    private double tickDistance=-1;
    private int navigationCalls;
    private long combatNavigationWaits,combatNavigationFailures;
    private Map<String,Object> pickup=Map.of(),firstCombatWait=Map.of(),lastCombatWait=Map.of();
    private final List<Map<String,Object>> damageFirst=new ArrayList<>();
    private Map<String,Object> damageLast;
    private final Map<UUID,Target> targets=new LinkedHashMap<>();
    private final Map<String,Long> damageCounts=new LinkedHashMap<>();
    private final Map<String,Double> damageAmounts=new LinkedHashMap<>();
    private final Consumer<LivingIncomingDamageEvent> incoming=this::incoming;
    private final Consumer<LivingDamageEvent.Pre> pre=this::pre;
    private final Consumer<LivingDamageEvent.Post> post=this::post;
    private static final class Target {
        final LivingEntity entity;
        final Map<String,Object> facts=new LinkedHashMap<>();
        final Map<String,Long> counts=new LinkedHashMap<>();
        final Map<String,Double> amounts=new LinkedHashMap<>();
        float minimumHealth;long reads;
        Target(LivingEntity entity,long now){
            this.entity=entity;minimumHealth=entity.getHealth();
            facts.put("id",entity.getStringUUID());facts.put("type",entity.getType().toString());
            facts.put("first_game_time",now);facts.put("first_health",entity.getHealth());
            facts.put("first_maximum_health",entity.getMaxHealth());facts.put("damage_counts",counts);facts.put("damage_amounts",amounts);
        }
        void observe(long now,boolean targetRead){
            if(targetRead)reads++;minimumHealth=Math.min(minimumHealth,entity.getHealth());
            facts.put("target_reads",reads);facts.put("last_game_time",now);facts.put("last_health",entity.getHealth());
            facts.put("minimum_health",minimumHealth);facts.put("last_maximum_health",entity.getMaxHealth());
            facts.put("last_alive",entity.isAlive());facts.put("last_removed",entity.isRemoved());
        }
    }
    private NpcCoreCollectionObservation(HunterEntity hunter,ItemEntity drop,UUID finder){
        this.hunter=hunter;this.drop=drop;this.finder=finder;
    }
    public static NpcCoreCollectionObservation watch(HunterEntity hunter,ItemEntity drop,UUID finder){
        var observation=new NpcCoreCollectionObservation(hunter,drop,finder);
        if(current==null){
            current=observation;
            try{
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,observation.incoming);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Pre.class,observation.pre);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,observation.post);
            }catch(Throwable failure){observation.errors++;observation.removeDamageListeners();}
        }else observation.errors++;
        return observation;
    }
    private static NpcCoreCollectionObservation active(){
        var value=current;
        return value!=null&&!value.closed&&!value.collected&&!value.checkingRemovedReplay
            &&value.thread==Thread.currentThread()?value:null;
    }
    public static void hook(Entity entity){var value=active();if(value!=null&&value.hunter==entity)value.hooks++;}
    public static void begin(HunterEntity hunter){
        var value=active();if(value==null||value.hunter!=hunter)return;
        try{
            value.ticks++;value.row=new LinkedHashMap<>();value.calls=new ArrayList<>();
            value.tickBody=NpcCorePickupCheck.body(hunter);value.tickDistance=-1;value.navigationCalls=0;
            value.row.put("native_tick",hunter.tickCount);value.row.put("game_time",hunter.level().getGameTime());
            value.row.put("body_position",position(hunter));value.row.put("drop_position",position(value.drop));
            var movement=hunter.getDeltaMovement();value.row.put("body_velocity",List.of(movement.x,movement.y,movement.z));
            value.row.put("body_swinging",hunter.swinging);value.row.put("body_swing_time",hunter.swingTime);
            var hurt=hunter.getLastHurtMob();value.row.put("last_hurt_mob",hurt==null?"none":hurt.getStringUUID());
            value.row.put("last_hurt_mob_timestamp",hunter.getLastHurtMobTimestamp());
            var navigation=hunter.getNavigation();var path=navigation.getPath();var nav=new LinkedHashMap<String,Object>();
            nav.put("done",navigation.isDone());nav.put("stuck",navigation.isStuck());nav.put("has_path",path!=null);
            if(path!=null){
                nav.put("nodes",path.getNodeCount());nav.put("next_node",path.getNextNodeIndex());nav.put("can_reach",path.canReach());
                nav.put("distance_to_target",path.getDistToTarget());var goal=path.getTarget();
                nav.put("target",List.of(goal.getX(),goal.getY(),goal.getZ()));
            }
            value.row.put("native_navigation",nav);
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
            if(value.collectionCheck!=null)value.collectionCheck.guard(name,result);
            else if(name.equals("distance_squared")&&result instanceof Number number)value.tickDistance=number.doubleValue();
            if(name.equals("navigation.moveTo"))value.navigationCalls++;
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
        try{
            var observation=active();if(target!=null&&observation!=null)observation.observeTarget(target,true);
            value("getTarget",target==null?null:Map.of("id",target.getStringUUID(),"alive",target.isAlive(),
                "removed",target.isRemoved(),"type",target.getType().toString(),"position",position(target),
                "health",target.getHealth(),"maximum_health",target.getMaxHealth(),"invulnerable_ticks",target.invulnerableTime,
                "body_distance_squared",observation==null?-1:observation.hunter.distanceToSqr(target)));
        }catch(Throwable failure){error();}
    }
    private Target observeTarget(LivingEntity target,boolean targetRead){
        var known=targets.get(target.getUUID());
        if(known==null){
            if(targets.size()==TARGET_LIMIT){untrackedTargetObservations++;return null;}
            known=new Target(target,hunter.level().getGameTime());targets.put(target.getUUID(),known);
        }
        if(known.entity!=target){errors++;return null;}
        known.observe(hunter.level().getGameTime(),targetRead);return known;
    }
    private void incoming(LivingIncomingDamageEvent event){
        try{damage("incoming_lowest",event.getEntity(),event.getSource(),event.getOriginalAmount(),event.getAmount(),event.isCanceled());}
        catch(Throwable failure){errors++;}
    }
    private void pre(LivingDamageEvent.Pre event){
        try{damage("pre_lowest",event.getEntity(),event.getSource(),event.getOriginalDamage(),event.getNewDamage(),false);}
        catch(Throwable failure){errors++;}
    }
    private void post(LivingDamageEvent.Post event){
        try{damage("post",event.getEntity(),event.getSource(),event.getOriginalDamage(),event.getNewDamage(),false);}
        catch(Throwable failure){errors++;}
    }
    private void damage(String phase,LivingEntity target,DamageSource source,float originalAmount,float amount,boolean cancelled){
        if(active()!=this)return;
        boolean outgoing=source.getEntity()==hunter;var known=targets.get(target.getUUID());
        if(!outgoing&&(known==null||known.entity!=target))return;
        known=observeTarget(target,false);String key=phase+(outgoing?".original_body":".other_source");
        damageCounts.merge(key,1L,Long::sum);damageAmounts.merge(key,(double)amount,Double::sum);
        if(cancelled)damageCounts.merge(key+".cancelled",1L,Long::sum);
        if(known!=null){
            known.counts.merge(key,1L,Long::sum);known.amounts.merge(key,(double)amount,Double::sum);
            if(cancelled)known.counts.merge(key+".cancelled",1L,Long::sum);
        }
        var event=new LinkedHashMap<String,Object>();event.put("phase",phase);event.put("native_tick",hunter.tickCount);
        event.put("game_time",hunter.level().getGameTime());event.put("target",target.getStringUUID());
        event.put("target_type",target.getType().toString());event.put("original_body_outgoing",outgoing);
        String type=source.getMsgId();event.put("damage_type",type.substring(0,Math.min(type.length(),128)));
        event.put("source_actor",source.getEntity()==null?"none":source.getEntity().getStringUUID());
        event.put("original_amount",originalAmount);event.put("amount",amount);event.put("cancelled",cancelled);
        event.put("health",target.getHealth());event.put("maximum_health",target.getMaxHealth());
        event.put("invulnerable_ticks",target.invulnerableTime);event.put("body_distance_squared",hunter.distanceToSqr(target));
        event.put("body_position",position(hunter));event.put("target_position",position(target));
        damageEvents++;damageLast=event;if(damageFirst.size()<DAMAGE_LIMIT-1)damageFirst.add(event);
    }
    private void removeDamageListeners(){
        for(Object listener:List.of(incoming,pre,post))try{NeoForge.EVENT_BUS.unregister(listener);}
            catch(Throwable failure){errors++;}
    }
    public static void owner(HunterEntity hunter,ItemEntity drop,UUID owner){
        var value=active();if(value!=null&&value.hunter==hunter&&value.drop==drop)value("npcCoreOwner",owner==null?null:owner.toString());
    }
    public static void admission(HunterEntity hunter,String branch,boolean accepted){
        var value=active();if(value!=null&&value.hunter==hunter)value(branch,accepted);
    }
    public static void beforeCollection(HunterEntity hunter,ItemEntity drop){
        var value=active();if(value==null||value.hunter!=hunter||value.drop!=drop)return;
        try{value.collectionCheck=new NpcCorePickupCheck(hunter,drop,value.finder);}
        catch(Throwable failure){value.errors++;value.collectionCheck=null;}
    }
    public static void afterCollection(HunterEntity hunter,ItemEntity drop,boolean accepted){
        var value=active();if(value==null||value.hunter!=hunter||value.drop!=drop)return;
        try{
            if(accepted){
                if(value.collectionCheck==null||!value.pickup.isEmpty())throw new IllegalStateException("Missing sole original transfer snapshot");
                value.pickup=value.collectionCheck.transferred();value.pickup.put("navigation_move_calls",value.navigationCalls);
                value.checkingRemovedReplay=true;
                value.pickup.put("replay",value.collectionCheck.replay());
            }
        }catch(Throwable failure){value.errors++;}
        finally{value.checkingRemovedReplay=false;value.collectionCheck=null;}
    }
    public static void end(HunterEntity hunter){
        var value=active();if(value==null||value.hunter!=hunter||value.row==null)return;
        try{
            if(value.tickBody!=null&&value.tickBody.liveTarget()&&value.tickDistance>4){
                var wait=NpcCorePickupCheck.combatWait(hunter,value.tickBody,value.tickDistance,value.navigationCalls);
                if(!Boolean.TRUE.equals(wait.get("preserved")))value.combatNavigationFailures++;
                if(value.combatNavigationWaits++==0)value.firstCombatWait=wait;value.lastCombatWait=wait;
            }
            value.last=value.row;if(value.first.size()<SAMPLE_LIMIT-1)value.first.add(value.row);
            value.collected=!value.pickup.isEmpty();
        }catch(Throwable failure){value.errors++;}
        finally{value.row=null;value.calls=null;}
    }
    private static List<Double> position(Entity entity){return List.of(entity.getX(),entity.getY(),entity.getZ());}
    private static void error(){var value=active();if(value!=null)value.errors++;}
    @Override public void close(){
        if(closed)return;closed=true;if(current==this)current=null;removeDamageListeners();
        try{
            var samples=new ArrayList<>(first);if(last!=null&&(samples.isEmpty()||samples.getLast()!=last))samples.add(last);
            var document=new LinkedHashMap<String,Object>();document.put("schema",1);document.put("body",hunter.getStringUUID());
            document.put("original_drop",drop.getStringUUID());document.put("finder",finder.toString());
            document.put("source_commit",System.getenv().getOrDefault("EXACT_SOURCE",System.getenv().getOrDefault("GITHUB_SHA","local")));
            document.put("scope","original-native-npc-aegis-phase0-collection");
            document.put("sample_limit",SAMPLE_LIMIT);document.put("calls_per_sample_limit",CALL_LIMIT);document.put("byte_limit",BYTE_LIMIT);
            document.put("native_post_hook_calls",hooks);document.put("original_escrow_tick_calls",ticks);document.put("call_counts",counts);
            document.put("dropped_call_rows",droppedCalls);document.put("observation_errors",errors);document.put("collected",collected);
            document.put("pickup",pickup);document.put("combat_navigation_waits",combatNavigationWaits);
            document.put("combat_navigation_failures",combatNavigationFailures);
            document.put("first_combat_navigation_wait",firstCombatWait);document.put("last_combat_navigation_wait",lastCombatWait);
            var damageRows=new ArrayList<>(damageFirst);
            if(damageLast!=null&&(damageRows.isEmpty()||damageRows.getLast()!=damageLast))damageRows.add(damageLast);
            document.put("damage_event_limit",DAMAGE_LIMIT);document.put("target_limit",TARGET_LIMIT);
            document.put("damage_event_count",damageEvents);document.put("damage_events_omitted_by_row_cap",Math.max(0,damageEvents-damageRows.size()));
            document.put("untracked_target_observations",untrackedTargetObservations);document.put("damage_counts",damageCounts);
            document.put("damage_amounts",damageAmounts);document.put("damage_events",damageRows);
            document.put("target_aggregates",targets.values().stream().map(target->target.facts).toList());
            document.put("samples",samples);int removed=0,damageRemoved=0;var gson=new GsonBuilder().setPrettyPrinting().create();String json;
            do{document.put("file_samples_dropped",removed);document.put("file_damage_events_dropped",damageRemoved);json=gson.toJson(document);
                if(json.getBytes(StandardCharsets.UTF_8).length+1<=BYTE_LIMIT)break;
                if(samples.size()>1){samples.removeFirst();removed++;}
                else if(damageRows.size()>1){damageRows.removeFirst();damageRemoved++;}
                else throw new IllegalStateException("Bounded collection observation exceeded its byte limit");
            }while(true);
            Files.writeString(Path.of("npc-core-collection-observation.json"),json+"\n");
            LogUtils.getLogger().info("HG_NPC_CORE_COLLECTION_OBSERVATION {}",json);
        }catch(Throwable failure){LogUtils.getLogger().warn("HG_NPC_CORE_COLLECTION_OBSERVATION_UNAVAILABLE cause={}",failure.getClass().getName());}
    }
}

package com.huntersandgates.test;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.families.sans.SansAdvancedTechniqueRules;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.test.extensions.FamilyGameTestProbe.Context;
import com.mojang.logging.LogUtils;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Passive observations of the original matrix channel; never acceptance or a channel owner. */
final class SansReconstructionObservation implements AutoCloseable {
    private static final org.slf4j.Logger LOGGER=LogUtils.getLogger();
    private static final int TICK_LIMIT=32,EVENT_LIMIT=16,VISUAL_LIMIT=3;
    private final Context context;
    private final ServerPlayer player;
    private final Vec3 origin;
    private final long started;
    private final float initialHealth;
    private final List<Map<String,?>> samples=new ArrayList<>(),events=new ArrayList<>();
    private final Consumer<ServerTickEvent.Post> ticks=this::tick;
    private final Consumer<LivingDamageEvent.Post> damage=this::damage;
    private NativeCastCommits.Subscription casts;
    private UUID paidSession;
    private Boolean originalOutcome;
    private boolean ticksRegistered,damageRegistered,closed;
    private int tickSamples,eventsSeen,errors;
    private long previous;

    private SansReconstructionObservation(Context context,ServerPlayer player){
        this.context=context;this.player=player;origin=player.position();
        started=previous=player.serverLevel().getGameTime();initialHealth=player.getHealth();
    }
    static SansReconstructionObservation start(Context context){
        if(context.npc()||!context.ability().id().equals(SansAdvancedTechniqueRules.RECONSTRUCTION)
                ||!(context.actor() instanceof ServerPlayer player))return null;
        var observation=new SansReconstructionObservation(context,player);
        try{
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ServerTickEvent.Post.class,observation.ticks);
            observation.ticksRegistered=true;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,observation.damage);
            observation.damageRegistered=true;
            observation.casts=NativeCastCommits.observe(player,35,()->!observation.closed,observation::cast).orElse(null);
        }catch(RuntimeException|LinkageError failure){observation.errors++;}
        observation.sample("before_native_cast");
        return observation;
    }
    void afterCast(){sample("after_native_cast");}
    void finish(boolean evidence){originalOutcome=evidence;close();}
    private void tick(ServerTickEvent.Post event){
        if(closed||event.getServer()!=player.getServer()||tickSamples>=TICK_LIMIT)return;
        tickSamples++;sample("server_post_lowest");
    }
    private void damage(LivingDamageEvent.Post event){
        if(closed||event.getEntity()!=player)return;
        try{retainEvent(Map.of("kind","actual_damage_post","game_tick",player.serverLevel().getGameTime(),
                "damage_type",event.getSource().getMsgId(),"new_damage",event.getNewDamage(),
                "health_after",player.getHealth()));}
        catch(RuntimeException|LinkageError failure){errors++;}
    }
    private void cast(NativeCastCommits.Receipt receipt){
        if(closed)return;
        try{
            if(receipt.abilityId().equals(SansAdvancedTechniqueRules.RECONSTRUCTION))paidSession=receipt.castSession();
            retainEvent(Map.of("kind","actual_native_commit","game_tick",receipt.tick(),"ability",receipt.abilityId(),
                    "payment",receipt.paymentKind().name(),"paid_amount",receipt.paidAmount(),"borrowed",receipt.borrowed()));
        }catch(RuntimeException|LinkageError failure){errors++;}
    }
    private void retainEvent(Map<String,?> event){eventsSeen++;if(events.size()<EVENT_LIMIT)events.add(event);}
    private void sample(String phase){
        if(closed)return;
        try{
            long now=player.serverLevel().getGameTime();var row=new LinkedHashMap<String,Object>();
            row.put("clock",Map.of("phase",phase,"game_tick",now,"since_start",now-started,
                    "since_previous_observation",now-previous,"fixture_tick",context.helper().getTick(),"player_tick",player.tickCount));
            previous=now;
            row.put("health",Map.of("current",player.getHealth(),"maximum",player.getMaxHealth(),"before",initialHealth,
                    "hurt_time",player.hurtTime,"food",player.getFoodData().getFoodLevel(),"saturation",player.getFoodData().getSaturationLevel()));
            row.put("motion",Map.of("position",coordinates(player.position()),"origin",coordinates(origin),
                    "distance_squared",player.position().distanceToSqr(origin),"velocity",coordinates(player.getDeltaMovement())));
            row.put("state",Map.of("alive",player.isAlive(),"removed",player.isRemoved(),"on_ground",player.onGround(),
                    "no_gravity",player.isNoGravity(),"swinging",player.swinging,"using_item",player.isUsingItem(),
                    "passenger",player.isPassenger(),"suppressed",PowerOperations.suppressed(player),
                    "paid_session_observed",paidSession!=null,"same_paid_session",paidSession!=null&&PowerCombat.isCurrentSession(player,paidSession)));
            var visuals=player.serverLevel().getEntitiesOfClass(PowerEffectEntity.class,player.getBoundingBox().inflate(8),
                    effect->effect.ownedBy(player)&&effect.sourceAbility().equals(SansAdvancedTechniqueRules.RECONSTRUCTION));
            row.put("source_visual_count",visuals.size());
            row.put("source_visuals",visuals.stream().limit(VISUAL_LIMIT).map(effect->Map.of(
                    "style",effect.style(),"mode",effect.mode(),"age",effect.age(),"lifetime",effect.lifetime(),"removed",effect.isRemoved())).toList());
            samples.add(Collections.unmodifiableMap(row));
        }catch(RuntimeException|LinkageError failure){errors++;}
    }
    private static List<Double> coordinates(Vec3 point){return List.of(point.x,point.y,point.z);}
    @Override public void close(){
        if(closed)return;sample(originalOutcome==null?"cleanup_observation":"original_outcome");closed=true;
        try{if(ticksRegistered)NeoForge.EVENT_BUS.unregister(ticks);}catch(RuntimeException|LinkageError failure){errors++;}
        try{if(damageRegistered)NeoForge.EVENT_BUS.unregister(damage);}catch(RuntimeException|LinkageError failure){errors++;}
        try{if(casts!=null)casts.close();}catch(RuntimeException|LinkageError failure){errors++;}
        new NativeFailureObservation("family_sans_reconstruction/summary",LOGGER::info).capture(()->Map.of(
                "source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"),
                "timeline",Map.of("tick_limit",TICK_LIMIT,"tick_samples",tickSamples,"retained_samples",samples.size()),
                "events",Map.of("limit",EVENT_LIMIT,"seen",eventsSeen,"retained",events.size()),"observer_errors",errors,
                "original_outcome",Map.of("observed",originalOutcome!=null,"health_increased",Boolean.TRUE.equals(originalOutcome)),
                "observer_registration",Map.of("native_commit_watch_attached",casts!=null,"damage_listener_attached",damageRegistered,
                        "tick_listener_attached",ticksRegistered,"visual_limit",VISUAL_LIMIT),
                "scope","Stored observations only; original paid cast and health assertion remain authoritative"));
        for(int index=0;index<samples.size();index++){
            var row=samples.get(index);
            new NativeFailureObservation("family_sans_reconstruction/sample/"+index,LOGGER::info).capture(()->row);
        }
        for(int index=0;index<events.size();index++){
            var row=events.get(index);
            new NativeFailureObservation("family_sans_reconstruction/event/"+index,LOGGER::info).capture(()->row);
        }
    }
}

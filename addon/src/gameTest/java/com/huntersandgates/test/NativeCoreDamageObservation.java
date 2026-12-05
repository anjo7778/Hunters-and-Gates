package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.solocraft.entity.HunterEntity;

/** Passive phase-0 observations; original native calls and supplied events remain authoritative. */
public final class NativeCoreDamageObservation {
    private static final int MAX_CALLS=256,MAX_COMBAT_SCOPES=4000,MAX_BYTES=8192;
    private static volatile State armed;
    private static final ThreadLocal<CombatCall> COMBAT=new ThreadLocal<>();
    private static final ThreadLocal<HurtCall> HURT=new ThreadLocal<>();

    private static final class State {
        final NativeCoreCollectionObservation.Watch watch;
        LivingEntity lastTarget;
        String targetSite="unobserved";
        int targetBodyTick=-1;
        boolean reported;
        long errors,combatCalls,combatScopeOmissions,combatThrows;
        long actions,actionOmissions,actionReturns,actionTrue,actionThrows;
        long hurtCalls,hurtOmissions,hurtReturns,hurtTrue,hurtThrows,refusals,baseCalls,baseTrue;
        long incomingEvents,incomingOmissions,incomingCanceled,postEvents,postOmissions,positivePosts;
        long unmatchedIncoming,unmatchedPosts;
        double capturedPostDamage;
        Map<String,Object> firstAction,lastAction,firstHurt,lastHurt,firstUnmatchedPost,lastUnmatchedPost;
        State(NativeCoreCollectionObservation.Watch watch){this.watch=watch;}
    }
    public static final class CombatCall {
        final State state;
        final CombatCall prior;
        final int bodyTick;
        Map<String,Object> action;
        boolean executeEntered,executeReturned;
        CombatCall(State state,CombatCall prior){
            this.state=state;this.prior=prior;bodyTick=state==null?-1:state.watch.body.tickCount;
        }
    }
    public static final class HurtCall {
        final State state;
        final HurtCall prior;
        final LivingEntity receiver;
        final DamageSource source;
        final Map<String,Object> facts;
        long incoming,post;
        double damage;
        HurtCall(State state,HurtCall prior,LivingEntity receiver,DamageSource source){
            this.state=state;this.prior=prior;this.receiver=receiver;this.source=source;
            facts=state==null?null:new LinkedHashMap<>();
        }
    }

    public static void arm(NativeCoreCollectionObservation.Watch watch){
        try{
            if(watch!=null&&Boolean.getBoolean("huntersgates.npcAegisAcquisition")
                    &&Boolean.getBoolean("huntersgates.npcCoreDamageObservation"))armed=new State(watch);
        }catch(Throwable ignored){}
    }
    private static State scope(){
        var state=armed;
        return state!=null&&!state.watch.closed&&state.watch.thread==Thread.currentThread()
            &&state.watch.calls<=MAX_CALLS?state:null;
    }
    public static void escrowTarget(NativeCoreCollectionObservation.Watch watch,LivingEntity value){
        try{
            var state=scope();if(state==null||state.watch!=watch)return;
            state.lastTarget=value;state.targetSite="original_escrow_getTarget";
            state.targetBodyTick=watch.body.tickCount;
        }catch(Throwable unavailable){error();}
    }
    public static CombatCall beginCombat(HunterEntity body){
        CombatCall call=null;
        try{
            var prior=COMBAT.get();
            // A nested unmatched native call must not borrow its caller's observations.
            if(prior!=null){call=new CombatCall(null,prior);COMBAT.set(call);}
            var state=scope();if(state==null||body!=state.watch.body)return call;
            if(++state.combatCalls>MAX_COMBAT_SCOPES){state.combatScopeOmissions++;return call;}
            call=new CombatCall(state,prior);COMBAT.set(call);return call;
        }catch(Throwable unavailable){error();return call;}
    }
    public static void combatTarget(HunterEntity body,LivingEntity value){
        try{
            var call=COMBAT.get();
            if(call==null||call.state==null||body!=call.state.watch.body)return;
            var state=call.state;state.lastTarget=value;
            state.targetSite="original_combat_getTarget";state.targetBodyTick=body.tickCount;
        }catch(Throwable unavailable){error();}
    }
    public static void executeEntered(){
        try{
            var call=COMBAT.get();if(call==null||call.state==null)return;
            var state=call.state;call.executeEntered=true;
            if(++state.actions>MAX_CALLS){state.actionOmissions++;return;}
            var row=new LinkedHashMap<String,Object>();row.put("call",state.actions);
            row.put("body_tick",call.bodyTick);
            row.put("scope","Native execute entered; cached original getter is not an execute-argument capture");
            targetContext(row,state);
            call.action=row;
        }catch(Throwable unavailable){error();}
    }
    public static void executeReturned(boolean value){
        try{
            var call=COMBAT.get();if(call==null||call.state==null||!call.executeEntered)return;
            call.executeReturned=true;call.state.actionReturns++;if(value)call.state.actionTrue++;
            if(call.action!=null){call.action.put("returned_normally",true);call.action.put("returned",value);}
        }catch(Throwable unavailable){error();}
    }
    public static void endCombat(CombatCall call,boolean returnedNormally){
        if(call==null)return;
        try{
            if(call.state!=null){
                var state=call.state;
                if(!returnedNormally)state.combatThrows++;
                if(call.executeEntered&&!call.executeReturned){
                    state.actionThrows++;
                    if(call.action!=null)call.action.put("returned_normally",false);
                }
                if(call.action!=null){
                    call.action.put("outer_tick_returned_normally",returnedNormally);
                    if(state.firstAction==null)state.firstAction=Map.copyOf(call.action);
                    state.lastAction=Map.copyOf(call.action);
                }
            }
        }catch(Throwable unavailable){error();}
        finally{try{if(COMBAT.get()==call){if(call.prior==null)COMBAT.remove();else COMBAT.set(call.prior);}}catch(Throwable ignored){}}
    }

    public static HurtCall beginHurt(LivingEntity receiver,DamageSource source,float amount){
        HurtCall call=null;
        try{
            var prior=HURT.get();
            if(prior!=null){call=new HurtCall(null,prior,null,null);HURT.set(call);}
            var state=scope();
            if(state==null||source==null||source.getEntity()!=state.watch.body)return call;
            if(++state.hurtCalls>MAX_CALLS){state.hurtOmissions++;return call;}
            call=new HurtCall(state,prior,receiver,source);HURT.set(call);
            var row=call.facts;row.put("call",state.hurtCalls);row.put("body_tick",state.watch.body.tickCount);
            row.put("receiver",entity(receiver));row.put("amount_argument",number(amount));
            row.put("source_type",bounded(source.getMsgId()));
            row.put("responsible_same_original_body",true);
            row.put("direct_same_original_body",source.getDirectEntity()==state.watch.body);
            row.put("same_as_last_original_target",receiver==state.lastTarget);
            targetContext(row,state);return call;
        }catch(Throwable unavailable){error();return call;}
    }
    public static void refusalReturned(LivingEntity receiver,DamageSource source,boolean normal,boolean value){
        try{
            var call=HURT.get();if(!matches(call,receiver,source))return;
            call.facts.put("original_GodDominion_refuses_returned_normally",normal);
            if(normal){call.facts.put("original_GodDominion_refuses",value);if(value)call.state.refusals++;}
        }catch(Throwable unavailable){error();}
    }
    public static void baseHurtReturned(LivingEntity receiver,DamageSource source,boolean normal,boolean value){
        try{
            var call=HURT.get();if(!matches(call,receiver,source))return;
            call.state.baseCalls++;call.facts.put("original_Monster_hurt_returned_normally",normal);
            if(normal){call.facts.put("original_Monster_hurt",value);if(value)call.state.baseTrue++;}
        }catch(Throwable unavailable){error();}
    }
    private static boolean matches(HurtCall call,LivingEntity receiver,DamageSource source){
        return call!=null&&call.state!=null&&call.receiver==receiver&&call.source==source;
    }
    public static void incoming(LivingIncomingDamageEvent event){
        try{
            var state=scope();if(state==null||event.getSource().getEntity()!=state.watch.body)return;
            if(++state.incomingEvents>MAX_CALLS){state.incomingOmissions++;return;}
            boolean canceled=event.isCanceled();if(canceled)state.incomingCanceled++;
            var call=HURT.get();
            if(matches(call,event.getEntity(),event.getSource())){
                call.incoming++;call.facts.put("incoming_canceled_at_existing_lowest_listener",canceled);
            }else state.unmatchedIncoming++;
        }catch(Throwable unavailable){error();}
    }
    public static void damagePost(LivingDamageEvent.Post event){
        try{
            var state=scope();if(state==null||event.getSource().getEntity()!=state.watch.body)return;
            if(++state.postEvents>MAX_CALLS){state.postOmissions++;return;}
            float damage=event.getNewDamage();
            if(Float.isFinite(damage)){state.capturedPostDamage+=damage;if(damage>0)state.positivePosts++;}
            var call=HURT.get();
            if(matches(call,event.getEntity(),event.getSource())){
                call.post++;if(Float.isFinite(damage))call.damage+=damage;
                call.facts.put("last_original_Post_new_damage",number(damage));
            }else{
                state.unmatchedPosts++;
                var row=new LinkedHashMap<String,Object>();row.put("event",state.postEvents);
                row.put("body_tick",state.watch.body.tickCount);row.put("receiver",entity(event.getEntity()));
                row.put("source_type",bounded(event.getSource().getMsgId()));row.put("new_damage",number(damage));
                row.put("responsible_same_original_body",true);
                row.put("direct_same_original_body",event.getSource().getDirectEntity()==state.watch.body);
                row.put("same_as_last_original_target",event.getEntity()==state.lastTarget);
                if(state.firstUnmatchedPost==null)state.firstUnmatchedPost=Map.copyOf(row);
                state.lastUnmatchedPost=Map.copyOf(row);
            }
        }catch(Throwable unavailable){error();}
    }
    public static void endHurt(HurtCall call,boolean normal,boolean value){
        if(call==null)return;
        try{
            if(call.state!=null){
                var state=call.state;var row=call.facts;
                row.put("hurt_returned_normally",normal);
                if(normal){state.hurtReturns++;if(value)state.hurtTrue++;row.put("hurt_returned",value);}
                else state.hurtThrows++;
                row.put("same_receiver_and_source_incoming_events",call.incoming);
                row.put("same_receiver_and_source_Post_events",call.post);
                row.put("captured_Post_new_damage_sum",number(call.damage));
                if(state.firstHurt==null)state.firstHurt=Map.copyOf(row);state.lastHurt=Map.copyOf(row);
            }
        }catch(Throwable unavailable){error();}
        finally{try{if(HURT.get()==call){if(call.prior==null)HURT.remove();else HURT.set(call.prior);}}catch(Throwable ignored){}}
    }

    private static void targetContext(Map<String,Object> row,State state){
        row.put("last_original_target",state.lastTarget==null?"none_or_unobserved":state.lastTarget.getUUID().toString());
        row.put("last_original_target_site",state.targetSite);row.put("last_original_target_body_tick",state.targetBodyTick);
    }
    private static Map<String,Object> entity(LivingEntity value){
        return Map.of("uuid",value.getUUID().toString(),"type",bounded(String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(value.getType()))),
            "java_class",bounded(value.getClass().getName()),"tick",value.tickCount);
    }
    private static Object number(double value){return Double.isFinite(value)?value:"nonfinite";}
    private static String bounded(String value){return value.length()<=128?value:value.substring(0,112)+"...[truncated]";}
    private static void error(){var state=armed;if(state!=null&&state.watch.thread==Thread.currentThread())state.errors++;}
    public static void finish(NativeCoreCollectionObservation.Watch watch,String trigger){
        try{
            var state=armed;if(state==null||state.watch!=watch||state.reported)return;state.reported=true;
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("status","diagnostic_only");
            row.put("trigger",bounded(trigger));row.put("original_body",watch.body.getUUID().toString());
            row.put("scope","Original body/thread in phase0; first256 hurt/action/event captures and first4000 combat contexts; later calls counted only");
            row.put("semantics","Hurt/execute booleans are original returns. Incoming cancellation is an existing-listener observation, not accepted damage.");
            row.put("damage_semantics","Only original Post.newDamage is accepted damage; association requires identical receiver and DamageSource references.");
            row.put("absence_scope","No native execute/hurt observation is not proof of no other attack path. Absent operands were not reached or captured.");
            row.put("cached_target_scope","Last originally returned target with its own site/tick; never a current target or authority requery.");
            row.put("capture_limit",MAX_CALLS);row.put("combat_scope_limit",MAX_COMBAT_SCOPES);row.put("errors",state.errors);
            row.put("combat_calls",state.combatCalls);row.put("combat_scope_omissions",state.combatScopeOmissions);row.put("combat_throws",state.combatThrows);
            row.put("native_execute_entries",state.actions);row.put("action_omissions",state.actionOmissions);
            row.put("native_execute_returns",state.actionReturns);row.put("native_execute_true",state.actionTrue);row.put("native_execute_throws",state.actionThrows);
            row.put("native_hurt_calls",state.hurtCalls);row.put("hurt_omissions",state.hurtOmissions);row.put("native_hurt_returns",state.hurtReturns);
            row.put("native_hurt_true",state.hurtTrue);row.put("native_hurt_throws",state.hurtThrows);
            row.put("captured_GodDominion_refusals",state.refusals);row.put("captured_base_hurt_calls",state.baseCalls);row.put("captured_base_hurt_true",state.baseTrue);
            row.put("incoming_events",state.incomingEvents);row.put("incoming_omissions",state.incomingOmissions);row.put("captured_incoming_canceled",state.incomingCanceled);
            row.put("Post_events",state.postEvents);row.put("Post_omissions",state.postOmissions);row.put("captured_positive_Post_events",state.positivePosts);
            row.put("captured_Post_new_damage_sum",number(state.capturedPostDamage));
            row.put("captured_unmatched_incoming_events",state.unmatchedIncoming);row.put("captured_unmatched_Post_events",state.unmatchedPosts);
            row.put("first_action",state.firstAction==null?Map.of():state.firstAction);row.put("last_action",state.lastAction==null?Map.of():state.lastAction);
            row.put("first_hurt",state.firstHurt==null?Map.of():state.firstHurt);row.put("last_hurt",state.lastHurt==null?Map.of():state.lastHurt);
            row.put("first_unmatched_Post",state.firstUnmatchedPost==null?Map.of():state.firstUnmatchedPost);
            row.put("last_unmatched_Post",state.lastUnmatchedPost==null?Map.of():state.lastUnmatchedPost);
            String json=new GsonBuilder().setPrettyPrinting().create().toJson(row);
            if(json.getBytes(StandardCharsets.UTF_8).length>MAX_BYTES||json.lines().anyMatch(line->line.length()>512)){
                LogUtils.getLogger().warn("HG_NPC_CORE_DAMAGE_UNAVAILABLE payload_bound");return;
            }
            LogUtils.getLogger().info("HG_NPC_CORE_DAMAGE {}",json);
        }catch(Throwable unavailable){
            try{LogUtils.getLogger().warn("HG_NPC_CORE_DAMAGE_UNAVAILABLE observation_failed");}catch(Throwable ignored){}
        }
    }
    public static void close(NativeCoreCollectionObservation.Watch watch){
        try{
            var state=armed;if(state==null||state.watch!=watch)return;
            armed=null;state.lastTarget=null;COMBAT.remove();HURT.remove();
        }catch(Throwable ignored){}
    }
    private NativeCoreDamageObservation(){}
}

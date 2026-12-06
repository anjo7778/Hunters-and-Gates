package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.society.commerce.CommerceState;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.solocraft.entity.HunterEntity;

/** Development-only actual-call observation; never a source of collection authority. */
public final class NativeCoreCollectionObservation {
    private static final int MAX_CALLS=256;
    private static final int MAX_TARGET_SETTER_STACKS=32,MAX_TARGET_STACK_FRAMES=8,MAX_HELPER_REFERENCES=16;
    private static volatile Watch armed;
    private static final ThreadLocal<Call> current=new ThreadLocal<>();
    private static final Consumer<ItemEntityPickupEvent.Pre> DROP_PRE=event->observeDropEvent(0,event);
    private static final Consumer<ItemEntityPickupEvent.Post> DROP_POST=event->observeDropEvent(1,event);
    private static final Consumer<EntityLeaveLevelEvent> DROP_LEAVE=event->observeDropEvent(2,event);
    private static volatile boolean dropCleanupPending;

    public static final class Watch {
        final Thread thread=Thread.currentThread();
        final HunterEntity body;
        final ItemEntity drop;
        final NativeAegisDiscovery.NpcParty party;
        final CommerceState fixtureCommerce;
        final long armedAtExistingFixtureTick;
        long calls,otherObjectCalls,droppedCalls,errors,collectionReturns,collectionTrue;
        final Map<String,Long> tickReturnCounts=new LinkedHashMap<>();
        long capturedTickCompletions,classificationErrors;
        Map<String,Object> first,last;
        boolean closed,reported;
        LivingEntity originalBoss,originalPlayer;
        List<LivingEntity> originalHelpers=List.of();
        int omittedHelperReferences;
        boolean targetContextCaptured,observeTargetAssignments,liveTargetAttempted,liveTargetReported;
        long targetSetterCalls,nullTargetSetterCalls,targetSetterStackRequests,uncapturedTargetSetters,targetErrors;
        TargetAssignment lastCapturedTargetSetter;
        boolean lastCapturedTargetSetterReturned;
        Map<String,Object> firstLiveTarget;
        volatile DropObservation dropObservation;
        Watch(HunterEntity body,ItemEntity drop,NativeAegisDiscovery.NpcParty party,
                CommerceState fixtureCommerce,long now){
            this.body=body;this.drop=drop;this.party=party;
            this.fixtureCommerce=fixtureCommerce;armedAtExistingFixtureTick=now;
        }
    }
    public static final class Call {
        final Watch watch;
        final long sequence,observationErrorsAtEntry;
        boolean nestedTickObserved,completionRecorded;
        final Map<String,Object> facts=new LinkedHashMap<>();
        String phase="tick";
        int ownerDepth;
        boolean watchedOwner;
        CommerceState actualCommerce;
        LivingEntity lastReturnedTarget;
        Call(Watch watch){this.watch=watch;sequence=watch.calls;observationErrorsAtEntry=watch.errors;}
    }
    public record Scope(Call call,String phase,int ownerDepth,boolean watchedOwner){}
    public record TargetAssignment(Watch watch,LivingEntity argument,String argumentUuid,long sequence,
            int bodyTick,List<String> callerFrames){}

    public static Watch arm(HunterEntity body,ItemEntity drop,NativeAegisDiscovery.NpcParty party,
            CommerceState fixtureCommerce,long existingNow,LivingEntity originalBoss,LivingEntity originalPlayer,
            Collection<? extends LivingEntity> originalHelpers){
        try{
            if(!Boolean.getBoolean("huntersgates.npcAegisAcquisition")||armed!=null)return null;
            var watch=new Watch(body,drop,party,fixtureCommerce,existingNow);
            try{
                watch.originalBoss=originalBoss;watch.originalPlayer=originalPlayer;
                var held=new ArrayList<LivingEntity>();
                for(var helper:originalHelpers){if(held.size()==MAX_HELPER_REFERENCES)break;held.add(helper);}
                watch.originalHelpers=List.copyOf(held);
                watch.omittedHelperReferences=Math.max(0,originalHelpers.size()-held.size());
                // The genuine-NPC caller arms only this exact original body and thread.
                watch.observeTargetAssignments=true;
                watch.targetContextCaptured=true;
            }catch(Throwable unavailable){watch.targetErrors++;}
            armed=watch;NativeCoreDamageObservation.arm(watch);armDropObservation(watch);return watch;
        }catch(Throwable unavailable){return null;}
    }
    public static Call begin(HunterEntity body){
        try{
            var watch=armed;
            if(watch==null||watch.closed||watch.thread!=Thread.currentThread())return null;
            var enclosing=current.get();
            if(enclosing!=null){enclosing.nestedTickObserved=true;return null;}
            if(body!=watch.body){
                if(body!=null&&body.getUUID().equals(watch.body.getUUID()))watch.otherObjectCalls++;
                return null; // Observe discontinuity; never follow a replacement body.
            }
            watch.calls++;
            if(watch.calls>MAX_CALLS){watch.droppedCalls++;return null;}
            var call=new Call(watch);current.set(call);
            call.facts.put("body_tick",body.tickCount);
            call.facts.put("body_position",position(body));
            call.facts.put("body_removed",body.isRemoved());call.facts.put("body_no_ai",body.isNoAi());
            call.facts.put("drop_tick",watch.drop.tickCount);
            call.facts.put("drop_position",position(watch.drop));
            call.facts.put("drop_removed",watch.drop.isRemoved());call.facts.put("drop_alive",watch.drop.isAlive());
            return call;
        }catch(Throwable unavailable){current.remove();return null;}
    }
    public static void end(Call call,boolean returnedNormally){
        if(call==null)return;
        try{
            recordTickCompletion(call,returnedNormally);
            call.facts.put("native_tick_returned_normally",returnedNormally);
            if(call.actualCommerce!=null){
                // Pure map reads, explicitly after the original call; no service/authority lookup.
                call.facts.put("actual_lot_after",call.actualCommerce.lot(call.watch.drop.getUUID())!=null);
                call.facts.put("fixture_lot_after",call.watch.fixtureCommerce.lot(call.watch.drop.getUUID())!=null);
            }
            if(call.watch.first==null)call.watch.first=new LinkedHashMap<>(call.facts);
            call.watch.last=new LinkedHashMap<>(call.facts);
        }catch(Throwable unavailable){call.watch.errors++;}
        finally{if(current.get()==call)current.remove();}
    }
    // Derive only from values already returned to the original invocation.
    private static String tickReturnClass(Call call,boolean returnedNormally){
        if(!returnedNormally)return "native_abrupt";
        if(call.nestedTickObserved)return "unclassified_nested_tick";
        if(call.watch.errors!=call.observationErrorsAtEntry)return "observer_incomplete";
        if(!call.phase.equals("tick")||call.ownerDepth!=0)return "unclassified_scope";
        var facts=call.facts;
        if(!facts.containsKey("tick.eligible"))return "entry_guard_unobserved";
        if(Boolean.FALSE.equals(facts.get("tick.eligible")))return "ineligible";
        if(Boolean.FALSE.equals(facts.get("tick.discovery_present")))return "discovery_absent";
        if(Boolean.TRUE.equals(facts.get("tick.issued")))return "already_issued";
        if(Boolean.FALSE.equals(facts.get("tick.services_present")))return "services_absent";
        if(Boolean.FALSE.equals(facts.get("tick.profile_present")))return "profile_absent";
        if(Boolean.FALSE.equals(facts.get("tick.identity")))return "identity_rejected";
        var cores=facts.get("tick.existing_authentic_cores");
        if(!(cores instanceof Number count))return "before_core_list_unclassified";
        if(count.intValue()>1)return "multiple_original_cores";
        if(count.intValue()==1)return "existing_core_branch";
        if(count.intValue()!=0)return "core_count_unclassified";
        if(Boolean.FALSE.equals(facts.get("tick.party_present")))return "party_absent";
        var drops=facts.get("tick.filtered_drop_count");
        if(!(drops instanceof Number size))return "query_unobserved";
        if(size.intValue()==0)return "filtered_query_empty";
        if(size.intValue()>1)return "filtered_query_multiple";
        if(size.intValue()!=1)return "query_count_unclassified";
        var distance=facts.get("tick.distance_squared");
        if(!(distance instanceof Number squared))return "distance_unobserved";
        if(squared.doubleValue()>4){
            if(Boolean.TRUE.equals(facts.get("tick.target_alive")))return "far_live_target";
            if(Boolean.FALSE.equals(facts.get("tick.line_of_sight")))return "far_line_of_sight_false";
            if(Boolean.TRUE.equals(facts.get("tick.line_of_sight")))return "far_navigation_returned";
            return "far_return_unclassified";
        }
        if(Boolean.TRUE.equals(facts.get("collect.returned")))return "near_collect_true";
        if(!Boolean.FALSE.equals(facts.get("collect.returned")))return "near_collect_return_unobserved";
        if(Boolean.TRUE.equals(facts.get("collect.pickup_delay")))return "near_collect_pickup_delay";
        var collectDistance=facts.get("collect.distance_squared");
        if(collectDistance instanceof Number value&&value.doubleValue()>4)return "near_collect_distance";
        if(Boolean.FALSE.equals(facts.get("collect.line_of_sight")))return "near_collect_line_of_sight";
        if("none".equals(facts.get("collect.owner.owner")))return "near_collect_owner_absent";
        if(Boolean.FALSE.equals(facts.get("collect.services_present")))return "near_collect_services_absent";
        if(Boolean.TRUE.equals(facts.get("collect.issued")))return "near_collect_issued";
        if(Boolean.FALSE.equals(facts.get("collect.identity")))return "near_collect_identity";
        return "near_collect_false_unclassified";
    }
    private static void recordTickCompletion(Call call,boolean returnedNormally){
        try{
            var watch=call.watch;
            if(call.completionRecorded||watch.closed||armed!=watch||current.get()!=call
                    ||watch.thread!=Thread.currentThread())return;
            call.completionRecorded=true;
            String classification=tickReturnClass(call,returnedNormally);
            call.facts.put("captured_call",call.sequence);
            call.facts.put("native_tick_return_class",classification);
            watch.tickReturnCounts.merge(classification,1L,Long::sum);
            watch.capturedTickCompletions++;
        }catch(Throwable unavailable){try{call.watch.classificationErrors++;}catch(Throwable ignored){}}
    }
    private static void observe(Consumer<Call> observation){
        Call call=null;
        try{call=current.get();if(call!=null)observation.accept(call);}
        catch(Throwable unavailable){if(call!=null)call.watch.errors++;}
    }
    private static void fact(Call call,String key,Object value){
        String prefix=call.phase+(call.ownerDepth>0?".owner.":".");
        if(call.ownerDepth>0&&!call.watchedOwner)return;
        call.facts.put(prefix+key,value);
        call.facts.put("last_recorded_native_call",prefix+key);
    }
    public static void result(String key,Object value){observe(call->{
        fact(call,key,value);
        if(key.equals("returned")&&call.phase.equals("collect")){
            call.watch.collectionReturns++;if(Boolean.TRUE.equals(value)){
                call.watch.collectionTrue++;rememberOriginalCollection(call);
            }
        }
    });}
    public static void discovery(UniqueAegisLedger.Discovery value){observe(call->{
        fact(call,"discovery_present",value!=null);
        if(value!=null)fact(call,"discovery_matches_expected",value.finder().equals(call.watch.party.finder())
            &&value.instance().equals(call.watch.party.instance()));
    });}
    public static void profile(SocietyHunterProfile value){observe(call->{
        fact(call,"profile_present",value!=null);
        if(value!=null)fact(call,"profile",Map.of("finder_matches",value.hunterId.equals(call.watch.party.finder()),
            "status",String.valueOf(value.status),"operation",String.valueOf(value.operationalState),
            "retirement_requested",value.retirementRequested));
    });}
    public static void commerce(CommerceState value){observe(call->{
        call.actualCommerce=value;
        fact(call,"commerce_same_as_fixture",value==call.watch.fixtureCommerce);
        fact(call,"actual_lot_at_commerce_return",value.lot(call.watch.drop.getUUID())!=null);
        fact(call,"fixture_lot_at_commerce_return",call.watch.fixtureCommerce.lot(call.watch.drop.getUUID())!=null);
    });}
    public static void target(LivingEntity value){observe(call->{
        call.lastReturnedTarget=value;
        if(call.ownerDepth==0)NativeCoreDamageObservation.escrowTarget(call.watch,value);
        fact(call,"target",value==null?"none":value.getUUID().toString());
    });}
    public static void targetAlive(LivingEntity value,boolean alive){observe(call->{
        fact(call,"target_alive",alive);
        if(alive&&call.ownerDepth==0)captureFirstLiveTarget(call,value);
    });}
    private static void captureFirstLiveTarget(Call call,LivingEntity value){
        var watch=call.watch;
        if(watch.liveTargetAttempted)return;
        watch.liveTargetAttempted=true;
        try{
            var row=new LinkedHashMap<String,Object>();
            row.put("native_phase",call.phase);row.put("captured_call",watch.calls);
            row.put("body_tick_at_call_entry",call.facts.get("body_tick"));
            row.put("actual_target_alive_return",true);
            row.put("same_as_last_getTarget_return",value==call.lastReturnedTarget);
            row.put("target_uuid",value.getUUID().toString());
            row.put("target_type",bounded(String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(value.getType()))));
            row.put("target_java_class",bounded(value.getClass().getName()));
            row.put("target_tick",value.tickCount);
            row.put("target_position",List.of(coordinate(value.getX()),coordinate(value.getY()),coordinate(value.getZ())));
            var removal=value.getRemovalReason();
            row.put("target_removed",value.isRemoved());row.put("target_removal_reason",removal==null?"none":removal.name());
            row.put("original_context_captured",watch.targetContextCaptured);
            row.put("same_as_watched_body",value==watch.body);
            if(watch.targetContextCaptured){
                row.put("same_as_original_boss",value==watch.originalBoss);
                row.put("same_as_original_player",value==watch.originalPlayer);
                int helperIndex=-1;
                for(int i=0;i<watch.originalHelpers.size();i++)if(value==watch.originalHelpers.get(i)){helperIndex=i;break;}
                row.put("original_helper_reference_index",helperIndex);
                row.put("held_helper_reference_count",watch.originalHelpers.size());
                row.put("held_helper_references_omitted",watch.omittedHelperReferences);
            }else row.put("original_reference_relations","unavailable");
            row.put("target_nbt_provenance","unavailable: no noninitializing existing-field accessor bound");
            var setter=watch.lastCapturedTargetSetter;
            var assignment=new LinkedHashMap<String,Object>();
            assignment.put("observed",setter!=null);
            if(setter!=null){
                assignment.put("sequence",setter.sequence());assignment.put("body_tick_at_entry",setter.bodyTick());
                assignment.put("argument_uuid_at_entry",setter.argumentUuid());
                assignment.put("argument_same_as_actual_target",setter.argument()==value);
                assignment.put("returned_normally",watch.lastCapturedTargetSetterReturned);
                assignment.put("caller_frames",setter.callerFrames());
            }
            assignment.put("scope","Last captured nonnull setter attempt; no accepted-state requery; first32 stack requests only");
            row.put("last_captured_setter",Map.copyOf(assignment));
            row.put("setter_calls_at_snapshot",watch.targetSetterCalls);
            row.put("setter_stack_requests_at_snapshot",watch.targetSetterStackRequests);
            row.put("uncaptured_setters_at_snapshot",watch.uncapturedTargetSetters);
            watch.firstLiveTarget=Map.copyOf(row);
        }catch(Throwable unavailable){watch.targetErrors++;}
        finally{watch.lastCapturedTargetSetter=null;}
    }
    public static TargetAssignment beginTargetAssignment(Mob body,LivingEntity argument){
        try{
            var watch=armed;
            if(watch==null||watch.closed||!watch.observeTargetAssignments||body!=watch.body
                    ||watch.thread!=Thread.currentThread())return null;
            watch.targetSetterCalls++;
            if(argument==null){watch.nullTargetSetterCalls++;return null;}
            if(watch.liveTargetAttempted||watch.targetSetterStackRequests>=MAX_TARGET_SETTER_STACKS){
                watch.uncapturedTargetSetters++;return null;
            }
            watch.targetSetterStackRequests++;
            var frames=StackWalker.getInstance().walk(values->values.skip(1).limit(MAX_TARGET_STACK_FRAMES)
                    .map(frame->bounded(frame.getClassName()+"."+frame.getMethodName()+":"+frame.getLineNumber())).toList());
            return new TargetAssignment(watch,argument,argument.getUUID().toString(),watch.targetSetterCalls,body.tickCount,frames);
        }catch(Throwable unavailable){
            try{var watch=armed;if(watch!=null&&body==watch.body&&watch.thread==Thread.currentThread())watch.targetErrors++;}
            catch(Throwable ignored){}
            return null;
        }
    }
    public static void endTargetAssignment(TargetAssignment assignment,boolean returnedNormally){
        if(assignment==null)return;
        try{
            var watch=assignment.watch();
            if(watch.closed||watch.liveTargetAttempted||watch.thread!=Thread.currentThread())return;
            watch.lastCapturedTargetSetter=assignment;watch.lastCapturedTargetSetterReturned=returnedNormally;
        }catch(Throwable unavailable){try{assignment.watch().targetErrors++;}catch(Throwable ignored){}}
    }
    private static Object coordinate(double value){return Double.isFinite(value)?value:"nonfinite";}
    private static String bounded(String value){return value.length()<=128?value:value.substring(0,112)+"...[truncated]";}
    private static void reportFirstLiveTarget(Watch watch,String trigger){
        try{
            if(watch.liveTargetReported)return;watch.liveTargetReported=true;
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("status","diagnostic_only");row.put("trigger",bounded(trigger));
            row.put("snapshot_scope","First reached actual live-target predicate within first256 escrow calls; retained on success or failure");
            row.put("setter_scope","Exact armed original body/thread only; argument/caller facts are not proof of accepted assignment");
            row.put("captured",watch.firstLiveTarget!=null);row.put("capture_attempted",watch.liveTargetAttempted);
            row.put("setter_observer_enabled",watch.observeTargetAssignments);row.put("target_observation_errors",watch.targetErrors);
            row.put("setter_calls",watch.targetSetterCalls);row.put("null_setter_calls",watch.nullTargetSetterCalls);
            row.put("setter_stack_requests",watch.targetSetterStackRequests);row.put("uncaptured_setters",watch.uncapturedTargetSetters);
            row.put("stack_frame_scope","First8 frames after observer, each at most128 characters; may omit deeper callers");
            row.put("snapshot",watch.firstLiveTarget==null?Map.of():watch.firstLiveTarget);
            String json=new GsonBuilder().setPrettyPrinting().create().toJson(row);
            if(json.getBytes(StandardCharsets.UTF_8).length>4096||json.lines().anyMatch(line->line.length()>512)){
                LogUtils.getLogger().warn("HG_NPC_CORE_LIVE_TARGET_UNAVAILABLE payload_bound");return;
            }
            LogUtils.getLogger().info("HG_NPC_CORE_LIVE_TARGET {}",json);
        }catch(Throwable unavailable){
            try{LogUtils.getLogger().warn("HG_NPC_CORE_LIVE_TARGET_UNAVAILABLE observation_failed");}catch(Throwable ignored){}
        }
    }
    public static void query(AABB bounds,List<?> value){observe(call->{
        fact(call,"query_bounds",List.of(bounds.minX,bounds.minY,bounds.minZ,bounds.maxX,bounds.maxY,bounds.maxZ));
        fact(call,"filtered_drop_count",value.size());
        if(value.size()==1){
            Object selected=value.getFirst();
            fact(call,"selected_drop_same_object",selected==call.watch.drop);
            if(selected instanceof Entity entity)fact(call,"selected_drop_uuid",entity.getUUID().toString());
        }
    });}
    public static Scope enterCollect(HunterEntity body,ItemEntity drop){
        try{
            var call=current.get();if(call==null||body!=call.watch.body)return null;
            var saved=new Scope(call,call.phase,call.ownerDepth,call.watchedOwner);
            call.phase="collect";fact(call,"entered",true);fact(call,"drop_same_object",drop==call.watch.drop);return saved;
        }catch(Throwable unavailable){return null;}
    }
    public static Scope enterOwner(HunterEntity body,ItemEntity drop){
        try{
            var call=current.get();if(call==null||body!=call.watch.body)return null;
            var saved=new Scope(call,call.phase,call.ownerDepth,call.watchedOwner);
            call.ownerDepth++;call.watchedOwner=drop==call.watch.drop;
            if(call.watchedOwner)fact(call,"entered",true);
            return saved;
        }catch(Throwable unavailable){return null;}
    }
    public static void leave(Scope saved){
        if(saved==null)return;
        try{saved.call.phase=saved.phase;saved.call.ownerDepth=saved.ownerDepth;saved.call.watchedOwner=saved.watchedOwner;}
        catch(Throwable unavailable){saved.call.watch.errors++;}
    }
    public static void owner(UUID value){observe(call->fact(call,"owner",value==null?"none":value.toString()));}
    public static void party(String site,NativeAegisDiscovery.NpcParty value){observe(call->{
        fact(call,site+"_present",value!=null);
        if(value!=null)fact(call,site+"_matches_expected",value.equals(call.watch.party));
    });}
    public static void loaded(UUID id,Entity value){observe(call->{
        if(id.equals(call.watch.drop.getUUID())){
            fact(call,"loaded_drop_same_object",value==call.watch.drop);
            fact(call,"loaded_drop_present",value!=null);
        }else if(id.equals(call.watch.body.getUUID())){
            fact(call,"loaded_body_same_object",value==call.watch.body);
            fact(call,"loaded_body_present",value!=null);
        }
    });}
    public static void finish(Watch watch,String trigger){
        if(watch==null)return;
        try{
            if(watch.reported)return;watch.reported=true;
            reportFirstLiveTarget(watch,trigger);
            NativeCoreDamageObservation.finish(watch,trigger);
            finishPickupVerdicts(watch,trigger);
            finishDropObservation(watch,trigger);
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("status","diagnostic_only");
            row.put("trigger",trigger);row.put("original_body",watch.body.getUUID().toString());
            row.put("original_drop",watch.drop.getUUID().toString());row.put("expected_party",watch.party);
            row.put("armed_at_existing_fixture_tick",watch.armedAtExistingFixtureTick);
            row.put("native_tick_calls",watch.calls);row.put("same_uuid_other_body_calls",watch.otherObjectCalls);
            row.put("observed_collection_returns",watch.collectionReturns);
            row.put("observed_collection_true_returns",watch.collectionTrue);
            row.put("capture_limit",MAX_CALLS);row.put("uncaptured_calls",watch.droppedCalls);
            row.put("observation_errors",watch.errors);
            row.put("captured_tick_completions",watch.capturedTickCompletions);
            row.put("return_classification_errors",watch.classificationErrors);
            row.put("tick_return_counts",new LinkedHashMap<>(watch.tickReturnCounts));
            row.put("return_class_scope","Original completion classified from already captured tap values within first256 calls; grouped branches stay grouped. Missing, abrupt, nested and observer-incomplete states are explicit. First/last rows retain their own class and call sequence; no new authority or accepted-target query.");
            row.put("semantics","First/last captured invocations among the first 256 calls; returned_normally distinguishes native throws. Last returned value per call site; absent keys were not observed. Poses are entry reads; lot-after is a pure post-call map read. Later uncaptured calls are counted only. No authority recheck.");
            row.put("first",watch.first==null?Map.of():watch.first);row.put("last",watch.last==null?Map.of():watch.last);
            String json=new GsonBuilder().setPrettyPrinting().create().toJson(row);
            if(json.getBytes(StandardCharsets.UTF_8).length>8192||json.lines().anyMatch(line->line.length()>512)){
                LogUtils.getLogger().warn("HG_NPC_CORE_COLLECTION_UNAVAILABLE payload_bound");return;
            }
            LogUtils.getLogger().info("HG_NPC_CORE_COLLECTION {}",json);
        }catch(Throwable unavailable){
            try{LogUtils.getLogger().warn("HG_NPC_CORE_COLLECTION_UNAVAILABLE observation_failed");}catch(Throwable ignored){}
        }finally{close(watch);}
    }
    public static void close(Watch watch){
        if(watch==null)return;
        closeDropObservation(watch);
        try{
            watch.closed=true;NativeCoreDamageObservation.close(watch);if(armed==watch)armed=null;if(current.get()!=null&&current.get().watch==watch)current.remove();
            watch.originalBoss=null;watch.originalPlayer=null;watch.originalHelpers=List.of();watch.lastCapturedTargetSetter=null;
        }
        catch(Throwable ignored){}
    }
    // Public event witness for the original phase0 drop; never collection authority.
    private static final class DropRows {
        final int limit;
        long matched,omitted;
        Map<String,Object> first,last;
        DropRows(int limit){this.limit=limit;}
    }
    private static final class DropObservation {
        Level level;
        volatile boolean active;
        boolean registrationComplete,cleanupComplete=true,reported,stackRequested,stackHasMore,stackAvailable;
        long wrongThread,wrongWorld,errors,registrationErrors,unregisterAttempts,unregisterErrors;
        int registrations,stackTruncatedFrames;
        final DropRows pre=new DropRows(64),post=new DropRows(16),leave=new DropRows(4);
        Map<String,Object> context=Map.of();
        List<String> firstLeaveStack=List.of();
        long finalReturns,finalReturnsOmitted,finalVerdictErrors,finalWrongThread,finalWrongWorld,postDelayRefusals;
        long firstRefusalNano,firstCollectionNano;
        Map<String,Object> firstFinalRefusal=Map.of(),firstOriginalCollection=Map.of();
    }
    private static void armDropObservation(Watch watch){
        DropObservation state=null;
        try{
            if(!Boolean.getBoolean("huntersgates.npcCoreDamageObservation"))return;
            state=new DropObservation();watch.dropObservation=state;
            state.level=watch.drop.level();
            var context=new LinkedHashMap<String,Object>();
            context.put("body_uuid",watch.body.getUUID().toString());
            context.put("drop_uuid",watch.drop.getUUID().toString());context.put("drop_id",watch.drop.getId());
            context.put("expected_player_known",watch.originalPlayer!=null);
            if(watch.originalPlayer!=null){
                context.put("expected_player_uuid",watch.originalPlayer.getUUID().toString());
                context.put("expected_player_id",watch.originalPlayer.getId());
            }
            state.context=Map.copyOf(context);
            // A previous failed unregister may leave only static, noncapturing listeners.
            if(dropCleanupPending&&!unregisterDropListeners(state))return;
            state.cleanupComplete=false;dropCleanupPending=true;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ItemEntityPickupEvent.Pre.class,DROP_PRE);
            state.registrations++;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ItemEntityPickupEvent.Post.class,DROP_POST);
            state.registrations++;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityLeaveLevelEvent.class,DROP_LEAVE);
            state.registrations++;
            state.registrationComplete=true;state.active=true;
        }catch(Throwable unavailable){
            if(state!=null){
                try{state.registrationErrors++;state.active=false;unregisterDropListeners(state);}
                catch(Throwable ignored){}
            }
            try{LogUtils.getLogger().warn("HG_NPC_CORE_DROP_UNAVAILABLE registration_failed");}catch(Throwable ignored){}
        }
    }
    private static boolean unregisterDropListeners(DropObservation state){
        synchronized(state){state.active=false;}boolean complete=true;
        for(var listener:List.of(DROP_PRE,DROP_POST,DROP_LEAVE)){
            try{state.unregisterAttempts++;NeoForge.EVENT_BUS.unregister(listener);}
            catch(Throwable unavailable){state.unregisterErrors++;complete=false;}
        }
        state.cleanupComplete=complete;dropCleanupPending=!complete;return complete;
    }
    private static void observeDropEvent(int kind,Object event){
        Watch watch=null;DropObservation state=null;
        try{
            watch=armed;if(watch==null)return;
            state=watch.dropObservation;if(state==null||!state.active)return;
            Entity item=kind==2?((EntityLeaveLevelEvent)event).getEntity()
                    :((ItemEntityPickupEvent)event).getItemEntity();
            if(item!=watch.drop)return; // Never follow another object, even with the same UUID.
            synchronized(state){
                if(!state.active||watch.closed||armed!=watch||watch.dropObservation!=state)return;
                if(watch.thread!=Thread.currentThread()){state.wrongThread++;return;}
                if(item.level()!=state.level||(kind==2&&((EntityLeaveLevelEvent)event).getLevel()!=state.level)){
                    state.wrongWorld++;return;
                }
                var rows=kind==0?state.pre:kind==1?state.post:state.leave;
                long sequence=++rows.matched;
                if(sequence>rows.limit){rows.omitted++;return;}
                long nano=System.nanoTime();
                if(kind==2&&!state.stackRequested){
                    state.stackRequested=true;
                    try{
                        var captured=StackWalker.getInstance().walk(frames->frames.skip(1).limit(25)
                                .map(frame->frame.getClassName()+"."+frame.getMethodName()+":"+frame.getLineNumber()).toList());
                        state.stackHasMore=captured.size()>24;
                        var kept=new ArrayList<String>();
                        for(int i=0;i<Math.min(24,captured.size());i++){
                            String frame=captured.get(i);
                            if(frame.length()>128)state.stackTruncatedFrames++;
                            kept.add(bounded(frame));
                        }
                        state.firstLeaveStack=List.copyOf(kept);state.stackAvailable=true;
                    }catch(Throwable unavailable){state.errors++;}
                }
                var row=new LinkedHashMap<String,Object>();
                row.put("seq",sequence);row.put("nano",Long.toString(nano));
                row.put("body_tick",watch.body.tickCount);row.put("drop_tick",watch.drop.tickCount);
                row.put("removed",watch.drop.isRemoved());row.put("alive",watch.drop.isAlive());
                var reason=watch.drop.getRemovalReason();
                row.put("reason",reason==null?"none":reason.name());
                if(kind==1){
                    var post=(ItemEntityPickupEvent.Post)event;
                    row.put("original_count",post.getOriginalStack().getCount());
                    row.put("current_count",post.getCurrentStack().getCount());
                }else row.put("current_count",watch.drop.getItem().getCount());
                if(kind!=2){
                    var pickup=(ItemEntityPickupEvent)event;
                    var player=pickup.getPlayer();
                    var playerUuid=player.getUUID();
                    row.put("player_uuid",playerUuid.toString());row.put("player_id",player.getId());
                    row.put("player_type",bounded(String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(player.getType()))));
                    row.put("player_ref",watch.originalPlayer==null?"unknown":player==watch.originalPlayer);
                    row.put("player_uuid_match",watch.originalPlayer==null?"unknown":playerUuid.equals(watch.originalPlayer.getUUID()));
                    if(kind==0){
                        row.put("delay",watch.drop.hasPickUpDelay());
                        var target=watch.drop.getTarget();row.put("target",target==null?"none":target.toString());
                        row.put("pre",String.valueOf(((ItemEntityPickupEvent.Pre)event).canPickup()));
                    }
                }
                var snapshot=Map.copyOf(row);
                if(rows.first==null)rows.first=snapshot;
                rows.last=snapshot;
            }
        }catch(Throwable unavailable){
            if(state!=null)try{synchronized(state){state.errors++;}}catch(Throwable ignored){}
        }
    }
    private static Map<String,Object> dropRows(DropRows rows){
        var value=new LinkedHashMap<String,Object>();
        value.put("limit",rows.limit);value.put("matched",rows.matched);value.put("omitted",rows.omitted);
        value.put("first",rows.first==null?Map.of():rows.first);
        // Do not duplicate a sole event or its callback stack.
        value.put("latest",rows.last==null||rows.last==rows.first?Map.of():rows.last);
        return value;
    }
    /** Observes the original public hook's returned event after every event listener. */
    public static void pickupPreReturned(ItemEntity item,Player player,ItemEntityPickupEvent.Pre event){
        Watch watch=null;DropObservation state=null;
        try{
            watch=armed;if(watch==null||watch.closed||item!=watch.drop||player!=watch.originalPlayer)return;
            state=watch.dropObservation;if(state==null||!state.active)return;
            synchronized(state){
                if(!state.active||watch.closed||armed!=watch||watch.dropObservation!=state)return;
                if(watch.thread!=Thread.currentThread()){state.finalWrongThread++;return;}
                if(item.level()!=state.level||player.level()!=state.level){state.finalWrongWorld++;return;}
                long sequence=++state.finalReturns;
                if(sequence>state.pre.limit){state.finalReturnsOmitted++;return;}
                if(event==null||event.getItemEntity()!=item||event.getPlayer()!=player||event.canPickup()==null){
                    state.finalVerdictErrors++;return;
                }
                if(event.canPickup()!=TriState.FALSE||item.hasPickUpDelay())return;
                state.postDelayRefusals++;
                if(!state.firstFinalRefusal.isEmpty())return;
                long nano=System.nanoTime();
                var row=new LinkedHashMap<String,Object>();
                row.put("seq",sequence);row.put("nano",Long.toString(nano));
                row.put("body_tick",watch.body.tickCount);row.put("drop_tick",item.tickCount);
                row.put("item_ref",item==watch.drop);row.put("player_ref",player==watch.originalPlayer);
                row.put("player_uuid",player.getUUID().toString());row.put("final_pre","FALSE");row.put("delay",false);
                row.put("current_count",item.getItem().getCount());row.put("removed",item.isRemoved());row.put("alive",item.isAlive());
                try{
                    var frames=StackWalker.getInstance().walk(stream->stream.skip(1).limit(9).toList());
                    var kept=new ArrayList<String>();int truncated=0;boolean playerTouch=false;
                    for(int i=0;i<Math.min(8,frames.size());i++){
                        var frame=frames.get(i);
                        if(frame.getClassName().equals("net.minecraft.world.entity.item.ItemEntity")
                                &&frame.getMethodName().equals("playerTouch"))playerTouch=true;
                        String value=frame.getClassName()+"."+frame.getMethodName()+":"+frame.getLineNumber();
                        if(value.length()>128)truncated++;
                        kept.add(bounded(value));
                    }
                    row.put("caller_frames",List.copyOf(kept));row.put("caller_more",frames.size()>8);
                    row.put("caller_truncated_frames",truncated);row.put("item_player_touch_frame",playerTouch);
                }catch(Throwable unavailable){state.finalVerdictErrors++;row.put("caller_unavailable",true);}
                state.firstFinalRefusal=Map.copyOf(row);state.firstRefusalNano=nano;
            }
        }catch(Throwable unavailable){
            if(state!=null)try{synchronized(state){state.finalVerdictErrors++;}}catch(Throwable ignored){}
        }
    }
    private static void rememberOriginalCollection(Call call){
        DropObservation state=null;
        try{
            var watch=call.watch;state=watch.dropObservation;
            if(state==null||!state.active||watch.closed||watch.thread!=Thread.currentThread()
                    ||!Boolean.TRUE.equals(call.facts.get("collect.drop_same_object")))return;
            synchronized(state){
                if(!state.active||watch.closed||armed!=watch||!state.firstOriginalCollection.isEmpty())return;
                long nano=System.nanoTime();var row=new LinkedHashMap<String,Object>();
                row.put("nano",Long.toString(nano));row.put("returned",true);row.put("drop_same_object",true);
                row.put("body_tick_at_call_entry",call.facts.getOrDefault("body_tick","unobserved"));
                row.put("drop_tick_at_call_entry",call.facts.getOrDefault("drop_tick","unobserved"));
                state.firstOriginalCollection=Map.copyOf(row);state.firstCollectionNano=nano;
            }
        }catch(Throwable unavailable){
            if(state!=null)try{synchronized(state){state.finalVerdictErrors++;}}catch(Throwable ignored){}
        }
    }
    private static void finishPickupVerdicts(Watch watch,String trigger){
        var state=watch.dropObservation;if(state==null)return;
        try{
            var row=new LinkedHashMap<String,Object>();
            synchronized(state){
                row.put("schema",1);row.put("status","diagnostic_only");row.put("trigger",bounded(trigger));
                row.put("context",state.context);
                row.put("scope","Actual fireItemPickupPre return after event dispatch, exact original player/item/thread/level. No pickup mutation or authority query.");
                row.put("final_return_limit",state.pre.limit);row.put("final_return_calls",state.finalReturns);
                row.put("final_return_omitted",state.finalReturnsOmitted);row.put("errors",state.finalVerdictErrors);
                row.put("wrong_thread",state.finalWrongThread);row.put("wrong_world",state.finalWrongWorld);
                row.put("post_delay_false_returns_within_cap",state.postDelayRefusals);
                row.put("post_delay_refusal_state",state.firstFinalRefusal.isEmpty()?"none_observed":"observed");
                row.put("first_post_delay_false_return",state.firstFinalRefusal);
                row.put("first_same_original_collect_true",state.firstOriginalCollection);
                row.put("observed_collection_returns",watch.collectionReturns);
                row.put("observed_collection_true_returns",watch.collectionTrue);
                row.put("sequence_observed",!state.firstFinalRefusal.isEmpty()&&!state.firstOriginalCollection.isEmpty()
                        &&Boolean.TRUE.equals(state.firstFinalRefusal.get("item_player_touch_frame"))
                        &&state.firstCollectionNano-state.firstRefusalNano>0&&state.finalVerdictErrors==0
                        &&state.finalWrongThread==0&&state.finalWrongWorld==0);
                row.put("limits","First post-delay FALSE within first 64 matching returns; one stack request, 8 frames/128 chars. Existing native collection and fixture assertions remain authoritative.");
            }
            String json=new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create().toJson(row);
            if(json.getBytes(StandardCharsets.UTF_8).length>4096||json.lines().anyMatch(line->line.length()>512)){
                LogUtils.getLogger().warn("HG_NPC_CORE_PICKUP_VERDICT_UNAVAILABLE payload_bound");return;
            }
            LogUtils.getLogger().info("HG_NPC_CORE_PICKUP_VERDICT {}",json);
        }catch(Throwable unavailable){
            try{LogUtils.getLogger().warn("HG_NPC_CORE_PICKUP_VERDICT_UNAVAILABLE observation_failed");}catch(Throwable ignored){}
        }
    }
    private static void finishDropObservation(Watch watch,String trigger){
        var state=watch.dropObservation;if(state==null)return;
        try{
            synchronized(state){
                if(state.reported)return;state.reported=true;state.active=false;
            }
            if(!state.cleanupComplete)unregisterDropListeners(state);
            var row=new LinkedHashMap<String,Object>();
            synchronized(state){
                row.put("schema",1);row.put("status","diagnostic_only");row.put("trigger",bounded(trigger));
                row.put("armed_tick",watch.armedAtExistingFixtureTick);row.put("context",state.context);
                row.put("scope","Exact item/thread/level. Pre is event-point state, Post follows Inventory.add true, leave is tracking end. No pickup verdict from leave.");
                row.put("rows_scope","First/latest successful snapshots within event caps; empty latest means no later retained event. Delay/target are Pre-only.");
                row.put("registration_complete",state.registrationComplete);row.put("registrations",state.registrations);
                row.put("registration_errors",state.registrationErrors);row.put("cleanup_complete",state.cleanupComplete);
                row.put("unregister_attempts",state.unregisterAttempts);row.put("unregister_errors",state.unregisterErrors);
                row.put("wrong_thread",state.wrongThread);row.put("wrong_world",state.wrongWorld);row.put("errors",state.errors);
                row.put("pre",dropRows(state.pre));row.put("post",dropRows(state.post));row.put("leave",dropRows(state.leave));
                row.put("stack_requested",state.stackRequested);row.put("stack_available",state.stackAvailable);
                row.put("stack_more",state.stackHasMore);
                row.put("stack_truncated_frames",state.stackTruncatedFrames);
                row.put("stack_scope","First leave only; 24 frames/128 chars after observer; deeper frames may be absent.");
                row.put("first_leave_stack",state.firstLeaveStack);
            }
            String json=new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create().toJson(row);
            if(json.getBytes(StandardCharsets.UTF_8).length>8192||json.lines().anyMatch(line->line.length()>512)){
                LogUtils.getLogger().warn("HG_NPC_CORE_DROP_UNAVAILABLE payload_bound");return;
            }
            LogUtils.getLogger().info("HG_NPC_CORE_DROP {}",json);
        }catch(Throwable unavailable){
            try{LogUtils.getLogger().warn("HG_NPC_CORE_DROP_UNAVAILABLE observation_failed");}catch(Throwable ignored){}
        }
    }
    private static void closeDropObservation(Watch watch){
        var state=watch.dropObservation;if(state==null)return;
        try{
            synchronized(state){state.active=false;}
            if(!state.cleanupComplete){
                unregisterDropListeners(state);
                if(state.reported)LogUtils.getLogger().warn("HG_NPC_CORE_DROP_CLEANUP complete={} errors={}",
                        state.cleanupComplete,state.unregisterErrors);
            }
        }catch(Throwable unavailable){
            try{LogUtils.getLogger().warn("HG_NPC_CORE_DROP_UNAVAILABLE cleanup_failed");}catch(Throwable ignored){}
        }finally{
            try{state.level=null;watch.dropObservation=null;}catch(Throwable ignored){}
        }
    }
    private static List<Double> position(Entity value){return List.of(value.getX(),value.getY(),value.getZ());}
    private NativeCoreCollectionObservation(){}
}

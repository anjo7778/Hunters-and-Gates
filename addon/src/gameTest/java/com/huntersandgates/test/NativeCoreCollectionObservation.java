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
import net.minecraft.world.phys.AABB;
import net.solocraft.entity.HunterEntity;

/** Development-only actual-call observation; never a source of collection authority. */
public final class NativeCoreCollectionObservation {
    private static final int MAX_CALLS=256;
    private static final int MAX_TARGET_SETTER_STACKS=32,MAX_TARGET_STACK_FRAMES=8,MAX_HELPER_REFERENCES=16;
    private static final String TARGET_ASSIGNMENTS="huntersgates.npcCoreTargetAssignments";
    private static volatile Watch armed;
    private static final ThreadLocal<Call> current=new ThreadLocal<>();

    public static final class Watch {
        final Thread thread=Thread.currentThread();
        final HunterEntity body;
        final ItemEntity drop;
        final NativeAegisDiscovery.NpcParty party;
        final CommerceState fixtureCommerce;
        final long armedAtExistingFixtureTick;
        long calls,otherObjectCalls,droppedCalls,errors,collectionReturns,collectionTrue;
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
        Watch(HunterEntity body,ItemEntity drop,NativeAegisDiscovery.NpcParty party,
                CommerceState fixtureCommerce,long now){
            this.body=body;this.drop=drop;this.party=party;
            this.fixtureCommerce=fixtureCommerce;armedAtExistingFixtureTick=now;
        }
    }
    public static final class Call {
        final Watch watch;
        final Map<String,Object> facts=new LinkedHashMap<>();
        String phase="tick";
        int ownerDepth;
        boolean watchedOwner;
        CommerceState actualCommerce;
        LivingEntity lastReturnedTarget;
        Call(Watch watch){this.watch=watch;}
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
                watch.observeTargetAssignments=Boolean.getBoolean(TARGET_ASSIGNMENTS);
                watch.targetContextCaptured=true;
            }catch(Throwable unavailable){watch.targetErrors++;}
            armed=watch;NativeCoreDamageObservation.arm(watch);return watch;
        }catch(Throwable unavailable){return null;}
    }
    public static Call begin(HunterEntity body){
        try{
            var watch=armed;
            if(watch==null||watch.closed||watch.thread!=Thread.currentThread()||current.get()!=null)return null;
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
            call.watch.collectionReturns++;if(Boolean.TRUE.equals(value))call.watch.collectionTrue++;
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
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("status","diagnostic_only");
            row.put("trigger",trigger);row.put("original_body",watch.body.getUUID().toString());
            row.put("original_drop",watch.drop.getUUID().toString());row.put("expected_party",watch.party);
            row.put("armed_at_existing_fixture_tick",watch.armedAtExistingFixtureTick);
            row.put("native_tick_calls",watch.calls);row.put("same_uuid_other_body_calls",watch.otherObjectCalls);
            row.put("observed_collection_returns",watch.collectionReturns);
            row.put("observed_collection_true_returns",watch.collectionTrue);
            row.put("capture_limit",MAX_CALLS);row.put("uncaptured_calls",watch.droppedCalls);
            row.put("observation_errors",watch.errors);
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
        try{
            watch.closed=true;NativeCoreDamageObservation.close(watch);if(armed==watch)armed=null;if(current.get()!=null&&current.get().watch==watch)current.remove();
            watch.originalBoss=null;watch.originalPlayer=null;watch.originalHelpers=List.of();watch.lastCapturedTargetSetter=null;
        }
        catch(Throwable ignored){}
    }
    private static List<Double> position(Entity value){return List.of(value.getX(),value.getY(),value.getZ());}
    private NativeCoreCollectionObservation(){}
}

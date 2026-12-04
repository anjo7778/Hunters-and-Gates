package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.society.commerce.CommerceState;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.solocraft.entity.HunterEntity;

/** Development-only actual-call observation; never a source of collection authority. */
public final class NativeCoreCollectionObservation {
    private static final int MAX_CALLS=256;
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
        Call(Watch watch){this.watch=watch;}
    }
    public record Scope(Call call,String phase,int ownerDepth,boolean watchedOwner){}

    public static Watch arm(HunterEntity body,ItemEntity drop,NativeAegisDiscovery.NpcParty party,
            CommerceState fixtureCommerce,long existingNow){
        try{
            if(!Boolean.getBoolean("huntersgates.npcAegisAcquisition")||armed!=null)return null;
            var watch=new Watch(body,drop,party,fixtureCommerce,existingNow);armed=watch;return watch;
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
        fact(call,"target",value==null?"none":value.getUUID().toString());
    });}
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
        try{watch.closed=true;if(armed==watch)armed=null;if(current.get()!=null&&current.get().watch==watch)current.remove();}
        catch(Throwable ignored){}
    }
    private static List<Double> position(Entity value){return List.of(value.getX(),value.getY(),value.getZ());}
    private NativeCoreCollectionObservation(){}
}

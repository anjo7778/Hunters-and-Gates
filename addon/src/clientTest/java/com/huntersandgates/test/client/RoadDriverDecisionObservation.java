package com.huntersandgates.test.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Default-off scalar witness for the already verified road subject.
 * Original driver/sweep/range calls run outside every observer lock.
 * No world scan, UUID lookup, chunk request, AI query or gameplay write is added.
 */
public final class RoadDriverDecisionObservation {
    private static final boolean ENABLED = Boolean.getBoolean("huntersgates.modernSmoke")
            && Boolean.getBoolean("huntersgates.journeyMovementChunkObservation");
    private static final int ACTIVE_LIMIT = 2, BLOCKER_LIMIT = 2, PASSENGER_LIMIT = 4;
    private static final int PAYLOAD_BYTES = 32_768, LINE_UNITS = 512, TEXT_UNITS = 64;
    private static final Gson COMPACT = new GsonBuilder().serializeNulls().create();
    private static final Gson JSON = new GsonBuilder().serializeNulls().setPrettyPrinting().create();
    private static final ThreadLocal<Call> CURRENT = new ThreadLocal<>();
    private static final AtomicLong ERRORS = new AtomicLong(), LATE = new AtomicLong(), WRONG_THREAD = new AtomicLong();
    private static final Object LIFECYCLE = new Object();
    private static volatile Subject current;
    private static volatile boolean terminalClosed;
    private static long subjects;

    private RoadDriverDecisionObservation() {}

    private static final class Subject {
        volatile ServerPlayer player;
        volatile Entity boarded, held;
        volatile ServerLevel world;
        volatile Thread owner;
        final String playerUuid, ticketUuid, vehicleUuid, entityUuid, dimension, ownerName;
        final boolean dimensionShortened, ownerNameShortened;
        final long boundNanos, boundWorldTick;
        long ordinal;
        final int boardedIdentity;
        int heldIdentity, active;
        volatile boolean closed;
        boolean saturated;
        String closeReason = "";
        long closedNanos, rowSequence, heldSamples, referenceChanges, driverEntries, normalReturns, abruptReturns;
        long maskedCalls, scopeRefusals, livingSweeps, trueLivingSweeps, winnerWrites, pendingWinnerUnwinds;
        long rangeEntries, rangeTrue, rangeFalse, rangeAbrupt, blockerEvictions, blockerRowsNotRetained;
        Map<String,Object> firstHeld, latestHeld, firstDriver, latestDriver, firstRangeFalse, latestRangeFalse, latestRangeTrue;
        final LinkedHashMap<String,Blocker> blockers = new LinkedHashMap<>();
        Subject(ServerPlayer p, Entity body, UUID ticket, UUID vehicle, UUID entity, long tick) {
            player=p; boarded=held=body; world=p.serverLevel(); owner=Thread.currentThread();
            playerUuid=p.getUUID().toString(); ticketUuid=ticket.toString(); vehicleUuid=vehicle.toString();
            entityUuid=entity.toString(); String fullDimension=world.dimension().location().toString();
            dimension=cut(fullDimension);dimensionShortened=fullDimension.length()>TEXT_UNITS;
            String fullOwnerName=owner.getName();ownerName=cut(fullOwnerName);ownerNameShortened=fullOwnerName.length()>TEXT_UNITS;
            boundNanos=System.nanoTime(); boundWorldTick=tick;
            boardedIdentity=heldIdentity=System.identityHashCode(body);
        }
    }
    private static final class RowBound extends RuntimeException {
        final int units;
        RowBound(int units){this.units=units;}
    }
    private static final class Blocker {
        Map<String,Object> first, latest;
        long completed;
    }
    /** Only an active original invocation retains candidate/native argument references. */
    public static final class Call {
        final Call previous;
        final Subject subject;
        final AutomobileEntity vehicle;
        final AutomobileEntity.Input input;
        final Entity passenger;
        final long id, beganNanos;
        final int depth;
        final boolean matched;
        LivingEntity winner;
        Map<String,Object> geometry, winnerState;
        String writtenReason, winnerUuid;
        long sweepNanos, winnerNanos;
        Call(Call previous, Subject subject, AutomobileEntity vehicle, AutomobileEntity.Input input,
                Entity passenger, long id, long beganNanos, int depth, boolean matched) {
            this.previous=previous; this.subject=subject; this.vehicle=vehicle; this.input=input;
            this.passenger=passenger; this.id=id; this.beganNanos=beganNanos; this.depth=depth; this.matched=matched;
        }
    }

    private static long increment(AtomicLong value) {
        return value.updateAndGet(v -> v == Long.MAX_VALUE ? v : v + 1);
    }
    private static long plus(Subject s,long value) {
        if(value==Long.MAX_VALUE){s.saturated=true;return value;}return value+1;
    }
    private static void error(){try{increment(ERRORS);}catch(Throwable ignored){}}
    private static void late(){try{increment(LATE);}catch(Throwable ignored){}}
    private static String text(long value){return Long.toString(value);}
    private static String cut(String value){
        if(value==null)return "";if(value.length()<=TEXT_UNITS)return value;
        int end=TEXT_UNITS;
        if(Character.isHighSurrogate(value.charAt(end-1))&&Character.isLowSurrogate(value.charAt(end)))end--;
        return value.substring(0,end);
    }
    /** Preserve every UTF16 unit in JSON before fragments can cross a surrogate pair. */
    private static String asciiJson(String json){
        StringBuilder out=new StringBuilder(json.length());
        for(int i=0;i<json.length();i++){
            char value=json.charAt(i);
            if(value<128)out.append(value);
            else{
                out.append('\\').append('u');
                for(int shift=12;shift>=0;shift-=4)out.append("0123456789abcdef".charAt((value>>>shift)&15));
            }
        }
        return out.toString();
    }
    private static boolean wellFormed(String value){
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);
            if(Character.isHighSurrogate(c)){
                if(++i>=value.length()||!Character.isLowSurrogate(value.charAt(i)))return false;
            }else if(Character.isLowSurrogate(c))return false;
        }
        return true;
    }
    private static Map<String,Object> frozen(Map<String,Object> value){
        return Collections.unmodifiableMap(new LinkedHashMap<>(value));
    }
    private static List<Object> list(Object... values){
        List<Object> out=new ArrayList<>(values.length);Collections.addAll(out,values);return Collections.unmodifiableList(out);
    }
    private static List<Object> point(double x,double y,double z){
        return list(Double.toString(x),Double.toString(y),Double.toString(z));
    }
    private static List<Object> box(AABB value){
        return list(Double.toString(value.minX),Double.toString(value.minY),Double.toString(value.minZ),
                Double.toString(value.maxX),Double.toString(value.maxY),Double.toString(value.maxZ));
    }
    private static boolean owner(Subject s){
        return s!=null&&s==current&&!terminalClosed&&!s.closed&&Thread.currentThread()==s.owner;
    }
    private static boolean live(Call call){
        return call!=null&&call.matched&&CURRENT.get()==call&&owner(call.subject)
                &&call.vehicle==call.subject.held;
    }

    /** Called only with the fixture's original verified player/body/identities and original world tick. */
    public static void held(ServerPlayer player,Entity body,UUID ticket,UUID vehicle,UUID entity,
            long originalWorldTick,boolean boarding){
        if(!ENABLED)return;
        try{
            if(terminalClosed){late();return;}
            if(player==null||body==null||ticket==null||vehicle==null||entity==null)return;
            Subject s=current;
            if(boarding){
                Subject next=new Subject(player,body,ticket,vehicle,entity,originalWorldTick);
                synchronized(LIFECYCLE){
                    if(terminalClosed){closeSubject(next,"terminal_won_before_publication");late();return;}
                    s=current;
                    if(s!=null)closeSubject(s,"next_original_verified_road_boarding");
                    next.ordinal=subjects==Long.MAX_VALUE?subjects:++subjects;
                    current=s=next;
                }
            }else{
                if(!owner(s)||s.player!=player||!s.ticketUuid.equals(ticket.toString())
                        ||!s.vehicleUuid.equals(vehicle.toString())||!s.entityUuid.equals(entity.toString())){
                    if(s!=null&&!s.closed&&Thread.currentThread()!=s.owner)increment(WRONG_THREAD);
                    late();return;
                }
                synchronized(s){
                    if(!owner(s)){late();return;}
                    if(s.held!=body)s.referenceChanges=plus(s,s.referenceChanges);
                    s.held=body;s.heldIdentity=System.identityHashCode(body);
                }
            }
            long at=System.nanoTime();
            Map<String,Object> state=pair(s,body,player,originalWorldTick,at,null,false);
            synchronized(s){
                if(!owner(s)||s.held!=body){late();return;}
                s.heldSamples=plus(s,s.heldSamples);
                Map<String,Object> row=row(s,"fixture_held",at,state);
                if(s.firstHeld==null)s.firstHeld=row;s.latestHeld=row;
            }
        }catch(Throwable ignored){error();}
    }
    public static void release(ServerPlayer player,UUID ticket){
        if(!ENABLED)return;
        try{
            Subject s=current;
            if(s!=null&&s.player==player&&ticket!=null&&s.ticketUuid.equals(ticket.toString())){
                if(!owner(s)){if(!s.closed)increment(WRONG_THREAD);late();return;}
                closeSubject(s,"original_road_release");
            }
        }catch(Throwable ignored){error();}
    }

    /** Masks unmatched/nested invocations so they cannot borrow an outer winner. */
    public static Call begin(AutomobileEntity vehicle,AutomobileEntity.Input input,Entity passenger){
        if(!ENABLED)return null;
        Call installed=null;Subject reserved=null;
        try{
            Call previous=CURRENT.get();Subject s=current;
            int depth=previous==null?1:previous.depth+1;
            if(s!=null&&!s.closed&&s.held==vehicle&&Thread.currentThread()!=s.owner)increment(WRONG_THREAD);
            boolean matched=owner(s)&&s.held==vehicle&&depth<=ACTIVE_LIMIT;
            long id=0;
            if(s!=null){
                synchronized(s){
                    if(matched&&owner(s)&&s.held==vehicle&&s.active<ACTIVE_LIMIT){
                        s.active++;reserved=s;s.driverEntries=plus(s,s.driverEntries);id=s.driverEntries;
                    }else{
                        matched=false;
                        if(!s.closed){s.maskedCalls=plus(s,s.maskedCalls);if(depth>ACTIVE_LIMIT||s.active>=ACTIVE_LIMIT)s.scopeRefusals=plus(s,s.scopeRefusals);}
                    }
                }
            }
            installed=new Call(previous,matched?s:null,matched?vehicle:null,matched?input:null,
                    matched?passenger:null,id,System.nanoTime(),depth,matched);
            CURRENT.set(installed);return installed;
        }catch(Throwable ignored){
            if(reserved!=null){try{synchronized(reserved){if(reserved.active>0)reserved.active--;reserved.scopeRefusals=plus(reserved,reserved.scopeRefusals);}}catch(Throwable ignoredReservation){}}
            // On observer failure do not let the original nested call borrow an outer scope.
            try{CURRENT.remove();}catch(Throwable ignoredAgain){}
            error();return null;
        }
    }
    private static void restore(Call call){
        try{if(call.previous==null)CURRENT.remove();else CURRENT.set(call.previous);}catch(Throwable ignored){error();}
    }
    /** Receives the original second intersectsSweep operands/result; the candidate box is never reread. */
    public static void livingSweep(LivingEntity candidate,AABB padded,Vec3 movement,AABB returnedBox,boolean result){
        if(!ENABLED)return;
        try{
            Call call=CURRENT.get();if(!live(call))return;
            Subject s=call.subject;
            synchronized(s){
                if(!live(call)){late();return;}
                s.livingSweeps=plus(s,s.livingSweeps);
                if(result)s.trueLivingSweeps=plus(s,s.trueLivingSweeps);
            }
            if(!result)return;
            Map<String,Object> geometry=new LinkedHashMap<>();
            geometry.put("original_intersects_sweep",true);
            geometry.put("filter_scope","element_returned_by_original_filtered_living_query");
            geometry.put("filter_limits","Rejected candidates and individual filter operand timestamps are not retained or requeried.");
            geometry.put("padded_native_body",box(padded));
            geometry.put("original_sweep",point(movement.x,movement.y,movement.z));
            geometry.put("original_candidate_box",box(returnedBox));
            call.winner=candidate;call.geometry=frozen(geometry);call.sweepNanos=System.nanoTime();
        }catch(Throwable ignored){error();}
    }
    /** Called after the original pedestrian stopReason field write has returned normally. */
    public static void pedestrianReasonWritten(String originalReason){
        if(!ENABLED)return;
        try{
            Call call=CURRENT.get();if(!live(call)||call.winner==null||call.geometry==null)return;
            if(originalReason==null||!originalReason.startsWith("pedestrian:")){error();return;}
            String uuid=originalReason.substring("pedestrian:".length());
            if(!uuid.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")){error();return;}
            call.winnerNanos=System.nanoTime();call.writtenReason=originalReason;call.winnerUuid=uuid;
            Map<String,Object> state=decisionState(call,call.winnerNanos);
            Map<String,Object> out=new LinkedHashMap<>(state);
            out.put("winner",body(call.subject,call.winner,uuid,call.passenger,true));
            out.put("geometry",call.geometry);out.put("sweep_observed_nanos",text(call.sweepNanos));
            out.put("winner_write_observed_nanos",text(call.winnerNanos));
            out.put("original_written_reason",originalReason);
            call.winnerState=frozen(out);
            synchronized(call.subject){
                if(live(call))call.subject.winnerWrites=plus(call.subject,call.subject.winnerWrites);
                else late();
            }
        }catch(Throwable ignored){error();}
    }

    /** Original method exceptions still unwind; observer completion is contained and cannot replace them. */
    public static void end(Call call,boolean returned,String originalStopReason){
        if(call==null)return;
        try{
            if(!call.matched)return;
            Subject s=call.subject;
            if(!live(call)){late();return;}
            long at=System.nanoTime();
            Map<String,Object> values=new LinkedHashMap<>();
            values.put("driver_call",text(call.id));values.put("began_nanos",text(call.beganNanos));
            values.put("completion_observed_nanos",text(at));values.put("original_normal_return",returned);
            values.put("original_stop_reason",returned?cut(originalStopReason):null);
            values.put("stop_reason_shortened",returned&&originalStopReason!=null&&originalStopReason.length()>TEXT_UNITS);
            values.put("winner_write_reached",call.writtenReason!=null);
            values.put("winning_geometry_without_completed_reason",call.geometry!=null&&call.writtenReason==null);
            values.put("pending_geometry",call.geometry!=null&&call.writtenReason==null?call.geometry:null);
            values.put("original_input",returned&&call.input!=null?list(call.input.accelerating,call.input.braking,
                    Float.toString(call.input.steering)):null);
            Map<String,Object> state=call.winnerState;
            if(state==null){
                try{state=decisionState(call,at);}catch(Throwable failed){
                    error();state=Map.of("state","observer_scalar_copy_failed","error_class",cut(failed.getClass().getName()));
                }
            }
            values.put("scalar_state",state);
            synchronized(s){
                if(!live(call)){late();return;}
                if(returned)s.normalReturns=plus(s,s.normalReturns);else s.abruptReturns=plus(s,s.abruptReturns);
                if(!returned&&call.geometry!=null&&call.writtenReason==null)s.pendingWinnerUnwinds=plus(s,s.pendingWinnerUnwinds);
                Map<String,Object> row=row(s,"original_driver_completion",at,frozen(values));
                if(s.firstDriver==null)s.firstDriver=row;s.latestDriver=row;
                if(call.writtenReason!=null&&call.winnerState!=null){
                    Blocker b=s.blockers.remove(call.winnerUuid);
                    if(b==null){
                        if(s.blockers.size()==BLOCKER_LIMIT){
                            String eldest=s.blockers.keySet().iterator().next();s.blockers.remove(eldest);
                            s.blockerEvictions=plus(s,s.blockerEvictions);
                        }
                        b=new Blocker();
                    }
                    b.completed=plus(s,b.completed);
                    if(b.first==null)b.first=row;
                    else if(b.latest!=b.first)s.blockerRowsNotRetained=plus(s,s.blockerRowsNotRetained);
                    b.latest=row;s.blockers.put(call.winnerUuid,b);
                }
            }
        }catch(Throwable ignored){error();}
        finally{
            try{
                if(call.matched&&call.subject!=null)synchronized(call.subject){if(call.subject.active>0)call.subject.active--;}
                call.winner=null;call.geometry=null;call.winnerState=null;call.writtenReason=null;call.winnerUuid=null;
            }catch(Throwable ignored){error();}
            restore(call);
        }
    }

    /** Original owner-scoped query result only: no new range predicate or chunk lookup. */
    public static void range(Entity originalBody,long originalChunkKey,boolean returned,boolean value){
        if(!ENABLED)return;
        try{
            Subject s=current;
            if(!owner(s)||s.held!=originalBody){
                if(s!=null&&!s.closed&&s.held==originalBody&&Thread.currentThread()!=s.owner)increment(WRONG_THREAD);
                return;
            }
            long at=System.nanoTime(),gameTick=s.world.getGameTime();
            Map<String,Object> state=pair(s,originalBody,s.player,gameTick,at,null,false);
            Map<String,Object> out=new LinkedHashMap<>(state);
            out.put("original_chunk_key",text(originalChunkKey));out.put("original_normal_return",returned);
            out.put("original_range_result",returned?value:null);
            synchronized(s){
                if(!owner(s)||s.held!=originalBody){late();return;}
                s.rangeEntries=plus(s,s.rangeEntries);
                if(!returned){s.rangeAbrupt=plus(s,s.rangeAbrupt);return;}
                Map<String,Object> row=row(s,"original_entity_ticking_range",at,frozen(out));
                if(value){s.rangeTrue=plus(s,s.rangeTrue);s.latestRangeTrue=row;}
                else{s.rangeFalse=plus(s,s.rangeFalse);if(s.firstRangeFalse==null)s.firstRangeFalse=row;s.latestRangeFalse=row;}
            }
        }catch(Throwable ignored){error();}
    }

    private static Map<String,Object> pair(Subject s,Entity vehicle,ServerPlayer player,long gameTick,long observed,Entity argument,boolean argumentObserved){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("state_observed_nanos",text(observed));out.put("game_tick",text(gameTick));
        out.put("vehicle",body(s,vehicle,s.entityUuid,argument,argumentObserved));
        out.put("armed_player",body(s,player,s.playerUuid,argument,argumentObserved));
        out.put("scope","Pure observer; no gameplay, clock or deadline change. Missing calls/operands remain unknown.");
        return frozen(out);
    }
    private static Map<String,Object> decisionState(Call call,long observed){
        Subject s=call.subject;
        Map<String,Object> out=new LinkedHashMap<>(pair(s,call.vehicle,s.player,s.world.getGameTime(),observed,call.passenger,true));
        out.put("original_passenger_argument",call.passenger==null?null:body(s,call.passenger,null,call.passenger,true));
        List<Entity> passengers=call.vehicle.getPassengers();
        List<Object> copied=new ArrayList<>();
        for(int i=0;i<Math.min(PASSENGER_LIMIT,passengers.size());i++)copied.add(body(s,passengers.get(i),null,call.passenger,true));
        out.put("mounted_passengers",Collections.unmodifiableList(copied));
        out.put("mounted_passengers_total",text(passengers.size()));
        out.put("mounted_passengers_not_retained",text(Math.max(0,passengers.size()-PASSENGER_LIMIT)));
        out.put("passenger_scope","One bounded list read from the already held vehicle; supplied passenger argument remains separate. No AI, attack-target or native ticking requery.");
        return frozen(out);
    }
    private static Map<String,Object> body(Subject s,Entity entity,String knownUuid,Entity argument,boolean argumentObserved){
        if(entity==null)return null;
        String className=entity.getClass().getName();
        var key=BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        String type=key==null?"":key.toString();
        double x=entity.getX(),y=entity.getY(),z=entity.getZ();
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("uuid",knownUuid!=null?knownUuid:entity==s.player?s.playerUuid:entity==s.held?s.entityUuid:entity.getUUID().toString());
        out.put("java_class",cut(className));out.put("class_shortened",className.length()>TEXT_UNITS);
        out.put("type",cut(type));out.put("type_shortened",type.length()>TEXT_UNITS);
        out.put("identity_hash_diagnostic",Integer.toString(System.identityHashCode(entity)));
        out.put("native_tick_count",Integer.toString(entity.tickCount));out.put("position",point(x,y,z));
        out.put("position_finite",Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z));
        out.put("same_held_body",entity==s.held);out.put("same_boarded_body",entity==s.boarded);
        out.put("same_armed_player",entity==s.player);out.put("original_passenger_argument_observed",argumentObserved);
        out.put("same_original_passenger_argument",argumentObserved&&entity==argument);
        out.put("same_world_reference",entity.level()==s.world);
        return frozen(out);
    }
    private static Map<String,Object> row(Subject s,String kind,long at,Map<String,Object> values){
        s.rowSequence=plus(s,s.rowSequence);
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("id",text(s.rowSequence));row.put("subject",text(s.ordinal));row.put("kind",kind);
        row.put("observed_nanos",text(at));row.put("values",values);return frozen(row);
    }

    private static void closeSubject(Subject s,String reason){
        long at=System.nanoTime();
        synchronized(s){
            if(s.closed)return;s.closed=true;s.closedNanos=at;s.closeReason=cut(reason);
            s.player=null;s.boarded=null;s.held=null;s.world=null;s.owner=null;
        }
    }
    public static void close(String reason){
        if(!ENABLED)return;
        try{synchronized(LIFECYCLE){terminalClosed=true;Subject s=current;if(s!=null)closeSubject(s,reason);}}catch(Throwable ignored){error();}
    }
    private static void keep(Map<String,Object> rows,Map<String,Object> row){
        if(row!=null)rows.put((String)row.get("id"),row);
    }
    private static Object id(Map<String,Object> row){return row==null?null:row.get("id");}

    @SuppressWarnings("unchecked")
    private static Map<String,Object> map(Object value){return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked")
    private static List<Object> array(Object value){return (List<Object>)value;}
    private static List<Object> packedBody(Object raw){
        if(raw==null)return null;Map<String,Object> b=map(raw);
        int flags=(Boolean.TRUE.equals(b.get("class_shortened"))?1:0)
                |(Boolean.TRUE.equals(b.get("type_shortened"))?2:0)
                |(!Boolean.TRUE.equals(b.get("position_finite"))?4:0)
                |(Boolean.TRUE.equals(b.get("same_held_body"))?8:0)
                |(Boolean.TRUE.equals(b.get("same_boarded_body"))?16:0)
                |(Boolean.TRUE.equals(b.get("same_armed_player"))?32:0)
                |(Boolean.TRUE.equals(b.get("same_original_passenger_argument"))?64:0)
                |(Boolean.TRUE.equals(b.get("same_world_reference"))?128:0)
                |(Boolean.TRUE.equals(b.get("original_passenger_argument_observed"))?256:0);
        return list(b.get("uuid"),b.get("java_class"),b.get("type"),b.get("identity_hash_diagnostic"),
                b.get("native_tick_count"),b.get("position"),Integer.toString(flags));
    }
    private static List<Object> packedPair(Map<String,Object> p){
        return list(p.get("state_observed_nanos"),p.get("game_tick"),packedBody(p.get("vehicle")),packedBody(p.get("armed_player")));
    }
    private static List<Object> packedGeometry(Object raw){
        if(raw==null)return null;Map<String,Object> g=map(raw);
        return list(g.get("original_intersects_sweep"),g.get("padded_native_body"),g.get("original_sweep"),g.get("original_candidate_box"));
    }
    private static List<Object> packedDecision(Map<String,Object> d){
        if("observer_scalar_copy_failed".equals(d.get("state")))return list("observer_scalar_copy_failed",d.get("error_class"));
        List<Object> passengers=new ArrayList<>();
        for(Object p:array(d.get("mounted_passengers")))passengers.add(packedBody(p));
        return list(packedPair(d),packedBody(d.get("original_passenger_argument")),Collections.unmodifiableList(passengers),
                d.get("mounted_passengers_total"),d.get("mounted_passengers_not_retained"),packedBody(d.get("winner")),
                packedGeometry(d.get("geometry")),d.get("sweep_observed_nanos"),d.get("winner_write_observed_nanos"),d.get("original_written_reason"));
    }
    private static Map<String,Object> encodedRow(Map<String,Object> row){
        Map<String,Object> values=map(row.get("values"));String kind=(String)row.get("kind");List<Object> tuple;
        if("fixture_held".equals(kind))tuple=packedPair(values);
        else if("original_entity_ticking_range".equals(kind))tuple=list(packedPair(values),values.get("original_chunk_key"),
                values.get("original_normal_return"),values.get("original_range_result"));
        else if("original_driver_completion".equals(kind))tuple=list(values.get("driver_call"),values.get("began_nanos"),
                values.get("completion_observed_nanos"),values.get("original_normal_return"),values.get("original_stop_reason"),
                values.get("stop_reason_shortened"),values.get("winner_write_reached"),values.get("winning_geometry_without_completed_reason"),
                packedGeometry(values.get("pending_geometry")),values.get("original_input"),packedDecision(map(values.get("scalar_state"))));
        else throw new IllegalStateException("Unknown observer row kind");
        String compact=asciiJson(COMPACT.toJson(list(row.get("id"),row.get("subject"),kind,row.get("observed_nanos"),tuple)));
        if(compact.length()>8192)throw new RowBound(compact.length());
        List<String> fragments=new ArrayList<>();
        for(int i=0;i<compact.length();i+=128)fragments.add(compact.substring(i,Math.min(compact.length(),i+128)));
        return Map.of("id",row.get("id"),"fragments",Collections.unmodifiableList(fragments));
    }
    private static Map<String,Object> columns(){
        Map<String,Object> columns=new LinkedHashMap<>();
        columns.put("row",String.join("|",List.of("id","subject","kind","observed_nanos","values")));
        columns.put("body",String.join("|",List.of("uuid","java_class","type","identity_hash_diagnostic","native_tick_count","position","flags")));
        columns.put("body_flag_bits","1=class_shortened|2=type_shortened|4=position_nonfinite|8=same_held_body|16=same_boarded_body|32=same_armed_player|64=same_original_passenger_argument|128=same_world_reference|256=original_passenger_argument_observed");
        columns.put("pair",String.join("|",List.of("state_observed_nanos","game_tick","vehicle","armed_player")));
        columns.put("geometry",String.join("|",List.of("original_intersects_sweep","padded_native_body","original_sweep","original_candidate_box")));
        columns.put("decision_state",String.join("|",List.of("pair","original_passenger_argument","mounted_passengers","mounted_passengers_total",
                "mounted_passengers_not_retained","winner","geometry","sweep_observed_nanos","winner_write_observed_nanos","original_written_reason")));
        columns.put("driver",String.join("|",List.of("driver_call","began_nanos","completion_observed_nanos","original_normal_return","original_stop_reason",
                "stop_reason_shortened","winner_write_reached","winning_geometry_without_completed_reason","pending_geometry","original_input","scalar_state")));
        columns.put("range",String.join("|",List.of("pair","original_chunk_key","original_normal_return","original_range_result")));
        return frozen(columns);
    }

    /** Pure scalar copy. Timeout closes references first; it performs no native/world/stack query or join. */
    public static Map<String,Object> snapshot(boolean terminal){
        if(!ENABLED)return Map.of();
        try{
            if(terminal)close("existing_fixture_terminal_publication");
            long copiedAt=System.nanoTime();
            Subject s=current;
            if(s==null)return Map.of("schema",1,"enabled",true,"state","not_bound_to_verified_road_subject",
                    "terminal_closed",terminalClosed,"copied_at_nanos",text(copiedAt));
            Map<String,Object> out=new LinkedHashMap<>();
            synchronized(s){
                if(!wellFormed(s.dimension)||!wellFormed(s.ownerName)||!wellFormed(s.closeReason))
                    return Map.of("schema",1,"enabled",true,"state","payload_refused","reason","outer_utf16_unpaired");
                out.put("schema",1);out.put("enabled",true);out.put("state",s.closed?"closed_retained":"current_retained");
                out.put("copied_at_nanos",text(copiedAt));out.put("terminal_closed",terminalClosed);
                out.put("subject",text(s.ordinal));out.put("player_uuid",s.playerUuid);out.put("ticket_uuid",s.ticketUuid);
                out.put("vehicle_uuid",s.vehicleUuid);out.put("native_entity_uuid",s.entityUuid);
                out.put("dimension",s.dimension);out.put("dimension_shortened",s.dimensionShortened);out.put("owner_thread_name",s.ownerName);
                out.put("owner_thread_name_shortened",s.ownerNameShortened);
                out.put("bound_nanos",text(s.boundNanos));out.put("bound_world_tick",text(s.boundWorldTick));
                out.put("closed_nanos",text(s.closedNanos));out.put("close_reason",s.closeReason);
                out.put("previous_subjects_not_retained",text(Math.max(0,s.ordinal-1)));
                out.put("held_samples",text(s.heldSamples));out.put("held_reference_changes",text(s.referenceChanges));
                out.put("boarded_identity_hash_diagnostic",Integer.toString(s.boardedIdentity));
                out.put("latest_held_identity_hash_diagnostic",Integer.toString(s.heldIdentity));
                out.put("driver_entries",text(s.driverEntries));out.put("driver_normal_returns",text(s.normalReturns));
                out.put("driver_abrupt_returns",text(s.abruptReturns));out.put("active_original_calls",text(s.active));
                out.put("masked_original_calls",text(s.maskedCalls));out.put("scope_refusals",text(s.scopeRefusals));
                out.put("living_sweeps",text(s.livingSweeps));out.put("true_living_sweeps",text(s.trueLivingSweeps));
                out.put("winner_reason_writes",text(s.winnerWrites));out.put("pending_winner_abrupt_unwinds",text(s.pendingWinnerUnwinds));
                out.put("range_calls",text(s.rangeEntries));out.put("range_true",text(s.rangeTrue));
                out.put("range_false",text(s.rangeFalse));out.put("range_abrupt",text(s.rangeAbrupt));
                out.put("blocker_identity_evictions",text(s.blockerEvictions));out.put("intermediate_blocker_rows_not_retained",text(s.blockerRowsNotRetained));
                out.put("counter_saturated",s.saturated);
                Map<String,Object> roles=new LinkedHashMap<>();
                roles.put("first_held",id(s.firstHeld));roles.put("latest_held",id(s.latestHeld));
                roles.put("first_driver_completion",id(s.firstDriver));roles.put("latest_driver_completion",id(s.latestDriver));
                roles.put("first_range_false",id(s.firstRangeFalse));roles.put("latest_range_false",id(s.latestRangeFalse));
                roles.put("latest_range_true",id(s.latestRangeTrue));
                Map<String,Object> rows=new LinkedHashMap<>();
                keep(rows,s.firstHeld);keep(rows,s.latestHeld);keep(rows,s.firstDriver);keep(rows,s.latestDriver);
                keep(rows,s.firstRangeFalse);keep(rows,s.latestRangeFalse);keep(rows,s.latestRangeTrue);
                List<Object> blockers=new ArrayList<>();
                for(var entry:s.blockers.entrySet()){
                    Blocker b=entry.getValue();Map<String,Object> role=new LinkedHashMap<>();
                    role.put("uuid",entry.getKey());role.put("completed_decisions",text(b.completed));
                    role.put("first",id(b.first));role.put("latest",id(b.latest));blockers.add(frozen(role));
                    keep(rows,b.first);keep(rows,b.latest);
                }
                out.put("roles",frozen(roles));out.put("blockers",Collections.unmodifiableList(blockers));
                List<Object> encoded=new ArrayList<>();for(Object value:rows.values())encoded.add(encodedRow(map(value)));
                out.put("rows",Collections.unmodifiableList(encoded));
            }
            out.put("columns",columns());
            out.put("row_encoding","Join ASCII fragments; parse one JSON array. Non-ASCII UTF16 units are escaped before splitting. Columns use |; body flags are bits. Fragment128/row8192 units; max64 fragments.");
            out.put("decision_state_error_variant","Two-value error tuple: observer_scalar_copy_failed|class; no native-state claim.");
            out.put("observer_errors",text(ERRORS.get()));out.put("late_or_closed_observations",text(LATE.get()));
            out.put("wrong_thread_observations",text(WRONG_THREAD.get()));
            out.put("limits",Map.of("rows","11","blocker_identities","2","mounted_passengers_per_driver_row","4",
                    "active_original_calls","2","parent_bytes","32768","line_utf16_units","512","text_utf16_units","64","row_utf16_units","8192","fragment_utf16_units","128"));
            out.put("scope","Original driver/sweep/write and native range observations for one verified road subject. No altered original call, input, predicate, actor, clock or deadline. Missing calls are not false returns.");
            out.put("freshness","Rows have distinct times and sequential scalar reads. copied_at_nanos is assembly time; timeout closes then copies retained data.");
            out.put("state_read_limits","Class/type do not prove AI. No AI, target, navigation, liveness or range requery. Filter acceptance is source-path only.");
            out.put("numeric_encoding","Counters/times/IDs are decimal strings. Float toString values preserve nonfinite markers (body flag4).");
            out.put("retention","One subject; first/latest driver/held; first/latest false range+latest true;2 blocker residencies first/latest. Roles deduplicate IDs, not chronology.");
            String json=JSON.toJson(Map.of("road_driver_decision_observation",out));
            int bytes=json.getBytes(StandardCharsets.UTF_8).length+1;
            int maxLine=json.lines().mapToInt(String::length).max().orElse(0)+1;
            if(bytes>PAYLOAD_BYTES||maxLine>LINE_UNITS)return Map.of("schema",1,"enabled",true,"state","payload_refused",
                    "original_parent_bytes",Integer.toString(bytes),"original_max_line_utf16_units",Integer.toString(maxLine),
                    "byte_limit","32768","line_limit","512","scope","Complete new component refused; no original native behavior or other report section changed.");
            return frozen(out);
        }catch(RowBound refusal){
            return Map.of("schema",1,"enabled",true,"state","payload_refused","reason","encoded_row_bound",
                    "original_row_utf16_units",Integer.toString(refusal.units),"row_limit","8192");
       }catch(Throwable failed){
            error();return Map.of("schema",1,"enabled",true,"state","observer_snapshot_error",
                    "error_class_json",asciiJson(COMPACT.toJson(cut(failed.getClass().getName()))));
        }
    }
}

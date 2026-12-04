package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bounded, test-only original-call observations. No authority, packet, movement or timer writes. */
public final class RailPassengerProtocolObservation {
    private static final boolean RAIL_ENABLED=Boolean.getBoolean("huntersgates.railProtocolObservation")
            &&Boolean.getBoolean("huntersgates.modernSmoke")&&!Boolean.getBoolean("huntersgates.modernFerrySmoke")
            &&System.getProperty("huntersgates.modernOrder","").isEmpty();
    private static final boolean FERRY_ENABLED=Boolean.getBoolean("huntersgates.ferryProtocolObservation")
            &&Boolean.getBoolean("huntersgates.modernSmoke")&&Boolean.getBoolean("huntersgates.modernFerrySmoke")
            &&System.getProperty("huntersgates.modernOrder","").isEmpty();
    private static final boolean ENABLED=RAIL_ENABLED||FERRY_ENABLED;
    private static final int CONTEXT_LIMIT=16,FIRST_LIMIT=16,LAST_LIMIT=80,OUTPUT_BYTES=128*1024;
    private static final int OPERAND_LIMIT=24,GUIDE_CONTEXT_LIMIT=3,GUIDE_FIRST_LIMIT=2,GUIDE_LAST_LIMIT=6,GUIDE_PATH_LIMIT=32;
    private static final Object LOCK=new Object();
    private static final ArrayDeque<Context> CONTEXTS=new ArrayDeque<>();
    private static final List<Map<String,Object>> FIRST=new ArrayList<>();
    private static final ArrayDeque<Map<String,Object>> LAST=new ArrayDeque<>();
    private static final ThreadLocal<Admission> ADMISSION=new ThreadLocal<>();
    private static final LinkedHashMap<Long,Guide> GUIDES=new LinkedHashMap<>();
    private static final int START_CONTEXT_LIMIT=3;
    private static final ThreadLocal<Start> START=new ThreadLocal<>();
    private static final LinkedHashMap<Long,Starts> STARTS=new LinkedHashMap<>();
    private static long startCallsCreated,startReturnsObserved,startContextsDropped;
    private static volatile Context active;
    private static volatile Session session;
    private static volatile boolean closed;
    private static long sessionsCreated,contextsCreated,contextsDropped,callsCreated,eventsObserved,eventsDropped,observerErrors;
    private static long differentServerActors,zeroNativeNoops;
    private static long guideContextsDropped;
    private RailPassengerProtocolObservation(){}

    private static final class Session {
        final long id;final String player,clientIdentity;
        Object clientActor,serverActor;String serverIdentity="";
        Session(long id,LocalPlayer actor){this.id=id;clientActor=actor;player=actor.getUUID().toString();
            clientIdentity=Integer.toString(System.identityHashCode(actor));}
    }
    private record Context(long id,Session session,String player,String ticket,String journey,int leg,
                           long selectedVehicle,int selectedCar,String model){}
    public record Call(long id,long context,long session,String kind){}
    public static final class Admission {
        final Call call;final Admission previous;
        final Map<String,Object> operands=new LinkedHashMap<>();int omitted;
        Admission(Call call,Admission previous){this.call=call;this.previous=previous;}
    }
    private static final class Guide {
        final long context,session;long observations,transitions,omitted;
        final List<Map<String,Object>> first=new ArrayList<>();
        final ArrayDeque<Map<String,Object>> last=new ArrayDeque<>();
        final Map<String,Long> invalidations=new LinkedHashMap<>();
        Map<String,Object> latest=Map.of(),latestBody=Map.of(),firstPlan=Map.of(),lastPlan=Map.of();String key="";
        Guide(long context,long session){this.context=context;this.session=session;}
    }

    /** Per actual startRiding call; never retains the original floor list or actor. */
    public static final class Start {
        final Start previous;long id,context,session,began,canMountCalls,boxCalls,boxMatches;
        String thread="",canMountVehicle="";Boolean canMount;
        Map<String,Object> arguments=Map.of(),before=Map.of(),firstBox=Map.of(),firstMatchingBox=Map.of();
        Start(Start previous){this.previous=previous;}
    }
    private static final class Starts {
        final long context,session;long returns,exceptions,canMountReturns,canMountTrue,boxReturns,boxTrue;
        Map<String,Object> first=Map.of(),latest=Map.of(),firstFloorMatch=Map.of();
        Starts(long context,long session){this.context=context;this.session=session;}
    }

    public static boolean enabled(){return ENABLED;}
    public static boolean ferryEnabled(){return FERRY_ENABLED;}

    /** Only the existing controller supplies the actual actor and already-selected native doorway. */
    public static void select(boolean rail,LocalPlayer actor,UUID ticket,String journey,int leg,
                              long vehicle,int car,String model){
        if(!ENABLED||closed)return;
        try{
            synchronized(LOCK){
                if(closed)return;
                if(!rail||actor==null||ticket==null||vehicle==0||car<0){active=null;return;}
                String player=actor.getUUID().toString(),paid=ticket.toString();
                if(session==null||session.clientActor!=actor)session=new Session(++sessionsCreated,actor);
                Context old=active;
                if(old!=null&&old.session==session&&old.player.equals(player)&&old.ticket.equals(paid)
                        &&old.leg==leg&&old.selectedVehicle==vehicle&&old.selectedCar==car
                        &&old.journey.equals(journey)&&old.model.equals(model))return;
                Context next=new Context(++contextsCreated,session,player,paid,shortText(journey),leg,
                        vehicle,car,shortText(model));
                active=next;
                if(CONTEXTS.size()==CONTEXT_LIMIT){CONTEXTS.removeFirst();contextsDropped++;}
                CONTEXTS.addLast(next);
                append(next.id,next.session.id,0,"controller_selected_context",Map.of());
            }
        }catch(Throwable ignored){error();}
    }

    private static Context client(long vehicle,boolean allowCleared){
        if(!ENABLED||closed)return null;
        Object actor=Minecraft.getInstance().player;
        synchronized(LOCK){
            Context now=active;
            if(closed||now==null||now.session.clientActor!=actor)return null;
            if(vehicle==now.selectedVehicle||allowCleared&&vehicle==0)return now;
            for(var it=CONTEXTS.descendingIterator();it.hasNext();){
                Context saved=it.next();
                if(saved.session==now.session&&saved.selectedVehicle==vehicle)return saved;
            }
            return null;
        }
    }

    private static Context server(ServerPlayer actor,long vehicle,boolean allowCleared){
        if(!ENABLED||closed||actor==null)return null;
        String player=actor.getUUID().toString();
        synchronized(LOCK){
            Context now=active;
            if(closed||now==null||!now.player.equals(player))return null;
            if(now.session.serverActor==null){now.session.serverActor=actor;now.session.serverIdentity=Integer.toString(System.identityHashCode(actor));}
            else if(now.session.serverActor!=actor){differentServerActors++;return null;}
            if(vehicle==now.selectedVehicle||allowCleared&&vehicle==0)return now;
            for(var it=CONTEXTS.descendingIterator();it.hasNext();){
                Context saved=it.next();
                if(saved.session==now.session&&saved.selectedVehicle==vehicle)return saved;
            }
            return null;
        }
    }

    private static Map<String,Object> nativeState(long vehicle,long siding,int car,long deadline,
            int cooldown,float shift,double x,double y,double z){
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("native_vehicle",Long.toString(vehicle));row.put("native_siding",Long.toString(siding));
        row.put("native_car",car);row.put("send_position_update_time",Long.toString(deadline));
        row.put("native_cooldown",cooldown);row.put("native_shift_holding_ticks",finite(shift));
        row.put("native_local_position",List.of(finite(x),finite(y),finite(z)));return row;
    }

    public static Call beginNative(String kind,boolean exit,long vehicle,long siding,int car,long deadline,
            int cooldown,float shift,double x,double y,double z){
        if(!ENABLED||closed)return null;
        try{
            Context scope=client(vehicle,true);if(scope==null)return null;
            if(vehicle==0){synchronized(LOCK){zeroNativeNoops++;}return null;}
            Map<String,Object> row=nativeState(vehicle,siding,car,deadline,cooldown,shift,x,y,z);
            row.put("original_exit_argument",exit);return begin(scope,kind,row);
        }catch(Throwable ignored){error();return null;}
    }

    public static void endNative(Call call,boolean returned,long vehicle,long siding,int car,long deadline,
            int cooldown,float shift,double x,double y,double z){
        if(call==null||closed)return;
        try{
            Map<String,Object> row=nativeState(vehicle,siding,car,deadline,cooldown,shift,x,y,z);
            row.put("returned_normally",returned);append(call.context,call.session,call.id,call.kind+"_return",row);
        }catch(Throwable ignored){error();}
    }

    /** Called only immediately after an existing native field write, never to create one. */
    public static void nativeWrite(String kind,long originalVehicle,long vehicle,long siding,int car,long deadline,
            int cooldown,float shift,double x,double y,double z){
        if(!ENABLED||closed)return;
        try{
            Context scope=client(originalVehicle,false);if(scope==null)return;
            Map<String,Object> row=nativeState(vehicle,siding,car,deadline,cooldown,shift,x,y,z);
            row.put("original_move_vehicle",Long.toString(originalVehicle));append(scope.id,scope.session.id,0,kind,row);
        }catch(Throwable ignored){error();}
    }

    /** FERRY only: original supplied arguments and existing native fields, without a floor/world query.
     * An unscoped nested invocation installs an empty capture so it cannot borrow an outer call. */
    public static Start beginStart(long depot,long siding,long vehicle,int car,double x,double y,double z,double yaw,
            long beforeVehicle,long beforeSiding,int beforeCar,long deadline,int cooldown,float shift,
            double beforeX,double beforeY,double beforeZ){
        if(!FERRY_ENABLED||closed)return null;
        Start capture=null;
        try{
            Start previous=START.get();
            if(previous!=null){capture=new Start(previous);START.set(capture);}
            Context scope=client(vehicle,false);if(scope==null||car!=scope.selectedCar)return capture;
            if(capture==null){capture=new Start(null);START.set(capture);}
            synchronized(LOCK){
                if(closed||session==null||scope.session!=session)return capture;
                capture.id=++startCallsCreated;capture.context=scope.id;capture.session=scope.session.id;
            }
            capture.began=System.nanoTime();capture.thread=shortText(Thread.currentThread().getName());
            capture.arguments=Map.of("depot",Long.toString(depot),"siding",Long.toString(siding),
                    "vehicle",Long.toString(vehicle),"car",car,"local_position",List.of(finite(x),finite(y),finite(z)),
                    "yaw",finite(yaw));
            capture.before=nativeState(beforeVehicle,beforeSiding,beforeCar,deadline,cooldown,shift,beforeX,beforeY,beforeZ);
            return capture;
        }catch(Throwable ignored){error();return capture;}
    }

    /** Called only after the one actual canMountOn invocation returns. */
    public static void startCanMount(long vehicle,boolean result){
        if(!FERRY_ENABLED||closed)return;
        try{
            Start capture=START.get();if(capture==null||capture.context==0)return;
            capture.canMountCalls++;capture.canMountVehicle=Long.toString(vehicle);capture.canMount=result;
        }catch(Throwable ignored){error();}
    }

    /** One instruction inside the original floor iterator; zero or many original calls are possible. */
    public static void startBoxContains(AABB box,double x,double y,double z,boolean result){
        if(!FERRY_ENABLED||closed)return;
        try{
            Start capture=START.get();if(capture==null||capture.context==0)return;
            capture.boxCalls++;if(result)capture.boxMatches++;
            if(!capture.firstBox.isEmpty()&&(!result||!capture.firstMatchingBox.isEmpty()))return;
            Map<String,Object> row=Map.of("original_result",result,"original_call_index",capture.boxCalls,
                    "box",List.of(finite(box.minX),finite(box.minY),finite(box.minZ),
                            finite(box.maxX),finite(box.maxY),finite(box.maxZ)),
                    "local_position",List.of(finite(x),finite(y),finite(z)));
            if(capture.firstBox.isEmpty())capture.firstBox=row;
            if(result&&capture.firstMatchingBox.isEmpty())capture.firstMatchingBox=row;
        }catch(Throwable ignored){error();}
    }

    public static void endStart(Start capture,boolean returned,long vehicle,long siding,int car,long deadline,
            int cooldown,float shift,double x,double y,double z){
        try{
            if(capture!=null){
                if(START.get()!=capture){error();START.remove();}
                else if(capture.previous==null)START.remove();else START.set(capture.previous);
            }
            if(capture==null||capture.context==0||closed||capture.arguments.isEmpty()||capture.before.isEmpty())return;
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("start_call",capture.id);row.put("context",capture.context);row.put("session",capture.session);
            row.put("begin_nanos",Long.toString(capture.began));row.put("return_nanos",Long.toString(System.nanoTime()));
            row.put("thread",capture.thread);row.put("returned_normally",returned);
            row.put("arguments",capture.arguments);row.put("native_before",capture.before);
            row.put("native_after",nativeState(vehicle,siding,car,deadline,cooldown,shift,x,y,z));
            row.put("can_mount_returns",capture.canMountCalls);row.put("can_mount_captured",capture.canMount!=null);
            if(capture.canMount!=null){row.put("can_mount_vehicle",capture.canMountVehicle);row.put("original_can_mount_result",capture.canMount);}
            row.put("box_contains_returns",capture.boxCalls);row.put("box_contains_true",capture.boxMatches);
            row.put("first_box_call",capture.firstBox);row.put("first_matching_box_call",capture.firstMatchingBox);
            Map<String,Object> snapshot=Map.copyOf(row);
            synchronized(LOCK){
                if(closed||session==null||session.id!=capture.session)return;
                Starts calls=STARTS.get(capture.context);
                if(calls==null){
                    if(STARTS.size()==START_CONTEXT_LIMIT){STARTS.remove(STARTS.keySet().iterator().next());startContextsDropped++;}
                    calls=new Starts(capture.context,capture.session);STARTS.put(capture.context,calls);
                }
                startReturnsObserved++;calls.returns++;if(!returned)calls.exceptions++;
                calls.canMountReturns+=capture.canMountCalls;if(Boolean.TRUE.equals(capture.canMount))calls.canMountTrue++;
                calls.boxReturns+=capture.boxCalls;calls.boxTrue+=capture.boxMatches;
                if(calls.first.isEmpty())calls.first=snapshot;calls.latest=snapshot;
                if(capture.boxMatches>0&&calls.firstFloorMatch.isEmpty())calls.firstFloorMatch=snapshot;
            }
        }catch(Throwable ignored){error();}
    }

    /** Separate retention keeps repeated local start attempts out of the protocol event ring. */
    private static void addFerryStartSnapshot(Map<String,Object> out){
        if(!FERRY_ENABLED)return;
        List<Map<String,Object>> rows=new ArrayList<>();
        for(Starts calls:STARTS.values()){
            Map<Long,Map<String,Object>> retained=new LinkedHashMap<>();
            for(var row:List.of(calls.first,calls.latest,calls.firstFloorMatch))
                if(!row.isEmpty())retained.put(((Number)row.get("start_call")).longValue(),row);
            Map<String,Object> row=new LinkedHashMap<>();row.put("context",calls.context);row.put("session",calls.session);
            row.put("returns_observed",calls.returns);row.put("exceptional_returns",calls.exceptions);
            row.put("can_mount_returns",calls.canMountReturns);row.put("can_mount_true_calls",calls.canMountTrue);
            row.put("box_contains_returns",calls.boxReturns);row.put("box_contains_true",calls.boxTrue);
            row.put("first_call",calls.first.get("start_call"));row.put("latest_call",calls.latest.get("start_call"));
            row.put("first_floor_match_call",calls.firstFloorMatch.isEmpty()?"not_observed":calls.firstFloorMatch.get("start_call"));
            row.put("retained_calls",List.copyOf(retained.values()));
            row.put("intermediate_call_details_omitted",calls.returns-retained.size());rows.add(Map.copyOf(row));
        }
        out.put("observation_profile","FERRY");out.put("local_start_context_limit",START_CONTEXT_LIMIT);
        out.put("local_start_calls_total",startCallsCreated);out.put("local_start_returns_observed",startReturnsObserved);
        out.put("local_start_contexts_dropped",startContextsDropped);out.put("local_start_observations",List.copyOf(rows));
        out.put("local_start_scope","Actual startRiding calls for the armed actor and selected vehicle/car only. First/latest/first floor-match return per retained context; first/first matching original box calls within each. Counts include other observed returns, not unevaluated predicates. Native field snapshots are not an authority acknowledgement. In-flight or omitted calls cannot prove absence.");
    }

    /** Two distinct actual zero-write instructions; neither predicate is re-evaluated here. */
    public static void nativeClear(int site,long originalVehicle,long vehicle,long siding,int car,long deadline,
            int cooldown,float shift,double x,double y,double z){
        String kind=!FERRY_ENABLED?"native_move_player_clear_after_original_write":
                site==0?"native_move_player_gangway_clear_after_original_write":"native_move_player_empty_clamp_clear_after_original_write";
        nativeWrite(kind,originalVehicle,vehicle,siding,car,deadline,cooldown,shift,x,y,z);
    }

    private record Packet(long vehicle,long siding,int car,String player,Map<String,Object> facts){}
    private static Packet packet(String content){
        if(content==null||content.length()>16384)return null;
        JsonObject root=JsonParser.parseString(content).getAsJsonObject();
        var riders=root.getAsJsonArray("ridingEntities");if(riders==null||riders.size()!=1)return null;
        JsonObject rider=riders.get(0).getAsJsonObject();
        long vehicle=root.get("vehicleId").getAsLong(),siding=root.get("sidingId").getAsLong();
        int car=rider.get("ridingCar").getAsInt();String player=rider.get("clientId").getAsString();
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("packet_vehicle",Long.toString(vehicle));row.put("packet_siding",Long.toString(siding));
        row.put("packet_car",car);row.put("packet_player",shortText(player));
        row.put("packet_local_position",List.of(finite(rider.get("x").getAsDouble()),
                finite(rider.get("y").getAsDouble()),finite(rider.get("z").getAsDouble())));
        row.put("packet_characters",content.length());return new Packet(vehicle,siding,car,player,row);
    }

    /** Original immutable payload is inspected before the native sender schedules its callbacks. */
    public static Call beginPacket(String content){
        if(!ENABLED||closed)return null;
        try{
            Packet packet=packet(content);if(packet==null)return null;
            Context scope=client(packet.vehicle,packet.car<0);if(scope==null||!scope.player.equals(packet.player)
                    ||packet.car>=0&&(packet.vehicle!=scope.selectedVehicle||packet.car!=scope.selectedCar))return null;
            return begin(scope,"native_packet_send_scheduling",packet.facts);
        }catch(Throwable ignored){error();return null;}
    }

    /** Every actual segment callback receives the original byte[] and original exception path exactly once. */
    public static Consumer<byte[]> observeDispatch(Call call,Consumer<byte[]> original){
        if(call==null||closed)return original;
        try{
            return bytes->{
                Call dispatch=beginDispatch(call,bytes);boolean returned=false;
                try{original.accept(bytes);returned=true;}
                finally{end(dispatch,returned,null);}
            };
        }catch(Throwable ignored){error();return original;}
    }

    private static Call beginDispatch(Call scheduled,byte[] bytes){
        try{
            if(closed)return null;
            return begin(scheduled.context,scheduled.session,"native_transport_consumer",Map.of("scheduled_call",scheduled.id,
                    "segment_bytes",bytes==null?-1:bytes.length,
                    "scope","Original byte-array consumer invocation; no client/world reads here."));
        }catch(Throwable ignored){error();return null;}
    }

    public static Call beginAdmission(ServerPlayer player,String content){
        if(!ENABLED||closed)return null;
        try{
            Packet packet;
            try{packet=packet(content);}catch(RuntimeException malformed){packet=null;}
            if(packet==null)return begin(server(player,0,true),"allow_packet",
                    Map.of("payload_scope","armed actor; bounded original payload could not be summarized"));
            Context scope=server(player,packet.vehicle,packet.car<0);
            if(scope==null||!scope.player.equals(packet.player)
                    ||packet.car>=0&&(packet.vehicle!=scope.selectedVehicle||packet.car!=scope.selectedCar))return null;
            return begin(scope,"allow_packet",packet.facts);
        }catch(Throwable ignored){error();return null;}
    }

    public static Call beginRejection(ServerPlayer player,long vehicle,String reason){
        if(!ENABLED||closed)return null;
        try{return begin(server(player,0,true),"existing_reject",Map.of("actual_vehicle",Long.toString(vehicle),
                "binding","Exact armed actor; actual vehicle argument is retained without treating -1 as a vehicle sentinel.",
                "already_selected_reason",shortText(reason)));}
        catch(Throwable ignored){error();return null;}
    }

    /** Scope only the original allowPacket invocation; nested/unarmed calls cannot borrow an outer capture. */
    public static Admission openAdmission(Call call){
        if(!ENABLED||closed)return null;
        try{var capture=new Admission(call,ADMISSION.get());ADMISSION.set(capture);return capture;}
        catch(Throwable ignored){error();return null;}
    }
    /** Called after a targeted original invocation returned, with no second native/authority query. */
    public static void admissionOperand(String name,Object value){
        if(!ENABLED||closed)return;
        try{
            Admission capture=ADMISSION.get();if(capture==null||capture.call==null)return;
            if(capture.operands.containsKey(name)||capture.operands.size()>=OPERAND_LIMIT){capture.omitted++;return;}
            capture.operands.put(shortText(name),value);
        }catch(Throwable ignored){error();}
    }
    public static void endAdmission(Admission capture,Call call,boolean returned,boolean result){
        try{
            if(capture!=null){
                if(ADMISSION.get()!=capture){error();ADMISSION.remove();}
                else if(capture.previous==null)ADMISSION.remove();else ADMISSION.set(capture.previous);
            }
            if(call==null||closed)return;
            Map<String,Object> row=new LinkedHashMap<>();row.put("returned_normally",returned);
            if(returned)row.put("original_boolean_result",result);
            row.put("evaluated_operands",capture==null?Map.of():Map.copyOf(capture.operands));
            row.put("operand_order",capture==null?List.of():List.copyOf(capture.operands.keySet()));
            row.put("operand_capture_available",capture!=null);row.put("operand_omissions",capture==null?-1:capture.omitted);
            row.put("operand_scope","Original call returns in original order only. Absent operands were not captured; short-circuited operands remain unknown. No reconstructed re-evaluation.");
            append(call.context,call.session,call.id,call.kind+"_return",row);
        }catch(Throwable ignored){error();}
    }

    /** Separate finite guide buffer: never evicts protocol events or drives input/path decisions. */
    public static void guide(LocalPlayer actor,UUID ticket,long vehicle,String phase,int index,List<Vec3> path,
            Vec3 from,Vec3 waypoint,Vec3 target,AABB body,Boolean supported,Boolean firm){
        if(!ENABLED||closed)return;
        try{
            synchronized(LOCK){
                Context scope=active;
                if(closed||scope==null||scope.session.clientActor!=actor||ticket==null
                        ||!scope.ticket.equals(ticket.toString())||scope.selectedVehicle!=vehicle)return;
                Guide guide=GUIDES.get(scope.id);
                if(guide==null){
                    if(GUIDES.size()==GUIDE_CONTEXT_LIMIT){GUIDES.remove(GUIDES.keySet().iterator().next());guideContextsDropped++;}
                    guide=new Guide(scope.id,scope.session.id);GUIDES.put(scope.id,guide);
                }
                Map<String,Object> row=new LinkedHashMap<>();row.put("observation",++guide.observations);
                row.put("observation_nanos",Long.toString(System.nanoTime()));row.put("phase",shortText(phase));
                row.put("waypoint_index",index);row.put("path_size",path.size());
                row.put("from",point(from));row.put("waypoint",point(waypoint));row.put("door_target",point(target));
                row.put("body",body==null?List.of():List.of(finite(body.minX),finite(body.minY),finite(body.minZ),
                        finite(body.maxX),finite(body.maxY),finite(body.maxZ)));
                if(supported!=null)row.put("original_center_floor_supported",supported);
                if(firm!=null)row.put("original_firm_footprint",firm);
                Map<String,Object> snapshot=Map.copyOf(row);guide.latest=snapshot;
                if(body!=null)guide.latestBody=snapshot;
                String key=phase+"|"+index+"|"+path.size()+"|"+point(from)+"|"+point(waypoint)+"|"+point(target);
                if(!key.equals(guide.key)){
                    guide.key=key;guide.transitions++;
                    if(guide.first.size()<GUIDE_FIRST_LIMIT)guide.first.add(snapshot);
                    else{if(guide.last.size()==GUIDE_LAST_LIMIT){guide.last.removeFirst();guide.omitted++;}guide.last.addLast(snapshot);}
                }
                if(phase.startsWith("invalidate_")&&(guide.invalidations.containsKey(phase)||guide.invalidations.size()<16))
                    guide.invalidations.merge(shortText(phase),1L,Long::sum);
                if(phase.equals("plan_return")){
                    List<List<Object>> nodes=new ArrayList<>();
                    for(int i=0;i<Math.min(path.size(),GUIDE_PATH_LIMIT);i++)nodes.add(point(path.get(i)));
                    Map<String,Object> plan=Map.of("observation",guide.observations,"path_size",path.size(),
                            "nodes",List.copyOf(nodes),"nodes_truncated",path.size()>GUIDE_PATH_LIMIT,
                            "from",point(from),"door_target",point(target));
                    if(guide.firstPlan.isEmpty())guide.firstPlan=plan;guide.lastPlan=plan;
                }
            }
        }catch(Throwable ignored){error();}
    }
    private static List<Object> point(Vec3 p){return p==null?List.of():List.of(finite(p.x),finite(p.y),finite(p.z));}

    private static List<Map<String,Object>> guideSnapshots(){
        List<Map<String,Object>> rows=new ArrayList<>();
        for(Guide guide:GUIDES.values())rows.add(Map.ofEntries(Map.entry("context",guide.context),Map.entry("session",guide.session),
                Map.entry("observations",guide.observations),Map.entry("state_transitions",guide.transitions),
                Map.entry("states_omitted",guide.omitted),Map.entry("first_states",List.copyOf(guide.first)),
                Map.entry("last_states",List.copyOf(guide.last)),Map.entry("latest_observation",guide.latest),
                Map.entry("latest_nonnull_body_observation",guide.latestBody),
                Map.entry("first_returned_plan",guide.firstPlan),Map.entry("last_returned_plan",guide.lastPlan),
                Map.entry("invalidation_counts",Map.copyOf(guide.invalidations))));
        return List.copyOf(rows);
    }

    public static Call beginDisembark(ServerPlayer player,long vehicle){
        if(!ENABLED||closed)return null;
        try{return begin(server(player,0,true),"server_disembark",Map.of("actual_vehicle",Long.toString(vehicle),
                "binding","Exact armed actor; actual vehicle argument is retained independently of the selected body.",
                "original_connection_present",player!=null&&player.connection!=null));}
        catch(Throwable ignored){error();return null;}
    }

    public static Call beginClientExit(long vehicle){
        if(!ENABLED||closed)return null;
        try{return begin(client(0,true),"client_exit_handler",Map.of("actual_vehicle",Long.toString(vehicle),
                "binding","Exact armed client object; actual Exit argument may differ from current/selected native ID."));}
        catch(Throwable ignored){error();return null;}
    }

    private static Call begin(Context scope,String kind,Map<String,Object> facts){
        if(scope==null)return null;
        return begin(scope.id,scope.session.id,kind,facts);
    }

    private static Call begin(long context,long sessionId,String kind,Map<String,Object> facts){
        synchronized(LOCK){
            if(closed)return null;
            Call call=new Call(++callsCreated,context,sessionId,kind);
            append(context,sessionId,call.id,kind+"_begin",facts);return call;
        }
    }

    public static void end(Call call,boolean returned,Boolean result){
        if(call==null||closed)return;
        try{
            Map<String,Object> row=new LinkedHashMap<>();row.put("returned_normally",returned);
            if(returned&&result!=null)row.put("original_boolean_result",result);
            append(call.context,call.session,call.id,call.kind+"_return",row);
        }catch(Throwable ignored){error();}
    }

    private static void append(long context,long sessionId,long call,String kind,Map<String,Object> facts){
        synchronized(LOCK){
            if(closed)return;
            Map<String,Object> row=new LinkedHashMap<>();row.put("sequence",++eventsObserved);
            row.put("observation_nanos",Long.toString(System.nanoTime()));
            row.put("thread",shortText(Thread.currentThread().getName()));
            row.put("context",context);row.put("session",sessionId);
            row.put("context_is_current_session",session!=null&&sessionId==session.id);
            row.put("call",call);row.put("kind",kind);row.put("facts",facts);
            if(FIRST.size()<FIRST_LIMIT)FIRST.add(row);
            else{if(LAST.size()==LAST_LIMIT){LAST.removeFirst();eventsDropped++;}LAST.addLast(row);}
        }
    }

    private static String shortText(String text){return text==null?"":text.substring(0,Math.min(160,text.length()));}
    private static Object finite(double value){return Double.isFinite(value)?value:"nonfinite";}
    private static void error(){try{synchronized(LOCK){observerErrors++;}}catch(Throwable ignored){}}
    public static void unavailable(){error();}

    /** Nonterminal copy for the existing 15-second report cadence; no observer state is changed.
     * Only retained scalar/value data is copied under LOCK. JSON encoding happens after release. */
    public static Map<String,Object> currentSnapshot(){
        if(!ENABLED)return Map.of();
        try{
            Map<String,Object> out;
            synchronized(LOCK){
                if(closed)return Map.of("schema",1,"kind","bounded_original_rail_protocol_observation_v1",
                        "snapshot_kind","current_retained_nonterminal_state","observation_closed",true,
                        "observer_snapshot_unavailable",true);
                List<Map<String,Object>> contexts=new ArrayList<>();
                for(Context context:CONTEXTS){
                    Map<String,Object> row=new LinkedHashMap<>();row.put("id",context.id);row.put("player",context.player);
                    row.put("session",context.session.id);row.put("actual_client_object_identity",context.session.clientIdentity);
                    row.put("first_actual_server_object_identity",context.session.serverIdentity);
                    row.put("ticket",context.ticket);row.put("journey",context.journey);row.put("leg",context.leg);
                    row.put("selected_vehicle",Long.toString(context.selectedVehicle));row.put("selected_car",context.selectedCar);
                    row.put("selected_model",context.model);contexts.add(row);
                }
                out=new LinkedHashMap<>();out.put("schema",1);
                out.put("kind","bounded_original_rail_protocol_observation_v1");out.put("contexts",contexts);
                out.put("contexts_total",contextsCreated);out.put("contexts_dropped",contextsDropped);
                out.put("context_limit",CONTEXT_LIMIT);out.put("calls_total",callsCreated);
                out.put("sessions_total",sessionsCreated);out.put("different_server_object_calls_omitted",differentServerActors);
                out.put("server_reference_scope","First actual ServerPlayer argument matching the armed client UUID; subsequent observations require that same object. This is not another authority validation.");
                out.put("already_zero_native_calls_omitted",zeroNativeNoops);out.put("observation_closed",false);
                out.put("events_total",eventsObserved);out.put("events_dropped",eventsDropped);
                out.put("first_limit",FIRST_LIMIT);out.put("last_limit",LAST_LIMIT);out.put("observer_errors",observerErrors);
                out.put("first_events",List.copyOf(FIRST));out.put("last_events",List.copyOf(LAST));
                out.put("guide_context_limit",GUIDE_CONTEXT_LIMIT);out.put("guide_contexts_dropped",guideContextsDropped);
                out.put("guide_first_limit",GUIDE_FIRST_LIMIT);out.put("guide_last_limit",GUIDE_LAST_LIMIT);
                out.put("guide_plan_node_limit",GUIDE_PATH_LIMIT);out.put("guide_observations",guideSnapshots());
                out.put("guide_scope","Original returned path and actual guide branches only; compound branch labels do not identify an unrecorded operand. Same-phase/waypoint inputs coalesce. Latest nonnull-body row is retained separately with its own observed time/phase; it is not a new sample at a later bodyless invalidation. No additional support/world/authority query.");
                out.put("admission_operand_limit",OPERAND_LIMIT);
                out.put("output_bytes_limit",OUTPUT_BYTES);
                out.put("scope","Actual original-call sequence only; scheduling, per-segment transport invocation, authority result and exit delivery are distinct. No packet receipt or native admission is inferred from motion or a scheduling return.");
                out.put("limits","Racing cross-thread scalar observations; finite retention can omit intermediate events or older contexts. Call returns after terminal closure are not captured; original delayed callbacks are still forwarded. Passive nanos never govern fixture/native work. Instrumentation overhead is not measured; no prior failure cause is established.");
                addFerryStartSnapshot(out);
                out.put("snapshot_kind","current_retained_nonterminal_state");
                out.put("snapshot_is_terminal",false);
                out.put("snapshot_captured_nanos",Long.toString(System.nanoTime()));
                out.put("snapshot_scope","Retained observer buffers at snapshot_captured_nanos; reused by step reports until the next existing 15-second memory/report point. Row times remain their original observations. This is not a new native/world query or a terminal closure.");
            }
            byte[] encoded=new GsonBuilder().serializeNulls().setPrettyPrinting().create()
                    .toJson(Map.of("native_rail_protocol_observation",out)).getBytes(StandardCharsets.UTF_8);
            if(encoded.length>OUTPUT_BYTES)return Map.of("schema",1,"kind","bounded_original_rail_protocol_observation_v1",
                    "snapshot_kind","current_retained_nonterminal_state","snapshot_captured_nanos",out.get("snapshot_captured_nanos"),
                    "observation_closed",false,"output_cap_exceeded",true,"attempted_bytes",encoded.length,
                    "output_bytes_limit",OUTPUT_BYTES,"events_total",out.get("events_total"),"observer_errors",out.get("observer_errors"));
            return Map.copyOf(out);
        }catch(Throwable ignored){return Map.of("schema",1,"kind","bounded_original_rail_protocol_observation_v1",
                "snapshot_kind","current_retained_nonterminal_state","observer_snapshot_unavailable",true);}
    }

    /** Called only for passed/failed publication; closes observation and releases original actor references. */
    public static Map<String,Object> finishAndSnapshot(){
        if(!ENABLED)return Map.of();
        try{
            synchronized(LOCK){
                closed=true;active=null;
                List<Map<String,Object>> contexts=new ArrayList<>();
                for(Context context:CONTEXTS){
                    Map<String,Object> row=new LinkedHashMap<>();row.put("id",context.id);row.put("player",context.player);
                    row.put("session",context.session.id);row.put("actual_client_object_identity",context.session.clientIdentity);
                    row.put("first_actual_server_object_identity",context.session.serverIdentity);
                    row.put("ticket",context.ticket);row.put("journey",context.journey);row.put("leg",context.leg);
                    row.put("selected_vehicle",Long.toString(context.selectedVehicle));row.put("selected_car",context.selectedCar);
                    row.put("selected_model",context.model);contexts.add(row);
                }
                Map<String,Object> out=new LinkedHashMap<>();out.put("schema",1);
                out.put("kind","bounded_original_rail_protocol_observation_v1");out.put("contexts",contexts);
                out.put("contexts_total",contextsCreated);out.put("contexts_dropped",contextsDropped);
                out.put("context_limit",CONTEXT_LIMIT);out.put("calls_total",callsCreated);
                out.put("sessions_total",sessionsCreated);out.put("different_server_object_calls_omitted",differentServerActors);
                out.put("server_reference_scope","First actual ServerPlayer argument matching the armed client UUID; subsequent observations require that same object. This is not another authority validation.");
                out.put("already_zero_native_calls_omitted",zeroNativeNoops);out.put("observation_closed",true);
                out.put("events_total",eventsObserved);out.put("events_dropped",eventsDropped);
                out.put("first_limit",FIRST_LIMIT);out.put("last_limit",LAST_LIMIT);out.put("observer_errors",observerErrors);
                out.put("first_events",List.copyOf(FIRST));out.put("last_events",List.copyOf(LAST));
                out.put("guide_context_limit",GUIDE_CONTEXT_LIMIT);out.put("guide_contexts_dropped",guideContextsDropped);
                out.put("guide_first_limit",GUIDE_FIRST_LIMIT);out.put("guide_last_limit",GUIDE_LAST_LIMIT);
                out.put("guide_plan_node_limit",GUIDE_PATH_LIMIT);out.put("guide_observations",guideSnapshots());
                out.put("guide_scope","Original returned path and actual guide branches only; compound branch labels do not identify an unrecorded operand. Same-phase/waypoint inputs coalesce. Latest nonnull-body row is retained separately with its own observed time/phase; it is not a new sample at a later bodyless invalidation. No additional support/world/authority query.");
                out.put("admission_operand_limit",OPERAND_LIMIT);
                out.put("output_bytes_limit",OUTPUT_BYTES);
                out.put("scope","Actual original-call sequence only; scheduling, per-segment transport invocation, authority result and exit delivery are distinct. No packet receipt or native admission is inferred from motion or a scheduling return.");
                out.put("limits","Racing cross-thread scalar observations; finite retention can omit intermediate events or older contexts. Call returns after terminal closure are not captured; original delayed callbacks are still forwarded. Passive nanos never govern fixture/native work. Instrumentation overhead is not measured; no prior failure cause is established.");
                addFerryStartSnapshot(out);
                for(Context context:CONTEXTS){context.session.clientActor=null;context.session.serverActor=null;}
                CONTEXTS.clear();session=null;FIRST.clear();LAST.clear();GUIDES.clear();STARTS.clear();
                byte[] encoded=new GsonBuilder().serializeNulls().setPrettyPrinting().create()
                        .toJson(Map.of("native_rail_protocol_observation",out)).getBytes(StandardCharsets.UTF_8);
                if(encoded.length>OUTPUT_BYTES)return Map.of("schema",1,"kind","bounded_original_rail_protocol_observation_v1",
                        "output_cap_exceeded",true,"attempted_bytes",encoded.length,"output_bytes_limit",OUTPUT_BYTES,
                        "events_total",eventsObserved,"observer_errors",observerErrors);
                return out;
            }
        }catch(Throwable ignored){error();return Map.of("schema",1,"observer_snapshot_unavailable",true);}
    }
}

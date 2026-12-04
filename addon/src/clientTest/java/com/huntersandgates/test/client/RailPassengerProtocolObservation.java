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

/** Bounded, test-only original-call observations. No authority, packet, movement or timer writes. */
public final class RailPassengerProtocolObservation {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.railProtocolObservation")
            &&Boolean.getBoolean("huntersgates.modernSmoke")&&!Boolean.getBoolean("huntersgates.modernFerrySmoke")
            &&System.getProperty("huntersgates.modernOrder","").isEmpty();
    private static final int CONTEXT_LIMIT=16,FIRST_LIMIT=16,LAST_LIMIT=80,OUTPUT_BYTES=128*1024;
    private static final Object LOCK=new Object();
    private static final ArrayDeque<Context> CONTEXTS=new ArrayDeque<>();
    private static final List<Map<String,Object>> FIRST=new ArrayList<>();
    private static final ArrayDeque<Map<String,Object>> LAST=new ArrayDeque<>();
    private static volatile Context active;
    private static volatile Session session;
    private static volatile boolean closed;
    private static long sessionsCreated,contextsCreated,contextsDropped,callsCreated,eventsObserved,eventsDropped,observerErrors;
    private static long differentServerActors,zeroNativeNoops;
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

    public static boolean enabled(){return ENABLED;}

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

    /** Called only for passed/failed publication; running/step reports never serialize this observer. */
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
                out.put("output_bytes_limit",OUTPUT_BYTES);
                out.put("scope","Actual original-call sequence only; scheduling, per-segment transport invocation, authority result and exit delivery are distinct. No packet receipt or native admission is inferred from motion or a scheduling return.");
                out.put("limits","Racing cross-thread scalar observations; finite retention can omit intermediate events or older contexts. Call returns after terminal closure are not captured; original delayed callbacks are still forwarded. Passive nanos never govern fixture/native work. Instrumentation overhead is not measured; no prior failure cause is established.");
                for(Context context:CONTEXTS){context.session.clientActor=null;context.session.serverActor=null;}
                CONTEXTS.clear();session=null;FIRST.clear();LAST.clear();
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

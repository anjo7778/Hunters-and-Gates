package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.transport.service.NativePlatformArrival;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Vehicle;

/** Failure-only BOAT fixture evidence. No strong native reference or additional native query. */
final class NativeBoatReturnObservation {
    private static final int BYTES=16_384,LINE=512,IDENTITIES=4,FIELDS=48;
    private final List<WeakReference<Vehicle>> identities=new ArrayList<>();
    private Thread thread;
    private Frame active;
    private boolean closed,saturated,failureAttempted;
    private String closedAt="";
    private long errors,wrongThread,nested,untracked,vehicleCalls,arrivalCalls,tickCalls;
    private int tick,stage;
    private Map<String,Object> firstDestination,firstDeepestOrigin,latestDeepestOrigin,latestVehicle;
    private final Map<String,Long> originReasons=new LinkedHashMap<>();
    private int deepestOrigin=-1;

    static NativeBoatReturnObservation create(boolean boat){
        try{return boat?new NativeBoatReturnObservation():null;}catch(Throwable ignored){return null;}
    }
    private long inc(long n){if(n==Long.MAX_VALUE){saturated=true;return n;}return n+1;}
    private void error(){errors=inc(errors);}

    static void tick(NativeBoatReturnObservation owner,int tick,int stage){
        if(owner==null)return;
        try{synchronized(owner){
            if(owner.closed)return;
            if(owner.thread==null)owner.thread=Thread.currentThread();
            if(owner.thread!=Thread.currentThread()){owner.wrongThread=owner.inc(owner.wrongThread);return;}
            owner.tick=tick;owner.stage=stage;owner.tickCalls=0;
        }}catch(Throwable ignored){try{synchronized(owner){owner.error();}}catch(Throwable ignoredAgain){}}
    }
    static Frame begin(NativeBoatReturnObservation owner,Vehicle vehicle){
        if(owner==null)return null;
        try{synchronized(owner){
            if(owner.closed)return null;
            if(owner.thread!=Thread.currentThread()){owner.wrongThread=owner.inc(owner.wrongThread);return null;}
            owner.vehicleCalls=owner.inc(owner.vehicleCalls);owner.tickCalls=owner.inc(owner.tickCalls);
            if(owner.active!=null){owner.nested=owner.inc(owner.nested);return null;}
            String identity="";
            for(int i=0;vehicle!=null&&i<owner.identities.size();i++)if(owner.identities.get(i).get()==vehicle){identity=Integer.toString(i+1);break;}
            if(identity.isEmpty()&&vehicle!=null){
                if(owner.identities.size()<IDENTITIES){owner.identities.add(new WeakReference<>(vehicle));identity=Integer.toString(owner.identities.size());}
                else owner.untracked=owner.inc(owner.untracked);
            }
            Frame frame=new Frame(owner,owner.tick,owner.stage,owner.tickCalls,identity);
            owner.active=frame;return frame;
        }}catch(Throwable ignored){try{synchronized(owner){owner.error();}}catch(Throwable ignoredAgain){}return null;}
    }
    static boolean bool(Frame frame,String field,boolean value){
        if(frame!=null)try{frame.scalar(field,Boolean.toString(value));}catch(Throwable ignored){}
        return value;
    }
    static double number(Frame frame,String field,double value){
        if(frame!=null)try{frame.scalar(field,Double.toString(value));}catch(Throwable ignored){}
        return value;
    }

    static boolean arrival(Frame frame,String role,Vehicle vehicle,Platform platform){
        if(frame==null)return NativePlatformArrival.matches(vehicle,platform);
        Call call=null;
        if(frame!=null)try{synchronized(frame.owner){
            if(frame.live()){
                frame.owner.arrivalCalls=frame.owner.inc(frame.owner.arrivalCalls);
                call=new Call(frame,role);
                if(role.equals("destination"))frame.destination=call;else frame.origin=call;
            }
        }}catch(Throwable ignored){try{synchronized(frame.owner){frame.owner.error();}}catch(Throwable ignoredAgain){}}
        boolean normal=false,value=false;
        try{value=NativePlatformArrival.matches(vehicle,platform,call);normal=true;return value;}
        finally{
            if(call!=null)try{synchronized(frame.owner){call.normal=normal;call.value=normal?Boolean.valueOf(value):null;call.finished=true;}}
            catch(Throwable ignored){try{synchronized(frame.owner){frame.owner.error();}}catch(Throwable ignoredAgain){}}
        }
    }
    static void finish(Frame frame,boolean normal){
        if(frame==null)return;
        NativeBoatReturnObservation owner=frame.owner;
        try{synchronized(owner){
            if(owner.active!=frame||frame.finished)return;
            frame.finished=true;owner.active=null;
            if(owner.closed||owner.thread!=Thread.currentThread())return;
            Map<String,Object> row=frame.row(normal);
            owner.latestVehicle=row;
            if(frame.destination!=null&&frame.destination.normal&&Boolean.TRUE.equals(frame.destination.value)&&owner.firstDestination==null)owner.firstDestination=row;
            if(frame.origin!=null){
                String reason=frame.origin.normal?frame.origin.values.get("return_reason"):"abrupt";
                int rank=originRank(reason);
                if(reason==null||rank<0&&!reason.equals("abrupt"))reason="capture_unavailable";
                owner.originReasons.put(reason,owner.inc(owner.originReasons.getOrDefault(reason,0L)));
                if(rank>owner.deepestOrigin){owner.deepestOrigin=rank;owner.firstDeepestOrigin=row;owner.latestDeepestOrigin=row;}
                else if(rank>=0&&rank==owner.deepestOrigin)owner.latestDeepestOrigin=row;
            }
        }}catch(Throwable ignored){try{synchronized(owner){owner.active=null;owner.error();}}catch(Throwable ignoredAgain){}}
    }
    private static int originRank(String reason){
        if(reason==null)return -1;
        return switch(reason){
            case "initial_guard" -> 0;
            case "doors_nonpositive" -> 1;
            case "final_display_metadata" -> 2;
            case "stopping_point_or_path" -> 3;
            case "path_index" -> 4;
            case "final_stop" -> 5;
            case "direct_platform" -> 6;
            default -> -1;
        };
    }
    static void close(NativeBoatReturnObservation owner,String reason){
        if(owner==null)return;
        try{synchronized(owner){if(!owner.closed){owner.closed=true;owner.closedAt=reason;}owner.active=null;owner.identities.clear();}}
        catch(Throwable ignored){}
    }
    static String failure(NativeBoatReturnObservation owner,boolean boat,String original,int tick,int stage,
                          double minimum,double maximum,boolean departed,boolean reached,boolean returned,boolean airborne){
        if(!boat)return original;
        try{
            if(owner!=null)synchronized(owner){if(owner.failureAttempted)return original;owner.failureAttempted=true;}
            Map<String,Object> packet=new LinkedHashMap<>();
            packet.put("schema","1");packet.put("kind","native_boat_return_original_operands");
            packet.put("state",owner==null?"unavailable":"captured");
            packet.put("scope","Original evaluated scalar values only; missing operand keys mean unobserved. Identity tokens are fixture-local Java reference identities, not native vehicle IDs. Row ticks may precede failure.");
            packet.put("original_failure",original);
            packet.put("failure_tick",Integer.toString(tick));packet.put("failure_stage",Integer.toString(stage));
            packet.put("minimum_on_route_head_x",Double.toString(minimum));packet.put("maximum_on_route_head_x",Double.toString(maximum));
            packet.put("departed_latch",departed);packet.put("destination_latch",reached);packet.put("returned_latch",returned);packet.put("airborne_latch",airborne);
            if(owner!=null)synchronized(owner){
                packet.put("capture_tick",Integer.toString(owner.tick));packet.put("capture_stage",Integer.toString(owner.stage));
                packet.put("observed_vehicle_callback_entries",Long.toString(owner.vehicleCalls));packet.put("observed_vehicle_entries_this_tick",Long.toString(owner.tickCalls));
                packet.put("observed_arrival_entries",Long.toString(owner.arrivalCalls));packet.put("observer_errors",Long.toString(owner.errors));
                packet.put("wrong_thread",Long.toString(owner.wrongThread));packet.put("nested_frames",Long.toString(owner.nested));
                packet.put("identity_untracked",Long.toString(owner.untracked));packet.put("counter_saturated",owner.saturated);
                packet.put("closed_before_failure",owner.closed);packet.put("prior_close_reason",owner.closedAt);
                packet.put("origin_retention_rank",Integer.toString(owner.deepestOrigin));
                Map<String,String> reasons=new LinkedHashMap<>();owner.originReasons.forEach((key,value)->reasons.put(key,Long.toString(value)));
                packet.put("origin_return_reasons",reasons);
                packet.put("first_destination",owner.firstDestination);packet.put("first_retained_origin",owner.firstDeepestOrigin);
                packet.put("latest_retained_origin",owner.latestDeepestOrigin);packet.put("latest_vehicle",owner.latestVehicle);
                owner.closed=true;owner.closedAt="failure";owner.active=null;owner.identities.clear();
            }
            emit(packet);
        }catch(Throwable ignored){
            try{emit(Map.of("schema","1","kind","native_boat_return_original_operands","state","unavailable","reason","observer_failure"));}
            catch(Throwable ignoredAgain){}
        }finally{close(owner,"failure");}
        return original;
    }
    private static void emit(Map<String,Object> packet){
        try{
            var prettyGson=new GsonBuilder().serializeNulls().disableHtmlEscaping().setPrettyPrinting().create();
            var compactGson=new GsonBuilder().serializeNulls().disableHtmlEscaping().create();
            String pretty=ascii(prettyGson.toJson(packet))+"\n";int size=pretty.getBytes(StandardCharsets.UTF_8).length;
            int widest=0;for(String line:pretty.split("\n",-1))widest=Math.max(widest,line.length());
            if(size>BYTES||widest>LINE){
                packet=new LinkedHashMap<>();packet.put("schema","1");packet.put("kind","native_boat_return_original_operands");
                packet.put("state","refused");packet.put("reason","complete_component_bound");packet.put("observed_bytes",Integer.toString(size));
                packet.put("observed_line_chars",Integer.toString(widest));packet.put("byte_limit",Integer.toString(BYTES));packet.put("pretty_line_limit",Integer.toString(LINE));
                pretty=ascii(prettyGson.toJson(packet))+"\n";
            }
            String compact=ascii(compactGson.toJson(packet));
            try{
                var cwd=Path.of("").toAbsolutePath().normalize();
                String profile=switch(cwd.getFileName().toString()){
                    case "gametest-world" -> "full";
                    case "gametest-without-society" -> "without-society";
                    default -> null;
                };
                if(profile!=null){
                    Path folder=cwd.getParent().resolve("modern-native-evidence");Files.createDirectories(folder);
                    Files.writeString(folder.resolve(profile+"-boat-return-observation.json"),pretty,StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
                }
            }catch(Throwable ignored){}
            try{System.out.println("HG_NATIVE_BOAT_RETURN "+compact);}catch(Throwable ignored){}
        }catch(Throwable ignored){}
    }
    private static String ascii(String text){
        StringBuilder result=new StringBuilder(text.length());
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);
            if(c<128)result.append(c);
            else{result.append("\\u");String hex=Integer.toHexString(c);result.append("0".repeat(4-hex.length())).append(hex);}
        }
        return result.toString();
    }
    static final class Frame {
        private final NativeBoatReturnObservation owner;
        private final int tick,stage;
        private final long ordinal;
        private final String identity;
        private final Map<String,String> values=new LinkedHashMap<>();
        private Call destination,origin;
        private boolean finished,partial;
        private Frame(NativeBoatReturnObservation owner,int tick,int stage,long ordinal,String identity){
            this.owner=owner;this.tick=tick;this.stage=stage;this.ordinal=ordinal;this.identity=identity;
        }
        private boolean live(){return !finished&&!owner.closed&&owner.active==this&&owner.thread==Thread.currentThread();}
        private void scalar(String field,String value){
            try{synchronized(owner){if(live()){if(values.size()<16||values.containsKey(field))values.put(field,value);else{partial=true;owner.error();}}}}
            catch(Throwable ignored){try{synchronized(owner){partial=true;owner.error();}}catch(Throwable ignoredAgain){}}
        }
        private Map<String,Object> row(boolean normal){
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("tick",Integer.toString(tick));row.put("stage",Integer.toString(stage));row.put("ordinal_this_tick",Long.toString(ordinal));
            row.put("vehicle_reference_token",identity);row.put("native_vehicle_id_observed",false);
            row.put("vehicle_callback_normal_return_observed",normal);row.put("capture_partial",partial);
            row.put("head_z_observed",false);row.put("vehicle",new LinkedHashMap<>(values));
            row.put("destination",destination==null?null:destination.row());row.put("origin",origin==null?null:origin.row());return row;
        }
    }
    private static final class Call implements NativePlatformArrival.Observation {
        private final Frame frame;private final String role;
        private final Map<String,String> values=new LinkedHashMap<>();
        private boolean normal,finished,partial;private Boolean value;
        private Call(Frame frame,String role){this.frame=frame;this.role=role;}
        public void observed(String field,String scalar){
            try{synchronized(frame.owner){
                if(!frame.live()||finished)return;
                if(values.size()<FIELDS||values.containsKey(field))values.put(field,scalar);
                else{partial=true;frame.owner.error();}
            }}catch(Throwable ignored){try{synchronized(frame.owner){partial=true;frame.owner.error();}}catch(Throwable ignoredAgain){}}
        }
        private Map<String,Object> row(){
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("role",role);row.put("normal_return_observed",normal);row.put("result",value);
            row.put("completion",finished?(normal?"normal":"abrupt"):"unobserved");row.put("capture_partial",partial);
            row.put("operands",new LinkedHashMap<>(values));return row;
        }
    }
}

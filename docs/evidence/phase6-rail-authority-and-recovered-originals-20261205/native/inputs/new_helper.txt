package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Rail-only scalar observations. The sole opaque native reference is learned from an
 * original guard return, never queried. This helper never calls back into the parent.
 */
public final class RailAdmissionBoundaryObservation {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.railAdmissionBoundaryObservation")
            &&Boolean.getBoolean("huntersgates.railProtocolObservation")
            &&Boolean.getBoolean("huntersgates.modernSmoke")&&!Boolean.getBoolean("huntersgates.modernFerrySmoke")
            &&System.getProperty("huntersgates.modernOrder","").isEmpty();
    private static final int CONTEXT_LIMIT=2,ROLE_LIMIT=24,ACTIVE_PER_KIND=2,OUTPUT_BYTES=32768,TEXT_LIMIT=160;
    private static final String[] KINDS={"start","admission","authority_mutation","stop","nonexit_send","scheduling",
            "segment","server_disembark","client_exit","gangway_clear","empty_clear"};
    private static final String[] ROLES={"start_first","start_latest","start_first_attached",
            "admission_first","admission_latest","admission_first_false","authority_mutation_first","authority_mutation_latest",
            "gangway_clear_first","gangway_clear_latest","empty_clear_first","empty_clear_latest",
            "stop_first","stop_latest","nonexit_send_first","nonexit_send_latest",
            "scheduling_first","scheduling_latest","segment_first","segment_latest",
            "server_disembark_first","server_disembark_latest","client_exit_first","client_exit_latest"};
    private static final int[] FIRST={0,3,6,12,14,16,18,20,22,8,10};
    private static final String[] OPERANDS={"origin_stop_present","origin_platform_present","destination_stop_present",
            "destination_platform_present","server_cycle","route_available","departure_cycle","origin_ready",
            "distance_squared","this_platform","next_platform","this_route","next_route","door_multiplier",
            "required_origin_platform","required_destination_platform","expected_this_route","expected_next_route",
            "original_on_vehicle"};
    private static final String[] RECORD_COMMON={"id","original_call","kind","nanos","threads","completion","text_truncated"};
    private static final String[][] RECORD_COLUMNS={
            {"arguments","before","after","after_selected_local_id_car","can_mount","box_contains"},
            {"packet","packet_summary_available","original_reject_calls","last_original_reject_vehicle","last_original_reject_reason","guard_result","operand_capture_available","operand_omissions","operands","simulator_return","on_vehicle"},
            {"operation","arguments","same_original_simulator_reference","receiver_identity_hash","binding_original_admission_call"},
            {"before","exit_argument","after"},
            {"before","exit_argument","after"},
            {"packet","packet_summary_available"},
            {"scheduled_call_and_segment_bytes"},
            {"actual_vehicle_argument","original_connection_present"},
            {"actual_vehicle_argument"},
            {"clear_site","after","original_move_vehicle"},
            {"clear_site","after","original_move_vehicle"}
    };
    private static final Object LOCK=new Object();
    private static final LinkedHashMap<Long,Context> CONTEXTS=new LinkedHashMap<>();
    private static final LinkedHashMap<Long,Token> PENDING=new LinkedHashMap<>();
    private static long currentContext,currentSession,contextsCreated,contextsDropped,callsCreated,errors,
            capturesRefused,lateCompletions,completionUnobserved,unmatchedCompletions,rideBindingUnavailable;
    private static Object simulator;
    private static boolean simulatorAmbiguous,closed;
    private static long simulatorAdmission;
    private RailAdmissionBoundaryObservation(){}

    private static final class Context {
        final long id,session,vehicle;final int car,leg;
        final String player,ticket,journey,model;
        final Map<String,Object>[] roles;
        final long[][] totals=new long[KINDS.length][4];
        long captured,receiverReturns,receiverNulls,receiverChanges;String receiverIdentity="",receiverState="unobserved";
        boolean textTruncated;
        @SuppressWarnings("unchecked")
        Context(long id,long session,String player,String ticket,String journey,int leg,long vehicle,int car,String model){
            this.id=id;this.session=session;this.vehicle=vehicle;this.car=car;this.leg=leg;
            this.player=text(player);this.ticket=text(ticket);this.journey=text(journey);this.model=text(model);
            textTruncated=longText(player)||longText(ticket)||longText(journey)||longText(model);
            roles=(Map<String,Object>[])new Map<?,?>[ROLE_LIMIT];
        }
    }

    /** Pure scalar capture; no actor, native receiver, packet, level, floor or future reference. */
    public static final class Token {
        final long id,context,session,originalCall,began;final int kind;
        final String beginThread;final Map<String,Object> facts=new LinkedHashMap<>();
        long ended,canMountCalls,canMountTrue,canMountVehicle,boxCalls,boxTrue,rejectCalls;
        Boolean canMount,firstBox,lastBox,onVehicle;
        String endThread="",completion="completion_unobserved",receiver="unobserved";
        boolean finished,textTruncated;
        Token(long id,Context context,long originalCall,int kind){
            this.id=id;this.context=context.id;this.session=context.session;this.originalCall=originalCall;this.kind=kind;
            began=System.nanoTime();String name=Thread.currentThread().getName();
            beginThread=text(name);textTruncated=longText(name);
        }
    }

    public static void select(long context,long session,String player,String ticket,String journey,int leg,
            long vehicle,int car,String model){
        if(!ENABLED)return;
        try{synchronized(LOCK){
            if(closed)return;
            if(context==currentContext&&session==currentSession)return;
            abandonPending();simulator=null;simulatorAmbiguous=false;simulatorAdmission=0;
            currentContext=context;currentSession=session;
            if(CONTEXTS.size()==CONTEXT_LIMIT){CONTEXTS.remove(CONTEXTS.keySet().iterator().next());contextsDropped++;}
            CONTEXTS.put(context,new Context(context,session,player,ticket,journey,leg,vehicle,car,model));contextsCreated++;
        }}catch(Throwable ignored){unavailable();}
    }

    public static void clearSelection(){
        if(!ENABLED)return;
        try{synchronized(LOCK){abandonPending();currentContext=0;currentSession=0;
            simulator=null;simulatorAmbiguous=false;simulatorAdmission=0;}}
        catch(Throwable ignored){unavailable();}
    }

    private static void abandonPending(){
        completionUnobserved+=PENDING.size();
        for(Token token:PENDING.values())token.finished=true;
        PENDING.clear();
    }

    private static Context current(long context,long session){
        Context selected=CONTEXTS.get(context);
        return !closed&&context==currentContext&&session==currentSession&&selected!=null&&selected.session==session?selected:null;
    }

    private static boolean live(Token token){
        return token!=null&&!token.finished&&PENDING.get(token.id)==token&&current(token.context,token.session)!=null;
    }

    private static Token begin(Context context,long originalCall,int kind){
        context.totals[kind][0]++;
        int active=0;for(Token pending:PENDING.values())if(pending.kind==kind)active++;
        if(active>=ACTIVE_PER_KIND){capturesRefused++;context.totals[kind][3]++;return null;}
        Token token=new Token(++callsCreated,context,originalCall,kind);context.captured++;boolean retained=false;
        try{PENDING.put(token.id,token);retain(context,token);retained=true;return token;}
        finally{if(!retained){PENDING.remove(token.id);token.finished=true;completionUnobserved++;}}
    }

    private static Map<String,Object> row(Token token){
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("id",token.id);row.put("original_call",token.originalCall);row.put("kind",KINDS[token.kind]);
        row.put("nanos",Long.toString(token.began)+"|"+(token.ended==0?"unobserved":Long.toString(token.ended)));
        row.put("threads",List.of(token.beginThread,token.endThread));row.put("completion",token.completion);
        row.putAll(token.facts);
        if(token.kind==0){
            row.put("can_mount",token.canMountCalls+"|"+token.canMountTrue+"|"+token.canMountVehicle+"|"+bool(token.canMount));
            row.put("box_contains",token.boxCalls+"|"+token.boxTrue+"|"+bool(token.firstBox)+"|"+bool(token.lastBox));
        }
        if(token.kind==1){row.put("simulator_return",token.receiver);row.put("on_vehicle",bool(token.onVehicle));}
        row.put("text_truncated",token.textTruncated);return Map.copyOf(row);
    }

    private static void retain(Context context,Token token){
        Map<String,Object> value=row(token);int first=FIRST[token.kind];
        for(int i=0;i<ROLE_LIMIT;i++)if(context.roles[i]!=null
                &&((Number)context.roles[i].get("id")).longValue()==token.id)context.roles[i]=value;
        if(context.roles[first]==null)context.roles[first]=value;
        context.roles[first+1]=value;
        if(token.kind==0&&token.completion.equals("normal")&&Boolean.TRUE.equals(token.facts.get("after_selected_local_id_car"))&&context.roles[2]==null)context.roles[2]=value;
        if(token.kind==1&&Boolean.FALSE.equals(token.facts.get("guard_result"))&&context.roles[5]==null)context.roles[5]=value;
    }

    private static void complete(Token token,boolean returned){
        Context context=current(token.context,token.session);
        if(!live(token)||context==null){lateCompletions++;return;}
        token.ended=System.nanoTime();String name=Thread.currentThread().getName();
        token.endThread=text(name);token.textTruncated|=longText(name);
        token.completion=token.kind>=9?"observed_write":returned?"normal":"abrupt";context.totals[token.kind][returned?1:2]++;
        retain(context,token);PENDING.remove(token.id);token.finished=true;
    }

    public static Token beginStart(long context,long session,long depot,long siding,long vehicle,int car,
            double x,double y,double z,double yaw,long beforeVehicle,long beforeSiding,int beforeCar,
            long deadline,int cooldown,float shift,double beforeX,double beforeY,double beforeZ){
        if(!ENABLED)return null;Token token=null;
        try{synchronized(LOCK){
            Context selected=current(context,session);if(selected==null||selected.vehicle!=vehicle||selected.car!=car)return null;
            token=begin(selected,0,0);if(token==null)return null;
            token.facts.put("arguments",depot+"|"+siding+"|"+vehicle+"|"+car+"|"+number(x)+"|"+number(y)+"|"+number(z)+"|"+number(yaw));
            token.facts.put("before",state(beforeVehicle,beforeSiding,beforeCar,deadline,cooldown,shift,beforeX,beforeY,beforeZ));
            retain(selected,token);return token;
        }}catch(Throwable ignored){cancelIfPending(token);unavailable();return null;}
    }

    public static void canMount(Token token,long vehicle,boolean result){
        if(!ENABLED)return;
        try{synchronized(LOCK){if(!live(token))return;token.canMountCalls++;if(result)token.canMountTrue++;
            token.canMountVehicle=vehicle;token.canMount=result;}}
        catch(Throwable ignored){unavailable();}
    }

    public static void boxContains(Token token,boolean result){
        if(!ENABLED)return;
        try{synchronized(LOCK){if(!live(token))return;token.boxCalls++;if(result)token.boxTrue++;
            if(token.firstBox==null)token.firstBox=result;token.lastBox=result;}}
        catch(Throwable ignored){unavailable();}
    }

    public static void endStart(Token token,boolean returned,long vehicle,long siding,int car,long deadline,
            int cooldown,float shift,double x,double y,double z){
        if(!ENABLED)return;
        try{synchronized(LOCK){if(!live(token)){if(token!=null)lateCompletions++;return;}
            token.facts.put("after",state(vehicle,siding,car,deadline,cooldown,shift,x,y,z));
            Context selected=current(token.context,token.session);
            token.facts.put("after_selected_local_id_car",vehicle==selected.vehicle&&car==selected.car);
            complete(token,returned);
        }}catch(Throwable ignored){unavailable();}
        finally{cancelIfPending(token);}
    }

    /** The parent calls this only with its already-created scalar event, under parent then child lock. */
    public static void observeEvent(long context,long session,long originalCall,String event,Map<String,Object> facts){
        if(!ENABLED)return;
        Token token=null;
        try{synchronized(LOCK){
            Context selected=current(context,session);if(selected==null)return;
            int kind=kind(event);
            if(kind<0)return;
            if(kind==9||kind==10){
                token=begin(selected,originalCall,kind);if(token==null)return;
                token.facts.put("clear_site",kind==9?0:1);token.facts.put("after",state(facts));token.facts.put("original_move_vehicle",scalar(facts.get("original_move_vehicle")));
                complete(token,true);return;
            }
            if(event.endsWith("_begin")){
                if(kind==4&&!Boolean.FALSE.equals(facts.get("original_exit_argument")))return;
                token=begin(selected,originalCall,kind);if(token==null)return;
                if(kind==3||kind==4){token.facts.put("before",state(facts));token.facts.put("exit_argument",Boolean.TRUE.equals(facts.get("original_exit_argument")));}
                if(kind==1||kind==5){
                    token.facts.put("packet",packet(facts));
                    token.facts.put("packet_summary_available",facts.containsKey("packet_vehicle"));
                }
                if(kind==6)token.facts.put("scheduled_call_and_segment_bytes",scalar(facts.get("scheduled_call"))+"|"+scalar(facts.get("segment_bytes")));
                if(kind==7||kind==8)token.facts.put("actual_vehicle_argument",scalar(facts.get("actual_vehicle")));
                if(kind==7)token.facts.put("original_connection_present",facts.getOrDefault("original_connection_present","unobserved"));
                retain(selected,token);token=null;return;
            }
            token=find(context,session,originalCall,kind);
            if(token==null){unmatchedCompletions++;return;}
            boolean returned=Boolean.TRUE.equals(facts.get("returned_normally"));
            if(kind==3||kind==4)token.facts.put("after",state(facts));
            if(kind==1){
                if(returned)token.facts.put("guard_result",facts.getOrDefault("original_boolean_result","unobserved"));
                token.facts.put("operand_capture_available",facts.getOrDefault("operand_capture_available",false));
                token.facts.put("operand_omissions",facts.getOrDefault("operand_omissions",-1));
                token.facts.put("operands",operands(facts));
            }
            complete(token,returned);
        }}catch(Throwable ignored){unavailable();}
        finally{cancelIfPending(token);}
    }

    private static int kind(String event){
        return switch(event){
            case "allow_packet_begin","allow_packet_return"->1;
            case "native_stop_riding_begin","native_stop_riding_return"->3;
            case "native_send_update_begin","native_send_update_return"->4;
            case "native_packet_send_scheduling_begin","native_packet_send_scheduling_return"->5;
            case "native_transport_consumer_begin","native_transport_consumer_return"->6;
            case "server_disembark_begin","server_disembark_return"->7;
            case "client_exit_handler_begin","client_exit_handler_return"->8;
            case "native_move_player_gangway_clear_after_original_write"->9;
            case "native_move_player_empty_clamp_clear_after_original_write"->10;
            default->-1;
        };
    }

    private static Token find(long context,long session,long originalCall,int kind){
        for(Token token:PENDING.values())if(token.context==context&&token.session==session&&token.originalCall==originalCall&&token.kind==kind)return token;
        return null;
    }

    public static Token admission(long context,long session,long originalCall){
        if(!ENABLED)return null;
        try{synchronized(LOCK){if(current(context,session)==null)return null;return find(context,session,originalCall,1);}}
        catch(Throwable ignored){unavailable();return null;}
    }

    /** No cast, Optional call, native getter or map lookup; only the actual original returned reference. */
    public static void admissionSimulator(Token token,Object value){
        if(!ENABLED)return;
        try{synchronized(LOCK){if(!live(token))return;
            Context context=current(token.context,token.session);context.receiverReturns++;
            if(value==null){context.receiverNulls++;token.receiver="returned_null";return;}
            if(simulatorAmbiguous){token.receiver="binding_ambiguous";return;}
            if(simulator==null){simulator=value;simulatorAdmission=token.originalCall;
                context.receiverIdentity=Integer.toString(System.identityHashCode(value));context.receiverState="bound_original_return";
                token.receiver="bound_original_return";return;}
            if(simulator==value){token.receiver="same_original_reference";return;}
            context.receiverChanges++;context.receiverState="ambiguous_different_original_reference";
            token.receiver=context.receiverState;simulator=null;simulatorAdmission=0;simulatorAmbiguous=true;
        }}catch(Throwable ignored){unavailable();}
    }

    public static void admissionOnVehicle(Token token,boolean value){
        if(!ENABLED)return;
        try{synchronized(LOCK){if(live(token))token.onVehicle=value;}}
        catch(Throwable ignored){unavailable();}
    }

    public static void admissionReason(Token token,long vehicle,String reason){
        if(!ENABLED)return;
        try{synchronized(LOCK){if(!live(token))return;
            token.facts.put("original_reject_calls",++token.rejectCalls);
            token.facts.put("last_original_reject_vehicle",Long.toString(vehicle));
            token.facts.put("last_original_reject_reason",text(reason));token.textTruncated|=longText(reason);
        }}catch(Throwable ignored){unavailable();}
    }

    public static Token beginRide(Object receiver,UUID player,long vehicle){
        return beginMutation(receiver,player,"ride",Long.toString(vehicle));
    }
    public static Token beginStopRiding(Object receiver,UUID player){
        return beginMutation(receiver,player,"stopRiding",null);
    }

    private static Token beginMutation(Object receiver,UUID player,String operation,String vehicle){
        if(!ENABLED)return null;Token token=null;
        try{synchronized(LOCK){
            Context context=current(currentContext,currentSession);
            if(context==null||player==null||!context.player.equals(player.toString()))return null;
            if(simulatorAmbiguous||simulator==null||simulator!=receiver){rideBindingUnavailable++;return null;}
            token=begin(context,0,2);if(token==null)return null;
            token.facts.put("operation",operation);
            token.facts.put("arguments",vehicle==null?player.toString():player+"|"+vehicle);
            token.facts.put("same_original_simulator_reference",true);
            token.facts.put("receiver_identity_hash",context.receiverIdentity);
            token.facts.put("binding_original_admission_call",simulatorAdmission);
            retain(context,token);return token;
        }}catch(Throwable ignored){cancelIfPending(token);unavailable();return null;}
    }

    public static void endMutation(Token token,boolean returned){
        if(!ENABLED)return;
        try{synchronized(LOCK){if(token==null)return;complete(token,returned);}}
        catch(Throwable ignored){unavailable();}
        finally{cancelIfPending(token);}
    }

    public static void cancelOriginal(long context,long session,long originalCall,String kind){
        if(!ENABLED)return;
        try{synchronized(LOCK){int index=kind(kind+"_return");
            if(index>=0)cancel(find(context,session,originalCall,index));}}
        catch(Throwable ignored){unavailable();}
    }

    private static void cancel(Token token){
        if(token!=null&&PENDING.get(token.id)==token){PENDING.remove(token.id);token.finished=true;completionUnobserved++;}
    }

    /** Called from original-call finally blocks: null, closed and late values are no-ops. */
    public static void cancelIfPending(Token token){
        try{synchronized(LOCK){cancel(token);}}catch(Throwable ignored){unavailable();}
    }

    /** Deliberately no-throw even when invoked from another observer's catch/finally. */
    public static void unavailable(){
        try{synchronized(LOCK){errors++;}}catch(Throwable ignored){}
    }

    private static List<String> operands(Map<String,Object> facts){
        List<String> result=new ArrayList<>();
        Object sequence=facts.get("operand_order"),values=facts.get("evaluated_operands");
        if(!(sequence instanceof List<?> order)||!(values instanceof Map<?,?> map))return List.of();
        int count=0;
        for(Object name:order){
            if(count++>=24)break;
            int index=-1;for(int i=0;i<OPERANDS.length;i++)if(OPERANDS[i].equals(name)){index=i;break;}
            result.add(index<0?"unclassified_operand":index+"="+scalar(map.get(name)));
        }
        return List.copyOf(result);
    }

    private static String packet(Map<String,Object> facts){
        return scalar(facts.get("packet_vehicle"))+"|"+scalar(facts.get("packet_siding"))+"|"+scalar(facts.get("packet_car"))
                +"|"+scalar(facts.get("packet_player"))+"|"+triple(facts.get("packet_local_position"))
                +"|"+scalar(facts.get("packet_characters"));
    }
    private static String state(Map<String,Object> facts){
        return scalar(facts.get("native_vehicle"))+"|"+scalar(facts.get("native_siding"))+"|"+scalar(facts.get("native_car"))
                +"|"+scalar(facts.get("send_position_update_time"))+"|"+scalar(facts.get("native_cooldown"))
                +"|"+scalar(facts.get("native_shift_holding_ticks"))+"|"+triple(facts.get("native_local_position"));
    }
    private static String state(long vehicle,long siding,int car,long deadline,int cooldown,float shift,double x,double y,double z){
        return vehicle+"|"+siding+"|"+car+"|"+deadline+"|"+cooldown+"|"+number(shift)+"|"+number(x)+"|"+number(y)+"|"+number(z);
    }
    private static String triple(Object value){
        if(!(value instanceof List<?> list)||list.size()!=3)return "unobserved|unobserved|unobserved";
        return scalar(list.get(0))+"|"+scalar(list.get(1))+"|"+scalar(list.get(2));
    }
    private static String scalar(Object value){
        if(value==null)return "unobserved";
        if(value instanceof Boolean||value instanceof Number)return value.toString();
        if(value instanceof String string&&string.length()<=TEXT_LIMIT&&string.indexOf('|')<0&&string.indexOf('=')<0)return string;
        return "unclassified";
    }
    private static String bool(Boolean value){return value==null?"unobserved":value.toString();}
    private static String number(double value){return Double.isFinite(value)?Double.toString(value):"nonfinite";}
    private static boolean longText(String value){return value!=null&&value.length()>TEXT_LIMIT;}
    private static String text(String value){return value==null?"":value.substring(0,Math.min(TEXT_LIMIT,value.length()));}

    private static Map<String,Object> snapshot(boolean terminal){
        List<Map<String,Object>> contexts=new ArrayList<>();
        for(Context context:CONTEXTS.values()){
            Map<Long,Map<String,Object>> records=new LinkedHashMap<>();List<Long> roles=new ArrayList<>();
            for(Map<String,Object> retained:context.roles){
                long id=retained==null?0:((Number)retained.get("id")).longValue();roles.add(id);
                if(id!=0){Token active=PENDING.get(id);records.put(id,active==null?retained:row(active));}
            }
            List<String> totals=new ArrayList<>();
            for(int i=0;i<KINDS.length;i++)totals.add(KINDS[i]+"|"+context.totals[i][0]+"|"+context.totals[i][1]+"|"+context.totals[i][2]+"|"+context.totals[i][3]);
            Map<String,Object> value=new LinkedHashMap<>();
            value.put("context",context.id);value.put("session",context.session);value.put("player",context.player);
            value.put("ticket",context.ticket);value.put("journey",context.journey);value.put("leg",context.leg);
            value.put("selected_vehicle",Long.toString(context.vehicle));value.put("selected_car",context.car);value.put("model",context.model);
            value.put("context_text_truncated",context.textTruncated);value.put("role_calls",roleText(roles));
            List<String> encodedRecords=new ArrayList<>();for(Map<String,Object> record:records.values())encodedRecords.add(recordText(record));
            value.put("records",List.copyOf(encodedRecords));value.put("kind_totals",List.copyOf(totals));
            value.put("captures_created",context.captured);value.put("created_captures_without_retained_role",context.captured-records.size());
            value.put("receiver_state",context.receiverState);value.put("receiver_identity_hash",context.receiverIdentity);
            value.put("receiver_returns_null_changes",context.receiverReturns+"|"+context.receiverNulls+"|"+context.receiverChanges);
            contexts.add(Map.copyOf(value));
        }
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("schema",1);out.put("kind","rail_admission_boundaries_v1");out.put("closed",terminal);
        out.put("snapshot_nanos",Long.toString(System.nanoTime()));out.put("contexts",List.copyOf(contexts));
        out.put("contexts_created",contextsCreated);out.put("contexts_dropped",contextsDropped);out.put("calls_created",callsCreated);
        out.put("capture_refusals",capturesRefused);out.put("pending_captures",PENDING.size());
        out.put("completion_unobserved",completionUnobserved);out.put("late_completions",lateCompletions);
        out.put("unmatched_completion_rows",unmatchedCompletions);out.put("ride_binding_unavailable",rideBindingUnavailable);out.put("observer_errors",errors);
        out.put("context_limit",CONTEXT_LIMIT);out.put("role_limit",ROLE_LIMIT);out.put("active_per_kind",ACTIVE_PER_KIND);
        out.put("active_kind_limit",9);out.put("output_bytes_limit",OUTPUT_BYTES);
        out.put("role_order",String.join("|",ROLES));out.put("operand_name_order",String.join("|",OPERANDS));
        out.put("record_common_columns",String.join("|",RECORD_COMMON));
        Map<String,String> columns=new LinkedHashMap<>();for(int i=0;i<KINDS.length;i++)columns.put(KINDS[i],String.join("|",RECORD_COLUMNS[i]));
        out.put("record_kind_columns",Map.copyOf(columns));
        out.put("records_encoding","Each records string is a compact JSON array: common columns followed by its kind columns; missing fields are null. Parse once. role_calls are IDs in role_order, pipe-separated; zero means unobserved. All published values are immutable scalar copies.");
        out.put("tuple_fields","nanos=begin|end; state=vehicle|siding|car|deadline|cooldown|shift|x|y|z; start arguments=depot|siding|vehicle|car|x|y|z|yaw; packet=vehicle|siding|car|UUID|x|y|z|characters; native mutation arguments=UUID|actualVehicle for ride, UUID only for stopRiding; can_mount=returns|true|lastVehicle|lastResult; box_contains=returns|true|firstResult|lastResult; kind_totals=kind|begin|normal-or-observed-write|abrupt|refused. Numbers use original primitive text; nonfinite collapses NaN/infinities; unclassified/unobserved are not values.");
        out.put("scope","Two latest selected contexts, 24 role references each. Rows are scalar original boundaries; latest means latest observed entry/completion. One opaque current Simulator reference is learned only from an original scoped guard return; reference changes disable matching. Native mutation captures each actual ride assignment or stopRiding removal for that receiver and armed UUID in the current context, sharing two first/latest roles. Native calls occur outside observer locks. A local attachment, guard result or mutation return does not prove packet correlation or continuing authority.");
        out.put("limits","First/latest roles omit intermediate calls. Two pending captures per original-call kind; empty parent masks follow native nesting. Context change/close abandons pending capture and releases the native reference. Missing predicate, pre-binding native mutation, late completion, truncated/unclassified value or cap refusal stays unavailable. Snapshot times are observation points and not atomic native state. No future, native map, world, clock, authority or geometry query.");
        return out;
    }

    private static String roleText(List<Long> roles){
        StringBuilder out=new StringBuilder();
        for(long role:roles){if(out.length()>0)out.append('|');out.append(role);}return out.toString();
    }
    private static String recordText(Map<String,Object> row){
        List<Object> values=new ArrayList<>();
        for(String key:RECORD_COMMON)values.add(row.get(key));
        int kind=-1;for(int i=0;i<KINDS.length;i++)if(KINDS[i].equals(row.get("kind"))){kind=i;break;}
        if(kind<0)throw new IllegalStateException("Unknown scalar observation kind");
        for(String key:RECORD_COLUMNS[kind])values.add(row.get(key));
        return new GsonBuilder().serializeNulls().disableHtmlEscaping().create().toJson(values);
    }

    private static Map<String,Object> bounded(Map<String,Object> out){
        byte[] bytes=new GsonBuilder().serializeNulls().setPrettyPrinting().create()
                .toJson(Map.of("native_rail_protocol_observation",Map.of("rail_admission_boundaries",out))).getBytes(StandardCharsets.UTF_8);
        if(bytes.length>OUTPUT_BYTES)return Map.of("schema",1,"kind","rail_admission_boundaries_v1",
                "closed",out.get("closed"),"output_cap_exceeded",true,"attempted_bytes",bytes.length,
                "output_bytes_limit",OUTPUT_BYTES,"calls_created",out.get("calls_created"),"observer_errors",out.get("observer_errors"));
        return Map.copyOf(out);
    }

    public static Map<String,Object> currentSnapshot(){
        if(!ENABLED)return Map.of();
        try{Map<String,Object> value;synchronized(LOCK){if(closed)return Map.of("closed",true,"snapshot_unavailable",true);value=snapshot(false);}
            return bounded(value);}
        catch(Throwable ignored){unavailable();return Map.of("schema",1,"snapshot_unavailable",true);}
    }

    public static Map<String,Object> finishAndSnapshot(){
        if(!ENABLED)return Map.of();
        try{Map<String,Object> value;
            synchronized(LOCK){
                closed=true;simulator=null;simulatorAdmission=0;simulatorAmbiguous=false;
                try{value=snapshot(true);}
                finally{abandonPending();currentContext=0;currentSession=0;CONTEXTS.clear();}
            }
            return bounded(value);
        }catch(Throwable ignored){unavailable();return Map.of("schema",1,"snapshot_unavailable",true);}
    }
}

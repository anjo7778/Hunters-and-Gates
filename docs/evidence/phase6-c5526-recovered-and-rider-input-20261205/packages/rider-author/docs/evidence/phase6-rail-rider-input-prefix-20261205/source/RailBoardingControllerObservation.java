package com.huntersandgates.test.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Optional scalar copies at existing rail-controller boundaries.
 * No actor, world, future, native Reading, Door, path or Throwable is retained.
 * Times are helper observation points, not native instruction times.
 */
final class RailBoardingControllerObservation {
    private static final int MAX_CONTEXTS=4,MAX_ROWS=6,MAX_CAPTURE=131072;
    private static final int MAX_BYTES=65536,MAX_LINE=512,TEXT_LIMIT=48,MODEL_LIMIT=128;
    private static final int FRAGMENT_UNITS=256,MAX_FRAGMENTS=32;
    private final Object owner=new Object();
    // Bind once from an accepted client tick step, not mod construction.
    private long clientThread=-1;
    private final Gson gson=new GsonBuilder().serializeNulls().setPrettyPrinting().create();
    private final Gson compact=new GsonBuilder().serializeNulls().create();
    private final CityFixtureWatchdog.RailControllerPublication publication;
    private final List<Context> contexts=new ArrayList<>();
    private Object stepContext;
    private long step=-1,sequence,publicationSequence,lastTransition;
    private long contextOmissions,staleCompletions,closedPoints,wrongThread,errors,publicationRefusals;
    private boolean closed,saturated;
    private List<Object> lastError;

    private static final class Context {
        final String journey,ticket;
        final int leg;
        final Row[] roles=new Row[MAX_ROWS];
        long points,captured,capOmissions,postureReturned,postureOmitted;
        boolean localTrue;
        RiderPrefix riderPrefix;
        Context(String journey,String ticket,int leg){this.journey=journey;this.ticket=ticket;this.leg=leg;}
    }
    private static final class Row {
        final long id;
        final List<String> fragments;
        Row(long id,List<String> fragments){this.id=id;this.fragments=fragments;}
    }
    /** Opaque publication identity and scalar context key only. */
    static final class Scope {
        final Object owner,stepContext;
        final long step;
        final String journey,ticket;
        final int leg;
        Scope(Object owner,Object stepContext,long step,String journey,String ticket,int leg){
            this.owner=owner;this.stepContext=stepContext;this.step=step;
            this.journey=journey;this.ticket=ticket;this.leg=leg;
        }
    }
    /** A transient scalar token; never retained after complete(). */
    static final class Frame {
        final Scope scope;
        final long id,at,requested;
        final String point;
        final boolean evaluated,result,hasApproach;
        boolean identityComplete=true,numericComplete=true,completed;
        Frame(Scope scope,long id,String point,boolean evaluated,long requested,boolean result,boolean hasApproach){
            this.scope=scope;this.id=id;this.point=point;this.evaluated=evaluated;this.requested=requested;
            this.result=result;this.hasApproach=hasApproach;at=System.nanoTime();
        }
    }

    /** Aggregate only until the first original forward request; no extra role/history. */
    private static final class RiderPrefix {
        final long row;
        long firstEntry,firstFinite,firstForward,lastPoint;
        int entries,abrupt,omitted,incomplete;
        final int[] returns=new int[13],nullRequests=new int[3];
        final int[][] stages=new int[8][3];
        List<Object> last;
        boolean frozen;
        RiderPrefix(long row){this.row=row;}
    }
    /** Transient primitive call token; never retains the returned native pair/vector. */
    static final class RiderTrace {
        final RailBoardingControllerObservation observation;
        final Scope scope;
        final RiderPrefix prefix;
        final int entry;
        final long priorRequested;
        long requested;
        boolean requestedObserved;
        int reason,attempted,normal,truth,car,numbers;
        final double[] xyz=new double[3];
        long finiteAt;
        boolean carObserved,omitted,committed;
        RiderTrace(RailBoardingControllerObservation observation,Scope scope,RiderPrefix prefix,long priorRequested){
            this.observation=observation;this.scope=scope;this.prefix=prefix;entry=prefix.entries;this.priorRequested=priorRequested;
        }
    }

    private RailBoardingControllerObservation(CityFixtureWatchdog watchdog){
        publication=watchdog.openRailControllerObservation(owner);
        if(publication==null)throw new IllegalStateException("Rail controller publication unavailable");
    }
    static RailBoardingControllerObservation create(CityFixtureWatchdog watchdog,boolean completeFixture){
        try{
            if(!completeFixture||!Boolean.getBoolean("huntersgates.modernSmoke")
                    ||!Boolean.getBoolean("huntersgates.railBoardingControllerObservation"))return null;
            return new RailBoardingControllerObservation(watchdog);
        }catch(Throwable error){
            try{watchdog.railControllerUnavailable(error.getClass().getName());}catch(Throwable ignored){}
            return null;
        }
    }
    static void step(RailBoardingControllerObservation observation,long sequence){
        if(observation==null)return;
        synchronized(observation){try{
            if(observation.closed)return;
            long currentThread=Thread.currentThread().getId();
            if(observation.clientThread!=-1&&observation.clientThread!=currentThread){
                observation.wrongThread=observation.inc(observation.wrongThread);return;
            }
            observation.stepContext=null;observation.step=sequence;
            Object next=new Object();
            if(!observation.publication.bind(observation.owner,next,sequence))return;
            if(observation.clientThread==-1)observation.clientThread=currentThread;
            observation.stepContext=next;
            observation.changed();
        }catch(Throwable error){observation.error(error);}}
    }
    private boolean current(){
        if(closed){closedPoints=inc(closedPoints);return false;}
        if(Thread.currentThread().getId()!=clientThread){wrongThread=inc(wrongThread);return false;}
        return stepContext!=null&&publication.accepts(owner,stepContext,step);
    }
    private static boolean admitted(String journey,int leg){
        return ("international_train".equals(journey)||"return_train".equals(journey))&&leg==1
                ||"metro_transfer".equals(journey)&&(leg==1||leg==2);
    }
    private Context find(String journey,String ticket,int leg){
        for(Context context:contexts)if(context.leg==leg&&context.journey.equals(journey)&&context.ticket.equals(ticket))return context;
        return null;
    }
    private Context admit(String journey,UUID ticket,int leg){
        if(!current()||ticket==null||!admitted(journey,leg))return null;
        String key=ticket.toString();Context context=find(journey,key,leg);
        if(context!=null)return context;
        if(contexts.size()==MAX_CONTEXTS){contextOmissions=inc(contextOmissions);changed();return null;}
        context=new Context(journey,key,leg);contexts.add(context);return context;
    }
    private Scope scope(Context context){
        return new Scope(owner,stepContext,step,context.journey,context.ticket,context.leg);
    }
    private Context accepts(Scope scope){
        if(scope==null||!current())return null;
        if(scope.owner!=owner||scope.stepContext!=stepContext||scope.step!=step){
            staleCompletions=inc(staleCompletions);changed();return null;
        }
        return find(scope.journey,scope.ticket,scope.leg);
    }
    static Frame begin(RailBoardingControllerObservation observation,String journey,UUID ticket,int leg,
                       String point,boolean evaluated,long requested,boolean result,boolean hasApproach){
        if(observation==null)return null;
        synchronized(observation){try{
            Context context=observation.admit(journey,ticket,leg);
            if(context==null)return null;
            context.points=observation.inc(context.points);
            if(context.points>MAX_CAPTURE){
                context.capOmissions=observation.inc(context.capOmissions);observation.changed();return null;
            }
            if(!"local_check".equals(point)&&!"selected_null_before_clear".equals(point))
                throw new IllegalArgumentException("Unknown scalar boundary");
            if(observation.sequence==Long.MAX_VALUE){observation.saturated=true;return null;}
            observation.sequence=observation.inc(observation.sequence);
            return new Frame(observation.scope(context),observation.sequence,point,evaluated,requested,result,hasApproach);
        }catch(Throwable error){observation.error(error);return null;}}
    }
    static void complete(RailBoardingControllerObservation observation,Frame frame,List<Object> state){
        if(observation==null||frame==null)return;
        synchronized(observation){try{
            Context context=observation.accepts(frame.scope);
            if(context==null)return;
            @SuppressWarnings("unchecked") List<Object> safe=(List<Object>)freeze(state,0,new int[]{0});
            List<Object> values=immutable(Arrays.asList(Long.toString(frame.id),Long.toString(frame.scope.step),
                    Long.toString(frame.at),frame.point,frame.evaluated,frame.evaluated?Long.toString(frame.requested):null,
                    frame.evaluated?frame.result:null,frame.hasApproach,frame.identityComplete,frame.numericComplete,safe));
            Row row=new Row(frame.id,fragments(observation.compact.toJson(values)));
            context.captured=observation.inc(context.captured);
            if("local_check".equals(frame.point)){
                if(context.roles[0]==null)context.roles[0]=row;
                if(frame.evaluated&&frame.result){
                    context.localTrue=true;if(context.roles[1]==null)context.roles[1]=row;
                }
                context.roles[4]=row;
            }else{
                if(frame.hasApproach&&context.roles[2]==null)context.roles[2]=row;
                if(context.localTrue&&context.roles[3]==null)context.roles[3]=row;
                context.roles[5]=row;
            }
            frame.completed=true;
            observation.changed();
        }catch(Throwable error){observation.error(error);}}
    }
    static RiderTrace riderBegin(RailBoardingControllerObservation observation,Frame frame){
        if(observation==null||frame==null)return null;
        try{synchronized(observation){
            if(!frame.completed||!"local_check".equals(frame.point)||!frame.evaluated||!frame.result)return null;
            Context context=observation.accepts(frame.scope);
            if(context==null||context.roles[1]==null)return null;
            RiderPrefix prefix=context.riderPrefix;
            if(prefix==null){prefix=new RiderPrefix(context.roles[1].id);context.riderPrefix=prefix;}
            if(prefix.frozen)return null;
            if(prefix.entries>=MAX_CAPTURE||prefix.incomplete!=0){
                if(prefix.omitted<MAX_CAPTURE)prefix.omitted++;
                observation.changed();return null;
            }
            prefix.entries++;prefix.incomplete++;
            prefix.lastPoint=System.nanoTime();if(prefix.firstEntry==0)prefix.firstEntry=prefix.lastPoint;
            prefix.last=immutable(Arrays.asList(Integer.toString(prefix.entries),"pending","0","0","0",false,null,null,null,null,null,false));
            RiderTrace trace=new RiderTrace(observation,frame.scope,prefix,frame.requested);
            observation.changed();return trace;
        }}catch(Throwable error){try{observation.error(error);}catch(Throwable ignored){}return null;}
    }
    /** These taps always return the original primitive and never call native code. */
    static boolean riderAttempt(RiderTrace trace,int site){
        try{if(trace!=null)trace.attempted|=1<<site;}catch(Throwable ignored){}
        return true;
    }
    static boolean riderTest(RiderTrace trace,int site,boolean value){
        try{if(trace!=null){trace.normal|=1<<site;if(value)trace.truth|=1<<site;}}catch(Throwable ignored){}
        return value;
    }
    static long riderRequested(RiderTrace trace,long value){
        try{if(trace!=null){trace.requested=value;trace.requestedObserved=true;}}catch(Throwable ignored){}
        return value;
    }
    static int riderCar(RiderTrace trace,int value){
        try{if(trace!=null){trace.car=value;trace.carObserved=true;}}catch(Throwable ignored){}
        return value;
    }
    static double riderNumber(RiderTrace trace,int axis,double value){
        try{if(trace!=null){trace.xyz[axis]=value;trace.numbers|=1<<axis;}}catch(Throwable ignored){
            try{if(trace!=null)trace.omitted=true;}catch(Throwable unused){}
        }
        return value;
    }
    static void riderFinite(RiderTrace trace){
        try{if(trace!=null&&trace.finiteAt==0)trace.finiteAt=System.nanoTime();}catch(Throwable ignored){}
    }
    static boolean riderReturn(RiderTrace trace,int site){
        try{if(trace!=null)trace.reason=site;}catch(Throwable ignored){}
        return true;
    }
    static void riderForward(RiderTrace trace){riderFinish(trace,false,true);}
    static void riderEnd(RiderTrace trace,boolean returned){riderFinish(trace,returned,false);}
    private static void riderFinish(RiderTrace trace,boolean returned,boolean forward){
        if(trace==null)return;
        RailBoardingControllerObservation observation=trace.observation;
        try{synchronized(observation){
            if(trace.committed)return;
            Context context=observation.accepts(trace.scope);
            if(context==null||context.riderPrefix!=trace.prefix)return;
            RiderPrefix prefix=trace.prefix;
            if(prefix.frozen)return;
            trace.committed=true;prefix.lastPoint=System.nanoTime();
            if(trace.finiteAt!=0&&prefix.firstFinite==0)prefix.firstFinite=trace.finiteAt;
            for(int site=0;site<8;site++){
                int mask=1<<site;
                if((trace.attempted&mask)!=0)prefix.stages[site][0]++;
                if((trace.normal&mask)!=0)prefix.stages[site][1]++;
                if((trace.truth&mask)!=0)prefix.stages[site][2]++;
            }
            if((trace.normal&1)!=0&&(trace.truth&1)!=0&&trace.requestedObserved)
                prefix.nullRequests[trace.requested==0?0:trace.requested==trace.priorRequested?1:2]++;
            if(forward){prefix.frozen=true;prefix.firstForward=prefix.lastPoint;}
            else{
                prefix.incomplete--;
                if(!returned)prefix.abrupt++;
                else if(trace.reason>=1&&trace.reason<=13)prefix.returns[trace.reason-1]++;
                else if(prefix.omitted<MAX_CAPTURE)prefix.omitted++;
            }
            if(trace.omitted&&prefix.omitted<MAX_CAPTURE)prefix.omitted++;
            prefix.last=immutable(Arrays.asList(Integer.toString(trace.entry),
                    forward?"first_forward":!returned?"abrupt":Integer.toString(trace.reason),
                    Integer.toString(trace.attempted),Integer.toString(trace.normal),Integer.toString(trace.truth),
                    trace.requestedObserved,trace.requestedObserved?Long.toString(trace.requested):null,
                    trace.carObserved?Integer.toString(trace.car):null,
                    (trace.numbers&1)!=0?riderNumberText(trace.xyz[0]):null,
                    (trace.numbers&2)!=0?riderNumberText(trace.xyz[1]):null,
                    (trace.numbers&4)!=0?riderNumberText(trace.xyz[2]):null,trace.omitted));
            observation.changed();
        }}catch(Throwable error){try{observation.error(error);}catch(Throwable ignored){}}
    }
    private static String riderNumberText(double value){
        return Double.isFinite(value)?Double.toString(value):
                Double.isNaN(value)?"nonfinite:NaN":value>0?"nonfinite:+Infinity":"nonfinite:-Infinity";
    }
    private static String riderCounts(int[] values){
        StringBuilder out=new StringBuilder();
        for(int value:values){if(!out.isEmpty())out.append('|');out.append(value);}
        return out.toString();
    }
    /**
     * counts: entries/abrupt/omitted/incomplete/frozen; times: first entry,
     * first finite-offset point, first forward point, latest prefix point.
     * Null-request categories partition normally returned null offsets:
     * zero, nonzero equal to this call's earlier local-query argument,
     * nonzero different. Missing argument capture is not classified as zero.
     * last: entry/reason/attempted mask/normal mask/true mask/argument evaluated/
     * argument/car/x/y/z/omitted. Stages commit at return or forward, not entry.
     * Forward freezes an incomplete invocation before its later receipt/return.
     */
    private List<String> riderPrefix(RiderPrefix prefix){
        if(prefix==null)return null;
        StringBuilder stages=new StringBuilder();
        for(int[] values:prefix.stages){if(!stages.isEmpty())stages.append(';');stages.append(riderCounts(values));}
        String times=prefix.firstEntry+"|"+(prefix.firstFinite==0?"":prefix.firstFinite)+"|"
                +(prefix.firstForward==0?"":prefix.firstForward)+"|"+prefix.lastPoint;
        return fragments(compact.toJson(Arrays.asList(Long.toString(prefix.row),
                riderCounts(new int[]{prefix.entries,prefix.abrupt,prefix.omitted,prefix.incomplete,prefix.frozen?1:0}),
                times,riderCounts(prefix.returns),stages.toString(),prefix.last,riderCounts(prefix.nullRequests))));
    }

    static void failed(RailBoardingControllerObservation observation,Throwable error){
        if(observation==null)return;
        synchronized(observation){observation.error(error);}
    }
    static Object text(Frame frame,String value,boolean model){
        if(value==null)return null;
        int limit=model?MODEL_LIMIT:TEXT_LIMIT,kept=Math.min(value.length(),limit);
        if(kept>0&&kept<value.length()&&Character.isHighSurrogate(value.charAt(kept-1))
                &&Character.isLowSurrogate(value.charAt(kept)))kept--;
        int omitted=value.length()-kept;
        if(omitted!=0)frame.identityComplete=false;
        return List.of(value.substring(0,kept),Integer.toString(omitted));
    }
    static Object number(Frame frame,double value){
        if(Double.isFinite(value))return Double.toString(value);
        frame.numericComplete=false;
        return Double.isNaN(value)?"nonfinite:NaN":value>0?"nonfinite:+Infinity":"nonfinite:-Infinity";
    }
    private static Object freeze(Object value,int depth,int[] count){
        if(depth>10||++count[0]>512)throw new IllegalArgumentException("Scalar state bound");
        if(value==null||value instanceof Boolean)return value;
        if(value instanceof String text){
            if(text.length()>MODEL_LIMIT)throw new IllegalArgumentException("Scalar text bound");
            return text;
        }
        if(value instanceof List<?> values){
            var safe=new ArrayList<Object>();
            for(Object item:values)safe.add(freeze(item,depth+1,count));
            return Collections.unmodifiableList(safe);
        }
        throw new IllegalArgumentException("Non-scalar observation value");
    }
    private static List<Object> immutable(List<Object> values){
        return Collections.unmodifiableList(new ArrayList<>(values));
    }

    /** Fragment order is exact; concatenate all fragments before parsing the row. */
    private static List<String> fragments(String json){
        var parts=new ArrayList<String>();
        for(int at=0;at<json.length();){
            if(parts.size()==MAX_FRAGMENTS)throw new IllegalArgumentException("Scalar row fragment bound");
            int end=Math.min(json.length(),at+FRAGMENT_UNITS);
            if(end<json.length()&&Character.isHighSurrogate(json.charAt(end-1))
                    &&Character.isLowSurrogate(json.charAt(end)))end--;
            parts.add(json.substring(at,end));at=end;
        }
        return List.copyOf(parts);
    }

    /** Captured at submission; never creates a context on a late completion. */
    static Scope postureScope(RailBoardingControllerObservation observation,String journey,UUID ticket,int leg){
        if(observation==null)return null;
        synchronized(observation){try{
            Context context=observation.admit(journey,ticket,leg);
            return context==null?null:observation.scope(context);
        }catch(Throwable error){observation.error(error);return null;}}
    }
    /**
     * Only copies an already-returned original Reading after original server
     * read and posture calls. The requested argument was evaluated on the server.
     */
    static Map<String,Object> posture(RailBoardingControllerObservation observation,Scope scope,
                                     String journey,UUID ticket,int leg,long requested,
                                     long serverTick,long nativeMillis,long observedAt,String ridingVehicle){
        if(observation==null||scope==null)return Map.of();
        synchronized(observation){try{
            Context context=observation.accepts(scope);
            if(context==null)return Map.of();
            if(ticket==null||!scope.journey.equals(journey)||!scope.ticket.equals(ticket.toString())||scope.leg!=leg){
                observation.staleCompletions=observation.inc(observation.staleCompletions);observation.changed();return Map.of();
            }
            context.postureReturned=observation.inc(context.postureReturned);
            String expected=Long.toString(requested);
            boolean consistent=ridingVehicle!=null&&(ridingVehicle.isEmpty()||requested!=0&&ridingVehicle.equals(expected));
            if(!consistent)throw new IllegalArgumentException("Returned Reading identity");
            var out=new LinkedHashMap<String,Object>();
            out.put("schema",1);out.put("context",List.of(scope.journey,scope.ticket,Integer.toString(scope.leg)));
            out.put("step",Long.toString(scope.step));out.put("requested_vehicle",expected);
            out.put("native_query_evaluated",requested!=0);
            out.put("native_query_result",requested==0?null:ridingVehicle.equals(expected));
            out.put("returned_riding_vehicle",ridingVehicle);
            out.put("server_tick",Long.toString(serverTick));out.put("native_millis",Long.toString(nativeMillis));
            out.put("observed_at_nanos",Long.toString(observedAt));
            out.put("client_copy_nanos",Long.toString(System.nanoTime()));
            out.put("scope","Original server argument and returned Reading; requested0 is not queried; timestamps are non-atomic, not packet/admission instruction times");
            String json=observation.gson.toJson(out);
            int lines=1,line=0,maxLine=0;
            for(int i=0;i<json.length();i++){
                if(json.charAt(i)=='\n'){lines++;maxLine=Math.max(maxLine,line);line=0;}else line++;
            }
            maxLine=Math.max(maxLine,line);
            // Original history/first-reason nesting adds at most twelve spaces per line.
            if(json.getBytes(StandardCharsets.UTF_8).length+12L*lines+64>1536||maxLine+80>MAX_LINE){
                context.postureOmitted=observation.inc(context.postureOmitted);observation.changed();return Map.of();
            }
            observation.changed();return Collections.unmodifiableMap(out);
        }catch(Throwable error){observation.error(error);return Map.of();}}
    }
    static void close(RailBoardingControllerObservation observation){
        if(observation==null)return;
        synchronized(observation){
            if(observation.closed)return;
            try{observation.closed=true;observation.changed();}
            catch(Throwable error){observation.error(error);}
            finally{
                observation.stepContext=null;observation.contexts.clear();
                try{observation.publication.close(observation.owner);}catch(Throwable ignored){}
            }
        }
    }
    static void appendFrozen(Map<String,Object> evidence,CityFixtureWatchdog watchdog){
        try{
            String json=watchdog.railControllerJson();
            if(json!=null)evidence.put("rail_boarding_controller_observation",com.google.gson.JsonParser.parseString(json));
        }catch(Throwable error){try{
            String name=error.getClass().getName();
            evidence.put("rail_boarding_controller_publication_error",name.substring(0,Math.min(name.length(),TEXT_LIMIT)));
        }catch(Throwable ignored){}}
    }
    private long inc(long value){
        if(value==Long.MAX_VALUE){saturated=true;return value;}return value+1;
    }
    private void error(Throwable error){
        try{
            errors=inc(errors);String type=error.getClass().getName();
            lastError=List.of(type.substring(0,Math.min(type.length(),TEXT_LIMIT)),Integer.toString(Math.max(0,type.length()-TEXT_LIMIT)));
            if(!closed&&stepContext!=null)changed();
        }catch(Throwable ignored){}
    }
    private Map<String,Object> snapshot(){
        var out=new LinkedHashMap<String,Object>();
        out.put("schema",1);out.put("kind","existing_rail_controller_scalar_boundaries_v1");
        out.put("limits",List.of(MAX_CONTEXTS,MAX_ROWS,MAX_CAPTURE,MAX_BYTES,MAX_LINE,TEXT_LIMIT,MODEL_LIMIT));
        out.put("limit_columns",List.of("contexts","role_rows","captures_per_context","frozen_and_parent_component_bytes","parent_line_chars","display_utf16","model_utf16"));
        out.put("scope","Normal original local-check and selected-null-before-clear points; not terminal native state or accepted boarding");
        out.put("encoding","rows=[id,fragments]; concatenate fragments in array order then parse one JSON row. Finite doubles/longs are round-trip strings; display=[prefix,omitted UTF16]; null=unobserved/inapplicable");
        out.put("fragment_limits",List.of(FRAGMENT_UNITS,MAX_FRAGMENTS));
        out.put("fragment_limit_columns",List.of("UTF16_units_per_fragment","fragments_per_row"));
        out.put("identity_scope","Incomplete identity or nonfinite numeric fields cannot establish equality; no observed value re-enters native control");
        out.put("closed",closed);out.put("step",Long.toString(step));out.put("publication",Long.toString(publicationSequence));
        out.put("transition_ns",Long.toString(lastTransition));
        out.put("decoded_row_columns",List.of("id","step","point_ns","point","local_query_evaluated","requested_vehicle","local_query_result",
                "has_approach","identity_complete","numeric_complete","state"));
        out.put("state_columns",List.of("path","recovery","selected","approach_door","released_door","same_current_player","prepared","rider","wait","last_stored_reading"));
        out.put("path_columns",List.of("size","index","from","waypoint","goal","planned_ns","height_changing","entering"));
        out.put("support_columns",List.of("block","top_box","center"));
        out.put("door_columns",List.of("vehicle","model","car","box","target"));
        out.put("prepared_columns",List.of("sequence","held","held_recorded","closed","goal","support","door","same_current_player"));
        out.put("reading_columns",List.of("server_tick","native_millis","observed_ns","riding_vehicle"));
        out.put("posture_copy_scope","At most 1536 parent bytes per copy in the original eight-history/three-first-reason receipt; those copies are separate from this scalar-history cap");
        out.put("roles",List.of("first_local","first_local_true","first_null_with_approach","first_null_after_local_true","latest_captured_local","latest_captured_null"));
        out.put("small_columns",List.of("selected:vehicle/model","same_current_player:approach/released","rider:done/requests","wait:height_lost/drift/posture"));
        out.put("rider_prefix_schema",1);
        out.put("rider_prefix_encoding","JSON fragments: [row,counts,times,returns,stages,last,null_requests].");
        out.put("rider_return_sites","actor|door|offset|finite|done|motion|bound|crouch|fleet|car|model|target|delta");
        out.put("rider_stage_sites","offset_null|car_mismatch|right_null|left_null|local_null|finite_x|finite_y|finite_z");
        var all=new ArrayList<Object>();
        for(Context context:contexts){
            var data=new LinkedHashMap<String,Object>();data.put("key",List.of(context.journey,context.ticket,Integer.toString(context.leg)));
            data.put("counts",List.of(Long.toString(context.points),Long.toString(context.captured),Long.toString(context.capOmissions),
                    Long.toString(context.postureReturned),Long.toString(context.postureOmitted)));
            var roleIds=new ArrayList<Object>();var rows=new ArrayList<Object>();var seen=new java.util.HashSet<Long>();
            for(Row row:context.roles){roleIds.add(row==null?null:Long.toString(row.id));if(row!=null&&seen.add(row.id))rows.add(List.of(Long.toString(row.id),row.fragments));}
            data.put("role_ids",roleIds);data.put("rows",rows);data.put("rider_input_prefix",riderPrefix(context.riderPrefix));all.add(data);
        }
        out.put("context_count_columns",List.of("normal_points","captured_points","cap_omissions","posture_return_copies","posture_copy_omissions"));
        out.put("contexts",all);
        out.put("counts",List.of(Long.toString(contextOmissions),Long.toString(staleCompletions),Long.toString(closedPoints),
                Long.toString(wrongThread),Long.toString(errors),Long.toString(publicationRefusals)));
        out.put("count_columns",List.of("extra_contexts","stale_completions","closed_points","wrong_thread","observer_errors","publication_refusals"));
        out.put("saturated",saturated);out.put("last_error",lastError);
        out.put("freshness","Rows are sequential scalar copies; latest means latest captured before any cap. Timeout consumes the last frozen value without querying native state.");
        return out;
    }
    private void changed(){
        if(publicationSequence==Long.MAX_VALUE){saturated=true;return;}
        lastTransition=System.nanoTime();publicationSequence=inc(publicationSequence);
        String json=gson.toJson(snapshot());
        int lines=1,maxLine=0,line=0;
        for(int i=0;i<json.length();i++){if(json.charAt(i)=='\n'){lines++;maxLine=Math.max(maxLine,line);line=0;}else line++;}
        maxLine=Math.max(maxLine,line);
        int parentBytes=json.getBytes(StandardCharsets.UTF_8).length+2*lines+64;
        if(parentBytes>MAX_BYTES||maxLine+66>MAX_LINE){
            var refusal=new LinkedHashMap<String,Object>();refusal.put("schema",1);refusal.put("serialization_refused",true);
            refusal.put("parent_component_bytes_bound",parentBytes);refusal.put("parent_line_chars_bound",maxLine+66);
            refusal.put("byte_limit",MAX_BYTES);refusal.put("line_limit",MAX_LINE);
            refusal.put("step",Long.toString(step));refusal.put("publication",Long.toString(publicationSequence));
            refusal.put("transition_ns",Long.toString(lastTransition));refusal.put("closed",closed);
            refusal.put("normal_contexts",contexts.size());refusal.put("observer_errors",Long.toString(errors));
            json=gson.toJson(refusal);
        }
        if(!publication.publish(owner,stepContext,step,publicationSequence,json,closed))
            publicationRefusals=inc(publicationRefusals);
    }
}

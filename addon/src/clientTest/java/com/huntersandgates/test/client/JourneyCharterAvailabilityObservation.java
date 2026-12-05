package com.huntersandgates.test.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.huntersandgates.transport.service.PrivateAirService;
import com.huntersandgates.transport.service.TransportService;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Optional scalar witness of the existing private-charter calls. It never owns
 * a player, server, Ride, future, Reading or Throwable, and never queries one.
 * A server return point is distinct from future completion and client join.
 */
final class JourneyCharterAvailabilityObservation {
    private static final int MAX_BYTES=8192,MAX_LINES=512,TEXT_LIMIT=48,ERROR_LIMIT=48;
    private final Object owner;
    private final Gson gson=new GsonBuilder().serializeNulls().disableHtmlEscaping().create();
    private final CityFixtureWatchdog.FrozenObservation publication;
    private Object context;
    private long step=-1,sequence,publicationSequence,quoteCount,offerCount,readingCount;
    private long staleEvents,closedEvents,detachedCalls,observerErrors,publicationRefusals,stringOmissions;
    private boolean closed,counterSaturated;
    private Object lastError;
    private long lastTransition;
    private Call firstQuote,lastQuote,firstOffer,lastOffer,firstAvailable,firstAbrupt;
    private Call activeOffer,activeReading,lastReading;
    private Call firstEligibility,lastEligibility;
    private long eligibilityUnavailable;
    private String selectedQuote;
    private List<String> nativeLeg;

    /** These tokens contain only scalars and an opaque owner/context pair. */
    static final class Call {
        final Object owner,context;
        final long id,step;
        final String kind,player,requested;
        final long began;
        Object from,to;
        final Long[] at=new Long[8];
        final Object[] errors=new Object[3];
        final Boolean[] lookup=new Boolean[2];
        List<Object> result;
        List<Object> eligibility;
        Boolean selected;
        Call(Object owner,Object context,long id,long step,String kind,String player,String requested,long began){
            this.owner=owner;this.context=context;this.id=id;this.step=step;this.kind=kind;
            this.player=player;this.requested=requested;this.began=began;
        }
    }

    private JourneyCharterAvailabilityObservation(CityFixtureWatchdog watchdog,Object owner){
        this.owner=owner;publication=watchdog.openCharterObservation(owner);
        if(publication==null)throw new IllegalStateException("Charter observation owner unavailable");
    }
    static JourneyCharterAvailabilityObservation create(CityFixtureWatchdog watchdog,boolean completeFixture){
        Object owner=null;
        try{
            if(!completeFixture||!Boolean.getBoolean("huntersgates.modernSmoke")
                    ||!Boolean.getBoolean("huntersgates.journeyCharterAvailabilityObservation"))return null;
            owner=new Object();return new JourneyCharterAvailabilityObservation(watchdog,owner);
        }catch(Throwable error){try{
            if(owner!=null)watchdog.charterObservationUnavailable(owner,error.getClass().getName());
        }catch(Throwable ignored){}return null;}
    }
    static void step(JourneyCharterAvailabilityObservation observation,long sequence){
        if(observation==null)return;
        synchronized(observation){try{
            if(observation.closed)return;
            observation.context=null;observation.step=sequence;
            observation.activeOffer=null;observation.activeReading=null;
            if(observation.quoteCount==0&&observation.offerCount==0&&observation.readingCount==0)return;
            Object context=new Object();
            if(!observation.publication.bind(observation.owner,context,sequence))return;
            observation.context=context;observation.changed();
        }catch(Throwable error){observation.error(error);}}
    }
    static Call quote(JourneyCharterAvailabilityObservation observation,String from,String to){
        if(observation==null)return null;
        synchronized(observation){try{
            Call call=observation.begin("quote",null,null);
            if(call==null)return null;
            call.from=observation.text(from,TEXT_LIMIT);call.to=observation.text(to,TEXT_LIMIT);
            call.at[3]=call.began;
            observation.quoteCount=observation.increment(observation.quoteCount);
            if(observation.firstQuote==null)observation.firstQuote=call;
            observation.lastQuote=call;observation.changed();return call;
        }catch(Throwable error){observation.error(error);return null;}}
    }
    static Call submit(JourneyCharterAvailabilityObservation observation,String kind,UUID player,long requested,
                       long origin,long destination,long route){
        if(observation==null)return null;
        synchronized(observation){try{
            Call call=observation.begin(kind,player.toString(),"reading".equals(kind)?Long.toString(requested):null);
            if(call==null)return null;
            if("offer".equals(kind)){
                observation.offerCount=observation.increment(observation.offerCount);
                if(observation.firstOffer==null)observation.firstOffer=call;
                observation.lastOffer=call;observation.activeOffer=call;
            }else{
                observation.readingCount=observation.increment(observation.readingCount);
                observation.activeReading=call;
                observation.nativeLeg=List.of(Long.toString(call.id),Long.toString(call.step),Long.toString(origin),Long.toString(destination),Long.toString(route));
            }
            observation.changed();return call;
        }catch(Throwable error){observation.error(error);return null;}}
    }
    private Call begin(String kind,String player,String requested){
        if(!closed&&context==null){
            Object next=new Object();if(publication.bind(owner,next,step))context=next;
        }
        if(!current())return null;
        if(sequence==Long.MAX_VALUE){counterSaturated=true;return null;}
        sequence=increment(sequence);
        return new Call(owner,context,sequence,step,kind,player,requested,System.nanoTime());
    }
    private boolean current(){
        if(closed){closedEvents=increment(closedEvents);return false;}
        if(context==null||!publication.accepts(owner,context,step))return false;
        return true;
    }
    private boolean accepts(Call call){
        if(call==null)return false;
        if(closed){closedEvents=increment(closedEvents);return false;}
        if(call.owner!=owner||call.context!=context||call.step!=step
                ||!publication.accepts(owner,context,step)){
            staleEvents=increment(staleEvents);return false;
        }
        return true;
    }
    static void submitted(JourneyCharterAvailabilityObservation observation,Call call){
        event(observation,call,0,null);
    }
    static void serverBegin(JourneyCharterAvailabilityObservation observation,Call call){
        event(observation,call,2,null);
    }
    static void operationBegin(JourneyCharterAvailabilityObservation observation,Call call){
        event(observation,call,3,null);
    }
    static void consumed(JourneyCharterAvailabilityObservation observation,Call call){
        event(observation,call,6,null);
    }
    static void submitAbrupt(JourneyCharterAvailabilityObservation observation,Call call,Throwable error){
        event(observation,call,1,error);
    }
    static void serverAbrupt(JourneyCharterAvailabilityObservation observation,Call call,Throwable error){
        event(observation,call,5,error);
    }
    static void consumeAbrupt(JourneyCharterAvailabilityObservation observation,Call call,Throwable error){
        event(observation,call,7,error);
    }
    private static void event(JourneyCharterAvailabilityObservation observation,Call call,int index,Throwable error){
        if(observation==null||call==null)return;
        synchronized(observation){try{
            if(!observation.accepts(call))return;
            call.at[index]=System.nanoTime();
            if(error!=null){
                int errorIndex=index==1?0:index==5?1:2;
                call.errors[errorIndex]=observation.text(error.getClass().getName(),ERROR_LIMIT);
                if("offer".equals(call.kind)&&observation.firstAbrupt==null)observation.firstAbrupt=call;
            }
            if(index==6){
                if(observation.activeOffer==call)observation.activeOffer=null;
                if(observation.activeReading==call)observation.activeReading=null;
            }
            observation.changed();
        }catch(Throwable failure){observation.error(failure);}}
    }
    static void lookup(JourneyCharterAvailabilityObservation observation,Call call,boolean present,boolean sameServer){
        if(observation==null||call==null)return;
        synchronized(observation){try{
            if(!observation.accepts(call))return;
            call.lookup[0]=present;call.lookup[1]=present?sameServer:null;observation.changed();
        }catch(Throwable error){observation.error(error);}}
    }
    static void arguments(JourneyCharterAvailabilityObservation observation,Call call,String from,String to){
        if(observation==null||call==null)return;
        synchronized(observation){try{
            if(!observation.accepts(call))return;
            call.from=observation.text(from,TEXT_LIMIT);call.to=observation.text(to,TEXT_LIMIT);
            observation.changed();
        }catch(Throwable error){observation.error(error);}}
    }
    static void returnedQuote(JourneyCharterAvailabilityObservation observation,Call call,TransportService.Quote quote){
        if(observation==null||call==null)return;
        synchronized(observation){try{
            if(!observation.accepts(call))return;
            var result=new ArrayList<Object>();
            result.add(quote.available());result.add(observation.text(quote.message(),TEXT_LIMIT));
            result.add(Long.toString(quote.fare()));result.add(Long.toString(quote.departure()));result.add(Long.toString(quote.arrival()));
            result.add(quote.legs().size());
            if(quote.legs().size()==1){
                var route=quote.legs().getFirst();
                result.add(observation.text(route.id(),TEXT_LIMIT));result.add(observation.text(route.origin(),TEXT_LIMIT));
                result.add(observation.text(route.destination(),TEXT_LIMIT));result.add(route.mode().name());
                result.add(Long.toString(route.distance()));
            }else for(int i=0;i<5;i++)result.add(null);
            call.result=result;call.at[4]=System.nanoTime();observation.changed();
        }catch(Throwable error){observation.error(error);}}
    }
    static void selected(JourneyCharterAvailabilityObservation observation,Call call,boolean selected){
        if(observation==null||call==null)return;
        synchronized(observation){try{
            if(!observation.accepts(call))return;
            call.selected=selected;if(selected)observation.selectedQuote=Long.toString(call.id);
            observation.changed();
        }catch(Throwable error){observation.error(error);}}
    }
    static PrivateAirService.OfferObservation beginEligibility(JourneyCharterAvailabilityObservation observation,Call call){
        if(observation==null||call==null)return null;
        synchronized(observation){try{
            if(!observation.accepts(call)||!"offer".equals(call.kind))return null;
            var scope=PrivateAirService.beginOfferObservation(value->eligibility(observation,call,value));
            if(scope==null){observation.eligibilityUnavailable=observation.increment(observation.eligibilityUnavailable);observation.changed();}
            return scope;
        }catch(Throwable error){observation.error(error);return null;}}
    }
    static void endEligibility(PrivateAirService.OfferObservation scope){
        try{if(scope!=null)scope.close();}catch(Throwable ignored){}
    }
    private static void eligibility(JourneyCharterAvailabilityObservation observation,Call call,PrivateAirService.OfferEligibility value){
        if(observation==null||call==null)return;
        synchronized(observation){try{
            if(!observation.accepts(call))return;
            if(value==null||"uninvoked".equals(value.completion())){
                observation.eligibilityUnavailable=observation.increment(observation.eligibilityUnavailable);observation.changed();return;
            }
            call.eligibility=java.util.Collections.unmodifiableList(java.util.Arrays.asList(value.completion(),value.returnSite(),
                    value.nativeRoute(),value.link()==null?null:List.of(value.link(),value.omittedLinkUnits()),
                    value.counts(),value.saturated(),value.observerError()));
            if(observation.firstEligibility==null)observation.firstEligibility=call;
            observation.lastEligibility=call;observation.changed();
        }catch(Throwable error){observation.error(error);}}
    }
    private List<Object> eligibilityRows(){
        var rows=new ArrayList<Object>();
        for(Call call:new Call[]{firstEligibility,lastEligibility})if(call!=null
                &&(rows.isEmpty()||call!=firstEligibility))
            rows.add(java.util.Arrays.asList(id(call),Long.toString(call.step),call.eligibility));
        return rows;
    }
    static void returnedOffer(JourneyCharterAvailabilityObservation observation,Call call,PrivateAirService.Offer offer){
        if(observation==null||call==null)return;
        synchronized(observation){try{
            if(!observation.accepts(call))return;
            var result=new ArrayList<Object>();
            result.add(offer.available());result.add(observation.text(offer.message(),TEXT_LIMIT));
            result.add(Long.toString(offer.fare()));result.add(Long.toString(offer.aircraft()));
            result.add(observation.text(offer.route(),TEXT_LIMIT));
            call.result=result;call.at[4]=System.nanoTime();
            if(offer.available()&&observation.firstAvailable==null)observation.firstAvailable=call;
            observation.changed();
        }catch(Throwable error){observation.error(error);}}
    }
    static void returnedReading(JourneyCharterAvailabilityObservation observation,Call call,NativeTimetableObservation.Reading reading){
        if(observation==null||call==null)return;
        synchronized(observation){try{
            if(!observation.accepts(call))return;
            call.result=List.of(Long.toString(reading.serverTick()),Long.toString(reading.nativeMillis()),
                    Long.toString(reading.observedAtNanos()),Long.toString(reading.bound().entryMillis()),
                    Long.toString(reading.bound().deadlineMillis()),observation.text(reading.ridingVehicle(),TEXT_LIMIT));
            call.at[4]=System.nanoTime();observation.lastReading=call;observation.changed();
        }catch(Throwable error){observation.error(error);}}
    }
    static void detached(JourneyCharterAvailabilityObservation observation,Call call){
        if(observation==null||call==null)return;
        synchronized(observation){try{
            if(observation.closed)return;
            if(call.owner!=observation.owner)return;
            observation.detachedCalls=observation.increment(observation.detachedCalls);
            if(observation.activeReading==call)observation.activeReading=null;
            // Do not relabel a prior step's return or consume an abandoned handle.
            observation.changed();
        }catch(Throwable error){observation.error(error);}}
    }
    static void close(JourneyCharterAvailabilityObservation observation){
        if(observation==null)return;
        synchronized(observation){try{
            if(observation.closed)return;
            observation.closed=true;observation.changed();
        }catch(Throwable error){observation.error(error);}
        finally{
            observation.context=null;observation.firstQuote=null;observation.lastQuote=null;
            observation.firstOffer=null;observation.lastOffer=null;observation.firstAvailable=null;observation.firstAbrupt=null;
            observation.activeOffer=null;observation.activeReading=null;observation.lastReading=null;observation.nativeLeg=null;
            observation.selectedQuote=null;observation.firstEligibility=null;observation.lastEligibility=null;
            try{observation.publication.close(observation.owner);}catch(Throwable ignored){}
        }}
    }
    static void appendFrozen(Map<String,Object> evidence,CityFixtureWatchdog watchdog){
        try{
            String json=watchdog.charterObservationJson();
            if(json!=null)evidence.put("journey_charter_availability_observation",com.google.gson.JsonParser.parseString(json));
        }catch(Throwable error){
            try{
                String name=error.getClass().getName();
                evidence.put("journey_charter_availability_publication_error",name.substring(0,Math.min(name.length(),ERROR_LIMIT)));
            }catch(Throwable ignored){}
        }
    }
    private Object text(String value,int limit){
        if(value==null)return null;
        int kept=Math.min(value.length(),limit);
        if(kept>0&&kept<value.length()&&Character.isHighSurrogate(value.charAt(kept-1))&&Character.isLowSurrogate(value.charAt(kept)))kept--;
        int omitted=value.length()-kept;
        stringOmissions=add(stringOmissions,omitted);
        return List.of(value.substring(0,kept),omitted);
    }
    private long increment(long value){return add(value,1);}
    private long add(long value,long amount){
        if(amount>=Long.MAX_VALUE-value){counterSaturated=true;return Long.MAX_VALUE;}
        return value+amount;
    }
    private void error(Throwable error){
        try{
            observerErrors=increment(observerErrors);
            lastError=text(error.getClass().getName(),ERROR_LIMIT);
            changed();
        }catch(Throwable ignored){}
    }
    private List<Object> row(Call call){
        if("quote".equals(call.kind))return java.util.Arrays.asList(Long.toString(call.id),Long.toString(call.step),
                Long.toString(call.began),call.at[4]==null?null:Long.toString(call.at[4]),
                call.at[5]==null?null:Long.toString(call.at[5]),call.errors[1],call.from,call.to,call.result,call.selected);
        var at=new ArrayList<Object>();for(Long value:call.at)at.add(value==null?null:Long.toString(value));
        return java.util.Arrays.asList(Long.toString(call.id),Long.toString(call.step),Long.toString(call.began),
                at,java.util.Arrays.asList(call.lookup),call.player,
                "offer".equals(call.kind)?java.util.Arrays.asList(call.from,call.to):call.requested,
                java.util.Arrays.asList(call.errors),call.result);
    }
    private List<Object> rows(Call... calls){
        var result=new ArrayList<Object>();var ids=new java.util.HashSet<Long>();
        for(Call call:calls)if(call!=null&&ids.add(call.id))result.add(row(call));
        return result;
    }
    private List<Object> availableSummary(){
        Call call=firstAvailable;
        if(call==null||call==firstOffer||call==lastOffer)return null;
        return java.util.Arrays.asList(id(call),Long.toString(call.step),call.player,
                java.util.Arrays.asList(call.lookup),time(call,4),time(call,6),time(call,7),call.errors[2],call.result);
    }
    private List<Object> abruptSummary(){
        Call call=firstAbrupt;
        if(call==null||call==firstOffer||call==lastOffer)return null;
        return java.util.Arrays.asList(id(call),Long.toString(call.step),call.player,
                java.util.Arrays.asList(call.lookup),time(call,1),time(call,5),time(call,7),java.util.Arrays.asList(call.errors));
    }
    private String time(Call call,int index){return call.at[index]==null?null:Long.toString(call.at[index]);}
    private String id(Call call){return call==null?null:Long.toString(call.id);}
    private Map<String,Object> snapshot(){
        var out=new LinkedHashMap<String,Object>();
        out.put("schema",1);out.put("limits",List.of(MAX_BYTES,MAX_LINES,TEXT_LIMIT,ERROR_LIMIT,2,2,2,2));
        out.put("limit_columns",List.of("bytes","lines","text_utf16","error_utf16","quotes","offers","offer_summaries","readings"));out.put("scope","charter calls; UUID=lookup argument");
        out.put("freshness","return!=future completion; Reading precedes client validation");
        out.put("closed",closed);out.put("step",Long.toString(step));
        out.put("publication",Long.toString(publicationSequence));out.put("transition_ns",Long.toString(lastTransition));
        out.put("text_encoding","[prefix,omitted UTF16]; null=unobserved/inapplicable; longs=decimal");
        out.put("at_columns",List.of("submit_return","submit_abrupt","server_begin","operation_begin","operation_return","body_abrupt","client_join_return","client_join_abrupt"));
        out.put("lookup_columns",List.of("present","same_submit_server"));
        out.put("quote_columns",List.of("id","step","begin_ns","return_ns","abrupt_ns","error","origin","destination","result","selected"));
        out.put("async_columns",List.of("id","step","begin_ns","at","lookup","lookup_uuid","airports_or_vehicle","errors","result"));
        out.put("error_columns",List.of("submit","server_body","client_join"));
        out.put("quote_result_columns",List.of("available","message","fare","departure","arrival","leg_count","single_route","route_origin","route_destination","single_mode","single_distance"));
        out.put("offer_result_columns",List.of("available","message","fare","aircraft","route"));
        out.put("reading_result_columns",List.of("server_tick","native_ms","observed_ns","entry_ms","deadline_ms","riding_vehicle"));
        out.put("quotes",rows(firstQuote,lastQuote));out.put("quote_roles",java.util.Arrays.asList(id(firstQuote),id(lastQuote),selectedQuote));
        out.put("offers",rows(firstOffer,lastOffer));
        out.put("eligibility",eligibilityRows());out.put("eligibility_unavailable",Long.toString(eligibilityUnavailable));
        out.put("eligibility_columns",List.of("call","step","value"));
        out.put("eligibility_value_columns",List.of("completion","return_site","native_route","link","counts","saturated","observer_error"));
        out.put("eligibility_return_sites","0:unclassified|1:context|2:route|3:fare|4:simulator|5:gate|6:exhausted|7:eligible");
        out.put("eligibility_count_columns","entries|origin|destination|doors|route|riders|passengers|reserved|registry|eligible");
        out.put("eligibility_scope","first/latest finished explicit bodies; caller return/join separate; first failing predicates;65,535 per counter; no fresh reads");
        out.put("offer_roles",java.util.Arrays.asList(id(firstOffer),id(lastOffer),id(firstAvailable),id(firstAbrupt),id(activeOffer)));
        out.put("available_summary",availableSummary());out.put("abrupt_summary",abruptSummary());
        out.put("offer_summary_scope","extra roles omit args/other phases; null=absent/already in offers");
        out.put("available_summary_columns",List.of("id","step","lookup_uuid","lookup","return_ns","join_return_ns","join_abrupt_ns","join_error","result"));
        out.put("abrupt_summary_columns",List.of("id","step","lookup_uuid","lookup","submit_abrupt_ns","server_abrupt_ns","join_abrupt_ns","errors"));
        out.put("roles",List.of("q:first/latest/selected","o:first/latest/first_available/first_abrupt/active","r:last_completed/active"));
        out.put("readings",rows(lastReading,activeReading));out.put("reading_roles",java.util.Arrays.asList(id(lastReading),id(activeReading)));
        out.put("native_leg_columns",List.of("call","step","origin","destination","route"));out.put("native_leg",nativeLeg);
        var counts=new LinkedHashMap<String,Object>();
        counts.put("quote_attempts",Long.toString(quoteCount));counts.put("offer_submit_attempts",Long.toString(offerCount));counts.put("reading_submit_attempts",Long.toString(readingCount));
        counts.put("unretained_quote_calls",Long.toString(Math.max(0,quoteCount-rows(firstQuote,lastQuote).size())));
        counts.put("unretained_offer_calls",Long.toString(Math.max(0,offerCount-rows(firstOffer,lastOffer,firstAvailable,firstAbrupt).size())));
        counts.put("unretained_reading_calls",Long.toString(Math.max(0,readingCount-rows(lastReading,activeReading).size())));
        counts.put("stale_events",Long.toString(staleEvents));counts.put("closed_events",Long.toString(closedEvents));
        counts.put("detached_handles",Long.toString(detachedCalls));counts.put("observer_errors",Long.toString(observerErrors));
        counts.put("publication_refusals",Long.toString(publicationRefusals));counts.put("omitted_text_units",Long.toString(stringOmissions));
        counts.put("saturated",counterSaturated);out.put("counts",counts);out.put("last_observer_error",lastError);
        return out;
    }
    private void changed(){
        if(publicationSequence==Long.MAX_VALUE){counterSaturated=true;return;}
        lastTransition=System.nanoTime();publicationSequence=increment(publicationSequence);
        String json=gson.toJson(snapshot());
        int bytes=json.getBytes(StandardCharsets.UTF_8).length,lines=1;
        for(int i=0;i<json.length();i++)if(json.charAt(i)=='\n')lines++;
        if(bytes>MAX_BYTES||lines>MAX_LINES){
            var refusal=new LinkedHashMap<String,Object>();
            refusal.put("schema",1);refusal.put("serialization_refused",true);refusal.put("original_bytes",bytes);refusal.put("original_lines",lines);
            refusal.put("byte_limit",MAX_BYTES);refusal.put("line_limit",MAX_LINES);
            refusal.put("step",Long.toString(step));refusal.put("publication",Long.toString(publicationSequence));
            refusal.put("transition_ns",Long.toString(lastTransition));refusal.put("closed",closed);
            refusal.put("quote_attempts",Long.toString(quoteCount));refusal.put("offer_submit_attempts",Long.toString(offerCount));
            refusal.put("reading_submit_attempts",Long.toString(readingCount));refusal.put("observer_errors",Long.toString(observerErrors));
            json=gson.toJson(refusal);
        }
        if(!publication.publish(owner,context,step,publicationSequence,json,closed))publicationRefusals=increment(publicationRefusals);
    }
}

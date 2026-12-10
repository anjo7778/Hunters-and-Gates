package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/** Bounded passive diagnostics for one witnessed native object, never acquisition evidence. */
final class NativeOriginalCoreTrace implements AutoCloseable {
    static final String PREFIX="HG_NPC_CORE_OBSERVATION ";
    static final int MAX_PAYLOAD=640;
    static final int MAX_FIELDS=48;
    private static final Gson JSON=new Gson();
    private final Object original;
    private final String identity;
    private final Consumer<String> sink;
    private final Map<String,Integer> observations=new HashMap<>();
    private boolean closed;

    NativeOriginalCoreTrace(Object original,UUID identity,Consumer<String> sink){
        this.original=Objects.requireNonNull(original);
        this.identity=Objects.requireNonNull(identity).toString();
        this.sink=Objects.requireNonNull(sink);
    }

    boolean matches(Object candidate){return !closed&&candidate==original;}

    boolean accepts(Object candidate,String event){
        if(!matches(candidate))return false;
        int limit=switch(event){case "native_tick"->6;case "pickup_pre"->4;case "pickup_post","leave"->2;case "observed","read_failure"->1;default->0;};
        return observations.getOrDefault(event,0)<limit;
    }

    void observe(Object candidate,String event,Map<String,?> facts){
        if(!accepts(candidate,event))return;
        int index=observations.getOrDefault(event,0);
        observations.put(event,++index);
        int fields=0;
        for(var fact:facts.entrySet()){
            if(fields++>=MAX_FIELDS)break;
            var row=new JsonObject();
            row.addProperty("scope","OBSERVATION_ONLY_NO_ACCEPTANCE");
            row.addProperty("original",identity);row.addProperty("event",event);row.addProperty("index",index);
            String field=fact.getKey();
            row.addProperty("field",field.substring(0,Math.min(field.length(),48)));row.add("value",JSON.toJsonTree(fact.getValue()));
            if(field.length()>48)row.addProperty("field_truncated",true);
            String line=JSON.toJson(row);
            if(line.getBytes(StandardCharsets.UTF_8).length>MAX_PAYLOAD){
                String summary=JSON.toJson(row.remove("value"));
                row.addProperty("truncated",true);
                do{
                    summary=summary.substring(0,summary.length()/2);
                    if(!summary.isEmpty()&&Character.isHighSurrogate(summary.charAt(summary.length()-1)))
                        summary=summary.substring(0,summary.length()-1);
                    row.addProperty("value",summary);line=JSON.toJson(row);
                }while(line.getBytes(StandardCharsets.UTF_8).length>MAX_PAYLOAD&&!summary.isEmpty());
            }
            // Observations cannot interrupt native event delivery if a logging sink fails.
            try{sink.accept(PREFIX+line);}catch(RuntimeException ignored){}
        }
    }

    @Override public void close(){closed=true;}
}

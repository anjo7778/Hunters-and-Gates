package com.huntersandgates.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Diagnostic identity/lifecycle/retention checks; these do not qualify native acquisition. */
class NativeOriginalCoreTraceTest {
    private static final UUID ID=UUID.fromString("94eb7357-9800-4447-a755-e330f110fb69");
    private static JsonObject row(String line){
        assertTrue(line.startsWith(NativeOriginalCoreTrace.PREFIX));
        return JsonParser.parseString(line.substring(NativeOriginalCoreTrace.PREFIX.length())).getAsJsonObject();
    }

    @Test void aCopiedEqualIdentityIsNeverTheWitnessedObject(){
        record Body(UUID id){}
        var original=new Body(ID);var copy=new Body(ID);var lines=new ArrayList<String>();
        assertEquals(original,copy);assertNotSame(original,copy);
        var trace=new NativeOriginalCoreTrace(original,ID,lines::add);
        trace.observe(copy,"leave",Map.of("removed",true));
        assertTrue(lines.isEmpty());assertFalse(trace.matches(copy));
        trace.observe(original,"leave",Map.of("removed",true));
        assertEquals(1,lines.size());assertEquals(ID.toString(),row(lines.getFirst()).get("original").getAsString());
    }

    @Test void observationsAreExplicitlyDiagnosticAndPreserveNativeScalarTypes(){
        var original=new Object();var lines=new ArrayList<String>();
        var trace=new NativeOriginalCoreTrace(original,ID,lines::add);
        var facts=new LinkedHashMap<String,Object>();facts.put("tick",4000L);facts.put("removed",true);
        facts.put("position",List.of(4069.4957669254927,97.0,3979.0755196932887));
        trace.observe(original,"leave",facts);
        assertEquals(3,lines.size());
        assertEquals(4000,row(lines.get(0)).get("value").getAsLong());
        assertTrue(row(lines.get(1)).get("value").getAsBoolean());
        assertEquals(JsonParser.parseString("[4069.4957669254927,97.0,3979.0755196932887]"),row(lines.get(2)).get("value"));
        for(String line:lines)assertEquals("OBSERVATION_ONLY_NO_ACCEPTANCE",row(line).get("scope").getAsString());
    }

    @Test void repeatedPickupCollisionsCannotConsumeTheFinalRemovalBudget(){
        var original=new Object();var lines=new ArrayList<String>();
        var trace=new NativeOriginalCoreTrace(original,ID,lines::add);
        for(int i=0;i<1000;i++)trace.observe(original,"pickup_pre",Map.of("tick",i));
        assertEquals(4,lines.size());
        assertFalse(trace.accepts(original,"pickup_pre"));assertTrue(trace.accepts(original,"leave"));
        trace.observe(original,"leave",Map.of("reason","DISCARDED"));
        trace.observe(original,"pickup_post",Map.of("player_original_stack_slots",1));
        assertEquals(6,lines.size());assertEquals("leave",row(lines.get(4)).get("event").getAsString());
        assertEquals("pickup_post",row(lines.get(5)).get("event").getAsString());
    }

    @Test void cleanupClosesTheWitnessBeforeNativeCleanupCanProduceFalseRemovalRecords(){
        var original=new Object();var lines=new ArrayList<String>();
        var trace=new NativeOriginalCoreTrace(original,ID,lines::add);
        trace.observe(original,"observed",Map.of("tick",1));trace.close();trace.close();
        assertFalse(trace.matches(original));
        trace.observe(original,"leave",Map.of("reason","DISCARDED"));
        trace.observe(original,"pickup_post",Map.of("tick",2));
        assertEquals(1,lines.size());
    }

    @Test void nativeCadenceReadsAreFiniteAndCannotConsumePickupOrRemovalEvidence(){
        var original=new Object();var lines=new ArrayList<String>();
        var trace=new NativeOriginalCoreTrace(original,ID,lines::add);
        for(int i=0;i<1000;i++)trace.observe(original,"native_tick",Map.of("tick",i));
        assertEquals(6,lines.size());assertFalse(trace.accepts(original,"native_tick"));
        trace.observe(original,"pickup_pre",Map.of("tick",1001));
        trace.observe(original,"pickup_post",Map.of("tick",1001));
        trace.observe(original,"leave",Map.of("reason","DISCARDED"));
        assertEquals(9,lines.size());
    }

    @Test void escapedAndLongValuesSurviveTheOriginalRawLogLineLimitWithAnExplicitTruncationMarker(){
        var original=new Object();var lines=new ArrayList<String>();
        var trace=new NativeOriginalCoreTrace(original,ID,lines::add);
        trace.observe(original,"leave",Map.of("caller",("\u0001\n\r\t\"\\🙂".repeat(1000))));
        assertEquals(1,lines.size());var observed=row(lines.getFirst());
        assertTrue(observed.get("truncated").getAsBoolean());
        String nativeEnvelope="[04Dec2026 23:40:13.653] [Server thread/INFO] [com.huntersandgates.test.NativeOriginalCoreTrace/]: ";
        assertTrue(lines.getFirst().length()<=NativeOriginalCoreTrace.PREFIX.length()+NativeOriginalCoreTrace.MAX_PAYLOAD);
        assertTrue((nativeEnvelope+lines.getFirst()).length()<1024);
        assertFalse(lines.getFirst().contains("\n"));assertFalse(lines.getFirst().contains("\r"));
    }

    @Test void unicodeValuesFitTheOriginalByteLimitEvenWhenTheirCharacterCountFits(){
        var original=new Object();var lines=new ArrayList<String>();
        var trace=new NativeOriginalCoreTrace(original,ID,lines::add);
        trace.observe(original,"leave",Map.of("caller","漢".repeat(350)));
        String payload=lines.getFirst().substring(NativeOriginalCoreTrace.PREFIX.length());
        assertTrue(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=NativeOriginalCoreTrace.MAX_PAYLOAD);
        assertTrue(row(lines.getFirst()).get("truncated").getAsBoolean());
        String envelope="[04Dec2026 23:40:13.653] [Server thread/INFO] [com.huntersandgates.test.NativeOriginalCoreTrace/]: ";
        assertTrue((envelope+lines.getFirst()).getBytes(java.nio.charset.StandardCharsets.UTF_8).length<1024);
    }

    @Test void fieldNamesCannotDefeatTheIndependentPayloadBound(){
        var original=new Object();var lines=new ArrayList<String>();
        var trace=new NativeOriginalCoreTrace(original,ID,lines::add);
        trace.observe(original,"leave",Map.of("x".repeat(5000),"y".repeat(5000)));
        assertTrue(row(lines.getFirst()).get("field_truncated").getAsBoolean());
        assertTrue(lines.getFirst().length()<=NativeOriginalCoreTrace.PREFIX.length()+NativeOriginalCoreTrace.MAX_PAYLOAD);
    }

    @Test void numberOfFieldsAndEachEventKindRemainBounded(){
        var original=new Object();var lines=new ArrayList<String>();
        var trace=new NativeOriginalCoreTrace(original,ID,lines::add);
        var facts=new LinkedHashMap<String,Object>();for(int i=0;i<100;i++)facts.put("field_"+i,i);
        for(int i=0;i<100;i++)trace.observe(original,"leave",facts);
        assertEquals(2*NativeOriginalCoreTrace.MAX_FIELDS,lines.size());
    }

    @Test void unknownEventKindsCannotCreateUnboundedObservations(){
        var original=new Object();var lines=new ArrayList<String>();
        var trace=new NativeOriginalCoreTrace(original,ID,lines::add);
        for(int i=0;i<100;i++)trace.observe(original,"unexpected_"+i,Map.of("tick",i));
        assertTrue(lines.isEmpty());
    }

    @Test void aDiagnosticSinkFailureNeverChangesNativeEventDelivery(){
        var original=new Object();var trace=new NativeOriginalCoreTrace(original,ID,line->{throw new IllegalStateException("sink unavailable");});
        assertDoesNotThrow(()->trace.observe(original,"leave",Map.of("reason","DISCARDED")));
    }
}

package com.huntersandgates.test;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeFailureObservationTest {
    @Test void repeatedFailureCallbacksNeverRepeatNativeSnapshotReads() {
        var lines = new ArrayList<String>(); var reads = new AtomicInteger();
        var trace = new NativeFailureObservation("original_native_fixture", lines::add);
        for (int i = 0; i < 10; i++) trace.capture(() -> {
            reads.incrementAndGet(); return Map.of("stage", 2);
        });
        assertEquals(1, reads.get()); assertEquals(1, lines.size());
    }

    @Test void scalarTypesAndExplicitObservationScopeAreRetained() {
        var lines = new ArrayList<String>();
        var facts = new LinkedHashMap<String, Object>();
        facts.put("route_denied", false); facts.put("physical_denied", true); facts.put("game_time", 370178L);
        new NativeFailureObservation("road", lines::add).capture(() -> facts);
        assertEquals(3, lines.size());
        var first = JsonParser.parseString(lines.getFirst().substring(NativeFailureObservation.PREFIX.length())).getAsJsonObject();
        assertEquals("OBSERVATION_ONLY_NO_ACCEPTANCE", first.get("scope").getAsString());
        assertFalse(first.get("value").getAsBoolean());
        var last = JsonParser.parseString(lines.getLast().substring(NativeFailureObservation.PREFIX.length())).getAsJsonObject();
        assertEquals(370178L, last.get("value").getAsLong());
    }

    @Test void anUnavailableObservationCannotReplaceTheOriginalFailureOrBeRetried() {
        var lines = new ArrayList<String>(); var reads = new AtomicInteger();
        var trace = new NativeFailureObservation("road", lines::add);
        assertDoesNotThrow(() -> trace.capture(() -> { reads.incrementAndGet(); throw new IllegalStateException("unavailable"); }));
        trace.capture(() -> { reads.incrementAndGet(); return Map.of("invented", true); });
        assertEquals(1, reads.get()); assertEquals(1, lines.size());
        assertTrue(lines.getFirst().contains("observation_read_failure"));
        assertFalse(lines.getFirst().contains("invented"));
    }

    @Test void escapedLargeFieldsStayInsideTheOriginalRawLogLineBound() {
        var lines = new ArrayList<String>();
        new NativeFailureObservation("\u0001\n🙂".repeat(5000), lines::add).capture(() ->
                Map.of("\u0001\n🙂".repeat(1000), "\u0001\n\r\t\"\\🙂".repeat(5000)));
        assertEquals(1, lines.size());
        String line = lines.getFirst();
        String envelope = "[04Dec2026 23:40:13.653] [Server thread/INFO] [com.huntersandgates.test.NativeFailureObservation/]: ";
        assertTrue(line.getBytes(StandardCharsets.UTF_8).length <= NativeFailureObservation.PREFIX.length() + NativeFailureObservation.MAX_PAYLOAD_BYTES);
        assertTrue((envelope + line).getBytes(StandardCharsets.UTF_8).length < 1024);
        assertFalse(line.contains("\n")); assertFalse(line.contains("\r"));
        assertTrue(JsonParser.parseString(line.substring(NativeFailureObservation.PREFIX.length())).getAsJsonObject()
                .get("truncated").getAsBoolean());
    }

    @Test void aShortUnicodeMessageCannotExceedTheUtf8PayloadBudget() {
        var lines = new ArrayList<String>();
        new NativeFailureObservation("road", lines::add).capture(() -> Map.of("native_message", "界".repeat(220)));
        String line = lines.getFirst();
        assertTrue(line.getBytes(StandardCharsets.UTF_8).length <= NativeFailureObservation.PREFIX.length() + NativeFailureObservation.MAX_PAYLOAD_BYTES);
        assertTrue(JsonParser.parseString(line.substring(NativeFailureObservation.PREFIX.length())).getAsJsonObject()
                .get("truncated").getAsBoolean());
    }

    @Test void fieldCountAndSinkFailuresRemainBounded() {
        var facts = new LinkedHashMap<String, Object>();
        for (int i = 0; i < 100; i++) facts.put("field_" + i, i);
        var calls = new AtomicInteger();
        assertDoesNotThrow(() -> new NativeFailureObservation("road", line -> {
            calls.incrementAndGet(); throw new IllegalStateException("sink unavailable");
        }).capture(() -> facts));
        assertEquals(NativeFailureObservation.MAX_FIELDS, calls.get());
    }
}

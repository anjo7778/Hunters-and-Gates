package com.huntersandgates.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RailObserverHistoryTest {
    private final Object client = new Object();
    private final UUID id = UUID.fromString("527ee69e-845c-401b-99cd-1b569f40f596");
    private RailObserverHistory trace() { return new RailObserverHistory(client, id, "international_train/leg_1"); }
    private static List<JsonObject> flush(RailObserverHistory trace) {
        var lines = new ArrayList<String>(); trace.flushFailure("original_failure", lines::add);
        return lines.stream().map(line -> JsonParser.parseString(line.substring(RailObserverHistory.PREFIX.length())).getAsJsonObject()).toList();
    }
    private static long value(List<JsonObject> rows, String field) {
        return rows.stream().filter(row -> row.get("field").getAsString().equals(field)).findFirst().orElseThrow().get("value").getAsLong();
    }
    private static List<JsonObject> samples(List<JsonObject> rows) {
        return rows.stream().filter(row -> row.get("kind").getAsString().equals("client_before_input")).toList();
    }

    @Test void retainsTheLast32NativeSamplesAndReportsOverwriteCount() {
        var trace = trace();
        for (int i = 0; i < 100; i++) { int value = i; trace.sample(client, i * 2L, "waiting", () -> Map.of("position", value)); }
        var rows = flush(trace); var sample = samples(rows);
        assertEquals(32, sample.size()); assertEquals(68, sample.getFirst().get("value").getAsInt());
        assertEquals(99, sample.getLast().get("value").getAsInt());
        assertEquals(100, value(rows, "samples_total")); assertEquals(68, value(rows, "samples_overwritten"));
    }

    @Test void doorAndInputChangesAreObservedEvenWithinPeriodicInterval() {
        var trace = trace(); var reads = new AtomicInteger();
        for (int tick = 0; tick < 8; tick++) trace.sample(client, tick, "closed:crouch", () -> Map.of("read", reads.incrementAndGet()));
        assertEquals(4, reads.get());
        trace.sample(client, 7, "open:crouch", () -> Map.of("read", reads.incrementAndGet()));
        trace.sample(client, 7, "open:forward", () -> Map.of("read", reads.incrementAndGet()));
        assertEquals(6, reads.get()); assertEquals(6, samples(flush(trace)).size());
    }

    @Test void equalUuidOrEqualObjectValueCannotReplaceTheOriginalBodies() {
        var trace = trace(); var server = new String("body"); var clone = new String("body"); var reads = new AtomicInteger();
        assertFalse(trace.bindServer(server, UUID.randomUUID()));
        assertTrue(trace.bindServer(server, id)); assertTrue(trace.bindServer(server, id));
        assertFalse(trace.bindServer(clone, id)); assertFalse(trace.owns(clone));
        trace.sample(clone, 1, "forged", () -> Map.of("read", reads.incrementAndGet()));
        trace.event(clone, 1, "forged", () -> Map.of("read", reads.incrementAndGet()));
        trace.sample(server, 1, "wrong_thread_body", () -> Map.of("read", reads.incrementAndGet()));
        assertEquals(0, reads.get()); assertTrue(trace.owns(client)); assertTrue(trace.owns(server));
    }

    @Test void crowdedNativePushCallbacksAreBoundedBeforeAnyWorldRead() {
        var trace = trace(); var reads = new AtomicInteger();
        for (int i = 0; i < 1000; i++) trace.event(client, 10, "push", () -> Map.of("read", reads.incrementAndGet()));
        assertEquals(4, reads.get()); var rows = flush(trace);
        assertEquals(996, value(rows, "events_throttled")); assertEquals(4, value(rows, "events_total"));
    }

    @Test void physicsCannotEvictInputHistoryAndItsOwnRingIsBounded() {
        var trace = trace(); trace.sample(client, 0, "before", () -> Map.of("input", "crouch"));
        for (int i = 0; i < 100; i++) { int tick = i; trace.event(client, i, "push", () -> Map.of("before", tick)); }
        var rows = flush(trace);
        assertEquals(1, samples(rows).size()); assertEquals(84, value(rows, "events_overwritten"));
        assertEquals(16, rows.stream().filter(row -> row.get("kind").getAsString().equals("push")).count());
    }

    @Test void pushSpamCannotSuppressTheDistinguishingNativeDamageOrKnockbackCallback() {
        var trace = trace(); var reads = new AtomicInteger();
        for (int i = 0; i < 1000; i++) if (trace.reserveEvent(client, 10))
            trace.eventReserved(client, 10, "entity_push_before_after", () -> Map.of("velocity", 1));
        trace.event(client, 10, "incoming_damage", () -> Map.of("read", reads.incrementAndGet()));
        trace.event(client, 10, "native_knockback_before_impulse", () -> Map.of("read", reads.incrementAndGet()));
        assertEquals(2, reads.get());
        var rows = flush(trace); assertEquals(996, value(rows, "events_throttled")); assertEquals(6, value(rows, "events_total"));
        assertTrue(rows.stream().anyMatch(row -> row.get("kind").getAsString().equals("incoming_damage")));
        assertTrue(rows.stream().anyMatch(row -> row.get("kind").getAsString().equals("native_knockback_before_impulse")));
    }

    @Test void serverAndClientEventBudgetsUseDistinctActualObjects() {
        var trace = trace(); var server = new Object(); assertTrue(trace.bindServer(server, id));
        for (int i = 0; i < 8; i++) {
            trace.event(client, 1, "client", () -> Map.of("side", "client"));
            trace.event(server, 1, "server", () -> Map.of("side", "server"));
        }
        var rows = flush(trace); assertEquals(8, value(rows, "events_total")); assertEquals(8, value(rows, "events_throttled"));
        var order = rows.stream().filter(row -> !row.get("kind").getAsString().equals("failure_summary"))
                .map(row -> row.get("sequence").getAsLong()).toList();
        assertEquals(order.stream().sorted().toList(), order);
    }

    @Test void successOrDisconnectDisarmsEveryDeferredCallbackWithoutEmission() {
        var trace = trace(); var reads = new AtomicInteger();
        assertTrue(trace.reserveEvent(client, 0)); trace.close(); trace.close();
        trace.eventReserved(client, 0, "late_return", () -> Map.of("read", reads.incrementAndGet()));
        trace.sample(client, 2, "late_tick", () -> Map.of("read", reads.incrementAndGet()));
        assertFalse(trace.bindServer(new Object(), id)); assertFalse(trace.owns(client));
        assertEquals(0, reads.get()); assertTrue(flush(trace).isEmpty());
    }

    @Test void originalFailureEmitsExactlyOnceAndDisarmsEvenIfTheSinkFails() {
        var trace = trace(); var writes = new AtomicInteger();
        trace.sample(client, 0, "native", () -> Map.of("health", 20));
        assertDoesNotThrow(() -> trace.flushFailure("failed", line -> { writes.incrementAndGet(); throw new IllegalStateException(); }));
        int original = writes.get(); assertTrue(original > 0);
        trace.flushFailure("cleanup", line -> writes.incrementAndGet());
        assertEquals(original, writes.get()); assertFalse(trace.owns(client));
    }

    @Test void snapshotsDoNotRetainMutableNativeCollections() {
        var trace = trace(); var values = new ArrayList<>(List.of("original"));
        trace.sample(client, 0, "native", () -> Map.of("door", values)); values.set(0, "replacement");
        assertEquals("original", samples(flush(trace)).getFirst().get("value").getAsJsonArray().get(0).getAsString());
    }

    @Test void readFailureCannotReplaceTheOriginalFailureOrQualifyAcceptance() {
        var trace = trace();
        assertDoesNotThrow(() -> trace.sample(client, 0, "native", () -> { throw new IllegalStateException("unavailable"); }));
        var rows = flush(trace); assertEquals(1, value(rows, "read_failures"));
        assertTrue(rows.stream().allMatch(row -> row.get("scope").getAsString().equals("OBSERVATION_ONLY_NO_ACCEPTANCE")));
        assertTrue(samples(rows).getFirst().get("value").getAsString().contains("IllegalStateException"));
    }

    @Test void unicodeEscapesAndLoggerEnvelopeFitTheOriginal1024ByteRawLineLimit() {
        var trace = new RailObserverHistory(client, id, "🙂\n".repeat(200)); var lines = new ArrayList<String>();
        trace.sample(client, 0, "native", () -> Map.of("unicode", "🙂漢字\n\r\t\"\\".repeat(4000)));
        trace.flushFailure("original_🙂_failure", lines::add);
        String envelope = "[04Dec2026 23:40:13.653] [Render thread/INFO] [com.huntersandgates.test.client.NativeRailObserverTrace/]: ";
        for (String line : lines) {
            assertTrue(line.substring(RailObserverHistory.PREFIX.length()).getBytes(StandardCharsets.UTF_8).length <= 640);
            assertTrue((envelope + line).getBytes(StandardCharsets.UTF_8).length < 1024);
            assertFalse(line.contains("\n")); assertFalse(line.contains("\r"));
        }
        var value = JsonParser.parseString(lines.getLast().substring(RailObserverHistory.PREFIX.length())).getAsJsonObject();
        assertTrue(value.get("truncated").getAsBoolean());
    }

    @Test void unexpectedFieldsAreExplicitlyTruncatedWithinTheRetentionContract() {
        var trace = trace(); var many = new LinkedHashMap<String, Object>();
        for (int i = 0; i < 1000; i++) many.put("field_" + i, i);
        trace.sample(client, 0, "native", () -> many);
        var sample = samples(flush(trace)); assertEquals(24, sample.size());
        assertEquals("fields_truncated", sample.getLast().get("field").getAsString());
        assertTrue(sample.getLast().get("value").getAsBoolean());
    }
}

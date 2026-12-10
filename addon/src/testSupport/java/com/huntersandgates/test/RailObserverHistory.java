package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Bounded passive observations, never journey acceptance. No native owners or clocks. */
public final class RailObserverHistory implements AutoCloseable {
    public static final String PREFIX = "HG_RAIL_OBSERVER_OBSERVATION ";
    public static final int SAMPLES = 32, EVENTS = 16, FIELDS = 24, PAYLOAD_BYTES = 640;
    private static final Gson JSON = new Gson();
    private final Object client;
    private final UUID identity;
    private final String leg;
    private Object server;
    private boolean closed;
    private long sequence, sampleCount, eventCount, throttled, readFailures;
    private long lastSampleTick = Long.MIN_VALUE, clientEventTick = Long.MIN_VALUE, serverEventTick = Long.MIN_VALUE;
    private int clientEvents, serverEvents, clientPushes, serverPushes;
    private String lastSignature;
    private final ArrayDeque<Entry> samples = new ArrayDeque<>(), events = new ArrayDeque<>();
    private record Entry(long sequence, long tick, String kind, JsonObject fields) {}

    public RailObserverHistory(Object client, UUID identity, String leg) {
        this.client = Objects.requireNonNull(client);
        this.identity = Objects.requireNonNull(identity);
        this.leg = safe(Objects.requireNonNull(leg), 64);
    }

    public synchronized boolean bindServer(Object body, UUID id) {
        if (closed || body == null || !identity.equals(id) || server != null && server != body) return false;
        server = body; return true;
    }

    public synchronized boolean owns(Object body) { return !closed && body != null && (body == client || body == server); }

    public synchronized void sample(Object body, long tick, String signature, Supplier<Map<String, ?>> read) {
        if (closed || body != client) return;
        if (lastSampleTick != Long.MIN_VALUE && tick >= lastSampleTick && tick - lastSampleTick < 2
                && Objects.equals(signature, lastSignature)) return;
        lastSampleTick = tick; lastSignature = signature; sampleCount++;
        append(samples, SAMPLES, tick, "client_before_input", read);
    }

    /** Reserve before native reads. A crowded platform cannot create unbounded event work. */
    public synchronized boolean reserveEvent(Object body, long tick) {
        return reserve(body, tick, true);
    }

    private boolean reserve(Object body, long tick, boolean push) {
        if (!owns(body)) return false;
        if (body == client) {
            if (clientEventTick != tick) { clientEventTick = tick; clientEvents = clientPushes = 0; }
            if ((push ? clientPushes++ : clientEvents++) >= 4) { throttled++; return false; }
        } else {
            if (serverEventTick != tick) { serverEventTick = tick; serverEvents = serverPushes = 0; }
            if ((push ? serverPushes++ : serverEvents++) >= 4) { throttled++; return false; }
        }
        return true;
    }

    public synchronized void eventReserved(Object body, long tick, String kind, Supplier<Map<String, ?>> read) {
        if (!owns(body)) return;
        eventCount++; append(events, EVENTS, tick, safe(kind, 40), read);
    }

    public synchronized void event(Object body, long tick, String kind, Supplier<Map<String, ?>> read) {
        // A collision crowd cannot consume the native damage/knockback budget.
        if (reserve(body, tick, false)) eventReserved(body, tick, kind, read);
    }

    private void append(ArrayDeque<Entry> ring, int limit, long tick, String kind, Supplier<Map<String, ?>> read) {
        JsonObject fields = new JsonObject();
        try {
            int count = 0;
            for (var field : read.get().entrySet()) {
                if (count++ == FIELDS - 1) {
                    fields.addProperty("fields_truncated", true); break;
                }
                fields.add(safe(field.getKey(), 48), JSON.toJsonTree(field.getValue()));
            }
        } catch (RuntimeException failure) {
            readFailures++; fields.addProperty("observation_error", failure.getClass().getName());
        }
        if (ring.size() == limit) ring.removeFirst();
        ring.addLast(new Entry(++sequence, tick, kind, fields));
    }

    /** Called only by the original failure path. Success/disconnect simply close. */
    public synchronized void flushFailure(String reason, Consumer<String> sink) {
        if (closed) return;
        closed = true;
        var summary = new JsonObject();
        summary.addProperty("reason", safe(reason, 80));
        summary.addProperty("sample_limit", SAMPLES); summary.addProperty("event_limit", EVENTS);
        summary.addProperty("samples_total", sampleCount); summary.addProperty("events_total", eventCount);
        summary.addProperty("samples_overwritten", Math.max(0, sampleCount - samples.size()));
        summary.addProperty("events_overwritten", Math.max(0, eventCount - events.size()));
        summary.addProperty("events_throttled", throttled); summary.addProperty("read_failures", readFailures);
        emit(new Entry(0, -1, "failure_summary", summary), sink);
        var all = new ArrayList<Entry>(samples); all.addAll(events);
        all.sort(Comparator.comparingLong(Entry::sequence));
        for (Entry entry : all) emit(entry, sink);
        samples.clear(); events.clear(); server = null;
    }

    private void emit(Entry entry, Consumer<String> sink) {
        for (var field : entry.fields.entrySet()) {
            var row = new JsonObject();
            row.addProperty("scope", "OBSERVATION_ONLY_NO_ACCEPTANCE"); row.addProperty("actor", identity.toString());
            row.addProperty("leg", leg); row.addProperty("sequence", entry.sequence); row.addProperty("tick", entry.tick);
            row.addProperty("kind", entry.kind); row.addProperty("field", field.getKey()); row.add("value", field.getValue());
            String line = JSON.toJson(row);
            if (bytes(line) > PAYLOAD_BYTES) {
                String value = JSON.toJson(row.remove("value")); row.addProperty("truncated", true);
                do {
                    value = cut(value, value.length() / 2); row.addProperty("value", value); line = JSON.toJson(row);
                } while (bytes(line) > PAYLOAD_BYTES && !value.isEmpty());
            }
            try { sink.accept(PREFIX + line); } catch (RuntimeException ignored) { /* Preserve the original failure. */ }
        }
    }

    private static int bytes(String value) { return value.getBytes(StandardCharsets.UTF_8).length; }
    private static String cut(String value, int limit) {
        int end = Math.min(value.length(), limit);
        if (end > 0 && Character.isHighSurrogate(value.charAt(end - 1))) end--;
        return value.substring(0, end);
    }
    private static String safe(String value, int limit) { return cut(value, limit).replaceAll("[^a-zA-Z0-9_./:-]", "?"); }
    @Override public synchronized void close() { closed = true; server = null; samples.clear(); events.clear(); }
}

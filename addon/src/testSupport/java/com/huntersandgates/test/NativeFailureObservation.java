package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** One bounded passive failure snapshot. It cannot qualify native acceptance. */
final class NativeFailureObservation {
    static final String PREFIX = "HG_NATIVE_FAILURE_OBSERVATION ";
    static final int MAX_PAYLOAD_BYTES = 640, MAX_FIELDS = 48;
    private static final Gson JSON = new Gson();
    private final String fixture;
    private final Consumer<String> sink;
    private boolean captured;

    NativeFailureObservation(String fixture, Consumer<String> sink) {
        this.fixture = Objects.requireNonNull(fixture);
        this.sink = Objects.requireNonNull(sink);
    }

    void capture(Supplier<Map<String, ?>> snapshot) {
        if (captured) return;
        captured = true; // Do not repeat world reads on timeout, cleanup or rerun callbacks.
        try { emit(snapshot.get()); }
        catch (RuntimeException failure) {
            emit(Map.of("observation_read_failure", failure.getClass().getName()));
        }
    }

    private void emit(Map<String, ?> facts) {
        int count = 0;
        for (var fact : facts.entrySet()) {
            if (count++ >= MAX_FIELDS) break;
            var row = new JsonObject();
            row.addProperty("scope", "OBSERVATION_ONLY_NO_ACCEPTANCE");
            row.addProperty("fixture", identifier(fixture, 160));
            row.addProperty("field", identifier(fact.getKey(), 48));
            if (fixture.length() > 160) row.addProperty("fixture_truncated", true);
            if (fact.getKey().length() > 48) row.addProperty("field_truncated", true);
            row.add("value", JSON.toJsonTree(fact.getValue()));
            String line = JSON.toJson(row);
            if (line.getBytes(StandardCharsets.UTF_8).length > MAX_PAYLOAD_BYTES) {
                String value = JSON.toJson(row.remove("value"));
                row.addProperty("truncated", true);
                do {
                    value = bounded(value, value.length() / 2);
                    row.addProperty("value", value);
                    line = JSON.toJson(row);
                } while (line.getBytes(StandardCharsets.UTF_8).length > MAX_PAYLOAD_BYTES && !value.isEmpty());
            }
            try { sink.accept(PREFIX + line); }
            catch (RuntimeException ignored) { /* Logging cannot replace the original failure. */ }
        }
    }

    private static String bounded(String value, int limit) {
        int end = Math.min(value.length(), limit);
        if (end > 0 && Character.isHighSurrogate(value.charAt(end - 1))) end--;
        return value.substring(0, end);
    }

    private static String identifier(String value, int limit) {
        return bounded(value, limit).replaceAll("[^a-zA-Z0-9_./:-]", "?");
    }
}

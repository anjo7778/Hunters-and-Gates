package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/** Compact diagnostic fields, deliberately incapable of granting acceptance. */
final class NativeWeaponFundsFields {
    static final String PREFIX = "HG_NATIVE_WEAPON_FUNDS_FAILURE ";
    static final int MAX_PAYLOAD = 640, MAX_EVENTS = 8, MAX_FIELDS = 48;
    private static final Gson JSON = new Gson();
    private final String fixture;
    private final Consumer<String> sink;
    private int events;
    private int omittedEvents;
    private boolean failed;

    NativeWeaponFundsFields(String fixture, Consumer<String> sink) {
        this.fixture = safe(Objects.requireNonNull(fixture), 96);
        this.sink = Objects.requireNonNull(sink);
    }

    boolean accepts(String stage) {
        return !failed && (stage.equals("original_assertion_failure") || events < MAX_EVENTS - 1);
    }

    void omitted() { omittedEvents++; }

    void emit(String stage, Map<String, ?> fields) {
        boolean failure = stage.equals("original_assertion_failure");
        if (!accepts(stage)) { omitted(); return; }
        if (failure) failed = true; // Reserve the final event for the original failure.
        int event = ++events, written = 0;
        for (var field : fields.entrySet()) {
            if (written++ >= MAX_FIELDS) break;
            var row = new JsonObject();
            row.addProperty("scope", "OBSERVATION_ONLY_NO_ACCEPTANCE");
            row.addProperty("fixture", fixture);
            row.addProperty("event", event);
            row.addProperty("event_limit", MAX_EVENTS);
            row.addProperty("omitted_events", omittedEvents);
            row.addProperty("fields_truncated", fields.size() > MAX_FIELDS);
            row.addProperty("stage", safe(stage, 64));
            row.addProperty("field", safe(field.getKey(), 64));
            row.add("value", JSON.toJsonTree(field.getValue()));
            String line = JSON.toJson(row);
            if (bytes(line) > MAX_PAYLOAD) {
                String value = JSON.toJson(row.remove("value"));
                row.addProperty("value_truncated", true);
                do {
                    value = bound(value, value.length() / 2);
                    row.addProperty("value", value);
                    line = JSON.toJson(row);
                } while (bytes(line) > MAX_PAYLOAD && !value.isEmpty());
            }
            try { sink.accept(PREFIX + line); }
            catch (RuntimeException ignored) { /* Preserve the original native result. */ }
        }
    }

    private static int bytes(String value) { return value.getBytes(StandardCharsets.UTF_8).length; }

    private static String safe(String value, int limit) {
        return bound(value, limit).replaceAll("[^a-zA-Z0-9_./:-]", "?");
    }

    private static String bound(String value, int limit) {
        int end = Math.min(value.length(), limit);
        if (end > 0 && Character.isHighSurrogate(value.charAt(end - 1))) end--;
        return value.substring(0, end);
    }
}

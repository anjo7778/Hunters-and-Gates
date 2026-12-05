package com.huntersandgates.story;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** A private, last-seen landmark. An unloaded gate is never treated as expired or recreated. */
public record StoryGateMemory(int schema, UUID gate, String dimension, int x, int y, int z,
                              int instance, long lastSeenDay) {
    private static final Gson GSON = new Gson();
    private static final Set<String> FIELDS = Set.of("schema", "gate", "dimension", "x", "y", "z", "instance", "lastSeenDay");
    public static final int MAX_CHARS = 1_024;

    public StoryGateMemory {
        if (schema != 1 || gate == null || dimension == null || dimension.length() > 160
                || !dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                || Math.abs((long) x) > 30_000_000 || Math.abs((long) z) > 30_000_000
                || y < -2_048 || y > 2_048 || instance <= 0 || lastSeenDay < 0)
            throw new IllegalArgumentException("Invalid remembered story gate");
    }

    public static Optional<StoryGateMemory> read(String saved) {
        if (saved == null || saved.isEmpty() || saved.length() > MAX_CHARS) return Optional.empty();
        try (var reader = new JsonReader(new StringReader(saved))) {
            reader.setLenient(false);
            reader.beginObject();
            var seen = new HashSet<String>();
            var value = new JsonObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                if (!FIELDS.contains(name) || !seen.add(name)) return Optional.empty();
                if (name.equals("gate") || name.equals("dimension")) {
                    if (reader.peek() != JsonToken.STRING) return Optional.empty();
                    value.addProperty(name, reader.nextString());
                } else {
                    if (reader.peek() != JsonToken.NUMBER) return Optional.empty();
                    var number = new BigDecimal(reader.nextString());
                    if (name.equals("lastSeenDay")) number.longValueExact();
                    else number.intValueExact();
                    value.addProperty(name, number);
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT || !seen.equals(FIELDS)) return Optional.empty();
            return Optional.ofNullable(GSON.fromJson(value, StoryGateMemory.class));
        } catch (java.io.IOException | RuntimeException invalid) { return Optional.empty(); }
    }

    public String write() { return GSON.toJson(this); }
    public String location() { return x + ", " + y + ", " + z + " (" + dimension + ")"; }
}

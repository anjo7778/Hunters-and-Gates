package com.huntersandgates.story.quest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Strict versioned attachment format. An unreadable payload is never replaced with an empty quest. */
public final class QuestCodec {
    public static final int MAX_CHARS = 48_000;
    private static final Gson GSON = new GsonBuilder().serializeNulls().create();
    private QuestCodec() {}

    public static Optional<QuestProgress> read(String raw, UUID owner) {
        if (raw == null || raw.length() > MAX_CHARS || owner == null) return Optional.empty();
        if (raw.isEmpty()) return Optional.of(QuestProgress.empty(owner));
        try (var reader = new JsonReader(new StringReader(raw))) {
            reader.setLenient(false);
            var tree = parse(reader, 0);
            if (reader.peek() != JsonToken.END_DOCUMENT) return Optional.empty();
            var root = object(tree, Set.of("schema", "owner", "revision", "started", "slot", "chapter", "phase", "route", "faction", "ending", "actors", "history", "run"));
            for (String key : new String[]{"schema", "slot", "chapter"}) integer(root.get(key), false);
            integer(root.get("revision"), true);
            uuid(root.get("owner")); bool(root.get("started"));
            for (String key : new String[]{"phase", "route", "faction", "ending"}) string(root.get(key));
            for (var value : array(root.get("actors"), 3)) {
                var actor = object(value, Set.of("role", "id", "status", "trust"));
                string(actor.get("role")); uuid(actor.get("id")); string(actor.get("status")); integer(actor.get("trust"), false);
            }
            for (var value : array(root.get("history"), 7)) {
                var record = object(value, Set.of("chapter", "worldDay", "attempt", "nativeProof", "route", "faction", "ending", "defeated", "sites", "rescued", "lost", "missing"));
                for (String key : new String[]{"chapter", "defeated", "sites"}) integer(record.get(key), false);
                integer(record.get("worldDay"), true); uuid(record.get("attempt"));
                for (String key : new String[]{"nativeProof", "route", "faction", "ending"}) string(record.get(key));
                for (String key : new String[]{"rescued", "lost", "missing"}) for (var id : array(record.get(key), 3)) uuid(id);
            }
            if (!root.get("run").isJsonNull()) {
                var run = object(root.get("run"), Set.of("id", "chapter", "enemies", "defeated", "participants", "escorted", "rescued", "sites", "nativeProof"));
                uuid(run.get("id")); integer(run.get("chapter"), false); integer(run.get("sites"), false); string(run.get("nativeProof"));
                for (String key : new String[]{"enemies", "defeated"}) for (var id : array(run.get(key), 12)) uuid(id);
                for (String key : new String[]{"participants", "escorted", "rescued"}) for (var id : array(run.get(key), 3)) uuid(id);
            }
            var progress = GSON.fromJson(root, QuestProgress.class);
            return owner.equals(progress.owner()) ? Optional.of(progress) : Optional.empty();
        } catch (IOException | RuntimeException invalid) {
            return Optional.empty();
        }
    }
    public static String write(QuestProgress state) {
        if (state == null) throw new IllegalArgumentException("Missing quest state");
        var raw = GSON.toJson(state);
        if (raw.length() > MAX_CHARS) throw new IllegalArgumentException("Quest state exceeds budget");
        return raw;
    }
    private static JsonElement parse(JsonReader reader, int depth) throws IOException {
        if (depth > 8) throw new IllegalArgumentException("Quest nesting exceeds budget");
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                reader.beginObject(); var value = new JsonObject(); var names = new HashSet<String>();
                while (reader.hasNext()) {
                    var name = reader.nextName();
                    if (name.length() > 32 || !names.add(name) || names.size() > 16) throw new IllegalArgumentException("Duplicate or excessive quest fields");
                    value.add(name, parse(reader, depth + 1));
                }
                reader.endObject(); yield value;
            }
            case BEGIN_ARRAY -> {
                reader.beginArray(); var value = new JsonArray();
                while (reader.hasNext()) {
                    if (value.size() >= 16) throw new IllegalArgumentException("Quest array exceeds budget");
                    value.add(parse(reader, depth + 1));
                }
                reader.endArray(); yield value;
            }
            case STRING -> {
                String value = reader.nextString();
                if (value.length() > 80) throw new IllegalArgumentException("Quest scalar exceeds budget");
                yield new JsonPrimitive(value);
            }
            case NUMBER -> new JsonPrimitive(new BigDecimal(reader.nextString()));
            case BOOLEAN -> new JsonPrimitive(reader.nextBoolean());
            case NULL -> { reader.nextNull(); yield JsonNull.INSTANCE; }
            default -> throw new IllegalArgumentException("Unexpected quest token");
        };
    }
    private static JsonObject object(JsonElement value, Set<String> keys) {
        if (value == null || !value.isJsonObject() || !value.getAsJsonObject().keySet().equals(keys))
            throw new IllegalArgumentException("Missing or unknown quest fields");
        return value.getAsJsonObject();
    }
    private static JsonArray array(JsonElement value, int maximum) {
        if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() > maximum)
            throw new IllegalArgumentException("Invalid quest array");
        return value.getAsJsonArray();
    }
    private static void string(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IllegalArgumentException("Expected quest text");
    }
    private static void uuid(JsonElement value) {
        string(value);
        if (!UUID.fromString(value.getAsString()).toString().equals(value.getAsString())) throw new IllegalArgumentException("Noncanonical quest UUID");
    }
    private static void bool(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException("Expected quest flag");
    }
    private static void integer(JsonElement value, boolean wide) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Expected quest integer");
        if (wide) value.getAsBigDecimal().longValueExact(); else value.getAsBigDecimal().intValueExact();
    }
}

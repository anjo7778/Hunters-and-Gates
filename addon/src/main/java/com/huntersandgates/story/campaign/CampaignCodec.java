package com.huntersandgates.story.campaign;

import com.google.gson.Gson;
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

/** Fail closed: callers retain unreadable/unknown attachment bytes verbatim. */
public final class CampaignCodec {
    public static final int MAX_CHARS = 32_000;
    private static final Gson GSON = new Gson();
    private static final Set<String> STATE_FIELDS = Set.of(
            "schema", "started", "enabled", "eraId", "revision", "offer", "approach", "receipts", "journal");
    private static final Set<String> RECEIPT_FIELDS = Set.of("milestone", "sourceId", "worldDay", "provenance");
    private static final Set<String> JOURNAL_FIELDS = Set.of("sequence", "kind", "worldDay");
    private CampaignCodec() {}

    public static Optional<CampaignState> read(String saved) {
        if (saved == null || saved.length() > MAX_CHARS) return Optional.empty();
        if (saved.isEmpty()) return Optional.of(CampaignState.empty());
        try (var reader = new JsonReader(new StringReader(saved))) {
            reader.setLenient(false);
            var root = readStrict(reader, 0);
            if (reader.peek() != JsonToken.END_DOCUMENT || !root.isJsonObject()) return Optional.empty();
            var object = root.getAsJsonObject();
            requireFields(object, STATE_FIELDS);
            requireInteger(object.get("schema"));
            if (object.get("schema").getAsBigDecimal().intValueExact() != CampaignState.SCHEMA) return Optional.empty();
            requireInteger(object.get("revision"));
            requireBoolean(object.get("started"));
            requireBoolean(object.get("enabled"));
            for (String key : new String[]{"eraId", "offer", "approach"}) requireString(object.get(key));
            if (!object.get("receipts").isJsonArray() || !object.get("journal").isJsonArray()) return Optional.empty();
            for (var element : object.getAsJsonArray("receipts")) {
                if (!element.isJsonObject()) return Optional.empty();
                var receipt = element.getAsJsonObject();
                requireFields(receipt, RECEIPT_FIELDS);
                for (String key : new String[]{"milestone", "sourceId", "provenance"}) requireString(receipt.get(key));
                requireInteger(receipt.get("worldDay"));
            }
            for (var element : object.getAsJsonArray("journal")) {
                if (!element.isJsonObject()) return Optional.empty();
                var entry = element.getAsJsonObject();
                requireFields(entry, JOURNAL_FIELDS);
                requireString(entry.get("kind"));
                requireInteger(entry.get("sequence"));
                requireInteger(entry.get("worldDay"));
            }
            return Optional.of(GSON.fromJson(object, CampaignState.class));
        } catch (RuntimeException | IOException invalid) {
            return Optional.empty();
        }
    }

    public static String write(CampaignState state) {
        if (state == null) throw new IllegalArgumentException("Missing campaign state");
        String encoded = GSON.toJson(state);
        if (encoded.length() > MAX_CHARS) throw new IllegalArgumentException("Campaign history too large");
        return encoded;
    }

    /** Gson's usual parser is intentionally lenient and permits duplicate object keys; saves do neither. */
    private static JsonElement readStrict(JsonReader reader, int depth) throws IOException {
        if (depth > 6) throw new IllegalArgumentException("Campaign save is too deeply nested");
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                reader.beginObject();
                var object = new JsonObject();
                var names = new HashSet<String>();
                while (reader.hasNext()) {
                    String name = reader.nextName();
                    if (!names.add(name) || names.size() > 16) throw new IllegalArgumentException("Duplicate or excess fields");
                    object.add(name, readStrict(reader, depth + 1));
                }
                reader.endObject();
                yield object;
            }
            case BEGIN_ARRAY -> {
                reader.beginArray();
                var array = new JsonArray();
                while (reader.hasNext()) {
                    if (array.size() >= CampaignState.MAX_JOURNAL) throw new IllegalArgumentException("Excess campaign entries");
                    array.add(readStrict(reader, depth + 1));
                }
                reader.endArray();
                yield array;
            }
            case STRING -> new JsonPrimitive(reader.nextString());
            case NUMBER -> new JsonPrimitive(new BigDecimal(reader.nextString()));
            case BOOLEAN -> new JsonPrimitive(reader.nextBoolean());
            case NULL -> { reader.nextNull(); yield JsonNull.INSTANCE; }
            default -> throw new IllegalArgumentException("Unexpected campaign token");
        };
    }

    private static void requireFields(JsonObject value, Set<String> fields) {
        if (!value.keySet().equals(fields)) throw new IllegalArgumentException("Missing or unknown campaign fields");
        for (String field : fields) if (value.get(field).isJsonNull()) throw new IllegalArgumentException("Null campaign field");
    }
    private static void requireString(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IllegalArgumentException("Expected campaign text");
    }
    private static void requireBoolean(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean())
            throw new IllegalArgumentException("Expected campaign flag");
    }
    private static void requireInteger(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new IllegalArgumentException("Expected campaign integer");
        value.getAsBigDecimal().longValueExact();
    }
}

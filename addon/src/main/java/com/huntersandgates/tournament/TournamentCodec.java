package com.huntersandgates.tournament;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

/** Exact-field typed JSON. Duplicate keys, coercions, future schemas and forged bracket links fail closed. */
public final class TournamentCodec {
    public static final int MAX_BYTES = 32 * 1024 * 1024;
    private static final Gson GSON = new GsonBuilder().serializeNulls().disableHtmlEscaping().create();
    private TournamentCodec() {}
    public static String write(TournamentState state) {
        var root = GSON.toJsonTree(state.save()).getAsJsonObject();
        if (root.get("schema").getAsInt() == 1) root.remove("annualSchedules");
        String json = GSON.toJson(root);
        if (json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw new IllegalStateException("Oversized tournament checkpoint");
        return json;
    }
    public static TournamentState read(String json) {
        if (json == null || json.length() > MAX_BYTES || json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES)
            throw new IllegalArgumentException("Oversized tournament checkpoint");
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            reader.setLenient(false);
            JsonObject root = parse(reader, 0, new int[]{750_000}).getAsJsonObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException("Trailing tournament JSON");
            int schema = number(root.get("schema")).intValueExact();
            if (schema == 1) fields(root, "schema", "revision", "enabled", "eventIntervalDays", "nextOfferCycle", "eventFloor", "issued", "arenas", "events", "standings", "guildStandings");
            else if (schema == 2) fields(root, "schema", "revision", "enabled", "eventIntervalDays", "nextOfferCycle", "eventFloor", "issued", "arenas", "events", "standings", "guildStandings", "annualSchedules");
            else throw new IllegalArgumentException("Unsupported tournament schema");
            ints(root, "schema", "eventIntervalDays"); longs(root, "revision", "nextOfferCycle", "eventFloor"); flags(root, "enabled");
            for (var raw : array(root, "issued", TournamentState.MAX_ISSUED)) uuid(raw);
            for (var raw : array(root, "arenas", TournamentState.MAX_ARENAS)) {
                var value = raw.getAsJsonObject(); fields(value, "id", "name", "arena"); uuid(value.get("id")); strings(value, "name"); arena(value.getAsJsonObject("arena"));
            }
            for (var raw : array(root, "events", TournamentState.MAX_EVENTS)) {
                var value = raw.getAsJsonObject();
                fields(value, "id", "name", "rules", "arena", "createdCycle", "season", "seed", "status", "entrants", "matches", "champion",
                        "prizePool", "sponsor", "prizeClaimed", "refundClaimed", "startedTick", "closedTick");
                uuid(value.get("id")); strings(value, "name", "status"); longs(value, "createdCycle", "season", "seed", "prizePool", "startedTick", "closedTick");
                flags(value, "prizeClaimed", "refundClaimed"); nullableUuid(value.get("champion")); nullableUuid(value.get("sponsor"));
                arena(value.getAsJsonObject("arena")); rules(value.getAsJsonObject("rules"));
                for (var entry : array(value, "entrants", TournamentState.MAX_ENTRANTS)) {
                    var entrant = entry.getAsJsonObject(); fields(entrant, "id", "player", "name", "country", "guild", "trueRank", "registeredRank", "newcomer", "registered");
                    uuid(entrant.get("id")); nullableUuid(entrant.get("guild")); strings(entrant, "name", "trueRank", "registeredRank"); ints(entrant, "country"); flags(entrant, "player", "newcomer", "registered");
                }
                for (var entry : array(value, "matches", TournamentState.MAX_ENTRANTS - 1)) {
                    var match = entry.getAsJsonObject(); fields(match, "id", "round", "slot", "first", "second", "winner", "outcome", "resolvedTick", "contested");
                    uuid(match.get("id")); nullableUuid(match.get("first")); nullableUuid(match.get("second")); nullableUuid(match.get("winner"));
                    if (!match.get("outcome").isJsonNull()) TournamentState.Outcome.valueOf(string(match.get("outcome")));
                    ints(match, "round", "slot"); longs(match, "resolvedTick"); flags(match, "contested");
                }
            }
            for (var raw : array(root, "standings", TournamentState.MAX_STANDINGS)) {
                var value = raw.getAsJsonObject(); fields(value, "id", "name", "country", "matches", "wins", "titles", "points", "season", "seasonWins", "seasonTitles", "seasonPoints");
                uuid(value.get("id")); strings(value, "name"); ints(value, "country"); totals(value);
            }
            for (var raw : array(root, "guildStandings", TournamentState.MAX_GUILDS)) {
                var value = raw.getAsJsonObject(); fields(value, "guild", "matches", "wins", "titles", "points", "season", "seasonWins", "seasonTitles", "seasonPoints");
                uuid(value.get("guild")); totals(value);
            }
            if (schema == 2) for (var raw : array(root, "annualSchedules", TournamentState.MAX_ARENAS)) {
                var value = raw.getAsJsonObject();
                fields(value, "venue", "enabled", "calendarVersion", "month", "day", "rules", "epoch", "offsetMinutes",
                        "observedDay", "throughYear", "eligibleYear", "notice", "receipt");
                uuid(value.get("venue")); uuid(value.get("epoch")); flags(value, "enabled");
                ints(value, "calendarVersion", "month", "day", "offsetMinutes");
                longs(value, "observedDay", "throughYear", "eligibleYear"); strings(value, "notice"); rules(value.getAsJsonObject("rules"));
                if (!value.get("receipt").isJsonNull()) {
                    var receipt = value.getAsJsonObject("receipt"); fields(receipt, "epoch", "year", "civilDay", "nativeCycle", "event");
                    uuid(receipt.get("epoch")); uuid(receipt.get("event")); longs(receipt, "year", "civilDay", "nativeCycle");
                }
            }
            return TournamentState.restore(GSON.fromJson(root, TournamentState.Saved.class));
        } catch (Exception invalid) { throw new IllegalArgumentException("Invalid tournament checkpoint: " + invalid.getMessage(), invalid); }
    }
    private static void totals(JsonObject value) { longs(value, "matches", "wins", "titles", "points", "season", "seasonWins", "seasonTitles", "seasonPoints"); }
    private static void rules(JsonObject value) {
        fields(value, "kind", "division", "format", "cap", "country", "capacity", "boutTicks", "recoveryTicks");
        strings(value, "kind", "division", "format", "cap"); ints(value, "country", "capacity"); longs(value, "boutTicks", "recoveryTicks");
    }
    private static void arena(JsonObject value) { fields(value, "dimension", "x", "y", "z", "radius"); strings(value, "dimension"); ints(value, "x", "y", "z", "radius"); }
    private static JsonElement parse(JsonReader input, int depth, int[] budget) throws Exception {
        if (depth > 10 || --budget[0] < 0) throw new IllegalArgumentException("Tournament checkpoint structural limit");
        return switch (input.peek()) {
            case BEGIN_OBJECT -> {
                var object = new JsonObject(); input.beginObject();
                while (input.hasNext()) { String key = input.nextName(); if (key.length() > 64 || object.has(key)) throw new IllegalArgumentException("Duplicate or oversized tournament key"); object.add(key, parse(input, depth + 1, budget)); }
                input.endObject(); yield object;
            }
            case BEGIN_ARRAY -> {
                var array = new JsonArray(); input.beginArray();
                while (input.hasNext()) { if (array.size() >= TournamentState.MAX_STANDINGS) throw new IllegalArgumentException("Oversized tournament array"); array.add(parse(input, depth + 1, budget)); }
                input.endArray(); yield array;
            }
            case STRING -> { String text = input.nextString(); if (text.length() > 128) throw new IllegalArgumentException("Oversized tournament text"); yield new JsonPrimitive(text); }
            case NUMBER -> {
                String raw = input.nextString(); if (raw.length() > 64) throw new IllegalArgumentException("Oversized tournament number");
                var number = new BigDecimal(raw); if (Math.abs((long) number.scale()) > 64) throw new IllegalArgumentException("Oversized tournament exponent"); yield new JsonPrimitive(number);
            }
            case BOOLEAN -> new JsonPrimitive(input.nextBoolean());
            case NULL -> { input.nextNull(); yield JsonNull.INSTANCE; }
            default -> throw new IllegalArgumentException("Invalid tournament JSON token");
        };
    }
    private static void fields(JsonObject value, String... names) { if (value == null || !value.keySet().equals(Set.of(names))) throw new IllegalArgumentException("Missing or unknown tournament field"); }
    private static JsonArray array(JsonObject value, String name, int limit) {
        var result = value.get(name).getAsJsonArray(); if (result.size() > limit) throw new IllegalArgumentException("Oversized tournament list " + name); return result;
    }
    private static void strings(JsonObject value, String... names) { for (String name : names) string(value.get(name)); }
    private static String string(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("Expected tournament text"); return value.getAsString();
    }
    private static BigDecimal number(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Expected tournament integer"); return value.getAsBigDecimal();
    }
    private static void ints(JsonObject value, String... names) { for (String name : names) number(value.get(name)).intValueExact(); }
    private static void longs(JsonObject value, String... names) { for (String name : names) number(value.get(name)).longValueExact(); }
    private static void flags(JsonObject value, String... names) {
        for (String name : names) { var flag = value.get(name); if (flag == null || !flag.isJsonPrimitive() || !flag.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException("Expected tournament flag"); }
    }
    private static void uuid(JsonElement value) { String raw = string(value); if (raw.length() != 36 || !UUID.fromString(raw).toString().equals(raw)) throw new IllegalArgumentException("Invalid canonical tournament UUID"); }
    private static void nullableUuid(JsonElement value) { if (value == null) throw new IllegalArgumentException("Missing tournament identity"); if (!value.isJsonNull()) uuid(value); }
}

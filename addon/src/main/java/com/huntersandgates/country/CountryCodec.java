package com.huntersandgates.country;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.UUID;

/** Strict typed checkpoint codec: fractional/coerced numbers and absent flags never become defaults. */
public final class CountryCodec {
    public static final int MAX_BYTES = 64 * 1024 * 1024;
    private static final Gson GSON = new GsonBuilder().serializeNulls().disableHtmlEscaping().create();
    private CountryCodec() {}
    public static String write(CountryState state) { return GSON.toJson(state.save()); }
    public static CountryState read(String json) {
        if (json == null || json.length() > MAX_BYTES) throw new IllegalArgumentException("Oversized country state");
        try {
            var root = JsonParser.parseString(json).getAsJsonObject();
            longs(root, "seed", "revision", "completedCycle", "workCycle", "responseFloor"); ints(root, "cursor");
            ints(object(root, "config"), "countryCount", "countrySize", "regionalCities");
            for (var raw : array(root, "countries", 32)) {
                var country = raw.getAsJsonObject(); ints(country, "id"); strings(country, "name", "government", "association");
                ints(object(country, "bounds"), "minX", "minZ", "maxX", "maxZ");
                var policy = object(country, "policy"); strings(policy, "border"); flags(policy, "migrationAllowed", "internationalAid");
                // Only the absent whole extension denotes an old checkpoint.
                // A present null, partial or malformed policy is never defaulted.
                if (!policy.has("roadPolicy")) policy.add("roadPolicy", GSON.toJsonTree(CountryModel.RoadPolicy.defaults()));
                var road = object(policy, "roadPolicy");
                strings(road, "trafficSide", "supplyRegion"); flags(road, "importsAllowed");
                CountryModel.TrafficSide.valueOf(road.get("trafficSide").getAsString());
                CountryModel.SupplyRegion.valueOf(road.get("supplyRegion").getAsString());
                for (var value : array(country, "cities", 9)) {
                    var city = value.getAsJsonObject(); ints(city, "id", "x", "z", "radius"); strings(city, "name"); flags(city, "capital");
                }
            }
            for (var raw : array(root, "citizens", CountryState.MAX_CITIZENS)) {
                var citizen = raw.getAsJsonObject(); uuid(required(citizen, "id")); strings(citizen, "origin");
                if (!required(citizen, "guild").isJsonNull()) uuid(citizen.get("guild"));
                ints(citizen, "nationality", "residence", "city", "ambition", "physicalCountry");
                longs(citizen, "lastCycle", "lastMigrationCycle"); flags(citizen, "player", "active", "available");
            }
            for (var raw : array(root, "relations", 496)) {
                var entry = raw.getAsJsonObject(); ints(entry, "first", "second"); strings(entry, "relation");
            }
            for (var raw : array(root, "pending", CountryState.MAX_CITIZENS)) uuid(raw);
            for (var raw : array(root, "responses", CountryState.MAX_RESPONSES)) {
                var response = raw.getAsJsonObject(); uuid(required(response, "id")); ints(response, "from", "to");
                longs(response, "cycle"); flags(response, "success");
            }
            for (var raw : array(root, "totals", 32)) {
                var total = raw.getAsJsonObject(); ints(total, "country"); longs(total, "sent", "received");
            }
            var guilds = object(root, "guildCountries");
            if (guilds.size() > CountryState.MAX_CITIZENS) throw new IllegalArgumentException("Too many regional guilds");
            guilds.entrySet().forEach(entry -> { UUID.fromString(entry.getKey()); integer(entry.getValue(), true); });
            // Old schema-one country saves have neither history field. Both must
            // be present together for a new checkpoint; never coerce a bad list.
            if (!root.has("diplomaticHistory") && !root.has("diplomaticHistoryOverflow")) {
                root.add("diplomaticHistory", new JsonArray());
                root.addProperty("diplomaticHistoryOverflow", 0);
            }
            longs(root, "diplomaticHistoryOverflow");
            for (var raw : array(root, "diplomaticHistory", CountryState.MAX_DIPLOMATIC_HISTORY)) {
                var transition = raw.getAsJsonObject();
                longs(transition, "revision", "cycle"); ints(transition, "first", "second");
                strings(transition, "relation");
            }
            return CountryState.restore(GSON.fromJson(root, CountryState.Saved.class));
        } catch (RuntimeException invalid) {
            throw new IllegalArgumentException("Invalid country checkpoint: " + invalid.getMessage(), invalid);
        }
    }
    private static JsonElement required(JsonObject object, String key) {
        if (!object.has(key)) throw new IllegalArgumentException("Missing country field: " + key);
        return object.get(key);
    }
    private static JsonObject object(JsonObject root, String key) { return required(root, key).getAsJsonObject(); }
    private static JsonArray array(JsonObject root, String key, int max) {
        var array = required(root, key).getAsJsonArray();
        if (array.size() > max) throw new IllegalArgumentException("Oversized country list: " + key); return array;
    }
    private static void longs(JsonObject root, String... keys) { for (String key : keys) integer(required(root, key), false); }
    private static void ints(JsonObject root, String... keys) { for (String key : keys) integer(required(root, key), true); }
    private static void integer(JsonElement value, boolean small) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Expected country integer");
        if (small) value.getAsBigDecimal().intValueExact(); else value.getAsBigDecimal().longValueExact();
    }
    private static void flags(JsonObject root, String... keys) {
        for (String key : keys) {
            var value = required(root, key);
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException("Expected country flag");
        }
    }
    private static void strings(JsonObject root, String... keys) { for (String key : keys) string(required(root, key)); }
    private static void string(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("Expected country text");
    }
    private static void uuid(JsonElement value) { string(value); UUID.fromString(value.getAsString()); }
}

package com.huntersandgates.country;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.UUID;

/** Strict typed checkpoint codec: fractional/coerced numbers and absent flags never become defaults. */
public final class CountryCodec {
    public static final int MAX_BYTES = 64 * 1024 * 1024;
    private static final Gson GSON = new GsonBuilder().serializeNulls().disableHtmlEscaping().create();
    private CountryCodec() {}
    public static String write(CountryState state) {
        var root=GSON.toJsonTree(state.save()).getAsJsonObject();
        if(state.countries().stream().anyMatch(c->c.geography()!=null))root.addProperty("geographyPolicy",CountryGeography.CATALOGUE_SHA256);
        return GSON.toJson(root);
    }
    public static CountryState read(String json) {
        if (json == null || json.length() > MAX_BYTES) throw new IllegalArgumentException("Oversized country state");
        try (var input = new JsonReader(new StringReader(json))) {
            var root = readValue(input, 0).getAsJsonObject();
            if (input.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException("Trailing country data");
            longs(root, "seed", "revision", "completedCycle", "workCycle", "responseFloor"); ints(root, "cursor");
            var config=object(root,"config");
            ints(config, "countryCount", "countrySize", "regionalCities");
            // Old checkpoints have neither origin field. Partial/malformed origins never become zero silently.
            boolean implicitOrigin = !config.has("originX") && !config.has("originZ");
            if(implicitOrigin){
                config.addProperty("originX",0);config.addProperty("originZ",0);
            }
            ints(config,"originX","originZ");
            // Schema-one saves predate native settlement sizes. Explicit malformed choices never become legacy.
            if(!config.has("settlementLayout"))config.addProperty("settlementLayout","LEGACY");
            strings(config,"settlementLayout");
            for (var raw : array(root, "countries", 32)) {
                var country = raw.getAsJsonObject(); ints(country, "id"); strings(country, "name", "government", "association");
                ints(object(country, "bounds"), "minX", "minZ", "maxX", "maxZ");
                if(country.has("geography")&&!country.get("geography").isJsonNull()){
                    var geography=object(country,"geography");strings(geography,"code","catalogueSha256");
                    var projection=object(geography,"projection");strings(projection,"mode");
                    if (implicitOrigin || geography.size()!=3 || projection.size()!=2)
                        throw new IllegalArgumentException("Incomplete or unknown geographic metadata");
                    var scale=required(projection,"worldScale");
                    if(!scale.isJsonPrimitive()||!scale.getAsJsonPrimitive().isNumber()||!Double.isFinite(scale.getAsDouble()))throw new IllegalArgumentException("Invalid geographic scale");
                }
                var policy = object(country, "policy"); strings(policy, "border"); flags(policy, "migrationAllowed", "internationalAid");
                for (var value : array(country, "cities", 9)) {
                    var city = value.getAsJsonObject(); ints(city, "id", "x", "z", "radius"); strings(city, "name"); flags(city, "capital");
                }
            }
            boolean geographic=array(root,"countries",32).asList().stream().anyMatch(raw->raw.getAsJsonObject().has("geography")&&!raw.getAsJsonObject().get("geography").isJsonNull());
            if(geographic){
                // Do not silently drop a later writer's geographic fields when
                // the first player enrollment makes this checkpoint dirty.
                if (!java.util.Set.of("seed","config","revision","countries","citizens","relations",
                        "completedCycle","workCycle","cursor","pending","responses","responseFloor",
                        "totals","guildCountries","diplomaticHistory","diplomaticHistoryOverflow",
                        "geographyPolicy").containsAll(root.keySet()))
                    throw new IllegalArgumentException("Unknown geographic state fields");
                exact(config,"countryCount","countrySize","regionalCities","originX","originZ","settlementLayout");
                for (var raw : root.getAsJsonArray("countries")) {
                    var region = raw.getAsJsonObject();
                    exact(region,"id","name","government","association","bounds","cities","policy","geography");
                    exact(object(region,"bounds"),"minX","minZ","maxX","maxZ");
                    exact(object(region,"policy"),"border","migrationAllowed","internationalAid");
                    for (var city : region.getAsJsonArray("cities"))
                        exact(city.getAsJsonObject(),"id","name","x","z","radius","capital");
                }
                strings(root,"geographyPolicy");
                if(!CountryGeography.CATALOGUE_SHA256.equals(root.get("geographyPolicy").getAsString()))throw new IllegalArgumentException("Changed geographic ownership policy");
            }else if(root.has("geographyPolicy"))throw new IllegalArgumentException("Geographic checkpoint lost its actual polygon references");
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
        } catch (IOException | RuntimeException invalid) {
            throw new IllegalArgumentException("Invalid country checkpoint: " + invalid.getMessage(), invalid);
        }
    }
    // Validate keys as they are decoded. A tree parser would silently replace an
    // earlier seed, origin or scale before the existing world binding can see it.
    private static JsonElement readValue(JsonReader input, int depth) throws IOException {
        if (depth > 24) throw new IllegalArgumentException("Country checkpoint nested too deeply");
        return switch (input.peek()) {
            case BEGIN_OBJECT -> {
                var object = new JsonObject();
                input.beginObject();
                while (input.hasNext()) {
                    String key = input.nextName();
                    if (object.has(key)) throw new IllegalArgumentException("Duplicate country checkpoint field");
                    object.add(key, readValue(input, depth + 1));
                }
                input.endObject();
                yield object;
            }
            case BEGIN_ARRAY -> {
                var array = new JsonArray();
                input.beginArray();
                while (input.hasNext()) {
                    if (array.size() >= CountryState.MAX_CITIZENS)
                        throw new IllegalArgumentException("Excessive country list");
                    array.add(readValue(input, depth + 1));
                }
                input.endArray();
                yield array;
            }
            case NUMBER -> {
                String raw = input.nextString();
                if (raw.length() > 64) throw new IllegalArgumentException("Oversized country number");
                var number = new BigDecimal(raw);
                if (Math.abs((long) number.scale()) > 64) throw new IllegalArgumentException("Invalid country exponent");
                yield new JsonPrimitive(number);
            }
            case STRING -> new JsonPrimitive(input.nextString());
            case BOOLEAN -> new JsonPrimitive(input.nextBoolean());
            case NULL -> {
                input.nextNull();
                yield com.google.gson.JsonNull.INSTANCE;
            }
            default -> throw new IllegalArgumentException("Expected country value");
        };
    }

    private static JsonElement required(JsonObject object, String key) {
        if (!object.has(key)) throw new IllegalArgumentException("Missing country field: " + key);
        return object.get(key);
    }
    private static void exact(JsonObject object, String... fields) {
        if (!object.keySet().equals(java.util.Set.of(fields)))
            throw new IllegalArgumentException("Unsupported geographic checkpoint fields");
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

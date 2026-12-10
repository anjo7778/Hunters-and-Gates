package com.huntersandgates.policy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.huntersandgates.monarch.MonarchRules;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;

/** Versioned settings persistence. Network codecs use the same validated immutable records. */
public final class PowerPolicyCodec {
    public static final int MAX_JSON_LENGTH = 262_144;
    private static final int MAX_JSON_DEPTH = 16;
    private static final int MAX_JSON_VALUES = 8192;
    private static final int MAX_NUMBER_LENGTH = 128;
    private PowerPolicyCodec() {}

    public static String write(PowerPolicy policy) {
        var root = new JsonObject();
        boolean extended = !policy.monarchs().equals(MonarchRules.legacy());
        root.addProperty("schema", extended ? 2 : 1);
        if (extended) {
            var monarchs = new JsonObject();
            monarchs.addProperty("mode", policy.monarchs().mode().name());
            monarchs.addProperty("exceptional_awakenings", policy.monarchs().exceptionalAwakenings());
            monarchs.addProperty("candidate_chance_per_million", policy.monarchs().candidateChancePerMillion());
            root.add("monarchs", monarchs);
        }
        var families = new JsonObject();
        policy.families().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(entry -> {
            var rule = entry.getValue();
            var value = new JsonObject();
            value.addProperty("availability", rule.availability().name());
            value.addProperty("rarity", rule.rarity().name());
            value.addProperty("player_weight", rule.playerWeight());
            value.addProperty("npc_weight", rule.npcWeight());
            value.addProperty("npc_opt_in", rule.npcOptIn());
            value.addProperty("reserve_player", rule.reservePlayer());
            if (rule.npcMastery() != null) value.add("npc_mastery", mastery(rule.npcMastery()));
            families.add(entry.getKey(), value);
        });
        root.add("families", families);
        root.add("player_pools", pools(policy.playerPools()));
        root.add("npc_pools", pools(policy.npcPools()));
        root.add("npc_mastery", mastery(policy.npcMastery()));
        var start = new JsonObject();
        start.addProperty("mode", policy.playerStart().mode().name());
        start.addProperty("rarity", policy.playerStart().rarity().name());
        start.addProperty("family", policy.playerStart().familyId());
        root.add("player_start", start);
        return root.toString();
    }

    public static PowerPolicy read(String encoded) {
        if (encoded == null || encoded.length() > MAX_JSON_LENGTH) throw new IllegalArgumentException("Invalid policy size");
        validateJson(encoded);
        var root = JsonParser.parseString(encoded).getAsJsonObject();
        int schema = integer(root, "schema");
        if (schema != 1 && schema != 2) throw new IllegalArgumentException("Unknown policy schema");
        if (schema == 1 && root.has("monarchs")) throw new IllegalArgumentException("Monarch rules require policy schema 2");
        MonarchRules monarchs = MonarchRules.legacy();
        if (schema == 2) {
            var rules = object(root, "monarchs");
            monarchs = new MonarchRules(MonarchRules.Mode.valueOf(text(rules, "mode", 32)),
                    flag(rules, "exceptional_awakenings"),
                    integer(rules, "candidate_chance_per_million", 1_000_000));
        }
        var families = new LinkedHashMap<String, PowerPolicy.FamilyRule>();
        var rules = object(root, "families");
        if (rules.size() > PowerPolicy.MAX_FAMILIES) throw new IllegalArgumentException("Too many family policies");
        for (var entry : rules.entrySet()) {
            var value = entry.getValue().getAsJsonObject();
            families.put(entry.getKey(), new PowerPolicy.FamilyRule(
                    PowerPolicy.Availability.valueOf(text(value, "availability", 32)),
                    PowerPolicy.Rarity.valueOf(text(value, "rarity", 24)),
                    integer(value, "player_weight"), integer(value, "npc_weight"),
                    flag(value, "npc_opt_in"), flag(value, "reserve_player"),
                    value.has("npc_mastery") ? mastery(object(value, "npc_mastery")) : null));
        }
        var start = object(root, "player_start");
        return new PowerPolicy(families, pools(object(root, "player_pools")), pools(object(root, "npc_pools")),
                mastery(object(root, "npc_mastery")), new PowerPolicy.PlayerStart(
                        PowerPolicy.StartMode.valueOf(text(start, "mode", 24)),
                        PowerPolicy.Rarity.valueOf(text(start, "rarity", 24)), text(start, "family", 80)), monarchs);
    }

    /** Gson's tree parser otherwise accepts duplicate names and lenient syntax before validation. */
    private static void validateJson(String encoded) {
        try (var reader = new JsonReader(new StringReader(encoded))) {
            reader.setLenient(false);
            if (reader.peek() != JsonToken.BEGIN_OBJECT) throw new IllegalArgumentException("Policy must be a JSON object");
            validateValue(reader, 0, new int[]{MAX_JSON_VALUES});
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException("Trailing policy JSON data");
        } catch (IOException | IllegalStateException invalid) {
            throw new IllegalArgumentException("Invalid policy JSON", invalid);
        }
    }

    private static void validateValue(JsonReader reader, int depth, int[] remaining) throws IOException {
        if (depth > MAX_JSON_DEPTH || --remaining[0] < 0) throw new IllegalArgumentException("Policy JSON is too complex");
        switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                reader.beginObject();
                var names = new HashSet<String>();
                while (reader.hasNext()) {
                    if (!names.add(reader.nextName())) throw new IllegalArgumentException("Duplicate policy JSON key");
                    validateValue(reader, depth + 1, remaining);
                }
                reader.endObject();
            }
            case BEGIN_ARRAY -> {
                reader.beginArray();
                while (reader.hasNext()) validateValue(reader, depth + 1, remaining);
                reader.endArray();
            }
            case NUMBER -> {
                if (reader.nextString().length() > MAX_NUMBER_LENGTH) throw new IllegalArgumentException("Policy number is too long");
            }
            case STRING -> reader.nextString();
            case BOOLEAN -> reader.nextBoolean();
            case NULL -> reader.nextNull();
            default -> throw new IllegalArgumentException("Invalid policy JSON value");
        }
    }

    private static JsonObject mastery(PowerPolicy.MasteryRule rule) {
        var result = new JsonObject();
        result.addProperty("mode", rule.mode().name()); result.addProperty("cap", rule.cap().name());
        return result;
    }
    private static PowerPolicy.MasteryRule mastery(JsonObject value) {
        return new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.valueOf(text(value, "mode", 24)),
                PowerMastery.valueOf(text(value, "cap", 24)));
    }
    private static JsonObject pools(java.util.Map<PowerPolicy.Rarity, Integer> weights) {
        var result = new JsonObject();
        for (var rarity : PowerPolicy.Rarity.values()) result.addProperty(rarity.name(), weights.get(rarity));
        return result;
    }
    private static java.util.Map<PowerPolicy.Rarity, Integer> pools(JsonObject values) {
        if (values.size() != PowerPolicy.Rarity.values().length) throw new IllegalArgumentException("Invalid rarity pools");
        var result = new EnumMap<PowerPolicy.Rarity, Integer>(PowerPolicy.Rarity.class);
        for (var rarity : PowerPolicy.Rarity.values()) result.put(rarity, integer(values, rarity.name()));
        return result;
    }
    private static JsonObject object(JsonObject value, String key) {
        if (!value.has(key) || !value.get(key).isJsonObject()) throw new IllegalArgumentException("Invalid policy object: " + key);
        return value.getAsJsonObject(key);
    }
    private static String text(JsonObject value, String key, int max) {
        JsonElement item = value.get(key);
        if (item == null || !item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()
                || item.getAsString().length() > max) throw new IllegalArgumentException("Invalid policy text: " + key);
        return item.getAsString();
    }
    private static int integer(JsonObject value, String key) {
        return integer(value, key, PowerPolicy.MAX_WEIGHT);
    }
    private static int integer(JsonObject value, String key, int maximum) {
        JsonElement item = value.get(key);
        if (item == null || !item.isJsonPrimitive() || !item.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Invalid policy number: " + key);
        try {
            var number = new BigDecimal(item.getAsString());
            if (number.signum() < 0 || number.compareTo(BigDecimal.valueOf(maximum)) > 0) {
                throw new IllegalArgumentException("Invalid policy number: " + key);
            }
            return number.intValueExact();
        } catch (NumberFormatException | ArithmeticException invalid) {
            throw new IllegalArgumentException("Invalid policy number: " + key);
        }
    }
    private static boolean flag(JsonObject value, String key) {
        JsonElement item = value.get(key);
        if (item == null || !item.isJsonPrimitive() || !item.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException("Invalid policy flag: " + key);
        return item.getAsBoolean();
    }
}

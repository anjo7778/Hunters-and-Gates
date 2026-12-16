package com.huntersandgates.society.civic;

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

/** Fails closed on future schemas, coerced types, duplicates, unknown fields, excessive depth and oversized collections. */
final class CivicCodec {
    private CivicCodec() {}
    static CivicState read(String json) {
        if (json == null || json.length() > CivicState.MAX_BYTES || json.getBytes(StandardCharsets.UTF_8).length > CivicState.MAX_BYTES)
            throw new IllegalArgumentException("Oversized civic state");
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            reader.setLenient(false);
            JsonObject root = parse(reader, 0, new int[]{2_000_000}).getAsJsonObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException("Trailing civic state");
            int schema = number(required(root, "schema")).intValueExact();
            if (schema == 1) {
                fields(root, "schema", "revision", "crimeIntensity", "laws", "people", "recognitions", "cases", "news", "offices",
                        "memorials", "councils", "events", "eventFloor", "completedCycle", "workCycle", "pending", "cursor", "untrackedPopulation", "underground", "contracts", "directives", "competitions");
            } else if (schema == 2) {
                fields(root, "schema", "revision", "crimeIntensity", "laws", "people", "recognitions", "cases", "news", "offices",
                        "memorials", "councils", "events", "eventFloor", "completedCycle", "workCycle", "pending", "cursor", "untrackedPopulation", "underground", "contracts", "directives", "competitions", "gateRights");
            } else if (schema == 3) {
                fields(root, "schema", "revision", "crimeIntensity", "laws", "people", "recognitions", "cases", "news", "offices",
                        "memorials", "councils", "events", "eventFloor", "completedCycle", "workCycle", "pending", "cursor", "untrackedPopulation", "underground", "contracts", "directives", "competitions", "gateRights", "nationalAwards");
            } else if (schema == 4) {
                fields(root, "schema", "revision", "crimeIntensity", "laws", "people", "recognitions", "cases", "news", "offices",
                        "memorials", "councils", "events", "eventFloor", "completedCycle", "workCycle", "pending", "cursor", "untrackedPopulation", "underground", "contracts", "directives", "competitions", "gateRights", "nationalAwards", "authorityDisclosures");
            } else if (schema == 5) {
                fields(root, "schema", "revision", "crimeIntensity", "laws", "people", "recognitions", "cases", "news", "offices",
                        "memorials", "councils", "events", "eventFloor", "completedCycle", "workCycle", "pending", "cursor", "untrackedPopulation", "underground", "contracts", "directives", "competitions", "gateRights", "nationalAwards", "authorityDisclosures", "soloS");
            } else if (schema == 6) {
                fields(root, "schema", "revision", "crimeIntensity", "laws", "people", "recognitions", "cases", "news", "offices",
                        "memorials", "councils", "events", "eventFloor", "completedCycle", "workCycle", "pending", "cursor", "untrackedPopulation", "underground", "contracts", "directives", "competitions", "gateRights", "nationalAwards", "authorityDisclosures", "soloS", "sDefeats");
            } else throw new IllegalArgumentException("Unsupported civil checkpoint schema");
            ints(root, "schema", "crimeIntensity", "cursor", "untrackedPopulation"); longs(root, "revision", "eventFloor", "completedCycle", "workCycle");
            for (JsonElement raw : array(root, "laws", 32)) {
                JsonObject value = raw.getAsJsonObject(); fields(value, "country", "requireLicense", "recognizeNeutral", "publicUse", "protectProperty", "enforceWarrants");
                ints(value, "country"); flags(value, "requireLicense", "recognizeNeutral", "protectProperty", "enforceWarrants"); strings(value, "publicUse");
            }
            for (JsonElement raw : array(root, "people", CivicState.MAX_PEOPLE)) {
                JsonObject value = raw.getAsJsonObject(); fields(value, "id", "player", "name", "country", "rank", "status", "concealed", "registeredCycle", "evaluatedCycle", "raids", "rescues", "discoveries", "lastObservedCycle");
                uuid(required(value, "id")); ints(value, "country"); flags(value, "player", "concealed"); strings(value, "name", "rank", "status");
                longs(value, "registeredCycle", "evaluatedCycle", "raids", "rescues", "discoveries", "lastObservedCycle");
            }
            for (JsonElement raw : array(root, "recognitions", 992)) {
                JsonObject value = raw.getAsJsonObject(); fields(value, "issuer", "destination", "recognized"); ints(value, "issuer", "destination"); flags(value, "recognized");
            }
            for (JsonElement raw : array(root, "cases", CivicState.MAX_CASES)) {
                JsonObject value = raw.getAsJsonObject(); fields(value, "id", "subject", "country", "offense", "openedCycle", "reviewedCycle", "status", "investigator", "evidence", "warrantUntil");
                uuid(required(value, "id")); uuid(required(value, "subject"));
                if (!required(value, "investigator").isJsonNull()) uuid(value.get("investigator"));
                ints(value, "country"); strings(value, "offense", "status"); longs(value, "openedCycle", "reviewedCycle", "warrantUntil");
                if(schema<5 && "ILLEGAL_GATE_ENTRY".equals(value.get("offense").getAsString()))
                    throw new IllegalArgumentException("New incident in legacy record");
                for (JsonElement item : array(value, "evidence", 16)) {
                    JsonObject evidence = item.getAsJsonObject(); fields(evidence, "witness", "source", "cycle");
                    uuid(required(evidence, "witness")); strings(evidence, "source"); longs(evidence, "cycle");
                }
            }
            for (JsonElement raw : array(root, "news", CivicState.MAX_NEWS)) {
                JsonObject value = raw.getAsJsonObject(); fields(value, "id", "topic", "subject", "country", "cycle", "name", "detail", "anonymous", "verified");
                uuid(required(value, "id")); uuid(required(value, "subject")); strings(value, "topic", "name", "detail");
                ints(value, "country"); longs(value, "cycle"); flags(value, "anonymous", "verified");
            }
            for (JsonElement raw : array(root, "offices", 32 * CivicState.Department.values().length)) {
                JsonObject value = raw.getAsJsonObject(); fields(value, "country", "department", "staff", "lastWorkedCycle", "completedCases");
                ints(value, "country"); strings(value, "department"); longs(value, "lastWorkedCycle", "completedCases");
                for (JsonElement id : array(value, "staff", 4)) uuid(id);
            }
            for (JsonElement raw : array(root, "memorials", CivicState.MAX_PEOPLE)) {
                JsonObject value = raw.getAsJsonObject(); fields(value, "subject", "name", "country", "cycle", "rescues", "raids");
                uuid(required(value, "subject")); strings(value, "name"); ints(value, "country"); longs(value, "cycle", "rescues", "raids");
            }
            for (JsonElement raw : array(root, "councils", 32)) {
                JsonObject value = raw.getAsJsonObject(); fields(value, "country", "members", "electedCycle"); ints(value, "country"); longs(value, "electedCycle");
                for (JsonElement id : array(value, "members", 5)) uuid(id);
            }
            for (JsonElement raw : array(root, "events", CivicState.MAX_EVENTS)) {
                JsonObject value = raw.getAsJsonObject(); fields(value, "id", "cycle"); uuid(required(value, "id")); longs(value, "cycle");
            }
            for (JsonElement id : array(root, "pending", CivicState.MAX_PEOPLE)) uuid(id);
            JsonObject underground = required(root,"underground").getAsJsonObject();
            fields(underground,"cells","transfers","dossiers","transferFloor","dossierFloor");
            longs(underground,"transferFloor","dossierFloor");
            for (JsonElement raw : array(underground,"cells",CivicCrimeState.MAX_CELLS)) {
                JsonObject value = raw.getAsJsonObject();
                fields(value,"id","country","city","purpose","members","formedCycle","lastAttemptCycle","thefts","trades","studies");
                uuid(required(value,"id")); ints(value,"country","city"); strings(value,"purpose");
                longs(value,"formedCycle","lastAttemptCycle","thefts","trades","studies");
                for (JsonElement id : array(value,"members",4)) uuid(id);
            }
            for (JsonElement raw : array(underground,"transfers",CivicCrimeState.MAX_TRANSFERS)) {
                JsonObject value = raw.getAsJsonObject(); fields(value,"id","cell","kind","from","to","item","witness","amount","cycle");
                for (String key : new String[]{"id","cell","from","to"}) uuid(required(value,key));
                for (String key : new String[]{"item","witness"}) if (!required(value,key).isJsonNull()) uuid(value.get(key));
                strings(value,"kind"); longs(value,"amount","cycle");
            }
            for (JsonElement raw : array(underground,"dossiers",CivicCrimeState.MAX_DOSSIERS)) {
                JsonObject value = raw.getAsJsonObject(); fields(value,"id","customer","broker","subject","cycle","fee","text");
                for (String key : new String[]{"id","customer","broker","subject"}) uuid(required(value,key));
                longs(value,"cycle","fee"); strings(value,"text");
            }
            JsonObject contracts = required(root,"contracts").getAsJsonObject();
            fields(contracts,"bounties","bribes","bountyFloor","bribeFloor"); longs(contracts,"bountyFloor","bribeFloor");
            for (JsonElement raw : array(contracts,"bounties",CivicContractsState.MAX_BOUNTIES)) {
                JsonObject value = raw.getAsJsonObject(); fields(value,"id","sponsor","caseId","amount","createdCycle","status","recipient","settledCycle");
                for (String key : new String[]{"id","sponsor","caseId"}) uuid(required(value,key));
                if (!required(value,"recipient").isJsonNull()) uuid(value.get("recipient"));
                longs(value,"amount","createdCycle","settledCycle"); strings(value,"status");
            }
            for (JsonElement raw : array(contracts,"bribes",CivicContractsState.MAX_BRIBES)) {
                JsonObject value = raw.getAsJsonObject(); fields(value,"id","payer","official","caseId","amount","cycle","witnesses","exposed");
                for (String key : new String[]{"id","payer","official","caseId"}) uuid(required(value,key));
                longs(value,"amount","cycle"); flags(value,"exposed");
                for (JsonElement witness : array(value,"witnesses",8)) uuid(witness);
            }
            for (JsonElement raw : array(root,"directives",32)) {
                JsonObject value = raw.getAsJsonObject(); fields(value,"country","cycle","caseId","voters");
                ints(value,"country"); longs(value,"cycle"); uuid(required(value,"caseId"));
                for (JsonElement voter : array(value,"voters",5)) uuid(voter);
            }
            JsonObject competitions=required(root,"competitions").getAsJsonObject();fields(competitions,"enabled","challenges","winners","replayFloor");
            flags(competitions,"enabled");longs(competitions,"replayFloor");
            for(JsonElement raw:array(competitions,"challenges",CivicCompetitionState.MAX_CHALLENGES)){
                JsonObject value=raw.getAsJsonObject();fields(value,"id","first","second","country","openedCycle","endsCycle","firstRaids","firstWins","secondRaids","secondWins","status","firstClears","secondClears","winner","closedCycle");
                for(String key:new String[]{"id","first","second"})uuid(required(value,key));if(!required(value,"winner").isJsonNull())uuid(value.get("winner"));
                ints(value,"country");strings(value,"status");longs(value,"openedCycle","endsCycle","firstRaids","firstWins","secondRaids","secondWins","firstClears","secondClears","closedCycle");
            }
            for(JsonElement raw:array(competitions,"winners",CivicState.MAX_PEOPLE)){
                JsonObject value=raw.getAsJsonObject();fields(value,"id","wins");uuid(required(value,"id"));longs(value,"wins");
            }
            if (schema == 1) {
                // Only the exact legacy shape is eligible. It gains no grants,
                // restrictions or native ownership when read by the new version.
                JsonObject rights = new JsonObject();
                rights.add("rules", new JsonArray()); rights.add("grants", new JsonArray());
                root.add("gateRights", rights); root.addProperty("schema", 2);
            } else validateGateRights(required(root, "gateRights").getAsJsonObject());
            if (schema < 3) {
                root.add("nationalAwards",new JsonArray()); root.addProperty("schema",3);
            } else for (JsonElement raw : array(root,"nationalAwards",CivicState.MAX_PEOPLE)) {
                JsonObject value = raw.getAsJsonObject();
                fields(value,"hunter","country","cycle","rank","clears","rescues","voters");
                uuid(required(value,"hunter")); ints(value,"country"); strings(value,"rank");
                longs(value,"cycle","clears","rescues");
                for (JsonElement voter : array(value,"voters",5)) uuid(voter);
            }
            if (schema < 4) {
                root.add("authorityDisclosures", new JsonArray()); root.addProperty("schema", 4);
            } else for (JsonElement raw : array(root, "authorityDisclosures", CivicState.MAX_AUTHORITY_DISCLOSURES)) {
                JsonObject value = raw.getAsJsonObject();
                fields(value, "event", "subject", "cycle");
                uuid(required(value, "event")); uuid(required(value, "subject")); longs(value, "cycle");
            }
            if (schema < 5) {
                // Aggregate raid counts do not establish a solo S clear.
                root.add("soloS", new JsonArray());
                root.addProperty("schema", 5);
            } else for (JsonElement raw : array(root, "soloS", CivicState.MAX_PEOPLE)) {
                JsonObject value = raw.getAsJsonObject();
                fields(value, "hunter", "raids");
                uuid(required(value, "hunter"));
                for (JsonElement raid : array(value, "raids", SoloSClearance.PERMANENT_AT)) uuid(raid);
            }
            if (schema < 6) {
                root.add("sDefeats", new JsonArray());
                root.addProperty("schema",6);
            } else for (JsonElement raw : array(root, "sDefeats", CivicState.MAX_PEOPLE)) {
                JsonObject value=raw.getAsJsonObject();
                fields(value,"hunter","incident","creature","episode");
                for (String key : java.util.List.of("hunter","incident","creature")) uuid(required(value,key));
                ints(value,"episode");
            }
            return CivicState.restore(CivicState.JSON.fromJson(root, CivicState.Saved.class));
        } catch (Exception invalid) {
            throw new IllegalArgumentException("Invalid civil checkpoint: " + invalid.getMessage(), invalid);
        }
    }
    private static void validateGateRights(JsonObject rights) {
        fields(rights, "rules", "grants");
        for (JsonElement raw : array(rights, "rules", GateRightsState.MAX_RULES)) {
            JsonObject value = raw.getAsJsonObject(); fields(value, "key", "country", "restriction", "mandate", "issuedCycle");
            gateKey(required(value, "key")); ints(value, "country"); strings(value, "restriction");
            uuid(required(value, "mandate")); longs(value, "issuedCycle");
        }
        for (JsonElement raw : array(rights, "grants", GateRightsState.MAX_GRANTS)) {
            JsonObject value = raw.getAsJsonObject();
            fields(value, "key", "recipient", "mode", "authority", "issuerUUID", "ownership", "country", "mandate", "issuedCycle", "expiresCycle");
            gateKey(required(value, "key")); uuid(required(value, "recipient")); uuid(required(value, "issuerUUID"));
            strings(value, "mode", "authority"); ints(value, "country"); longs(value, "issuedCycle", "expiresCycle");
            if (!required(value, "mandate").isJsonNull()) uuid(value.get("mandate"));
            if (!required(value, "ownership").isJsonNull()) {
                JsonObject ownership = value.getAsJsonObject("ownership"); fields(ownership, "guildId", "masterId", "claimedAtTick");
                uuid(required(ownership, "guildId")); uuid(required(ownership, "masterId")); longs(ownership, "claimedAtTick");
            }
        }
    }
    private static void gateKey(JsonElement raw) {
        JsonObject key = raw.getAsJsonObject(); fields(key, "gateId", "dimension");
        uuid(required(key, "gateId")); strings(key, "dimension");
    }
    private static JsonElement parse(JsonReader input, int depth, int[] budget) throws Exception {
        if (depth > 12 || --budget[0] < 0) throw new IllegalArgumentException("Civil checkpoint exceeds structural limits");
        return switch (input.peek()) {
            case BEGIN_OBJECT -> {
                JsonObject object = new JsonObject(); input.beginObject();
                while (input.hasNext()) {
                    String name = input.nextName();
                    if (name.length() > 64 || object.has(name)) throw new IllegalArgumentException("Duplicate or invalid civil key");
                    object.add(name, parse(input, depth + 1, budget));
                }
                input.endObject(); yield object;
            }
            case BEGIN_ARRAY -> {
                JsonArray array = new JsonArray(); input.beginArray();
                while (input.hasNext()) { if (array.size() >= CivicState.MAX_PEOPLE) throw new IllegalArgumentException("Excessive civic list"); array.add(parse(input, depth + 1, budget)); }
                input.endArray(); yield array;
            }
            case STRING -> { String value = input.nextString(); if (value.length() > 160) throw new IllegalArgumentException("Oversized civil text"); yield new JsonPrimitive(value); }
            case NUMBER -> {
                String raw = input.nextString(); if (raw.length() > 64) throw new IllegalArgumentException("Oversized civil number");
                BigDecimal number = new BigDecimal(raw); if (Math.abs((long) number.scale()) > 64) throw new IllegalArgumentException("Invalid civil exponent");
                yield new JsonPrimitive(number);
            }
            case BOOLEAN -> new JsonPrimitive(input.nextBoolean());
            case NULL -> { input.nextNull(); yield JsonNull.INSTANCE; }
            default -> throw new IllegalArgumentException("Invalid civil JSON token");
        };
    }
    private static JsonElement required(JsonObject value, String key) {
        if (!value.has(key)) throw new IllegalArgumentException("Missing civil field " + key); return value.get(key);
    }
    private static void fields(JsonObject object, String... keys) {
        if (!object.keySet().equals(Set.of(keys))) throw new IllegalArgumentException("Missing or unknown civil field");
    }
    private static JsonArray array(JsonObject value, String key, int limit) {
        JsonArray array = required(value, key).getAsJsonArray(); if (array.size() > limit) throw new IllegalArgumentException("Oversized civil list " + key); return array;
    }
    private static void ints(JsonObject value, String... keys) { for (String key : keys) number(required(value, key)).intValueExact(); }
    private static void longs(JsonObject value, String... keys) { for (String key : keys) number(required(value, key)).longValueExact(); }
    private static BigDecimal number(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Expected civil integer"); return value.getAsBigDecimal();
    }
    private static void flags(JsonObject value, String... keys) { for (String key : keys) {
        JsonElement field = required(value, key); if (!field.isJsonPrimitive() || !field.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException("Expected civil flag");
    } }
    private static void strings(JsonObject value, String... keys) { for (String key : keys) string(required(value, key)); }
    private static String string(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("Expected civil text"); return value.getAsString();
    }
    private static void uuid(JsonElement value) { String raw = string(value); if (raw.length() != 36 || !UUID.fromString(raw).toString().equals(raw)) throw new IllegalArgumentException("Invalid civil UUID"); }
}

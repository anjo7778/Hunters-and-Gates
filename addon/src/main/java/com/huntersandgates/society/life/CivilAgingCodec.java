package com.huntersandgates.society.life;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.huntersandgates.evolution.time.CalendarPhase;
import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import java.math.BigInteger;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Strict adopted schema. Any error reaches the original raw SocietyServices quarantine. */
final class CivilAgingCodec {
    private CivilAgingCodec() {}
    static JsonObject write(CivilAgingState state) {
        JsonObject root = new JsonObject(); root.addProperty("schema", 1); root.addProperty("adoption", state.adoption.toString());
        root.add("adopted_at", observation(state.adoptedAt)); root.add("checkpoint", observation(state.checkpoint));
        root.add("accepted_days", fraction(state.days)); root.addProperty("enabled", state.enabled);
        root.addProperty("carry_denominator", state.carryDenominator.toString());
        root.addProperty("continuous", state.continuous); root.addProperty("exhausted", state.exhausted);
        root.addProperty("status", state.status.name());
        if (state.lastExclusion != null) root.addProperty("last_exclusion", state.lastExclusion.name());
        root.addProperty("excluded_intervals", state.excludedIntervals); root.addProperty("excluded_native_ticks", state.excludedNativeTicks);
        root.addProperty("greatest_game_time", state.greatestGameTime);
        JsonArray ages = new JsonArray();
        for (var age : state.ages.values()) {
            JsonObject row = new JsonObject(); row.addProperty("id", age.id.toString()); row.addProperty("origin", age.origin.name());
            row.addProperty("source_cycle", age.sourceCycle); row.add("initial_years", fraction(age.initialYears));
            row.add("start_days", fraction(age.startDays)); row.addProperty("known", age.known); row.addProperty("legacy_capped", age.legacyCapped);
            row.add("dead_days", fraction(age.deadDays)); if (age.frozenAt != null) row.add("frozen_at", fraction(age.frozenAt));
            row.addProperty("last_status_cycle", age.lastStatusCycle); ages.add(row);
        }
        root.add("ages", ages);
        JsonArray witnesses = new JsonArray();
        state.witnesses.forEach((key, value) -> {
            JsonObject row = new JsonObject(); row.addProperty("role", key.role().name()); row.add("proof", proof(value)); witnesses.add(row);
        });
        root.add("witnesses", witnesses); return root;
    }
    static CivilAgingState read(JsonObject root) {
        keys(root, Set.of("schema", "adoption", "adopted_at", "checkpoint", "accepted_days", "carry_denominator", "enabled", "continuous", "exhausted",
                "status", "excluded_intervals", "excluded_native_ticks", "greatest_game_time", "ages", "witnesses"), Set.of("last_exclusion"));
        number(root, "schema", 1, 1);
        CivilAgingState state = new CivilAgingState(uuid(root, "adoption"), observation(object(root, "adopted_at")));
        state.checkpoint = observation(object(root, "checkpoint")); state.days = fraction(object(root, "accepted_days"));
        state.carryDenominator = integerString(root, "carry_denominator", CivilAgingState.MAX_CARRY_BITS);
        state.enabled = bool(root, "enabled"); state.continuous = bool(root, "continuous"); state.exhausted = bool(root, "exhausted");
        state.status = CivilAgingState.Status.valueOf(string(root, "status", 32));
        state.lastExclusion = root.has("last_exclusion") ? CivilAgingState.Status.valueOf(string(root, "last_exclusion", 32)) : null;
        state.excludedIntervals = number(root, "excluded_intervals", 0, Long.MAX_VALUE);
        state.excludedNativeTicks = number(root, "excluded_native_ticks", 0, Long.MAX_VALUE);
        state.greatestGameTime = number(root, "greatest_game_time", Math.max(state.adoptedAt.gameTime(), state.checkpoint.gameTime()), Long.MAX_VALUE);
        if (state.carryDenominator.signum() <= 0 || !state.hasCarry(state.days) || state.days.compareTo(CivilAgingState.MAX_DAYS) > 0
                || state.checkpoint.nativeCycle() < state.adoptedAt.nativeCycle()
                || state.exhausted != (state.status == CivilAgingState.Status.NUMERIC_LIMIT)
                || state.exhausted && state.continuous
                || state.status == CivilAgingState.Status.DISABLED && state.enabled
                || state.lastExclusion == CivilAgingState.Status.ADOPTED || state.lastExclusion == CivilAgingState.Status.ADVANCING
                || (state.excludedIntervals == 0) != (state.lastExclusion == null))
            throw new IllegalArgumentException("Invalid civil chronology checkpoint");
        for (JsonElement item : array(root, "ages", CivilAgingState.MAX_IDENTITIES)) {
            JsonObject row = item.getAsJsonObject();
            keys(row, Set.of("id", "origin", "source_cycle", "initial_years", "start_days", "known", "legacy_capped", "dead_days", "last_status_cycle"), Set.of("frozen_at"));
            UUID id = uuid(row, "id"); var origin = CivilAgingState.Origin.valueOf(string(row, "origin", 32));
            long cycle = number(row, "source_cycle", state.adoptedAt.nativeCycle(), Long.MAX_VALUE);
            CivilAgeFraction years = fraction(object(row, "initial_years")), start = fraction(object(row, "start_days"));
            var age = new CivilAgingState.Age(id, origin, cycle, years, start, bool(row, "known"), bool(row, "legacy_capped"), false);
            age.deadDays = fraction(object(row, "dead_days")); age.frozenAt = row.has("frozen_at") ? fraction(object(row, "frozen_at")) : null;
            age.lastStatusCycle = number(row, "last_status_cycle", cycle, Long.MAX_VALUE);
            CivilAgeFraction until = age.frozenAt == null ? state.days : age.frozenAt;
            boolean legacy = origin == CivilAgingState.Origin.LEGACY_PERSON || origin == CivilAgingState.Origin.LEGACY_DEPENDENT;
            if (years.compareTo(CivilAgeFraction.of(100)) > 0 || !state.hasCarry(start) || !state.hasCarry(age.deadDays)
                    || age.frozenAt != null && !state.hasCarry(age.frozenAt)
                    || start.compareTo(state.days) > 0 || until.compareTo(start) < 0
                    || until.compareTo(state.days) > 0 || age.deadDays.compareTo(until.subtract(start)) > 0
                    || !age.known && !years.equals(CivilAgeFraction.ZERO)
                    || age.legacyCapped && (!legacy || !age.known || !years.equals(CivilAgeFraction.of(100)))
                    || legacy && (!start.equals(CivilAgeFraction.ZERO) || cycle != state.adoptedAt.nativeCycle())
                    || (origin == CivilAgingState.Origin.LEGACY_DEPENDENT || origin == CivilAgingState.Origin.NEW_DEPENDENT) && !age.known
                    || origin == CivilAgingState.Origin.NEW_DEPENDENT && !years.equals(CivilAgeFraction.ZERO))
                throw new IllegalArgumentException("Invalid original civil age record");
            if (state.ages.put(id, age) != null) throw new IllegalArgumentException("Duplicate original civil identity");
            state.exactYears(id).floor();
        }
        for (JsonElement item : array(root, "witnesses", FamilyState.MAX_DEPENDENTS * CivilAgingState.WitnessRole.values().length)) {
            JsonObject row = item.getAsJsonObject(); keys(row, Set.of("role", "proof"), Set.of());
            var role = CivilAgingState.WitnessRole.valueOf(string(row, "role", 32));
            var proof = proof(object(row, "proof")); var key = new CivilAgingState.WitnessKey(proof.dependent(), role);
            if (!state.ages.containsKey(proof.dependent()) || state.witnesses.put(key, proof) != null)
                throw new IllegalArgumentException("Unknown or duplicate original family witness");
            state.validateProof(proof, role, proof.event(), proof.subject(), proof.dependent(), proof.firstParent(), proof.secondParent(), proof.nativeCycle());
        }
        return state;
    }
    static JsonObject observation(CivilAgingState.Observation point) {
        JsonObject row = new JsonObject(); row.addProperty("epoch", point.epoch().toString()); row.addProperty("settings_revision", point.settingsRevision());
        JsonObject settings = new JsonObject(); settings.addProperty("daylight", point.settings().daylightMinutes());
        settings.addProperty("night", point.settings().nightMinutes()); settings.addProperty("sunrise", point.settings().sunriseMinutes());
        settings.addProperty("sunset", point.settings().sunsetMinutes()); row.add("settings", settings);
        JsonObject position = new JsonObject(); position.addProperty("solar_day", point.position().solarDay()); position.addProperty("phase", point.position().phase().name());
        position.addProperty("numerator", point.position().numerator().toString()); position.addProperty("denominator", point.position().denominator().toString());
        row.add("position", position); row.addProperty("game_time", point.gameTime()); row.addProperty("native_cycle", point.nativeCycle()); return row;
    }
    static CivilAgingState.Observation observation(JsonObject row) {
        keys(row, Set.of("epoch", "settings_revision", "settings", "position", "game_time", "native_cycle"), Set.of());
        JsonObject s = object(row, "settings"); keys(s, Set.of("daylight", "night", "sunrise", "sunset"), Set.of());
        var settings = new LivingTimeSettings(true, (int) number(s, "daylight", 1, 10_080), (int) number(s, "night", 1, 10_080),
                (int) number(s, "sunrise", 1, 10_080), (int) number(s, "sunset", 1, 10_080));
        JsonObject p = object(row, "position"); keys(p, Set.of("solar_day", "phase", "numerator", "denominator"), Set.of());
        BigInteger n = integerString(p, "numerator", 256), d = integerString(p, "denominator", 256);
        var position = new CalendarPosition(number(p, "solar_day", 0, CalendarPosition.MAX_SOLAR_DAY), CalendarPhase.valueOf(string(p, "phase", 16)), n, d);
        if (!position.numerator().equals(n) || !position.denominator().equals(d)) throw new IllegalArgumentException("Noncanonical civil clock fraction");
        return new CivilAgingState.Observation(uuid(row, "epoch"), number(row, "settings_revision", 0, Long.MAX_VALUE), settings,
                position, number(row, "game_time", 0, Long.MAX_VALUE), number(row, "native_cycle", 0, Long.MAX_VALUE));
    }
    static JsonObject proof(CivilAgingState.Proof value) {
        JsonObject row = new JsonObject(); row.addProperty("schema", 1); row.addProperty("event", value.event().name());
        row.addProperty("adoption", value.adoption().toString()); row.addProperty("subject", value.subject().toString());
        row.addProperty("dependent", value.dependent().toString()); row.addProperty("first_parent", value.firstParent().toString());
        row.addProperty("second_parent", value.secondParent().toString()); row.addProperty("native_cycle", value.nativeCycle());
        row.add("progress_days", fraction(value.progressDays())); row.add("dead_days", fraction(value.deadDays())); row.add("clock", observation(value.clock())); return row;
    }
    static CivilAgingState.Proof proof(JsonObject row) {
        keys(row, Set.of("schema", "event", "adoption", "subject", "dependent", "first_parent", "second_parent", "native_cycle", "progress_days", "dead_days", "clock"), Set.of());
        number(row, "schema", 1, 1);
        return new CivilAgingState.Proof(CivilAgingState.Event.valueOf(string(row, "event", 32)), uuid(row, "adoption"), uuid(row, "subject"),
                uuid(row, "dependent"), uuid(row, "first_parent"), uuid(row, "second_parent"), number(row, "native_cycle", 0, Long.MAX_VALUE),
                fraction(object(row, "progress_days")), fraction(object(row, "dead_days")), observation(object(row, "clock")));
    }
    static JsonObject fraction(CivilAgeFraction value) {
        JsonObject row = new JsonObject(); row.addProperty("numerator", value.numerator().toString()); row.addProperty("denominator", value.denominator().toString()); return row;
    }
    static CivilAgeFraction fraction(JsonObject row) {
        keys(row, Set.of("numerator", "denominator"), Set.of());
        BigInteger n = integerString(row, "numerator", CivilAgeFraction.NUMERATOR_BITS), d = integerString(row, "denominator", CivilAgeFraction.DENOMINATOR_BITS);
        var value = new CivilAgeFraction(n, d);
        if (!value.numerator().equals(n) || !value.denominator().equals(d)) throw new IllegalArgumentException("Noncanonical civil age fraction");
        return value;
    }
    private static BigInteger integerString(JsonObject row, String key, int bits) {
        String text = string(row, key, (int) Math.ceil(bits * 0.302) + 1);
        if (!text.matches("0|[1-9][0-9]*")) throw new IllegalArgumentException("Invalid exact civil age integer");
        BigInteger value = new BigInteger(text); if (value.bitLength() > bits) throw new IllegalArgumentException("Civil age integer out of range"); return value;
    }
    static void keys(JsonObject row, Set<String> required, Set<String> optional) {
        Set<String> allowed = new HashSet<>(required); allowed.addAll(optional);
        if (!row.keySet().containsAll(required) || !allowed.containsAll(row.keySet())) throw new IllegalArgumentException("Missing or unknown civil chronology fields");
    }
    static JsonObject object(JsonObject row, String key) {
        JsonElement value = row.get(key); if (value == null || !value.isJsonObject()) throw new IllegalArgumentException("Missing civil chronology object"); return value.getAsJsonObject();
    }
    static JsonArray array(JsonObject row, String key, int limit) {
        JsonElement value = row.get(key); if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() > limit) throw new IllegalArgumentException("Invalid civil chronology array"); return value.getAsJsonArray();
    }
    static long number(JsonObject row, String key, long min, long max) {
        JsonElement value = row.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Invalid civil chronology number");
        long number; try { number = value.getAsBigDecimal().longValueExact(); } catch (ArithmeticException invalid) { throw new IllegalArgumentException("Invalid civil chronology integer", invalid); }
        if (number < min || number > max) throw new IllegalArgumentException("Civil chronology integer out of range"); return number;
    }
    static boolean bool(JsonObject row, String key) {
        JsonElement value = row.get(key); if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException("Invalid civil chronology flag"); return value.getAsBoolean();
    }
    static String string(JsonObject row, String key, int max) {
        JsonElement value = row.get(key); if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("Invalid civil chronology text");
        String text = value.getAsString(); if (text.length() > max) throw new IllegalArgumentException("Civil chronology text too long"); return text;
    }
    static UUID uuid(JsonObject row, String key) {
        String value = string(row, key, 36); UUID id = UUID.fromString(value);
        if (!id.toString().equals(value)) throw new IllegalArgumentException("Noncanonical civil identity"); return id;
    }
}

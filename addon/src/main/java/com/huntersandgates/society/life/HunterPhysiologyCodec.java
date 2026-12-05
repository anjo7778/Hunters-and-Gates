package com.huntersandgates.society.life;

import com.google.gson.JsonObject;
import java.util.Set;
import com.huntersandgates.evolution.time.LivingTimeSettings;

/** Strict optional schema; malformed data reaches the existing whole-services raw quarantine. */
final class HunterPhysiologyCodec {
    private HunterPhysiologyCodec() {}

    static JsonObject writePolicy(HunterPhysiologyState.Policy policy) {
        JsonObject row = new JsonObject(); row.addProperty("schema", 1);
        row.addProperty("adoption", policy.adoption().toString()); row.addProperty("civil_adoption", policy.civilAdoption().toString());
        row.add("adopted_at", CivilAgingCodec.observation(policy.adoptedAt()));
        row.addProperty("adopted_cycle", policy.adoptedCycle()); row.addProperty("enabled", policy.enabled()); return row;
    }
    static HunterPhysiologyState.Policy readPolicy(JsonObject row) {
        CivilAgingCodec.keys(row, Set.of("schema", "adoption", "civil_adoption", "adopted_at", "adopted_cycle", "enabled"), Set.of());
        CivilAgingCodec.number(row, "schema", 1, 1);
        return new HunterPhysiologyState.Policy(CivilAgingCodec.uuid(row, "adoption"), CivilAgingCodec.uuid(row, "civil_adoption"),
                CivilAgingCodec.observation(CivilAgingCodec.object(row, "adopted_at")),
                CivilAgingCodec.number(row, "adopted_cycle", 0, Long.MAX_VALUE), CivilAgingCodec.bool(row, "enabled"));
    }
    static JsonObject write(HunterPhysiologyState value) {
        JsonObject row = new JsonObject(); row.addProperty("schema", 1);
        row.addProperty("hunter", value.hunter().toString()); row.addProperty("adoption", value.adoption().toString());
        row.addProperty("civil_adoption", value.civilAdoption().toString());
        row.add("adopted_years", CivilAgingCodec.fraction(value.adoptedYears()));
        row.add("observed_years", CivilAgingCodec.fraction(value.observedYears()));
        row.add("wear_years", CivilAgingCodec.fraction(value.wearYears()));
        row.add("checkpoint", clock(value.checkpoint()));
        row.addProperty("adopted_cycle", value.adoptedCycle()); row.addProperty("observed_cycle", value.observedCycle());
        row.addProperty("availability", value.availability().name()); row.addProperty("continuous", value.continuous()); return row;
    }
    static HunterPhysiologyState read(JsonObject row) {
        CivilAgingCodec.keys(row, Set.of("schema", "hunter", "adoption", "civil_adoption", "adopted_years", "observed_years",
                "wear_years", "checkpoint", "adopted_cycle", "observed_cycle", "availability", "continuous"), Set.of());
        CivilAgingCodec.number(row, "schema", 1, 1);
        return new HunterPhysiologyState(CivilAgingCodec.uuid(row, "hunter"), CivilAgingCodec.uuid(row, "adoption"),
                CivilAgingCodec.uuid(row, "civil_adoption"), CivilAgingCodec.fraction(CivilAgingCodec.object(row, "adopted_years")),
                CivilAgingCodec.fraction(CivilAgingCodec.object(row, "observed_years")),
                CivilAgingCodec.fraction(CivilAgingCodec.object(row, "wear_years")),
                clock(CivilAgingCodec.object(row, "checkpoint")),
                CivilAgingCodec.number(row, "adopted_cycle", 0, Long.MAX_VALUE),
                CivilAgingCodec.number(row, "observed_cycle", 0, Long.MAX_VALUE),
                HunterPhysiologyState.Availability.valueOf(CivilAgingCodec.string(row, "availability", 32)),
                CivilAgingCodec.bool(row, "continuous"));
    }
    private static JsonObject clock(HunterPhysiologyState.Clock value) {
        JsonObject row = new JsonObject(); row.addProperty("epoch", value.epoch().toString());
        row.addProperty("settings_revision", value.settingsRevision());
        JsonObject settings = new JsonObject(); settings.addProperty("daylight", value.settings().daylightMinutes());
        settings.addProperty("night", value.settings().nightMinutes()); settings.addProperty("sunrise", value.settings().sunriseMinutes());
        settings.addProperty("sunset", value.settings().sunsetMinutes()); row.add("settings", settings);
        row.addProperty("game_time", value.gameTime()); row.addProperty("native_cycle", value.nativeCycle()); return row;
    }
    private static HunterPhysiologyState.Clock clock(JsonObject row) {
        CivilAgingCodec.keys(row, Set.of("epoch", "settings_revision", "settings", "game_time", "native_cycle"), Set.of());
        JsonObject settings = CivilAgingCodec.object(row, "settings");
        CivilAgingCodec.keys(settings, Set.of("daylight", "night", "sunrise", "sunset"), Set.of());
        var value = new LivingTimeSettings(true, (int) CivilAgingCodec.number(settings, "daylight", 1, 10_080),
                (int) CivilAgingCodec.number(settings, "night", 1, 10_080),
                (int) CivilAgingCodec.number(settings, "sunrise", 1, 10_080),
                (int) CivilAgingCodec.number(settings, "sunset", 1, 10_080));
        return new HunterPhysiologyState.Clock(CivilAgingCodec.uuid(row, "epoch"),
                CivilAgingCodec.number(row, "settings_revision", 0, Long.MAX_VALUE), value,
                CivilAgingCodec.number(row, "game_time", 0, Long.MAX_VALUE),
                CivilAgingCodec.number(row, "native_cycle", 0, Long.MAX_VALUE));
    }
}

package com.huntersandgates.society.life;

import com.google.gson.JsonObject;
import java.util.Set;

/** Prospective receipts supplement the original dependent's immutable native-cycle history. */
final class CivilFamilyHistory {
    final boolean legacy;
    final long baselineAge;
    final int legacyObservedAge;
    final long completedAwakening, completedSlumber;
    long observedAge, observedBirthdayCycle = -1;
    CivilAgingState.Proof firstBirthParent, secondBirthParent, awakening, slumber, lastBirthday, adulthood;

    CivilFamilyHistory(boolean legacy, long baselineAge, int legacyObservedAge, long awakening, long slumber) {
        this.legacy = legacy; this.baselineAge = baselineAge; this.legacyObservedAge = legacyObservedAge;
        completedAwakening = awakening; completedSlumber = slumber; observedAge = baselineAge;
    }
    JsonObject write() {
        JsonObject row = new JsonObject(); row.addProperty("schema", 1); row.addProperty("legacy", legacy);
        row.addProperty("baseline_age", baselineAge); row.addProperty("legacy_observed_age", legacyObservedAge);
        row.addProperty("completed_awakening", completedAwakening); row.addProperty("completed_slumber", completedSlumber);
        row.addProperty("observed_age", observedAge); row.addProperty("observed_birthday_cycle", observedBirthdayCycle);
        put(row, "first_birth_parent", firstBirthParent); put(row, "second_birth_parent", secondBirthParent);
        put(row, "awakening", awakening); put(row, "slumber", slumber);
        put(row, "last_birthday", lastBirthday); put(row, "adulthood", adulthood); return row;
    }
    static CivilFamilyHistory read(JsonObject row) {
        CivilAgingCodec.keys(row, Set.of("schema", "legacy", "baseline_age", "legacy_observed_age", "completed_awakening", "completed_slumber", "observed_age", "observed_birthday_cycle"),
                Set.of("first_birth_parent", "second_birth_parent", "awakening", "slumber", "last_birthday", "adulthood"));
        CivilAgingCodec.number(row, "schema", 1, 1);
        var history = new CivilFamilyHistory(CivilAgingCodec.bool(row, "legacy"), CivilAgingCodec.number(row, "baseline_age", 0, 100),
                (int) CivilAgingCodec.number(row, "legacy_observed_age", 0, 100),
                CivilAgingCodec.number(row, "completed_awakening", -1, Long.MAX_VALUE), CivilAgingCodec.number(row, "completed_slumber", -1, Long.MAX_VALUE));
        history.observedAge = CivilAgingCodec.number(row, "observed_age", history.baselineAge, Long.MAX_VALUE);
        history.observedBirthdayCycle = CivilAgingCodec.number(row, "observed_birthday_cycle", -1, Long.MAX_VALUE);
        history.firstBirthParent = get(row, "first_birth_parent"); history.secondBirthParent = get(row, "second_birth_parent");
        history.awakening = get(row, "awakening"); history.slumber = get(row, "slumber");
        history.lastBirthday = get(row, "last_birthday"); history.adulthood = get(row, "adulthood");
        if (!history.legacy && (history.baselineAge != 0 || history.legacyObservedAge != 0 || history.completedAwakening != -1 || history.completedSlumber != -1)
                || history.legacyObservedAge > history.baselineAge
                || history.legacy && (history.firstBirthParent != null || history.secondBirthParent != null)
                || !history.legacy && (history.firstBirthParent == null || history.secondBirthParent == null)
                || (history.observedAge == history.baselineAge) != (history.lastBirthday == null)
                || (history.lastBirthday == null) != (history.observedBirthdayCycle == -1)
                || (history.baselineAge < 18 && history.observedAge >= 18) != (history.adulthood != null))
            throw new IllegalArgumentException("Invalid prospective family history");
        return history;
    }
    private static void put(JsonObject row, String key, CivilAgingState.Proof proof) { if (proof != null) row.add(key, CivilAgingCodec.proof(proof)); }
    private static CivilAgingState.Proof get(JsonObject row, String key) { return row.has(key) ? CivilAgingCodec.proof(CivilAgingCodec.object(row, key)) : null; }
}

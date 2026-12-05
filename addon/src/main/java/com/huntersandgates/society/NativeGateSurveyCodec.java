package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** Exact optional source schema; the existing growth owner preserves invalid raw records. */
public final class NativeGateSurveyCodec {
    private static final Set<String> FIELDS = Set.of("schema", "rule", "hunter", "gates", "latest");
    private static final Set<String> RECEIPT = Set.of("event", "hunter", "body", "gate", "cycle", "previous_work_cycle",
            "work_days_before", "work_days_after", "observed_tick", "policy_revision", "country", "threat");
    private NativeGateSurveyCodec() {}

    public static CompoundTag write(NativeGateSurveys state) {
        var tag = new CompoundTag(); tag.putInt("schema", 1); tag.putString("rule", NativeGateSurveyReceipt.RULE);
        tag.putString("hunter", state.hunter().toString()); var gates = new ListTag();
        for (UUID gate : state.gates()) gates.add(StringTag.valueOf(gate.toString()));
        tag.put("gates", gates); var r = state.latest(); var latest = new CompoundTag();
        latest.putString("event", r.event().toString()); latest.putString("hunter", r.hunter().toString());
        latest.putString("body", r.body().toString()); latest.putString("gate", r.gate().toString());
        latest.putLong("cycle", r.cycle()); latest.putLong("previous_work_cycle", r.previousWorkCycle());
        latest.putInt("work_days_before", r.workDaysBefore()); latest.putInt("work_days_after", r.workDaysAfter());
        latest.putLong("observed_tick", r.observedTick()); latest.putLong("policy_revision", r.policyRevision());
        latest.putInt("country", r.country()); latest.putInt("threat", r.threat()); tag.put("latest", latest);
        return tag;
    }

    public static NativeGateSurveys read(CompoundTag tag) {
        if (!tag.getAllKeys().equals(FIELDS)) throw new IllegalArgumentException("Unknown or missing Gate survey fields");
        require(tag, "schema", Tag.TAG_INT); require(tag, "rule", Tag.TAG_STRING);
        if (tag.getInt("schema") != 1 || !tag.getString("rule").equals(NativeGateSurveyReceipt.RULE))
            throw new IllegalArgumentException("Unknown native Gate survey rules");
        require(tag, "gates", Tag.TAG_LIST); var raw = (ListTag) tag.get("gates");
        if (raw.getElementType() != Tag.TAG_STRING || raw.isEmpty() || raw.size() > NativeGateSurveys.CAPACITY)
            throw new IllegalArgumentException("Invalid retained Gate identity list");
        var gates = new ArrayList<UUID>();
        for (int i = 0; i < raw.size(); i++) gates.add(identity(raw.getString(i)));
        require(tag, "latest", Tag.TAG_COMPOUND); var r = tag.getCompound("latest");
        if (!r.getAllKeys().equals(RECEIPT)) throw new IllegalArgumentException("Unknown or missing Gate survey source fields");
        for (String key : Set.of("cycle", "previous_work_cycle", "observed_tick", "policy_revision")) require(r, key, Tag.TAG_LONG);
        for (String key : Set.of("work_days_before", "work_days_after", "country", "threat")) require(r, key, Tag.TAG_INT);
        var receipt = new NativeGateSurveyReceipt(identity(r, "hunter"), identity(r, "body"), identity(r, "gate"),
                r.getLong("cycle"), r.getLong("previous_work_cycle"), r.getInt("work_days_before"), r.getInt("work_days_after"),
                r.getLong("observed_tick"), r.getLong("policy_revision"), r.getInt("country"), r.getInt("threat"));
        if (!identity(r, "event").equals(receipt.event())) throw new IllegalArgumentException("Gate survey source identity mismatch");
        return new NativeGateSurveys(identity(tag, "hunter"), gates, receipt);
    }

    private static UUID identity(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_STRING); return identity(tag.getString(key));
    }
    private static UUID identity(String value) {
        if (value.length() != 36) throw new IllegalArgumentException("Invalid Gate survey identity width");
        var id = UUID.fromString(value);
        if (!id.toString().equals(value)) throw new IllegalArgumentException("Noncanonical Gate survey identity");
        return id;
    }
    private static void require(CompoundTag tag, String key, int kind) {
        if (!tag.contains(key, kind)) throw new IllegalArgumentException("Invalid native Gate survey field: " + key);
    }
}

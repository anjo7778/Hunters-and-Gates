package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthLedger.Curve;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.util.EnumMap;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Versioned inline persistence; callers quarantine invalid data, never reroll it. */
public final class NativeGrowthCodec {
    public static final String TAG_KEY = "huntersgates_growth";
    public static final int SCHEMA = 2;

    private NativeGrowthCodec() {}

    public static CompoundTag write(NativeGrowthState state) {
        var tag = new CompoundTag();
        // Legacy records retain their published encoding until explicit world
        // adoption. Merely loading/saving never opts a character into new rules.
        tag.putInt("schema", state.bounded() ? SCHEMA : 1);
        tag.putString("hunter_id", state.hunterId().toString());
        var growth = state.growth();
        tag.putString("awakening", growth.awakeningRank().name());
        tag.putString("current", growth.currentRank().name());
        tag.putString("unlocked", growth.unlockedCeiling().name());
        tag.putString("potential", growth.potentialCeiling().name());
        tag.putString("registered", growth.registeredRank().name());
        tag.putLong("training", growth.trainingProgress());
        tag.putLong("base_awakening_power", state.baseAwakeningPower());
        tag.putLong("base_power_ceiling", state.basePowerCeiling());
        tag.putInt("native_mastery_potential", state.nativeMasteryPotential());
        tag.putLong("training_sessions", state.trainingSessions());
        tag.putLong("raids", state.raids());
        tag.putLong("wins", state.wins());
        tag.putLong("last_evaluation_cycle", state.lastEvaluationCycle());
        tag.putLong("sequence", state.sequence());
        var curve = new CompoundTag();
        curve.putString("id", state.curve().id());
        curve.putLong("max_award", state.curve().maxTrainingAward());
        var thresholds = new CompoundTag();
        state.curve().thresholds().forEach((rank, value) -> thresholds.putLong(rank.name(), value));
        curve.put("thresholds", thresholds);
        tag.put("curve", curve);
        if (state.bounded()) {
            var bounded = new CompoundTag();
            bounded.putString("raw_growth_target", state.boundedProgress().rawGrowthTarget().name());
            if (state.boundedProgress().closedTrainingThrough() != 0)
                bounded.putLong("closed_training_through", state.boundedProgress().closedTrainingThrough());
            if (state.boundedProgress().deferredRaid() != 0) {
                bounded.putLong("deferred_raid", state.boundedProgress().deferredRaid());
                bounded.putInt("deferred_gate_rank", state.boundedProgress().deferredGateRank());
            }
            var monarch = state.boundedProgress().monarch();
            bounded.putString("monarch_identity", monarch.identity());
            bounded.putLong("monarch_level", monarch.level());
            bounded.putLong("monarch_progress", monarch.progress());
            tag.put("bounded_progression", bounded);
        }
        return tag;
    }

    public static NativeGrowthState read(CompoundTag tag) {
        require(tag, "schema", Tag.TAG_INT);
        int schema = tag.getInt("schema");
        if (schema != 1 && schema != SCHEMA) throw new IllegalArgumentException("Unknown native growth schema");
        String text = string(tag, "hunter_id");
        UUID id = UUID.fromString(text);
        if (!id.toString().equals(text)) throw new IllegalArgumentException("Noncanonical hunter identity");
        var growth = new NpcGrowthProfile(rank(tag, "awakening"), rank(tag, "current"),
                rank(tag, "unlocked"), rank(tag, "potential"), rank(tag, "registered"), number(tag, "training"));
        require(tag, "curve", Tag.TAG_COMPOUND);
        var encodedCurve = tag.getCompound("curve");
        String curveId = string(encodedCurve, "id");
        // Rules as well as the thresholds are versioned; unknown semantics must
        // not silently turn into the current balance policy.
        String expectedRules = schema == 1 ? NativeGrowthState.LEGACY_RULES : NativeGrowthState.BOUNDED_RULES;
        if (!curveId.equals(expectedRules)) throw new IllegalArgumentException("Unknown native growth rules");
        if (schema == 1 && tag.contains("bounded_progression"))
            throw new IllegalArgumentException("Bounded state cannot use legacy rules");
        require(encodedCurve, "thresholds", Tag.TAG_COMPOUND);
        var table = encodedCurve.getCompound("thresholds");
        var thresholds = new EnumMap<HumanRank, Long>(HumanRank.class);
        for (String key : table.getAllKeys()) thresholds.put(HumanRank.valueOf(key), number(table, key));
        var curve = new Curve(curveId, thresholds, number(encodedCurve, "max_award"));
        require(tag, "native_mastery_potential", Tag.TAG_INT);
        BoundedNpcProgress bounded = null;
        if (schema == SCHEMA) {
            require(tag, "bounded_progression", Tag.TAG_COMPOUND);
            var encoded = tag.getCompound("bounded_progression");
            bounded = new BoundedNpcProgress(rank(encoded, "raw_growth_target"),
                    new NpcMonarchProgress(string(encoded, "monarch_identity"),
                            number(encoded, "monarch_level"), number(encoded, "monarch_progress")));
            if (encoded.contains("closed_training_through")) {
                long through = number(encoded, "closed_training_through");
                if (through <= 0) throw new IllegalArgumentException("Invalid closed training range");
                bounded = bounded.withClosedTrainingThrough(through);
            }
            // Older schema-2 profiles have neither field. Partial evidence must not default to permission.
            if (encoded.contains("deferred_raid") || encoded.contains("deferred_gate_rank")) {
                long raid = number(encoded, "deferred_raid");
                require(encoded, "deferred_gate_rank", Tag.TAG_INT);
                if (raid <= 0) throw new IllegalArgumentException("Invalid deferred raid");
                bounded = bounded.withDeferredRaid(raid, encoded.getInt("deferred_gate_rank"));
            }
        }
        return new NativeGrowthState(id, growth, curve, number(tag, "base_awakening_power"),
                number(tag, "base_power_ceiling"), tag.getInt("native_mastery_potential"),
                number(tag, "training_sessions"), number(tag, "raids"), number(tag, "wins"),
                number(tag, "last_evaluation_cycle"), number(tag, "sequence"), bounded);
    }

    private static HumanRank rank(CompoundTag tag, String key) {
        return HumanRank.valueOf(string(tag, key));
    }

    private static String string(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_STRING);
        return tag.getString(key);
    }

    private static long number(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_LONG);
        return tag.getLong(key);
    }

    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid native growth field: " + key);
    }
}

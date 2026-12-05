package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthLedger.Curve;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.math.BigInteger;
import java.util.EnumMap;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Versioned inline persistence; callers quarantine invalid data, never reroll it. */
public final class NativeGrowthCodec {
    public static final String TAG_KEY = "huntersgates_growth";
    public static final int SCHEMA = 1;
    public static final int EVOLUTION_SCHEMA = 2;
    private static final int MAX_DECIMAL_DIGITS = 4_096;
    private static final Set<String> MEDICAL_SUPPORT_FIELDS = Set.of("rule", "event", "hunter", "wound",
            "patient", "aggressor", "cycle", "restored_milli_health");

    private static final Set<String> LOCAL_LOGISTICS_FIELDS = Set.of("rule", "event", "hunter", "body", "guild", "gate",
            "claim_tick", "session_cycle", "last_mine_tick", "collected_tick", "cycle", "previous_work_cycle", "policy_revision",
            "rank", "crystal", "offered", "delivered", "stored_before", "stored_after", "storage_before", "storage_after",
            "reserve", "session_crystals", "treasury");

    private NativeGrowthCodec() {}

    public static CompoundTag write(NativeGrowthState state) {
        var tag = new CompoundTag();
        tag.putInt("schema", state.evolution() == null ? SCHEMA : EVOLUTION_SCHEMA);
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
        if (state.evolution() != null) tag.put("evolution", writeEvolution(state.evolution()));
        return tag;
    }

    public static NativeGrowthState read(CompoundTag tag) {
        require(tag, "schema", Tag.TAG_INT);
        int schema = tag.getInt("schema");
        if (schema != SCHEMA && schema != EVOLUTION_SCHEMA) {
            throw new IllegalArgumentException("Unknown native growth schema");
        }
        if (schema == SCHEMA && tag.contains("evolution")) {
            throw new IllegalArgumentException("Continued progression cannot use the legacy schema");
        }
        if (schema == EVOLUTION_SCHEMA && tag.getCompound("evolution").getInt("schema") >= 3
                && !tag.getAllKeys().equals(Set.of("schema", "hunter_id", "awakening", "current", "unlocked", "potential",
                "registered", "training", "base_awakening_power", "base_power_ceiling", "native_mastery_potential",
                "training_sessions", "raids", "wins", "last_evaluation_cycle", "sequence", "curve", "evolution")))
            throw new IllegalArgumentException("Unknown or missing adopted discipline growth fields");
        String text = string(tag, "hunter_id");
        UUID id = UUID.fromString(text);
        if (!id.toString().equals(text)) throw new IllegalArgumentException("Noncanonical hunter identity");
        var growth = new NpcGrowthProfile(rank(tag, "awakening"), rank(tag, "current"),
                rank(tag, "unlocked"), rank(tag, "potential"), rank(tag, "registered"), number(tag, "training"));
        require(tag, "curve", Tag.TAG_COMPOUND);
        var encodedCurve = tag.getCompound("curve");
        if (schema == EVOLUTION_SCHEMA && tag.getCompound("evolution").getInt("schema") >= 3
                && !encodedCurve.getAllKeys().equals(Set.of("id", "max_award", "thresholds")))
            throw new IllegalArgumentException("Unknown or missing adopted discipline curve fields");
        String curveId = string(encodedCurve, "id");
        // Rules as well as the thresholds are versioned; unknown semantics must
        // not silently turn into the current balance policy.
        if (!curveId.equals("native-society-v1")) throw new IllegalArgumentException("Unknown native growth rules");
        require(encodedCurve, "thresholds", Tag.TAG_COMPOUND);
        var table = encodedCurve.getCompound("thresholds");
        var thresholds = new EnumMap<HumanRank, Long>(HumanRank.class);
        for (String key : table.getAllKeys()) thresholds.put(HumanRank.valueOf(key), number(table, key));
        var curve = new Curve(curveId, thresholds, number(encodedCurve, "max_award"));
        require(tag, "native_mastery_potential", Tag.TAG_INT);
        return new NativeGrowthState(id, growth, curve, number(tag, "base_awakening_power"),
                number(tag, "base_power_ceiling"), tag.getInt("native_mastery_potential"),
                number(tag, "training_sessions"), number(tag, "raids"), number(tag, "wins"),
                number(tag, "last_evaluation_cycle"), number(tag, "sequence"),
                schema == EVOLUTION_SCHEMA ? readEvolution(tag) : null);
    }

    private static CompoundTag writeEvolution(NativeEvolutionState state) {
        var tag = new CompoundTag();
        tag.putInt("schema", state.scouting() != null ? 5 : state.localLogistics() != null ? 4 : state.talents() != null ? 3 : state.medicalSupport() == null ? 1 : 2);
        tag.putString("curve", "native-quadratic-continuation-v1");
        tag.putString("level", decimal(state.progress().level()));
        tag.putString("xp", decimal(state.progress().xp()));
        tag.putInt("fractional_xp", state.progress().fractionalXp());
        tag.putInt("efficiency_permille", state.efficiencyPermille());
        tag.putInt("initial_native_level", state.initialNativeLevel());
        tag.putLong("initial_awakening_power", state.initialAwakeningPower());
        tag.putLong("initial_power_ceiling", state.initialPowerCeiling());
        tag.putLong("initial_combat_power", state.initialCombatPower());
        if (state.medicalSupport() != null) tag.put("medical_support", writeMedicalSupport(state.medicalSupport()));
        if (state.talents() != null) tag.put("talents", NativeDisciplineCodec.write(state.talents()));
        if (state.localLogistics() != null) tag.put("local_logistics", writeLocalLogistics(state.localLogistics()));
        if (state.scouting() != null) tag.put("scouting", NativeGateSurveyCodec.write(state.scouting()));
        return tag;
    }

    private static NativeEvolutionState readEvolution(CompoundTag outer) {
        require(outer, "evolution", Tag.TAG_COMPOUND);
        var tag = outer.getCompound("evolution");
        require(tag, "schema", Tag.TAG_INT);
        int schema = tag.getInt("schema");
        if ((schema != 1 && schema != 2 && schema != 3 && schema != 4 && schema != 5)
                || !string(tag, "curve").equals("native-quadratic-continuation-v1")) {
            throw new IllegalArgumentException("Unknown native continuation rules");
        }
        if (schema == 1 && tag.contains("medical_support"))
            throw new IllegalArgumentException("Medical support requires its versioned continuation schema");
        if (schema < 3 && tag.contains("talents"))
            throw new IllegalArgumentException("Discipline talents require their versioned continuation schema");
        if (schema < 4 && tag.contains("local_logistics"))
            throw new IllegalArgumentException("Local deliveries require their versioned continuation schema");
        if (schema < 5 && tag.contains("scouting"))
            throw new IllegalArgumentException("Gate surveys require their versioned continuation schema");
        if (schema >= 3) {
            var fields = new java.util.HashSet<>(Set.of("schema", "curve", "level", "xp", "fractional_xp", "efficiency_permille",
                    "initial_native_level", "initial_awakening_power", "initial_power_ceiling", "initial_combat_power"));
            if (tag.contains("medical_support")) fields.add("medical_support");
            if (schema == 3 || tag.contains("talents")) fields.add("talents");
            if (schema == 4 || tag.contains("local_logistics")) fields.add("local_logistics");
            if (schema == 5) fields.add("scouting");
            if (!tag.getAllKeys().equals(fields)) throw new IllegalArgumentException("Unknown or missing adopted discipline continuation fields");
            if (schema == 3 || tag.contains("talents")) require(tag, "talents", Tag.TAG_COMPOUND);
            if (schema == 4 || tag.contains("local_logistics")) require(tag, "local_logistics", Tag.TAG_COMPOUND);
            if (schema == 5) require(tag, "scouting", Tag.TAG_COMPOUND);
        }
        require(tag, "fractional_xp", Tag.TAG_INT);
        require(tag, "efficiency_permille", Tag.TAG_INT);
        require(tag, "initial_native_level", Tag.TAG_INT);
        return new NativeEvolutionState(new EvolutionProgress(integer(tag, "level"), integer(tag, "xp"),
                tag.getInt("fractional_xp")), tag.getInt("efficiency_permille"),
                tag.getInt("initial_native_level"), number(tag, "initial_awakening_power"),
                number(tag, "initial_power_ceiling"), number(tag, "initial_combat_power"),
                schema == 2 || schema >= 3 && tag.contains("medical_support") ? readMedicalSupport(tag) : null,
                schema >= 3 && tag.contains("talents") ? NativeDisciplineCodec.read(tag.getCompound("talents")) : null,
                schema >= 4 && tag.contains("local_logistics") ? readLocalLogistics(tag) : null,
                schema == 5 ? NativeGateSurveyCodec.read(tag.getCompound("scouting")) : null);
    }

    private static CompoundTag writeLocalLogistics(NativeLocalLogisticsReceipt r) {
        var tag = new CompoundTag();
        tag.putString("rule", NativeLocalLogisticsReceipt.RULE); tag.putString("event", r.event().toString());
        tag.putString("hunter", r.hunter().toString()); tag.putString("body", r.body().toString());
        tag.putString("guild", r.guild().toString()); tag.putString("gate", r.gate().toString());
        tag.putLong("claim_tick", r.claimTick()); tag.putLong("session_cycle", r.sessionCycle());
        tag.putLong("last_mine_tick", r.lastMineTick()); tag.putLong("collected_tick", r.collectedTick());
        tag.putLong("cycle", r.cycle()); tag.putLong("previous_work_cycle", r.previousWorkCycle());
        tag.putLong("policy_revision", r.policyRevision()); tag.putInt("rank", r.rank()); tag.putString("crystal", r.crystal());
        tag.putInt("offered", r.offered()); tag.putInt("delivered", r.delivered());
        tag.putInt("stored_before", r.storedBefore()); tag.putInt("stored_after", r.storedAfter());
        tag.putInt("storage_before", r.storageBefore()); tag.putInt("storage_after", r.storageAfter());
        tag.putInt("reserve", r.reserve()); tag.putInt("session_crystals", r.sessionCrystals());
        tag.putLong("treasury", r.treasury());
        return tag;
    }

    private static NativeLocalLogisticsReceipt readLocalLogistics(CompoundTag evolution) {
        require(evolution, "local_logistics", Tag.TAG_COMPOUND);
        var tag = evolution.getCompound("local_logistics");
        if (!tag.getAllKeys().equals(LOCAL_LOGISTICS_FIELDS)
                || !string(tag, "rule").equals(NativeLocalLogisticsReceipt.RULE))
            throw new IllegalArgumentException("Unknown or missing native local delivery fields or rules");
        for (String field : Set.of("rank", "offered", "delivered", "stored_before", "stored_after", "storage_before",
                "storage_after", "reserve", "session_crystals")) require(tag, field, Tag.TAG_INT);
        require(tag, "session_cycle", Tag.TAG_LONG); require(tag, "previous_work_cycle", Tag.TAG_LONG);
        var receipt = new NativeLocalLogisticsReceipt(identity(tag, "hunter"), identity(tag, "body"),
                identity(tag, "guild"), identity(tag, "gate"), number(tag, "claim_tick"), tag.getLong("session_cycle"),
                number(tag, "last_mine_tick"), number(tag, "collected_tick"), number(tag, "cycle"),
                tag.getLong("previous_work_cycle"), number(tag, "policy_revision"), tag.getInt("rank"), string(tag, "crystal"),
                tag.getInt("offered"), tag.getInt("delivered"), tag.getInt("stored_before"), tag.getInt("stored_after"),
                tag.getInt("storage_before"), tag.getInt("storage_after"), tag.getInt("reserve"),
                tag.getInt("session_crystals"), number(tag, "treasury"));
        if (!identity(tag, "event").equals(receipt.event()))
            throw new IllegalArgumentException("Native local delivery identity mismatch");
        return receipt;
    }

    private static CompoundTag writeMedicalSupport(NativeMedicalSupportReceipt receipt) {
        var tag = new CompoundTag();
        tag.putString("rule", NativeMedicalSupportReceipt.RULE);
        tag.putString("event", receipt.event().toString());
        tag.putString("hunter", receipt.hunter().toString());
        tag.putString("wound", receipt.wound().toString());
        tag.putString("patient", receipt.patient().toString());
        tag.putString("aggressor", receipt.aggressor().toString());
        tag.putLong("cycle", receipt.cycle());
        tag.putInt("restored_milli_health", receipt.restoredMilliHealth());
        return tag;
    }

    private static NativeMedicalSupportReceipt readMedicalSupport(CompoundTag evolution) {
        require(evolution, "medical_support", Tag.TAG_COMPOUND);
        var tag = evolution.getCompound("medical_support");
        if (!tag.getAllKeys().equals(MEDICAL_SUPPORT_FIELDS))
            throw new IllegalArgumentException("Unknown or missing medical support fields");
        if (!string(tag, "rule").equals(NativeMedicalSupportReceipt.RULE))
            throw new IllegalArgumentException("Unknown medical support rules");
        require(tag, "restored_milli_health", Tag.TAG_INT);
        var receipt = new NativeMedicalSupportReceipt(identity(tag, "hunter"), identity(tag, "wound"),
                identity(tag, "patient"), identity(tag, "aggressor"), number(tag, "cycle"),
                tag.getInt("restored_milli_health"));
        if (!identity(tag, "event").equals(receipt.event()))
            throw new IllegalArgumentException("Medical support source identity mismatch");
        return receipt;
    }

    private static UUID identity(CompoundTag tag, String field) {
        String text = string(tag, field);
        UUID id = UUID.fromString(text);
        if (!id.toString().equals(text)) throw new IllegalArgumentException("Noncanonical medical support identity");
        return id;
    }

    private static BigInteger integer(CompoundTag tag, String key) {
        String text = string(tag, key);
        if (text.isEmpty() || text.length() > MAX_DECIMAL_DIGITS
                || !text.matches("0|[1-9][0-9]*")) {
            throw new IllegalArgumentException("Invalid continued progression integer: " + key);
        }
        return new BigInteger(text);
    }

    private static String decimal(BigInteger value) {
        String text = value.toString();
        if (text.length() > MAX_DECIMAL_DIGITS) {
            throw new IllegalArgumentException("Continued progression exceeds the supported save envelope");
        }
        return text;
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

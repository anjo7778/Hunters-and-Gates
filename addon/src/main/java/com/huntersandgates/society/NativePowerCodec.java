package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.huntersandgates.policy.PowerMastery;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Private native-character storage, with strict types and a bounded cooldown table. */
public final class NativePowerCodec {
    public static final String TAG_KEY = "huntersgates_powers";
    public static final int SCHEMA = 3;
    private static final String LEGACY_MIGRATION = "legacy_entity_v1";
    private static final String UNASSIGNED_MIGRATION = "legacy_entity_unassigned_v1";

    private NativePowerCodec() {}

    public static CompoundTag write(NativePowerState state) {
        var tag = new CompoundTag();
        tag.putInt("schema", SCHEMA);
        tag.putString("hunter_id", state.hunterId().toString());
        tag.putString("family", state.familyId());
        tag.putLong("global_ready_at", state.globalReadyAt());
        tag.putString("earned_mastery", state.earnedMastery().name());
        var cooldowns = new CompoundTag();
        state.readyAt().forEach(cooldowns::putLong);
        tag.put("ready_at", cooldowns);
        tag.put("portfolio",com.huntersandgates.progression.PowerPortfolioNbt.write(state.portfolio()));
        return tag;
    }

    public static NativePowerState read(CompoundTag tag) {
        if (tag.contains("migration")) throw new IllegalArgumentException("Pending migration is not bound power state");
        int schema = schema(tag);
        UUID id = identity(tag);
        require(tag, "family", Tag.TAG_STRING);
        require(tag, "global_ready_at", Tag.TAG_LONG);
        PowerMastery mastery = PowerMastery.BEGINNER;
        if (schema >= 2) {
            require(tag, "earned_mastery", Tag.TAG_STRING);
            mastery = PowerMastery.valueOf(tag.getString("earned_mastery"));
        }
        var portfolio=com.huntersandgates.progression.PowerPortfolio.EMPTY;
        if(schema>=3){require(tag,"portfolio",Tag.TAG_COMPOUND);portfolio=com.huntersandgates.progression.PowerPortfolioNbt.read(tag.getCompound("portfolio"));}
        return new NativePowerState(id, tag.getString("family"), tag.getLong("global_ready_at"), deadlines(tag), mastery,portfolio);
    }

    /** A distinct temporary form at the same private save key; no second permanent ceiling. */
    public static CompoundTag writeMigration(NativePowerMigration migration) {
        var tag = new CompoundTag();
        tag.putInt("schema", SCHEMA);
        tag.putString("migration", migration.hasFamily() ? LEGACY_MIGRATION : UNASSIGNED_MIGRATION);
        if (migration.hasFamily()) tag.put("powers", write(migration.powers()));
        else {
            tag.putString("hunter_id", migration.hunterId().toString());
            var ready = new CompoundTag();
            migration.unassigned().readyAt().forEach(ready::putLong);
            tag.put("ready_at", ready);
        }
        if (migration.previousPotential() != null) {
            tag.putString("previous_potential", migration.previousPotential().name());
        }
        return tag;
    }

    public static NativePowerMigration readMigration(CompoundTag tag) {
        int schema = schema(tag);
        require(tag, "migration", Tag.TAG_STRING);
        boolean assigned = LEGACY_MIGRATION.equals(tag.getString("migration"));
        boolean unassigned = schema >= 2 && UNASSIGNED_MIGRATION.equals(tag.getString("migration"));
        if (!assigned && !unassigned) {
            throw new IllegalArgumentException("Unknown native power migration");
        }
        if (tag.contains("family") || tag.contains("global_ready_at") || tag.contains("earned_mastery")||tag.contains("portfolio")
                || (assigned && (tag.contains("hunter_id") || tag.contains("ready_at")))
                || (unassigned && tag.contains("powers"))) {
            throw new IllegalArgumentException("Mixed pending and bound native power fields");
        }
        HumanRank potential = null;
        if (tag.contains("previous_potential")) {
            require(tag, "previous_potential", Tag.TAG_STRING);
            potential = HumanRank.valueOf(tag.getString("previous_potential"));
        }
        if (unassigned) return NativePowerMigration.unassigned(identity(tag), deadlines(tag), potential);
        require(tag, "powers", Tag.TAG_COMPOUND);
        return new NativePowerMigration(read(tag.getCompound("powers")), potential);
    }

    private static int schema(CompoundTag tag) {
        require(tag, "schema", Tag.TAG_INT);
        int schema = tag.getInt("schema");
        if (schema < 1 || schema > SCHEMA) throw new IllegalArgumentException("Unknown native power schema");
        return schema;
    }

    private static UUID identity(CompoundTag tag) {
        require(tag, "hunter_id", Tag.TAG_STRING);
        String encoded = tag.getString("hunter_id");
        UUID id = UUID.fromString(encoded);
        if (!id.toString().equals(encoded)) throw new IllegalArgumentException("Noncanonical hunter identity");
        return id;
    }

    private static LinkedHashMap<String, Long> deadlines(CompoundTag tag) {
        require(tag, "ready_at", Tag.TAG_COMPOUND);
        var encoded = tag.getCompound("ready_at");
        if (encoded.size() > NativePowerState.MAX_COOLDOWNS) throw new IllegalArgumentException("Too many ability deadlines");
        var ready = new LinkedHashMap<String, Long>();
        for (String key : encoded.getAllKeys()) {
            require(encoded, key, Tag.TAG_LONG);
            ready.put(key, encoded.getLong(key));
        }
        return ready;
    }

    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid native power field: " + key);
    }
}

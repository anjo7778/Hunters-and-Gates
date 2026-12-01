package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Private native-character storage, with strict types and a bounded cooldown table. */
public final class NativePowerCodec {
    public static final String TAG_KEY = "huntersgates_powers";
    public static final int SCHEMA = 1;
    private static final String LEGACY_MIGRATION = "legacy_entity_v1";

    private NativePowerCodec() {}

    public static CompoundTag write(NativePowerState state) {
        var tag = new CompoundTag();
        tag.putInt("schema", SCHEMA);
        tag.putString("hunter_id", state.hunterId().toString());
        tag.putString("family", state.familyId());
        tag.putLong("global_ready_at", state.globalReadyAt());
        var cooldowns = new CompoundTag();
        state.readyAt().forEach(cooldowns::putLong);
        tag.put("ready_at", cooldowns);
        return tag;
    }

    public static NativePowerState read(CompoundTag tag) {
        if (tag.contains("migration")) throw new IllegalArgumentException("Pending migration is not bound power state");
        require(tag, "schema", Tag.TAG_INT);
        if (tag.getInt("schema") != SCHEMA) throw new IllegalArgumentException("Unknown native power schema");
        require(tag, "hunter_id", Tag.TAG_STRING);
        String encodedId = tag.getString("hunter_id");
        UUID id = UUID.fromString(encodedId);
        if (!id.toString().equals(encodedId)) throw new IllegalArgumentException("Noncanonical hunter identity");
        require(tag, "family", Tag.TAG_STRING);
        require(tag, "global_ready_at", Tag.TAG_LONG);
        require(tag, "ready_at", Tag.TAG_COMPOUND);
        var encoded = tag.getCompound("ready_at");
        if (encoded.size() > NativePowerState.MAX_COOLDOWNS) throw new IllegalArgumentException("Too many ability deadlines");
        var ready = new LinkedHashMap<String, Long>();
        for (String key : encoded.getAllKeys()) {
            require(encoded, key, Tag.TAG_LONG);
            ready.put(key, encoded.getLong(key));
        }
        return new NativePowerState(id, tag.getString("family"), tag.getLong("global_ready_at"), ready);
    }

    /** A distinct temporary form at the same private save key; no second permanent ceiling. */
    public static CompoundTag writeMigration(NativePowerMigration migration) {
        var tag = new CompoundTag();
        tag.putInt("schema", SCHEMA);
        tag.putString("migration", LEGACY_MIGRATION);
        tag.put("powers", write(migration.powers()));
        if (migration.previousPotential() != null) {
            tag.putString("previous_potential", migration.previousPotential().name());
        }
        return tag;
    }

    public static NativePowerMigration readMigration(CompoundTag tag) {
        require(tag, "schema", Tag.TAG_INT);
        require(tag, "migration", Tag.TAG_STRING);
        if (tag.getInt("schema") != SCHEMA || !LEGACY_MIGRATION.equals(tag.getString("migration"))) {
            throw new IllegalArgumentException("Unknown native power migration");
        }
        if (tag.contains("hunter_id") || tag.contains("family")
                || tag.contains("global_ready_at") || tag.contains("ready_at")) {
            throw new IllegalArgumentException("Mixed pending and bound native power fields");
        }
        require(tag, "powers", Tag.TAG_COMPOUND);
        HumanRank potential = null;
        if (tag.contains("previous_potential")) {
            require(tag, "previous_potential", Tag.TAG_STRING);
            potential = HumanRank.valueOf(tag.getString("previous_potential"));
        }
        return new NativePowerMigration(read(tag.getCompound("powers")), potential);
    }

    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid native power field: " + key);
    }
}

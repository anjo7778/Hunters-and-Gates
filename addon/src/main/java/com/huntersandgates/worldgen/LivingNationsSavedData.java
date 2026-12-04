package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryModel.Country;
import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Separate experimental metadata checkpoint. No registration, auto-creation,
 * publication or migration is performed here. A valid envelope is not proof
 * of a valid world binding: restore must match the canonical country geometry.
 */
public final class LivingNationsSavedData extends SavedData {
    public static final String NAME = "huntersgates_living_nations";
    private final byte[] payload;
    private final String checksum;
    private final CompoundTag preserved;
    private final boolean unreadable;

    private LivingNationsSavedData(byte[] payload, String checksum, CompoundTag preserved, boolean unreadable) {
        this.payload = payload;
        this.checksum = checksum;
        this.preserved = preserved;
        this.unreadable = unreadable;
    }

    public static LivingNationsSavedData create(LivingNationsCheckpoint checkpoint) {
        byte[] bytes = checkpoint.encode();
        var result = new LivingNationsSavedData(bytes, LivingNationsCheckpoint.digest(bytes), null, false);
        result.setDirty();
        return result;
    }

    public static LivingNationsSavedData unreadableFile() {
        return new LivingNationsSavedData(null, "", null, true);
    }

    /** Envelope health only; callers must also successfully restore for this world. */
    public boolean envelopeHealthy() { return preserved == null && !unreadable; }

    public LivingNationsCheckpoint restore(long seed, List<Country> countries) {
        if (!envelopeHealthy()) throw new IllegalStateException("Living Nations data is preserved read-only");
        return LivingNationsCheckpoint.decode(payload, seed, countries);
    }

    public static LivingNationsSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        try {
            if (!tag.getAllKeys().equals(Set.of("schema", "payload", "sha256"))
                    || !tag.contains("schema", Tag.TAG_INT)
                    || tag.getInt("schema") != LivingNationsCheckpoint.SCHEMA
                    || !tag.contains("payload", Tag.TAG_BYTE_ARRAY)
                    || !tag.contains("sha256", Tag.TAG_STRING))
                throw new IllegalArgumentException("Unknown Living Nations envelope");
            byte[] bytes = tag.getByteArray("payload");
            String hash = tag.getString("sha256");
            if (!hash.matches("[0-9a-f]{64}") || !LivingNationsCheckpoint.digest(bytes).equals(hash))
                throw new IllegalArgumentException("Invalid Living Nations checksum");
            return new LivingNationsSavedData(bytes.clone(), hash, null, false);
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            return new LivingNationsSavedData(null, "", tag.copy(), false);
        }
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (unreadable) throw new IllegalStateException("Cannot overwrite unreadable Living Nations data");
        if (preserved != null) return preserved.copy();
        // Always write a fresh exact envelope, including for a world-binding
        // mismatch. Never substitute a new geography or silently reset it.
        var result = new CompoundTag();
        result.putInt("schema", LivingNationsCheckpoint.SCHEMA);
        result.putByteArray("payload", payload.clone());
        result.putString("sha256", checksum);
        return result;
    }
}

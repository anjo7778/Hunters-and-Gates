package com.huntersandgates.monster.trial;

import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Persisted denial only, on the original body. It never grants admission, scale, completion, or a reward. */
record AdaptiveTrialMobExclusion(UUID body, UUID instance) {
    static final String KEY = "huntersgates_adaptive_practice_body";
    private static final Set<String> KEYS = Set.of("version", "dungeon", "dimension", "body", "instance", "profile_sha256");
    AdaptiveTrialMobExclusion {
        if (body == null || instance == null || body.equals(instance)) throw new IllegalArgumentException("Missing original practice body identity");
    }
    CompoundTag encode() {
        var tag = new CompoundTag(); tag.putInt("version", 1);
        tag.putString("dungeon", AdaptiveTrialAdmission.DUNGEON); tag.putString("dimension", AdaptiveTrialAdmission.DIMENSION);
        tag.putUUID("body", body); tag.putUUID("instance", instance); tag.putString("profile_sha256", AdaptiveTrialProfile.SHA256);
        return tag;
    }
    static AdaptiveTrialMobExclusion decode(Tag raw) {
        if (!(raw instanceof CompoundTag tag) || !tag.getAllKeys().equals(KEYS)
                || !tag.contains("version", Tag.TAG_INT) || tag.getInt("version") != 1
                || !tag.contains("dungeon", Tag.TAG_STRING) || !AdaptiveTrialAdmission.DUNGEON.equals(tag.getString("dungeon"))
                || !tag.contains("dimension", Tag.TAG_STRING) || !AdaptiveTrialAdmission.DIMENSION.equals(tag.getString("dimension"))
                || !tag.contains("body", Tag.TAG_INT_ARRAY) || !tag.hasUUID("body")
                || !tag.contains("instance", Tag.TAG_INT_ARRAY) || !tag.hasUUID("instance")
                || !tag.contains("profile_sha256", Tag.TAG_STRING) || !AdaptiveTrialProfile.SHA256.equals(tag.getString("profile_sha256")))
            throw new IllegalArgumentException("Invalid original practice body exclusion");
        return new AdaptiveTrialMobExclusion(tag.getUUID("body"), tag.getUUID("instance"));
    }
    static boolean identifies(Tag raw, UUID actualBody) {
        if (actualBody == null) return false;
        try { return decode(raw).body().equals(actualBody); }
        catch (RuntimeException invalid) { return false; }
    }
}

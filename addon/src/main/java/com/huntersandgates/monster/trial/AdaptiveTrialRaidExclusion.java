package com.huntersandgates.monster.trial;

import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** A denial for one original Society entry. It confers no entry, completion, refund or reward authority. */
public record AdaptiveTrialRaidExclusion(UUID player, UUID gate, UUID instance, UUID session,
                                         long nativeStarted, long nativeEntered) {
    public static final String KEY = "huntersgates_adaptive_practice_raid";
    private static final Set<String> KEYS = Set.of("version", "dungeon", "dimension", "player", "gate", "instance",
            "session", "native_started", "native_entered", "profile_sha256");

    public AdaptiveTrialRaidExclusion {
        if (player == null || gate == null || instance == null || session == null
                || Set.of(player, gate, instance, session).size() != 4 || nativeStarted < 0 || nativeEntered < nativeStarted)
            throw new IllegalArgumentException("Invalid original practice raid identity or entry times");
    }

    public CompoundTag encode() {
        var tag = new CompoundTag(); tag.putInt("version", 1);
        tag.putString("dungeon", AdaptiveTrialAdmission.DUNGEON); tag.putString("dimension", AdaptiveTrialAdmission.DIMENSION);
        tag.putUUID("player", player); tag.putUUID("gate", gate); tag.putUUID("instance", instance); tag.putUUID("session", session);
        tag.putLong("native_started", nativeStarted); tag.putLong("native_entered", nativeEntered);
        tag.putString("profile_sha256", AdaptiveTrialProfile.SHA256); return tag;
    }

    public static AdaptiveTrialRaidExclusion decode(Tag raw) {
        if (!(raw instanceof CompoundTag tag) || tag.size() != KEYS.size() || !tag.getAllKeys().equals(KEYS)
                || !tag.contains("version", Tag.TAG_INT) || tag.getInt("version") != 1
                || !tag.contains("dungeon", Tag.TAG_STRING) || !AdaptiveTrialAdmission.DUNGEON.equals(tag.getString("dungeon"))
                || !tag.contains("dimension", Tag.TAG_STRING) || !AdaptiveTrialAdmission.DIMENSION.equals(tag.getString("dimension"))
                || !uuid(tag, "player") || !uuid(tag, "gate") || !uuid(tag, "instance") || !uuid(tag, "session")
                || !tag.contains("native_started", Tag.TAG_LONG) || !tag.contains("native_entered", Tag.TAG_LONG)
                || !tag.contains("profile_sha256", Tag.TAG_STRING) || !AdaptiveTrialProfile.SHA256.equals(tag.getString("profile_sha256")))
            throw new IllegalArgumentException("Invalid original practice raid exclusion");
        return new AdaptiveTrialRaidExclusion(tag.getUUID("player"), tag.getUUID("gate"), tag.getUUID("instance"),
                tag.getUUID("session"), tag.getLong("native_started"), tag.getLong("native_entered"));
    }

    /** No account-wide or gate-wide match: the current original entry tuple must still be identical. */
    public boolean matchesNativeSession(UUID actualPlayer, CompoundTag nativePlayerData) {
        return player.equals(actualPlayer) && nativePlayerData != null
                && uuid(nativePlayerData, "hs_active_gate") && gate.equals(nativePlayerData.getUUID("hs_active_gate"))
                && uuid(nativePlayerData, "hs_active_gate_party_id") && session.equals(nativePlayerData.getUUID("hs_active_gate_party_id"))
                && nativePlayerData.contains("hs_active_gate_entered", Tag.TAG_BYTE) && nativePlayerData.getBoolean("hs_active_gate_entered")
                && nativePlayerData.contains("hs_active_gate_started", Tag.TAG_LONG)
                && nativePlayerData.getLong("hs_active_gate_started") == nativeStarted
                && nativePlayerData.contains("hs_active_gate_entered_at", Tag.TAG_LONG)
                && nativePlayerData.getLong("hs_active_gate_entered_at") == nativeEntered
                && (!nativePlayerData.contains("slr_dungeon_instance")
                    || nativePlayerData.contains("slr_dungeon_instance", Tag.TAG_STRING)
                        && (nativePlayerData.getString("slr_dungeon_instance").isEmpty()
                            || instance.toString().equals(nativePlayerData.getString("slr_dungeon_instance"))));
    }

    public boolean matchesNativeBinding(UUID actualGate, String actualDungeon, String actualInstance) {
        return gate.equals(actualGate) && AdaptiveTrialAdmission.DUNGEON.equals(actualDungeon)
                && instance.toString().equals(actualInstance);
    }

    private static boolean uuid(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_INT_ARRAY) && tag.hasUUID(key);
    }
}

package com.huntersandgates.integration.hunterlife;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.solocraft.entity.HunterEntity;

/**
 * A pending physical-state transfer inside an existing native HunterMemory entry.
 * It has no timer, progress tick, rescue reward, or independent death authority.
 */
final class HunterLifeRescueHandoff {
    static final String KEY = "huntersgates_rescue_handoff";
    private static final String UNTIL = "hunterbond_downed293_until";
    private static final String COOLDOWN = "hunterbond_downed293_cooldown";
    private static final Map<String, Byte> TYPES = Map.ofEntries(
            Map.entry(UNTIL, Tag.TAG_LONG), Map.entry(COOLDOWN, Tag.TAG_LONG),
            Map.entry("hunterbond_downed293_old_ai", Tag.TAG_BYTE),
            Map.entry("hb410.progress", Tag.TAG_INT), Map.entry("hb410.dead", Tag.TAG_BYTE),
            Map.entry("hb410.miracle", Tag.TAG_BYTE), Map.entry("hb410.tick", Tag.TAG_LONG),
            Map.entry("hb410.x", Tag.TAG_DOUBLE), Map.entry("hb410.y", Tag.TAG_DOUBLE), Map.entry("hb410.z", Tag.TAG_DOUBLE),
            Map.entry("hb410.awakeUntil", Tag.TAG_LONG), Map.entry("hb410.adrenalineUntil", Tag.TAG_LONG),
            Map.entry("hb410.adrenalineNext", Tag.TAG_LONG),
            Map.entry("hb414.finishDamage", Tag.TAG_FLOAT), Map.entry("hb414.fellAt", Tag.TAG_LONG));
    private static final Set<String> FIELDS = Set.of("schema", "profile", "body", "captured", "health", "no_ai", "native");
    private static final Set<String> DOWNED_FIELDS = Set.of(UNTIL, "hunterbond_downed293_old_ai", "hb410.progress",
            "hb414.finishDamage", "hb414.fellAt", "hb410.miracle", "hb410.x", "hb410.y", "hb410.z");

    record Pending(UUID profile, UUID body, long captured, float health, boolean noAi, CompoundTag state) {
        boolean active(long now) {
            // Native down() deliberately includes an elapsed but unresolved deadline.
            return pendingLifecycle(state, now);
        }
    }

    private HunterLifeRescueHandoff() {}

    static CompoundTag nativeSnapshot(Object memory, UUID profile) {
        if (!(memory instanceof HunterLifeMemoryAccess access))
            throw new IllegalStateException("Reviewed native memory accessor is missing");
        Tag tag = access.hg$nativeSnapshots().get(profile);
        if (tag == null) return null;
        if (!(tag instanceof CompoundTag compound))
            throw new IllegalStateException("Reviewed native companion snapshot is not a compound");
        return compound;
    }

    static boolean capture(CompoundTag snapshot, UUID profile, HunterEntity body, long now) {
        CompoundTag original = body.getPersistentData();
        if (original.getBoolean("hb410.dead") || !pendingLifecycle(original, now)) return false;
        CompoundTag nativeState = new CompoundTag();
        TYPES.forEach((key, type) -> {
            if (original.contains(key)) {
                if (!original.contains(key, type)) throw new IllegalStateException("Unexpected native rescue field type: " + key);
                nativeState.put(key, original.get(key).copy());
            }
        });
        CompoundTag pending = new CompoundTag();
        pending.putInt("schema", 1);
        pending.putUUID("profile", profile);
        pending.putUUID("body", body.getUUID());
        pending.putLong("captured", now);
        pending.putFloat("health", body.getHealth());
        pending.putBoolean("no_ai", body.isNoAi());
        pending.put("native", nativeState);
        validate(pending, profile);
        snapshot.put(KEY, pending);
        return true;
    }

    static Pending read(CompoundTag snapshot, UUID profile) {
        if (snapshot == null || !snapshot.contains(KEY)) return null;
        if (!snapshot.contains(KEY, Tag.TAG_COMPOUND)) throw new IllegalStateException("Invalid pending native rescue handoff");
        return validate(snapshot.getCompound(KEY), profile);
    }

    private static Pending validate(CompoundTag tag, UUID profile) {
        if (!tag.getAllKeys().equals(FIELDS) || !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != 1
                || !tag.hasUUID("profile") || !profile.equals(tag.getUUID("profile")) || !tag.hasUUID("body")
                || !tag.contains("captured", Tag.TAG_LONG) || tag.getLong("captured") < 0
                || !tag.contains("health", Tag.TAG_FLOAT) || !Float.isFinite(tag.getFloat("health")) || tag.getFloat("health") <= 0
                || !tag.contains("no_ai", Tag.TAG_BYTE) || tag.getByte("no_ai") < 0 || tag.getByte("no_ai") > 1
                || !tag.contains("native", Tag.TAG_COMPOUND))
            throw new IllegalStateException("Invalid pending native rescue identity or physical state");
        CompoundTag state = tag.getCompound("native");
        if (state.isEmpty() || state.getAllKeys().size() > TYPES.size() || state.getBoolean("hb410.dead")
                || !pendingLifecycle(state, tag.getLong("captured"))
                || state.getLong(UNTIL) > 0 && !state.getAllKeys().containsAll(DOWNED_FIELDS))
            throw new IllegalStateException("Pending native rescue state has no live original lifecycle");
        for (String key : state.getAllKeys()) {
            Byte type = TYPES.get(key);
            if (type == null || !state.contains(key, type)) throw new IllegalStateException("Unreviewed native rescue field");
            if (type == Tag.TAG_BYTE && (state.getByte(key) < 0 || state.getByte(key) > 1)
                    || type == Tag.TAG_LONG && state.getLong(key) < 0
                    || type == Tag.TAG_DOUBLE && !Double.isFinite(state.getDouble(key))
                    || type == Tag.TAG_FLOAT && (!Float.isFinite(state.getFloat(key)) || state.getFloat(key) < 0))
                throw new IllegalStateException("Invalid native rescue scalar");
        }
        if (state.getInt("hb410.progress") < 0 || state.getInt("hb410.progress") > 100)
            throw new IllegalStateException("Invalid original rescue progress");
        return new Pending(profile, tag.getUUID("body"), tag.getLong("captured"), tag.getFloat("health"), tag.getBoolean("no_ai"), state.copy());
    }

    private static boolean pendingLifecycle(CompoundTag state, long now) {
        return state.getLong(UNTIL) > 0 || state.getLong(COOLDOWN) > now
                || state.getLong("hb410.awakeUntil") > now || state.getLong("hb410.adrenalineUntil") > now
                || state.getLong("hb410.adrenalineNext") > now;
    }

    static boolean vacant(MinecraftServer server, Pending pending) {
        for (var level : server.getAllLevels()) if (level.getEntity(pending.body()) != null) return false;
        return true;
    }

    static void restore(HunterEntity body, Pending pending) {
        body.setUUID(pending.body());
        for (String key : pending.state().getAllKeys()) body.getPersistentData().put(key, pending.state().get(key).copy());
        body.setNoAi(pending.noAi());
    }

    /** Native join initializes the final health attributes; admission checks only original identity and rescue state. */
    static boolean restored(HunterEntity body, Pending pending) {
        if (!pending.body().equals(body.getUUID()) || body.isNoAi() != pending.noAi()) return false;
        for (String key : pending.state().getAllKeys())
            if (!pending.state().get(key).equals(body.getPersistentData().get(key))) return false;
        return true;
    }
}

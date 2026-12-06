package com.huntersandgates.integration;

import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData.EncounterState;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData.Instance;

/** Reconciles only SLR's existing failed-wave rollback with SLRDungeons' floor
 * preservation guard. No saved tag, game rule, encounter or owner is changed. */
public final class NativeEncounterRollback {
    public static void originalConsumer(ServerLevel level, Instance instance, EncounterState encounter,
                                        Mob body, Consumer<? super Mob> original) {
        var origin = new FailedEncounterRollback.Origin(body, body == null ? null : body.getUUID(),
                level, encounter, instance == null ? null : instance.id(),
                encounter == null ? null : encounter.key());
        FailedEncounterRollback.invoke(origin, () -> observe(level, instance, encounter, body),
                () -> original.accept(body));
    }

    public static boolean permits(Entity body, Entity.RemovalReason reason) {
        return FailedEncounterRollback.permits(body, reason == Entity.RemovalReason.DISCARDED);
    }

    private static FailedEncounterRollback.Observation observe(ServerLevel level, Instance instance,
                                                               EncounterState encounter, Mob body) {
        if (level == null || instance == null || encounter == null || body == null
                || !level.getServer().isSameThread()) return null;
        CompoundTag tag = body.getPersistentData();
        String marker = tag.getString("slr_dungeon_marker");
        boolean runtimeTagged = nativeTrue(tag, "slr_dungeon_spawned")
                && tag.contains("slr_dungeon_instance", Tag.TAG_STRING)
                && tag.contains("slr_dungeon_encounter", Tag.TAG_STRING)
                && tag.contains("slr_dungeon_marker", Tag.TAG_STRING) && !marker.isBlank();
        // An absent ability tag is native normal-spawn metadata. A malformed
        // or nonzero tag cannot impersonate that absence.
        boolean abilitySummon = tag.contains("slrdungeons_ability_add")
                && (!tag.contains("slrdungeons_ability_add", Tag.TAG_BYTE)
                    || tag.getByte("slrdungeons_ability_add") != 0);
        int markerMatches = (int) encounter.markers().stream().filter(value -> marker.equals(value.id())).count();
        // The public lookup excludes registered bodies in HIDDEN sections.
        // Require the native UUID owner and the exact existing section member.
        return new FailedEncounterRollback.Observation(body, body.getUUID(),
                NativeEntityRegistration.contains(level, body) ? body : null,
                body.level(), instance.encounter(encounter.key()).orElse(null),
                tag.getString("slr_dungeon_instance"), tag.getString("slr_dungeon_encounter"), markerMatches,
                true, body.isAlive(), body.isRemoved(), instance.dimension().equals(level.dimension()),
                runtimeTagged, nativeTrue(tag, "slr_dungeon_pending_track"), abilitySummon,
                instance.completed(), encounter.activated(), encounter.completed(),
                encounter.trackedMobs().contains(body.getUUID()));
    }

    private static boolean nativeTrue(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_BYTE) && tag.getByte(key) == 1;
    }

    private NativeEncounterRollback() {}
}

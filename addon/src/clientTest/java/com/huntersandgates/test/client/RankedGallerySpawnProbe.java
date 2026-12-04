package com.huntersandgates.test.client;

import com.huntersandgates.equipment.NativeOreTrial;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

/**
 * Exercise the pinned native spawn adapter at actual generated markers, including
 * entity-specific dimensions after initialization. This synchronous fixture does
 * not activate encounters, run natural waves, kill mobs or award their loot.
 */
public final class RankedGallerySpawnProbe {
    public static Map<String,Object> run(ServerLevel level, NativeOreTrial.Trial trial,
            DungeonInstanceSavedData.Instance instance) {
        check(Boolean.getBoolean("huntersgates.clientSmoke") && level != null
            && level.getServer().isSameThread(), "Spawn-fit probe requires the isolated client-test server thread");
        check(trial != null && NativeOreTrial.trials().contains(trial) && instance != null
            && instance.dungeonId().equals(trial.dungeon()) && instance.dimension().equals(level.dimension())
            && instance.effectiveLevel() == trial.level() && !instance.completed(),
            "Spawn-fit probe requires the actual fresh ranked trial instance");
        var registry = DungeonInstanceSavedData.get(level);
        check(registry.getInstance(instance.id()).orElse(null) == instance,
            "Spawn-fit instance must be the native saved instance");
        var encounters = instance.encounters().stream()
            .sorted(Comparator.comparingInt(DungeonInstanceSavedData.EncounterState::sequenceOrder)).toList();
        check(encounters.size() == 2 && encounters.stream().filter(e -> e.boss()).count() == 1
            && encounters.stream().filter(e -> !e.boss()).mapToInt(e -> e.markers().size()).sum() == 2
            && encounters.stream().filter(e -> e.boss()).mapToInt(e -> e.markers().size()).sum() == 1,
            "Spawn-fit probe requires two normal markers and one boss marker");
        check(encounters.stream().allMatch(e -> !e.activated() && !e.completed() && e.trackedMobs().isEmpty()),
            "Spawn-fit probe cannot touch active or previously tracked native encounters");

        var originalViews = encounters.stream().map(DungeonInstanceSavedData.EncounterState::view).toList();
        var spawned = new ArrayList<Mob>(3);
        var checked = new ArrayList<Map<String,Object>>(3);
        var markerKeys = new HashSet<String>();
        try {
            for (var encounter : encounters) {
                var entityId = encounter.boss() ? trial.bossEntity() : trial.normalEntity();
                var role = encounter.boss() ? DungeonMobLevelAdapter.MobRole.BOSS
                    : DungeonMobLevelAdapter.MobRole.NORMAL;
                var waveMobs = new ArrayList<Mob>();
                for (var marker : encounter.markers()) {
                    check(markerKeys.add(encounter.key() + "/" + marker.id()), "Unique actual native marker");
                    var spec = new DungeonMobLevelAdapter.SpawnSpec(instance.id().toString(), encounter.key(),
                        marker.id(), role, instance.effectiveLevel());
                    var result = DungeonMobLevelAdapter.spawnExact(level, entityId, marker.position(), 0F, spec);
                    var mob = result.mob();
                    if (mob != null) {
                        // Retain the handle before any assertion, so failed verification still removes it.
                        spawned.add(mob);
                        waveMobs.add(mob);
                    }
                    check(result.succeeded() && mob != null && !mob.isRemoved()
                        && entityId.equals(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()))
                        && result.appliedLevel() == instance.effectiveLevel(),
                        trial.rank() + " native adapter spawn failed for " + entityId + " at " + marker.id()
                            + ": " + result.failure() + " " + result.message());
                    mob.refreshDimensions();
                    var bounds = mob.getBoundingBox();
                    check(mob.distanceToSqr(marker.position().getX() + .5, marker.position().getY(),
                            marker.position().getZ() + .5) < 1.0e-8,
                        "Dimension refresh must preserve the authored spawn position: " + marker.id());
                    check(bounds.getXsize() > 0 && bounds.getYsize() > 0 && bounds.getZsize() > 0
                        && Double.isFinite(bounds.getXsize()) && Double.isFinite(bounds.getYsize())
                        && Double.isFinite(bounds.getZsize()) && level.noCollision(mob, bounds),
                        trial.rank() + " actual initialized body intersects the gallery at " + marker.id()
                            + ": " + entityId + " " + bounds);
                    check(!instance.completed() && originalViews.equals(
                        encounters.stream().map(DungeonInstanceSavedData.EncounterState::view).toList()),
                        "Native adapter spawn must leave encounter activation, tracking and completion unchanged");
                    checked.add(Map.ofEntries(
                        Map.entry("encounter", encounter.key()), Map.entry("marker", marker.id()),
                        Map.entry("entity", entityId.toString()), Map.entry("role", role.id()),
                        Map.entry("applied_level", result.appliedLevel()),
                        Map.entry("width", bounds.getXsize()), Map.entry("height", bounds.getYsize()),
                        Map.entry("depth", bounds.getZsize()), Map.entry("collision_free", true)));
                }
                // The normal pair coexist during their checks; the terminal boss belongs to another wave.
                discard(level, instance, waveMobs);
            }
        } finally {
            discard(level, instance, spawned);
        }
        check(checked.size() == 3 && spawned.stream().allMatch(mob -> mob.isRemoved()
            && !mob.getPersistentData().contains(DungeonMobLevelAdapter.PENDING_TRACK_TAG)),
            "Every native adapter probe entity and pending marker must be removed");
        check(!instance.completed() && originalViews.equals(
            encounters.stream().map(DungeonInstanceSavedData.EncounterState::view).toList()),
            "Spawn-fit fixture must preserve the native encounter records");
        return Map.of("native_adapter_spawn_fit", true, "spawned_markers", checked.size(),
            "normal_spawned", 2, "boss_spawned", 1, "markers", List.copyOf(checked),
            "encounters_unchanged", true, "spawned_entities_removed", true, "natural_waves", false);
    }

    private static void discard(ServerLevel level, DungeonInstanceSavedData.Instance instance, List<Mob> mobs) {
        boolean untracked = false;
        for (var mob : mobs) {
            for (var encounter : instance.encounters()) untracked |= encounter.untrackMob(mob.getUUID());
            // Native insertion uses this temporary tag until encounter tracking is committed.
            // This fixture never commits tracking and removes its entities without a death event.
            mob.getPersistentData().remove(DungeonMobLevelAdapter.PENDING_TRACK_TAG);
            mob.discard();
        }
        if (untracked) DungeonInstanceSavedData.get(level).setDirty();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private RankedGallerySpawnProbe() {}
}

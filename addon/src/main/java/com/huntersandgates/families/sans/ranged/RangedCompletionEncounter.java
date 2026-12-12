package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

/** Exact live native dungeon membership captured before the native hurt call.
 * Entity tags only locate the original owner; they never prove membership. */
final class RangedCompletionEncounter {
    final ServerPlayer owner;
    final LivingEntity target;
    final ServerLevel world;
    final DungeonInstanceSavedData saved;
    final DungeonInstanceSavedData.Instance instance;
    final DungeonInstanceSavedData.EncounterState encounter;
    final boolean boss;
    final int captured;
    private RangedCompletionEncounter(ServerPlayer owner, LivingEntity target, DungeonInstanceSavedData saved,
                                      DungeonInstanceSavedData.Instance instance, DungeonInstanceSavedData.EncounterState encounter) {
        this.owner = owner; this.target = target; this.world = owner.serverLevel(); this.saved = saved;
        this.instance = instance; this.encounter = encounter; boss = encounter.boss()
                && DungeonMobLevelAdapter.MobRole.BOSS.id().equals(target.getPersistentData().getString(DungeonMobLevelAdapter.ROLE_TAG));
        captured = owner.server.getTickCount();
    }
    static RangedCompletionEncounter capture(ServerPlayer owner, LivingEntity target) {
        if (owner == null || target == null || !owner.server.isSameThread() || owner.level() != target.level()
                || !(target instanceof Mob mob) || !target.isAlive() || target.isRemoved() || mob.isNoAi()
                || target.noPhysics || target.isInvulnerable() || target instanceof net.minecraft.world.entity.OwnableEntity
                || !RangedHostility.allowed(owner, target, false) || excluded(owner) || excluded(target)
                || owner.serverLevel().getEntity(target.getUUID()) != target) return null;
        var level = owner.serverLevel();
        if (level.dimension().equals(Level.OVERWORLD) || level.dimension().equals(Level.NETHER)
                || level.dimension().equals(Level.END) || level.dimension().equals(RangedJobTrial.DIMENSION)) return null;
        var tag = target.getPersistentData();
        if (!tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)) return null;
        try {
            UUID instanceId = UUID.fromString(tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG));
            if (!instanceId.toString().equals(owner.getPersistentData().getString("slr_dungeon_instance"))) return null;
            var saved = DungeonInstanceSavedData.get(level); var instance = saved.getInstance(instanceId).orElse(null);
            if (instance == null || instance.completed() || !instance.dimension().equals(level.dimension())
                    || !instance.participants().contains(owner.getUUID()) || instance.rooms().isEmpty()
                    || instance.rooms().size() > 256 || instance.encounters().size() > 256
                    || !inside(instance, owner) || !inside(instance, target)) return null;
            var encounter = instance.encounter(tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG)).orElse(null);
            if (encounter == null || !encounter.activated() || encounter.completed()
                    || !encounter.trackedMobs().contains(target.getUUID())) return null;
            String marker = tag.getString(DungeonMobLevelAdapter.MARKER_TAG);
            if (marker.isBlank() || encounter.markers().stream().noneMatch(m -> m.id().equals(marker))) return null;
            return new RangedCompletionEncounter(owner, target, saved, instance, encounter);
        } catch (IllegalArgumentException invalid) { return null; }
    }
    private static boolean excluded(LivingEntity body) {
        var tag = body.getPersistentData();
        return tag.getBoolean(TrainingService.SIMULATION) || tag.getBoolean("huntersgates_mastery_farm")
                || tag.contains("huntersgates_summoner") || TrainingService.active(body)
                || TournamentService.protectedEntity(body) || TournamentSuppression.limited(body);
    }
    private static boolean inside(DungeonInstanceSavedData.Instance instance, LivingEntity body) {
        return body.level() instanceof ServerLevel level
                && level.getChunkSource().getChunkNow(body.blockPosition().getX() >> 4, body.blockPosition().getZ() >> 4) != null
                && instance.rooms().stream().anyMatch(room -> room.bounds().contains(body.blockPosition()));
    }
    boolean currentOwner() {
        return owner.server.isSameThread() && owner.serverLevel() == world && owner.isAlive() && !owner.isRemoved()
                && owner.server.getPlayerList().getPlayer(owner.getUUID()) == owner && world.getEntity(owner.getUUID()) == owner
                && DungeonInstanceSavedData.get(world) == saved && saved.getInstance(instance.id()).orElse(null) == instance
                && instance.encounter(encounter.key()).orElse(null) == encounter
                && instance.participants().contains(owner.getUUID()) && instance.dimension().equals(world.dimension())
                && instance.id().toString().equals(owner.getPersistentData().getString("slr_dungeon_instance")) && inside(instance, owner);
    }
    boolean duringHit() {
        return currentOwner() && owner.server.getTickCount() == captured && world.getEntity(target.getUUID()) == target
                && !excluded(owner) && !excluded(target);
    }
    boolean completedOriginal() {
        return currentOwner() && boss && instance.completed() && encounter.completed() && !target.isAlive()
                && target.deathTime > 0 && world.getEntity(target.getUUID()) == target;
    }
}

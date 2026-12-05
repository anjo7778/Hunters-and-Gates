package com.huntersandgates.monster;

import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

/** Only accepted original damage and currently visible native enemies supply tactical information. */
final class MonsterAdaptationRuntime {
    private MonsterAdaptationRuntime() {}

    static boolean visibleEnemy(MonsterGuardEntity guard, LivingEntity enemy) {
        if (enemy == null || enemy == guard || enemy.level() != guard.level() || !enemy.isAlive() || enemy.isRemoved()
                || enemy.isInvisible() || enemy instanceof Player p && (p.isCreative() || p.isSpectator())
                || guard.isAlliedTo(enemy) || !guard.canAttack(enemy) || guard.distanceToSqr(enemy) > 24 * 24
                || !(guard.level() instanceof ServerLevel level) || level.getEntity(enemy.getUUID()) != enemy
                || !MonsterTerrain.loadedArea(level, enemy.blockPosition(), 1)
                || !PowerCombat.hasLoadedLineOfSight(guard, enemy)) return false;
        return !(enemy instanceof MonsterGuardEntity other) || MonsterGuardRuntime.hostile(guard, other);
    }

    static void wounded(MonsterGuardEntity guard, DamageSource source, float lostHealth) {
        var saved = MonsterGuardRuntime.evolutionOwner(guard);
        if (saved == null || !Float.isFinite(lostHealth) || !Float.isFinite(guard.getMaxHealth())
                || lostHealth < Math.max(.5F, guard.getMaxHealth() * .005F)
                || source == null || !source.is(DamageTypeTags.IS_PROJECTILE)
                || !(source.getDirectEntity() instanceof Projectile projectile)
                || !(source.getEntity() instanceof LivingEntity enemy) || projectile.getOwner() != enemy
                || projectile.level() != guard.level() || projectile.isRemoved()
                || ((ServerLevel) guard.level()).getEntity(projectile.getUUID()) != projectile
                || !visibleEnemy(guard, enemy)
                || guard.getPersistentData().getBoolean("huntersgates_mastery_farm")
                || enemy.getPersistentData().getBoolean("huntersgates_mastery_farm")) return;
        boolean enabled = saved.state().difficulty().individualGrowth(EvolutionPolicyServer.monsterGrowthEnabled(guard.level().getServer()));
        if (!enabled) return;
        MonsterEvolutionRuntime.observe(guard);
        if (saved.state().adaptation().observe(saved.state(), guard.lease(), guard.individualId(),
                projectile.getUUID(), guard.level().getGameTime(), true)) saved.setDirty();
    }

    static int observations(MonsterGuardEntity guard, LivingEntity enemy) {
        var saved = MonsterGuardRuntime.evolutionOwner(guard);
        if (saved == null || !visibleEnemy(guard, enemy)) return 0;
        long day = saved.state().colony(guard.lease().home()).orElseThrow().lastDay();
        return saved.state().adaptation().memory(guard.individualId())
                .map(memory -> memory.retainedObservations(day)).orElse(0);
    }
}

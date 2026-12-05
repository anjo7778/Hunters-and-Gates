package com.huntersandgates.monster;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.EvolutionCombatMath;
import com.huntersandgates.society.EvolutionCombatScaling;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Native callbacks are admitted by the ecology's existing exact-body owner. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class MonsterEvolutionRuntime {
    private MonsterEvolutionRuntime() {}
    @SubscribeEvent public static void started(ServerStartedEvent event) {
        EvolutionCombatScaling.registerResolver(event.getServer(), "huntersgates:monster_evolution", MonsterEvolutionRuntime::resolve);
    }
    public static EvolutionCombatMath.Scale resolve(LivingEntity actor) {
        if (!(actor instanceof MonsterGuardEntity guard)) return null;
        var saved = MonsterGuardRuntime.evolutionOwner(guard); if (saved == null) return null;
        var profile = saved.state().evolution().individual(guard.individualId()).orElse(null);
        if (profile == null) return null;
        double strength = MonsterEvolution.strengthLog2(profile.progress());
        // Pausing future growth never deletes capability that was already earned.
        return new EvolutionCombatMath.Scale(strength, strength);
    }
    static void observe(MonsterGuardEntity guard) {
        var saved = MonsterGuardRuntime.evolutionOwner(guard); if (saved == null) return;
        boolean enabled = saved.state().difficulty().individualGrowth(EvolutionPolicyServer.monsterGrowthEnabled(guard.level().getServer()));
        if (saved.state().evolution().observe(saved.state(), guard.lease(), guard.individualId(), enabled)) saved.setDirty();
    }
    /** Called at the original actuallyHurt health write; standalone event-bus reports cannot supply this source. */
    public static void nativeWound(MonsterGuardEntity guard, net.minecraft.world.damagesource.DamageSource source,
                                   float before, float after) {
        if (Float.isFinite(before) && Float.isFinite(after) && before > after)
            MonsterAdaptationRuntime.wounded(guard, source, before - after);
    }
    static void completed(MonsterGuardEntity guard, LivingEntity victim) {
        var saved = MonsterGuardRuntime.exceptionalOwner(guard);
        if (saved == null || victim == null || victim.level() != guard.level() || !victim.isDeadOrDying()) return;
        boolean enabled = saved.state().difficulty().individualGrowth(EvolutionPolicyServer.monsterGrowthEnabled(guard.level().getServer()));
        // The actual native objective/death is necessary. Very weak physical
        // opponents pay no combat XP; the rising exact XP curve also reduces
        // returns from repeatedly defeating the same class of opponent.
        long xp = Float.isFinite(victim.getMaxHealth()) && victim.getMaxHealth() >= Math.max(12, guard.getMaxHealth() / 4) ? 125 : 0;
        if (saved.state().evolution().consume(saved.state(), guard.lease(), guard.individualId(), enabled, xp)) saved.setDirty();
    }
}

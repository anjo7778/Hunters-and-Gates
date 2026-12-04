package com.huntersandgates.test;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Passive test diagnostics, independently loadable when optional Society holders are excluded. */
public final class NativeWeaponRollObservation {
    private static final Map<HunterEntity, Rolls> TRACKED = new IdentityHashMap<>();

    static Rolls track(HunterEntity hunter, LivingEntity target) {
        var rolls = new Rolls(target);
        if (TRACKED.putIfAbsent(hunter, rolls) != null) throw new IllegalStateException("Duplicate native roll observer");
        return rolls;
    }

    static void untrack(Entity entity) { TRACKED.remove(entity); }

    /** Receives the original result; it has no replacement value, seed or damage control. */
    public static void observe(HunterEntity hunter, LivingEntity target, String role, String skill,
                               double accuracy, boolean hit) {
        var evidence = TRACKED.get(hunter);
        if (evidence == null || evidence.target != target) return;
        evidence.attempts++;
        if (hit) evidence.hits++;
        evidence.accuracy = accuracy;
        if (evidence.attempts <= 12) com.mojang.logging.LogUtils.getLogger().info(
                "HG_NATIVE_AXE_ROLL class={} skill={} nativeHit={} accuracy={} distance={} tick={}",
                role, skill, hit, accuracy, hunter.distanceTo(target), hunter.level().getGameTime());
    }

    static final class Rolls {
        final LivingEntity target;
        int attempts;
        int hits;
        double accuracy;
        Rolls(LivingEntity target) { this.target = target; }
    }

    private NativeWeaponRollObservation() {}
}

package com.huntersandgates.society;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.solocraft.entity.HunterEntity;

/** Observes the pinned SLR block branch; native code still chooses and performs the defense. */
public final class NativeSocietyGuardBridge {
    private static final String DEFENSE_COOLDOWN = "slr_hunter_defense_cd";
    private static final Map<HunterEntity, Integer> DEFENSE_TICKS = new WeakHashMap<>();

    private NativeSocietyGuardBridge() {}

    /**
     * Fresh-draw capability only: SLR 1.3.3 gives these classes an actual block branch.
     * Match native syncIdentity's null/blank Fighter fallback and otherwise exact names.
     * Existing/legacy holdings are preserved even if their current class cannot charge them.
     */
    public static boolean canAcquireFamily(SocietyHunterProfile profile, String familyId) {
        if (!"kinetic".equals(familyId)) return true;
        if (profile == null) return false;
        String hunterClass = profile.hunterClass;
        if (hunterClass == null || hunterClass.isBlank()) hunterClass = "Fighter";
        return switch (hunterClass) {
            case "Tanker", "Fighter", "Assassin" -> true;
            default -> false;
        };
    }

    /**
     * A block cancels this incoming hit before armor or potion reductions. The captured
     * amount is the attack canceled by that branch, not estimated damage from a pose.
     * The original method is called exactly once, including for unsupported actors/events.
     */
    public static boolean observeBlock(ICancellableEvent event, LivingEntity defender, Entity attacker,
                                       int rank, boolean tanker, Operation<Boolean> original) {
        var incoming = event instanceof LivingIncomingDamageEvent damage ? damage : null;
        var source = incoming == null ? null : incoming.getSource();
        float amount = incoming == null ? 0 : incoming.getAmount();
        boolean candidate = incoming != null && !incoming.isCanceled()
                && Float.isFinite(amount) && amount > 0 && matches(incoming, defender, attacker);

        boolean blocked = original.call(event, defender, attacker, rank, tanker);

        if (candidate && blocked && incoming.isCanceled() && incoming.getSource() == source
                && matches(incoming, defender, attacker)) {
            PowerCombat.recordGuard(defender, amount);
        }
        return blocked;
    }

    private static boolean matches(LivingIncomingDamageEvent incoming, LivingEntity defender, Entity attacker) {
        if (!(defender instanceof HunterEntity hunter) || incoming.getEntity() != hunter
                || incoming.getSource() == null || incoming.getSource().getEntity() != attacker
                || !(attacker instanceof LivingEntity livingAttacker)) return false;
        return NativeSocietyPowerBridge.canUseAbility(hunter, PowerCatalog.get().abilities().get("kinetic_release"))
                && NativeSocietyPowerBridge.validTarget(hunter, livingAttacker);
    }

    /**
     * Society suppresses SLR's procedural tick, including its native defense countdown.
     * Restore only that counter in the existing entity tick; do not run the suppressed AI
     * or advance SLR's unrelated skill/backline-dodge counters.
     */
    public static void tickDefense(HunterEntity hunter) {
        if (hunter == null || !(hunter.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || hunter.isRemoved() || !hunter.isAlive()
                || !NativeSocietyPowerBridge.isManaged(hunter)) return;
        int tick = level.getServer().getTickCount();
        Integer previous = DEFENSE_TICKS.put(hunter, tick);
        if (previous != null && previous == tick) return;
        var data = hunter.getPersistentData();
        int remaining = data.getInt(DEFENSE_COOLDOWN);
        if (remaining > 0) data.putInt(DEFENSE_COOLDOWN, remaining - 1);
    }
}

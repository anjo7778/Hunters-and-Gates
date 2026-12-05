package com.huntersandgates.evolution.combat;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.PowerProgression;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.solocraft.api.HunterMana;

/** The original timed ability owns the entire lifetime. No saved mask or second resource ledger exists. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class ManaConcealmentRuntime {
    public static boolean technique(String id) { return ManaConcealmentRules.ID.equals(id); }

    public static boolean continues(LivingEntity actor) {
        return actor != null && actor.level() instanceof ServerLevel level && level.getServer().isSameThread()
                && actor.isAlive() && !actor.isRemoved() && !actor.isSpectator()
                && !actor.isSprinting() && !actor.isSleeping() && !actor.isUsingItem() && !actor.isPassenger()
                && SupernaturalCombatRuntime.enabled(actor) && !PowerOperations.suppressed(actor);
    }

    public static boolean mayBegin(LivingEntity actor, PowerEngine.StepLease lease) {
        var ability = PowerCatalog.get().abilities().get(ManaConcealmentRules.ID);
        return continues(actor) && ability != null && lease != null && technique(lease.abilityId())
                && ability.family().equals("nen") && ability.steps().size() == 1
                && lease.step() == ability.steps().getFirst() && lease.valid(actor)
                && !HunterMana.isFree(actor)
                && PowerProgression.effective(actor, "nen").ordinal() >= PowerMastery.INTERMEDIATE.ordinal()
                && PowerRuntime.activeCount(actor) == 0 && PowerOperations.activeCount(actor) == 0
                && PowerCombat.activeConstructs(actor) == 0;
    }

    /** Existing hostility, loaded visibility, range and target limits still select every actual candidate. */
    public static boolean maySense(LivingEntity observer, LivingEntity target, PowerEngine.StepLease lease) {
        if (observer == null || target == null || lease == null || !lease.valid(observer)
                || lease.step().type() != PowerCatalog.Operator.CONTROL || !lease.step().text("mode", "").equals("sense")) return false;
        if (!PowerRuntime.manaVeiled(target)) return true;
        var ability = PowerCatalog.get().abilities().get(lease.abilityId());
        if (ability == null) return false;
        return ManaConcealmentRules.sensed(true, PowerProgression.effective(target, "nen").ordinal(),
                PowerProgression.effective(observer, ability.family()).ordinal(), observer.distanceToSqr(target));
    }

    /** Called only after the scanner's original public-disclosure and explicit player-consent gates. */
    public static double measuredSignal(LivingEntity target, double current, double effectiveMaximum, double calibration) {
        return ManaConcealmentRules.signal(PowerRuntime.manaVeiled(target), current, effectiveMaximum, calibration);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damaged(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide || !Float.isFinite(event.getNewDamage()) || event.getNewDamage() <= 0) return;
        // Actual injury interrupts concentration; an actual outgoing hit also reveals its source.
        // Cancelled, fully absorbed and rejected hits produce no positive native damage here.
        PowerRuntime.interruptManaVeil(event.getEntity());
        if (event.getSource().getEntity() instanceof LivingEntity source) PowerRuntime.interruptManaVeil(source);
    }

    private ManaConcealmentRuntime() {}
}

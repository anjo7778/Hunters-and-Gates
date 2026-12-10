package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchLineages;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Finite retaliation from actual damage to the owner or native allies. No verdict is fabricated from mere proximity. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class MonarchJudgmentDomain extends LeasedFamilyController {
    private static final Map<LivingEntity, MonarchJudgmentDomain> ACTIVE = new WeakHashMap<>();
    private FamilyExecution source;
    private MonarchJudgmentRules receipts;
    private PowerEffectEntity field;
    private int discharges;
    private double returned;

    public MonarchJudgmentDomain(EntityType<? extends MonarchJudgmentDomain> type, Level level) { super(type, level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) {}
    @Override protected boolean followsOwner() { return true; }
    @Override protected boolean initialize(FamilyExecution execution) {
        if (execution.hostiles(7, 1).isEmpty() || ACTIVE.size() >= 64 || ACTIVE.containsKey(execution.actor())) return false;
        source = execution;
        receipts = new MonarchJudgmentRules(MonarchLineages.has(execution.actor(), MonarchLineages.VERDICT));
        ACTIVE.put(execution.actor(), this);
        return true;
    }
    private boolean visibleHostile(LivingEntity target) {
        return source != null && source.valid() && target != null && target.isAlive() && !target.isRemoved()
                && target.level() == level() && target.distanceToSqr(source.actor()) <= 49
                && NativeHunterAccess.isValidTarget(source.actor(), target)
                && PowerCombat.hasLoadedLineOfSight(source.actor(), target);
    }
    @SubscribeEvent public static void confirmedHarm(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide || !Float.isFinite(event.getNewDamage()) || event.getNewDamage() <= 0
                || !(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        for (var domain : java.util.List.copyOf(ACTIVE.values())) {
            if (domain.isRemoved() || !domain.isAddedToLevel() || !domain.leaseValid() || !domain.visibleHostile(attacker)) continue;
            var actor = domain.source.actor();
            var victim = event.getEntity();
            if (victim.level() == actor.level() && victim.distanceToSqr(actor) <= 49
                    && PowerTargets.ally(actor, victim) && PowerCombat.hasLoadedLineOfSight(actor, victim))
                domain.receipts.observe(attacker.getUUID(), event.getNewDamage());
        }
    }
    @Override protected void serverTick(FamilyExecution execution, int age) {
        if (age == 1) {
            field = execution.effect(PowerEffectEntity.DOME, execution.actor().position(), execution.actor().position().add(0, 1, 0), 7, 180);
            if (field != null) field.follow().mode("monarch_judgment");
        }
        // Only the at-most-eight already-recorded attackers are checked between pulses.
        var visible = new HashSet<UUID>();
        for (var id : receipts.targets()) {
            var entity = execution.level().getEntity(id);
            if (entity instanceof LivingEntity target && visibleHostile(target)) visible.add(id);
            else if (entity instanceof LivingEntity target) PowerOperations.releaseControl(execution.actor(), target, execution.lease());
        }
        receipts.retain(visible);
        if (age % 20 != 0) return;
        for (var id : receipts.targets()) {
            if (!execution.valid()) break;
            var entity = execution.level().getEntity(id);
            if (!(entity instanceof LivingEntity target) || !visibleHostile(target)) continue;
            double quote = receipts.quote(id);
            if (quote <= 0) continue;
            float before = target.getHealth() + target.getAbsorptionAmount();
            if (execution.hit(target, quote) && target.getHealth() + target.getAbsorptionAmount() < before && receipts.commit(id, quote)) {
                discharges++;
                returned += quote;
                execution.effect(PowerEffectEntity.TETHER, execution.actor().getEyePosition(), target.getEyePosition(), .16f, 12);
                if (quote >= 2) execution.controlNew(target, "blue_soul", MonarchLineages.has(execution.actor(), MonarchLineages.DISCIPLINE) ? 30 : 20);
            }
        }
    }
    public int discharges() { return discharges; }
    public double returned() { return returned; }
    @Override protected void cleanup(FamilyExecution execution) {
        ACTIVE.remove(execution.actor(), this);
        PowerOperations.releaseControls(execution.actor(), execution.lease());
        if (field != null) field.discard();
        if (receipts != null) receipts.clear();
        source = null;
    }
}

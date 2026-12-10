package com.huntersandgates.families.destruction;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One source locks its direction before three visible volleys. Moving behind cover or outside the cone avoids it. */
public final class DestructionBreath extends LeasedFamilyController {
    private Vec3 direction = Vec3.ZERO;
    private int volleys, hits;
    private final List<PowerEffectEntity> effects = new ArrayList<>();

    public DestructionBreath(EntityType<? extends DestructionBreath> type, Level level) { super(type, level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) {}
    @Override protected boolean followsOwner() { return true; }
    @Override protected boolean initialize(FamilyExecution execution) {
        direction = PowerTargets.aim(execution.actor()).normalize();
        return direction.lengthSqr() > .9 && execution.hostiles(24, 8).stream().anyMatch(target -> covered(execution, target));
    }
    private boolean covered(FamilyExecution execution, LivingEntity target) {
        var displacement = target.getEyePosition().subtract(execution.actor().getEyePosition());
        return DestructionBreathRules.covered(displacement.lengthSqr(), displacement.dot(direction))
                && PowerCombat.hasLoadedLineOfSight(execution.actor(), target);
    }
    @Override protected void serverTick(FamilyExecution execution, int age) {
        var origin = execution.actor().getEyePosition();
        if (age == 1) {
            var effect = execution.effect(PowerEffectEntity.SIGIL, origin, origin.add(direction), .9f, DestructionBreathRules.CHARGE);
            if (effect != null) effects.add(effect.mode("monarch_ruin"));
        }
        if (!DestructionBreathRules.fires(age)) return;
        volleys++;
        // The visual ray clips at the same loaded terrain boundary; no blocks are removed.
        var tip = PowerCombat.blockedEnd(execution.level(), execution.actor(), origin, origin.add(direction.scale(23)));
        var effect = execution.effect(PowerEffectEntity.ARC, origin, tip, .65f, 14);
        if (effect != null) effects.add(effect.mode("monarch_ruin"));
        for (var target : execution.hostiles(24, 8)) {
            if (!execution.valid()) break;
            if (!covered(execution, target)) continue;
            float before = target.getHealth() + target.getAbsorptionAmount();
            if (execution.hit(target, execution.step().number("damage", 10))
                    && target.getHealth() + target.getAbsorptionAmount() < before) hits++;
        }
        effects.removeIf(effectEntity -> effectEntity.isRemoved());
    }
    public int volleys() { return volleys; }
    public int hits() { return hits; }
    @Override protected void cleanup(FamilyExecution execution) { effects.forEach(PowerEffectEntity::discard); effects.clear(); }
}

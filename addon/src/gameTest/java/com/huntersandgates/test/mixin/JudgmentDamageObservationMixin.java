package com.huntersandgates.test.mixin;

import com.huntersandgates.families.sans.MonarchJudgmentDomain;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.test.JudgmentDamageObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Test-only observation; delegates every original Judgment hit exactly once without changing its arguments or result. */
@Mixin(value = MonarchJudgmentDomain.class, remap = false)
public abstract class JudgmentDamageObservationMixin {
    @WrapOperation(method = "serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
            at = @At(value = "INVOKE", target = "Lcom/huntersandgates/platform/extensions/FamilyExecution;hit(Lnet/minecraft/world/entity/LivingEntity;D)Z"),
            require = 1, expect = 1, allow = 1)
    private boolean observeOriginalHit(FamilyExecution execution, LivingEntity target, double damage, Operation<Boolean> original) {
        var call = JudgmentDamageObservation.beginHit((MonarchJudgmentDomain) (Object) this, target, damage);
        boolean returned = false, result = false;
        try { result = original.call(execution, target, damage); returned = true; return result; }
        finally { JudgmentDamageObservation.endHit(call, returned, result); }
    }
}

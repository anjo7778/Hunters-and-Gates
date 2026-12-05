package com.huntersandgates.progression.epic.mixin;

import com.huntersandgates.progression.epic.NativeEpicPhysicalRuntime;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.api.event.types.entity.ModifyBaseDamageEvent;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

@Mixin(value = LivingEntityPatch.class, remap = false)
public abstract class EpicPhysicalBaseDamageMixin {
    @WrapMethod(method = "getModifiedBaseDamage(F)F", require = 1, expect = 1, allow = 1)
    private float hg$baseScope(float amount, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.base((LivingEntityPatch<?>) (Object) this, amount, () -> original.call(amount));
    }

    @WrapOperation(method = "getModifiedBaseDamage(F)F",
            at = @At(value = "INVOKE", target = "Lyesman/epicfight/api/event/types/entity/ModifyBaseDamageEvent;calculateModifiedDamage()F"),
            require = 1, expect = 1, allow = 1)
    private float hg$actualEventEvaluation(ModifyBaseDamageEvent event, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.evaluationCall(event, () -> original.call(event));
    }
}

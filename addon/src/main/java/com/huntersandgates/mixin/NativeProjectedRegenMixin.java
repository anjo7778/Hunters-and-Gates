package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.solocraft.procedures.ManaRegenProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Change only the Intelligence contribution inside the original regeneration
 * operation. Suppression, extra per-tick regen, cap, and Sans's actual-gain
 * wrapper remain owned by their existing paths. */
@Mixin(value = ManaRegenProcedure.class, remap = false)
public abstract class NativeProjectedRegenMixin {
    @WrapOperation(method = "execute(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/util/TemporaryStatBonusManager;effectiveIntelligence(Lnet/minecraft/world/entity/Entity;)D"), require = 1, allow = 1)
    private static double hg$uncappedRegenIntelligence(Entity actor, Operation<Double> original) {
        return NativeStatProjectionConfig.linear(original.call(actor));
    }
}

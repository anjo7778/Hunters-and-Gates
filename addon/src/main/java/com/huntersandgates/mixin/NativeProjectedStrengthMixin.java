package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.solocraft.procedures.StrengthUpdateProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only the native linear attack attribute. Keep existing effective-stat readers,
 * equipment contribution sources, and the already-softened spell pipeline intact. */
@Mixin(value = StrengthUpdateProcedure.class, remap = false)
public abstract class NativeProjectedStrengthMixin {
    @WrapOperation(method = "execute(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/util/TemporaryStatBonusManager;effectiveStrength(Lnet/minecraft/world/entity/Entity;)D"), require = 1, allow = 1)
    private static double hg$uncappedStrength(Entity actor, Operation<Double> original) {
        return NativeStatProjectionConfig.linear(original.call(actor));
    }
}

package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePlayerLevelArithmetic;
import com.huntersandgates.progression.NativePlayerLevelRuntime;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.SLRSetLevelProcedure;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Original administrator authority, requested level and decrease behavior remain unchanged. */
@Mixin(value = SLRSetLevelProcedure.class, remap = false)
public abstract class NativePlayerSetLevelRewardMixin {
    @Inject(method = "lambda$setLevel$0(ILnet/minecraft/world/entity/Entity;Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;)V",
            at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1, remap = false)
    private static void hg$checkIncreasingBalancesBeforeAnyNativeWrite(int requestedLevel, Entity actor,
            SololevelingModVariables.PlayerVariables state, CallbackInfo callback) {
        if (!NativePlayerLevelRuntime.permitsAdminIncrease(actor, requestedLevel, state)) callback.cancel();
    }

    @WrapOperation(method = "lambda$setLevel$0(ILnet/minecraft/world/entity/Entity;Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;)V",
            at = @At(value = "FIELD", target = "Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;SkillPoints:D",
                    opcode = Opcodes.PUTFIELD, ordinal = 0, remap = false),
            require = 1, expect = 1, allow = 1, remap = false)
    private static void hg$preserveWideAdminSkillReward(SololevelingModVariables.PlayerVariables state,
            double narrowResult, Operation<Void> original, @Local(argsOnly = true) int requestedLevel,
            @Local(index = 3) int previousLevelFloor) {
        original.call(state, state.SkillPoints
                + NativePlayerLevelArithmetic.skillPointsForIncrease(requestedLevel, previousLevelFloor));
    }
}

package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePlayerLevelArithmetic;
import com.huntersandgates.progression.NativePlayerLevelRuntime;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.world.entity.Entity;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.LevelUpProcedure;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The pinned native loop's locals change; all original settlement after the loop stays original. */
@Mixin(value = LevelUpProcedure.class, remap = false)
public abstract class NativePlayerLevelArithmeticMixin {
    @WrapOperation(method = "lambda$execute$0(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;DDDLnet/solocraft/network/SololevelingModVariables$PlayerVariables;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/util/LevelCapRules;isCapped(II)Z", ordinal = 0, remap = false),
            require = 1, expect = 1, allow = 1, remap = false)
    private static boolean hg$resolveOriginalLoopOnce(int currentLevel, int resolvedCap, Operation<Boolean> original,
            @Local(argsOnly = true) Entity actor, @Local(argsOnly = true) SololevelingModVariables.PlayerVariables state,
            @Local(index = 15) LocalIntRef level, @Local(index = 16) LocalDoubleRef xp) {
        if (original.call(currentLevel, resolvedCap)) {
            NativePlayerLevelRuntime.observed(actor, NativePlayerLevelArithmetic.Status.CAPPED);
            return true;
        }
        var result = NativePlayerLevelRuntime.prepare(state, resolvedCap);
        NativePlayerLevelRuntime.observed(actor, result.status());
        if (result.advances()) { level.set(result.level()); xp.set(result.xp()); }
        // Only this first loop-condition call is wrapped. Returning true ends
        // the local loop; the later native real-cap check is not replaced.
        return true;
    }

    @WrapOperation(method = "lambda$execute$0(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;DDDLnet/solocraft/network/SololevelingModVariables$PlayerVariables;)V",
            at = @At(value = "FIELD", target = "Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;SkillPoints:D",
                    opcode = Opcodes.PUTFIELD, ordinal = 0, remap = false),
            require = 1, expect = 1, allow = 1, remap = false)
    private static void hg$preserveWideOriginalSkillReward(SololevelingModVariables.PlayerVariables state,
            double narrowResult, Operation<Void> original, @Local(index = 20) int gainedLevels) {
        // The preflight ran before any native field changed. In this pinned
        // method no intervening producer writes SkillPoints before this write.
        original.call(state, state.SkillPoints + NativePlayerLevelArithmetic.skillPointsForLevels(gainedLevels));
    }
}

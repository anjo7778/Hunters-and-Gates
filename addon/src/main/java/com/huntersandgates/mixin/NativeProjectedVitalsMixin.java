package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.PlayerVitalSync;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The two raw Vitality consumers bypass HunterStats. Preserve their native attribute
 * owners. The original respawn refill is reconciled with the actual mana maximum
 * before its normal sync; no ordinary refresh gains mana or heals. */
@Mixin(value = PlayerVitalSync.class, remap = false)
public abstract class NativeProjectedVitalsMixin {
    @ModifyExpressionValue(method = "lambda$applyDerivedAttributes$0",
            at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;Vitality:D"), require = 2, allow = 2)
    private static double hg$uncappedVitality(double raw) { return NativeStatProjectionConfig.linear(raw); }

    @WrapOperation(method = "lambda$restoreAfterRespawn$1", at = @At(value = "INVOKE",
            target = "Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;syncPlayerVariables(Lnet/minecraft/world/entity/Entity;)V"), require = 1, allow = 1)
    private static void hg$correctActualRespawnMaximum(SololevelingModVariables.PlayerVariables state, Entity actor, Operation<Void> original) {
        if (NativeStatProjectionConfig.enabled() && actor instanceof ServerPlayer player && !player.isCreative()) {
            double max = HunterMana.maximum(player);
            if (Double.isFinite(max) && max > 0) { state.Mana = max; state.MP = max; }
        }
        original.call(state, actor);
    }
}

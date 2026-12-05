package com.huntersandgates.mixin;

import com.huntersandgates.dungeon.suppression.SuppressionGateRuntime;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.UseSkillOnKeyPressedProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native selected spell refusal precedes QTE/urgency/payment preparation. */
@Mixin(value = UseSkillOnKeyPressedProcedure.class, remap = false)
public abstract class SuppressionSkillDispatchMixin {
    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private static void hg$beforeNativeMageDispatch(LevelAccessor level, double x, double y, double z,
            Entity actor, CallbackInfo callback) {
        if (actor == null || actor.level().isClientSide) return;
        var state = actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
        String selected = state == null || state.isEmpty() ? null : state.get().PselectedPower;
        if (!SuppressionGateRuntime.allowsNativeSkill(actor, selected)) {
            SuppressionGateRuntime.refused(actor); callback.cancel();
        }
    }
}

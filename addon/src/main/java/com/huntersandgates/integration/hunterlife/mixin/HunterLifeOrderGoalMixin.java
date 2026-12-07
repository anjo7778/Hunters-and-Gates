package com.huntersandgates.integration.hunterlife.mixin;

import com.huntersandgates.integration.hunterlife.HunterLifeDutyBridge;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.hunterbond.ai.HunterOrderGoal", remap = false)
public abstract class HunterLifeOrderGoalMixin {
    @Shadow @Final private Mob mob;
    @Inject(method = "canUse()Z", at = @At("HEAD"), cancellable = true, require = 1)
    private void hg$dutyOwnsMovement(CallbackInfoReturnable<Boolean> result) {
        if (HunterLifeDutyBridge.committed(mob)) result.setReturnValue(false);
    }
}

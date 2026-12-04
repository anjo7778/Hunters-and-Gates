package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.ForgePresentation;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A bounded workstation goal must precede native idle goals in the selector's
 * insertion order. The original combat, following and safety goals remain. */
@Mixin(value=HunterEntity.class,remap=false)
public abstract class ForgeMovementGoalMixin {
    @Inject(method="registerGoals()V",at=@At("HEAD"))
    private void huntersgates$registerWorkstationMovement(CallbackInfo callback){
        ForgePresentation.registerMovementGoal((HunterEntity)(Object)this);
    }
}

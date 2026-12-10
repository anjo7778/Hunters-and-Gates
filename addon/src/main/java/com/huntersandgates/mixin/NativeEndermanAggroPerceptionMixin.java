package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The native five-tick stare acquisition can aim at a subject before Mob.target is assigned. */
@Mixin(targets = "net.minecraft.world.entity.monster.EnderMan$EndermanLookForPlayerGoal")
public abstract class NativeEndermanAggroPerceptionMixin {
    @Shadow @Final private EnderMan enderman;
    @Shadow private Player pendingTarget;

    @Inject(method = "canUse", at = @At("RETURN"), cancellable = true)
    private void huntersgates$perceivedPendingStart(CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() && NativePerceptionGate.blocksSubject(enderman, pendingTarget))
            callback.setReturnValue(false);
    }

    @Inject(method = "canContinueToUse", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedPendingAim(CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksSubject(enderman, pendingTarget)) callback.setReturnValue(false);
    }
}

package com.huntersandgates.integration.hunterlife.mixin;

import com.huntersandgates.integration.hunterlife.HunterLifeDutyBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.hunterbond.HunterBondSafety309", remap = false)
public abstract class HunterLifeTeleportMixin {
    @Inject(method = "safeTeleport(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/server/level/ServerPlayer;)Z",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void hg$keepAssignedHunter(Mob mob, ServerPlayer player, CallbackInfoReturnable<Boolean> result) {
        if (HunterLifeDutyBridge.committed(mob)) result.setReturnValue(false);
    }
}

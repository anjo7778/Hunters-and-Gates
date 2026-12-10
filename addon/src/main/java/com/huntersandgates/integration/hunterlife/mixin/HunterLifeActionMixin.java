package com.huntersandgates.integration.hunterlife.mixin;

import com.huntersandgates.integration.hunterlife.HunterLifeDutyBridge;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.hunterbond.HunterService", remap = false)
public abstract class HunterLifeActionMixin {
    @Inject(method = "handleAction(Lnet/minecraft/server/level/ServerPlayer;Lcom/hunterbond/net/HunterActionPayload;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void hg$preserveDuty(ServerPlayer player, @Coerce Object payload, CallbackInfo ci) {
        if (HunterLifeDutyBridge.denyAction(player, payload)) ci.cancel();
    }
}

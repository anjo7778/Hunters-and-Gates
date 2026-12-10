package com.huntersandgates.integration.hunterlife.mixin;

import com.huntersandgates.integration.hunterlife.HunterLifeBridge;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.hunterbond.HelpManager", remap = false)
public abstract class HunterLifePhoneMixin {
    @Inject(method = "hasDevice(Lnet/minecraft/server/level/ServerPlayer;)Z", at = @At("RETURN"), cancellable = true, require = 1)
    private static void hg$boundPhone(ServerPlayer player, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() && HunterLifeBridge.ownsPhone(player)) result.setReturnValue(true);
    }
}

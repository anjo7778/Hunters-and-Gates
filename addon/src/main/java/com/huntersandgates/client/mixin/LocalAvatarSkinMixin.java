package com.huntersandgates.client.mixin;

import com.huntersandgates.client.appearance.LocalAvatarSkins;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve native account, cape and elytra fallback; override only local appearance. */
@Mixin(AbstractClientPlayer.class)
public abstract class LocalAvatarSkinMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void huntersgates$localAvatar(CallbackInfoReturnable<PlayerSkin> ci) {
        ci.setReturnValue(LocalAvatarSkins.override((AbstractClientPlayer)(Object)this, ci.getReturnValue()));
    }
}

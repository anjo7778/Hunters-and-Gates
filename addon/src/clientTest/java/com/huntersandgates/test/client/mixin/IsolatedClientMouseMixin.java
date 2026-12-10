package com.huntersandgates.test.client.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Opt-in operating-system pointer isolation for the disposable local renderer.
 * This client-test class is excluded from the production addon. */
@Mixin(MouseHandler.class)
public abstract class IsolatedClientMouseMixin {
    @Inject(method={"grabMouse","releaseMouse"},at=@At("HEAD"),cancellable=true)
    private void hg$offscreenPointerGuard(CallbackInfo callback) {
        if(Boolean.getBoolean("huntersgates.cityPreviewOffscreen"))callback.cancel();
    }
}

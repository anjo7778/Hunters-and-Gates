package com.huntersandgates.test.client.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Local isolated desktop verification never needs operating-system pointer capture. */
@Mixin(MouseHandler.class)
public abstract class IsolatedSmokeMouseMixin {
    @Inject(method={"grabMouse","releaseMouse"},at=@At("HEAD"),cancellable=true)
    private void hg$isolatedPointerGuard(CallbackInfo callback) {
        if(Boolean.getBoolean("huntersgates.isolatedSmokeOffscreen"))callback.cancel();
    }
}

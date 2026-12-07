package com.huntersandgates.test.city.mixin;

import com.huntersandgates.test.city.OffscreenInputGuard;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The isolated local renderer needs no operating-system pointer capture or release. */
@Mixin(MouseHandler.class)
public abstract class IsolatedPreviewMouseMixin implements OffscreenInputGuard {
    @Inject(method={"grabMouse","releaseMouse"},at=@At("HEAD"),cancellable=true)
    private void hg$offscreenPointerGuard(CallbackInfo callback) {
        if(Boolean.getBoolean("huntersgates.cityPreviewOffscreen"))callback.cancel();
    }
}

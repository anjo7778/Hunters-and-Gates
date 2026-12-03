package com.huntersandgates.client.mixin;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Camera's native setter maintains its cached block position. */
@Mixin(Camera.class)
public interface CameraPositionInvoker {
    @Invoker("setPosition")
    void huntersgates$setPosition(double x,double y,double z);
}

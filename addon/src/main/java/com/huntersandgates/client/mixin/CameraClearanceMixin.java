package com.huntersandgates.client.mixin;

import com.huntersandgates.client.appearance.NativeCameraClearance;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apply local third-person wall clearance after the native camera setup. */
@Mixin(Camera.class)
public abstract class CameraClearanceMixin {
    @Inject(method="setup",at=@At("RETURN"))
    private void huntersgates$clearance(BlockGetter level,Entity entity,boolean detached,
                                      boolean reverse,float partialTick,CallbackInfo ci){
        NativeCameraClearance.correct((Camera)(Object)this,partialTick);
    }
}

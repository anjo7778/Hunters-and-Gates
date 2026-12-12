package com.huntersandgates.client.mixin;

import com.huntersandgates.progression.SharedProgressionWorldPolicy;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve the native full-value text and controls while fitting the actual
 * localized glyph width. The pinned native minimum font scale otherwise lets
 * wide point banks and stats overflow their allotted cell. */
@Pseudo @Mixin(targets="com.nexs.sls.client.hud.AbstractSLRWindow",remap=false)
public abstract class NativeSlsStatusFitMixin {
    @WrapOperation(method="drawFittedText(Lcom/mojang/blaze3d/vertex/PoseStack;Ljava/lang/String;FFIFFF)V",
            at=@At(value="INVOKE",target="Ljava/lang/Math;max(FF)F"),require=1,allow=1)
    private float hg$fitWideStatusText(float minimum,float fitted,Operation<Float> original){
        if(SharedProgressionWorldPolicy.active()&&getClass().getName().equals("com.nexs.sls.client.hud.StatusWindow")
                &&Float.isFinite(fitted)&&fitted>0)return fitted;
        return original.call(minimum,fitted);
    }
}

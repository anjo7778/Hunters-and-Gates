package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.UncappedProgressionHudProbe;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Observe final cleaned glyphs and the actual native draw scale, not a preview. */
@Pseudo @Mixin(targets="com.nexs.sls.client.hud.AbstractSLRWindow",remap=false)
public abstract class NativeStatHudFitObservationMixin {
    @WrapOperation(method="drawFittedText(Lcom/mojang/blaze3d/vertex/PoseStack;Ljava/lang/String;FFIFFF)V",
            at=@At(value="INVOKE",target="Lcom/nexs/sls/client/hud/AbstractSLRWindow;drawText(Lcom/mojang/blaze3d/vertex/PoseStack;Ljava/lang/String;FFIF)V"),require=1,allow=1)
    private void hg$actualGlyphBounds(@Coerce Object window,PoseStack poses,String text,float x,float y,int color,float scale,
            Operation<Void> original,@Local(argsOnly=true,ordinal=3)float maximum){
        UncappedProgressionHudProbe.fitted(window,text,Minecraft.getInstance().font.width(text),scale,maximum);
        original.call(window,poses,text,x,y,color,scale);
    }
}

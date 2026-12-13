package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.families.sans.client.ranged.RangedHudClient;
import com.huntersandgates.families.sans.client.ranged.RangedPresentationPreferences;
import com.huntersandgates.test.client.SansRangedClientProof;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe only after the real non-editor panel drew and after the HUD pass. */
@Mixin(value=RangedHudClient.class,remap=false)
abstract class NativeSansHudReceiptMixin {
    @Inject(method="renderPanel",at=@At("TAIL"),require=1)
    private static void hg$panel(GuiGraphics g,RangedPresentationPreferences.Hud h,boolean editor,CallbackInfo ci){
        if(!editor&&Boolean.getBoolean("huntersgates.sansRangedClient"))SansRangedClientProof.panelDrawn(g,h);
    }
    @Inject(method="render",at=@At("RETURN"),require=1)
    private static void hg$pass(RenderGuiEvent.Post event,CallbackInfo ci){
        if(Boolean.getBoolean("huntersgates.sansRangedClient"))SansRangedClientProof.completedHudPass();
    }
}

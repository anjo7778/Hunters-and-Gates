package com.huntersandgates.client.mixin;

import com.huntersandgates.client.settings.NativeCombatPresentation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Modern native vitals only. Native legacy mode retains its original renderer. */
@Mixin(targets="net.solocraft.client.screens.MPOverlayOverlay",remap=false)
public abstract class NativeVitalsThemeMixin {
    @Redirect(method="renderSystemHud",at=@At(value="FIELD",target="Lnet/minecraft/client/Minecraft;font:Lnet/minecraft/client/gui/Font;",opcode=Opcodes.GETFIELD,remap=false),remap=false,require=1)
    private static Font huntersgates$hudFont(Minecraft mc){return NativeCombatPresentation.hudFont(mc);}
    @Inject(method="drawPanel",at=@At("HEAD"),cancellable=true,remap=false,require=1)
    private static void huntersgates$panel(GuiGraphics g,int x,int y,int w,int h,int bg,int accent,CallbackInfo ci){
        NativeCombatPresentation.panel(g,x,y,w,h);ci.cancel();
    }
    @Inject(method="drawLabeledBar",at=@At("HEAD"),cancellable=true,remap=false,require=1)
    private static void huntersgates$bar(GuiGraphics g,Font font,String label,float value,float max,int x,int y,int w,int h,
                                       int trackColor,int fillColor,int hotColor,CallbackInfo ci){
        NativeCombatPresentation.vitalBar(g,font,label,value,max,x,y,w,h,fillColor,hotColor);ci.cancel();
    }
}

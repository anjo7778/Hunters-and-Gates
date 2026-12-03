package com.huntersandgates.client.mixin;

import com.huntersandgates.client.settings.NativeCombatPresentation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Native SLR combat strip: do not recreate slot selection, cooldown or input logic. */
@Mixin(targets="net.solocraft.client.screens.DisplayOverlay",remap=false)
public abstract class NativeSkillBarThemeMixin {
    @Redirect(method="eventHandler",at=@At(value="FIELD",target="Lnet/minecraft/client/Minecraft;font:Lnet/minecraft/client/gui/Font;",opcode=Opcodes.GETFIELD,remap=false),remap=false,require=1)
    private static Font huntersgates$skillFont(Minecraft mc){return NativeCombatPresentation.hudFont(mc);}
    @Redirect(method="eventHandler",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V",remap=false),remap=false,require=1)
    private static void huntersgates$skillChrome(GuiGraphics g,ResourceLocation texture,int x,int y,float u,float v,int w,int h,int tw,int th){
        if(!NativeCombatPresentation.skillChrome(g,texture,x,y,u,v,w,h,tw,th))g.blit(texture,x,y,u,v,w,h,tw,th);
    }
    @Redirect(method="eventHandler",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I",remap=false),remap=false,require=1)
    private static int huntersgates$fitLabel(GuiGraphics g,Font font,String value,int x,int y,int color,boolean shadow){
        return NativeCombatPresentation.skillLabel(g,font,value,x,y,color,shadow);
    }
}

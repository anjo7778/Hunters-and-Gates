package com.huntersandgates.client.mixin;

import com.huntersandgates.client.settings.NativeCombatPresentation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Preserve native tooltip, button placement and slot actions; fit only its skill-name component. */
@Mixin(targets="net.solocraft.client.gui.EquippedAbilitiesScreen",remap=false)
public abstract class NativeEquippedLabelMixin {
    @Redirect(method="renderLabels",at=@At(value="INVOKE",
            target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I",
            remap=false),remap=false,require=1)
    private int huntersgates$fitNativeSkill(GuiGraphics g,Font font,Component name,int x,int y,int color,boolean shadow){
        return NativeCombatPresentation.fitEquippedLabel(g,font,name,x,y,color,shadow);
    }
}

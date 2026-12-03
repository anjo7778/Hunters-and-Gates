package com.huntersandgates.client.mixin;

import com.huntersandgates.client.settings.NativeCombatPresentation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets="net.solocraft.client.screens.MPOnlyOverlayOverlay",remap=false)
public abstract class NativeManaOnlyTypographyMixin {
    @Redirect(method="eventHandler",at=@At(value="FIELD",target="Lnet/minecraft/client/Minecraft;font:Lnet/minecraft/client/gui/Font;",opcode=Opcodes.GETFIELD,remap=false),remap=false,require=1)
    private static Font huntersgates$manaFont(Minecraft mc){return NativeCombatPresentation.hudFont(mc);}
}

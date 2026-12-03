package com.huntersandgates.client.mixin;

import com.huntersandgates.client.settings.NativeCombatPresentation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Exact SLHS 1.0.11 font sites; the optional mod owns all layout and actions. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.client.HunterSocietyTutorialScreen",remap=false)
public abstract class NativeSocietyTutorialFontMixin {
    @Redirect(method={"render","drawButton","mouseScrolled"},at=@At(value="FIELD",target="Lnet/minecraft/client/Minecraft;font:Lnet/minecraft/client/gui/Font;",opcode=Opcodes.GETFIELD,remap=false),remap=false,require=1)
    private Font huntersgates$nativeFont(Minecraft mc){return NativeCombatPresentation.systemFont(mc);}
}

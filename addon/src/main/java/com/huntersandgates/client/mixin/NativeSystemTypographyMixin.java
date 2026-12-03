package com.huntersandgates.client.mixin;

import com.huntersandgates.client.settings.NativeCombatPresentation;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The original native init and every native child widget still execute. */
@Mixin(targets={"net.solocraft.client.gui.system.SystemScreen",
        "net.solocraft.client.gui.system.SystemContainerScreen"},remap=false)
public abstract class NativeSystemTypographyMixin {
    @Inject(method="init()V",at=@At("HEAD"),remap=false,require=1)
    private void huntersgates$scopedTypography(CallbackInfo ci){
        NativeCombatPresentation.initScreen((Screen)(Object)this);
    }
}

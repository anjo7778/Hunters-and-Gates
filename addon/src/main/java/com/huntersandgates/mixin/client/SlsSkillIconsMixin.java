package com.huntersandgates.mixin.client;

import com.huntersandgates.client.appearance.SlsSkillIconBridge;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only the exact inspected client texture lookup, optional if SLS is absent. */
@Pseudo
@Mixin(targets="com.nexs.sls.slr.SLRSkillIcons",remap=false)
public abstract class SlsSkillIconsMixin {
    @Inject(method="texture(Ljava/lang/String;)Lnet/minecraft/resources/ResourceLocation;",
            at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private static void huntersgates$originalSkillArtwork(String nativeName,CallbackInfoReturnable<ResourceLocation> result){
        SlsSkillIconBridge.replacement(nativeName).ifPresent(result::setReturnValue);
    }
}

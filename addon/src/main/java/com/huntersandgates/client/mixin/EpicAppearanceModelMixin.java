package com.huntersandgates.client.mixin;

import com.huntersandgates.client.appearance.LocalAvatarSkins;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;

/** Keep the local customized avatar on the native animated renderer during
 * ordinary third-person exploration. This does not toggle battle mode, change
 * any saved Epic Fight preference, or affect another entity's rendering. */
@Pseudo
@Mixin(targets="yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch",remap=false)
public abstract class EpicAppearanceModelMixin {
    @Inject(method="overrideRender",at=@At("RETURN"),cancellable=true,remap=false,require=1)
    private void huntersgates$keepShapedPlayer(CallbackInfoReturnable<Boolean> result){
        var mc=Minecraft.getInstance();
        if(LocalAvatarSkins.allowed(mc)&&LocalAvatarSkins.texture()!=null&&LocalAvatarSkins.shape().requiresNativeMesh()
                &&((AbstractClientPlayerPatch<?>)(Object)this).getOriginal()==mc.player)result.setReturnValue(true);
    }
}

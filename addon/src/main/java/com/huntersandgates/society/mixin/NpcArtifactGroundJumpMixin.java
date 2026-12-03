package com.huntersandgates.society.mixin;

import com.huntersandgates.society.commerce.NpcArtifactUse;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pay a qualifying original accessory immediately before vanilla computes the real jump.
 * No cancellation, velocity rewrite or alternate navigation implementation. */
@Mixin(LivingEntity.class)
public abstract class NpcArtifactGroundJumpMixin {
    @Inject(method="jumpFromGround",at=@At("HEAD"))
    private void hg$paidNavigationJump(CallbackInfo ci){
        if((Object)this instanceof HunterEntity hunter)NpcArtifactUse.beforeGroundJump(hunter);
    }
}

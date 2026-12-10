package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.util.AssassinSkillManager"},remap=false)
public abstract class NativeAssassinManaFloorMixin {
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method="tickDomain",
            at=@At(value="INVOKE",target="Ljava/lang/Math;max(II)I"),require=1,allow=1)
    private static int hg$checkedDomainUpkeep(int floor,int divided,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Integer> original,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly=true)ServerPlayer actor){
        if(NativeStatProjectionConfig.enabled()&&net.solocraft.util.ManaRules.cost(actor,net.solocraft.util.ManaRules.Band.HIGH)<0)
            return com.huntersandgates.progression.CheckedNativeMana.rejected();
        return original.call(floor,divided);
    }
}

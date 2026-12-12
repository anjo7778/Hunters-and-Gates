package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.procedures.DaggerRushActProcedure"},remap=false)
public abstract class NativeDaggerRushManaMixin {
    @Inject(method="hasMp(Lnet/minecraft/world/entity/Entity;D)Z",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$checkedDaggerRushDebit(Entity actor,double amount,CallbackInfoReturnable<Boolean> result){
        if(NativeStatProjectionConfig.enabled()&&!NativePaymentGuard.safeAttempt(actor,amount,1e-6))result.setReturnValue(false);
    }
}

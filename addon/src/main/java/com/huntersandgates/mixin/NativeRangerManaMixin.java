package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.util.RangerCombatManager"},remap=false)
public abstract class NativeRangerManaMixin {
    @Inject(method="spendMana(Lnet/minecraft/server/level/ServerPlayer;DI)Z",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$checkedRangerDebit(ServerPlayer actor,double amount,int lock,CallbackInfoReturnable<Boolean> result){
        if(NativeStatProjectionConfig.enabled()&&!NativePaymentGuard.safeAttempt(actor,amount,1e-4))result.setReturnValue(false);
    }
    @Inject(method="canAffordMana(Lnet/minecraft/server/level/ServerPlayer;D)Z",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$checkedRangerAfford(ServerPlayer actor,double amount,CallbackInfoReturnable<Boolean> result){
        if(NativeStatProjectionConfig.enabled()&&!NativePaymentGuard.safeAttempt(actor,amount,1e-4))result.setReturnValue(false);
    }
}

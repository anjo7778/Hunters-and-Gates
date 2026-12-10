package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.util.AntaresCombatManager","net.solocraft.util.GoliathCombatManager","net.solocraft.util.GrandMarshalAbilityManager","net.solocraft.util.BeastMonarchManager","net.solocraft.util.LiuZhigangCombatManager","net.solocraft.util.SungIlHwanCombatManager","net.solocraft.util.WhiteFlameMonarchManager"},remap=false)
public abstract class NativeLegacyIntegerManaMixin {
    @Inject(method="consumeMana(Lnet/minecraft/server/level/ServerPlayer;I)Z",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$checkedNativeDebit(ServerPlayer actor,int amount,CallbackInfoReturnable<Boolean> result){
        if(NativeStatProjectionConfig.enabled()&&!NativePaymentGuard.safeAttempt(actor,amount,1e-6))result.setReturnValue(false);
    }
}

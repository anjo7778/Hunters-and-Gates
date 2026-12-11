package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.util.OrbOfAvariceManager"},remap=false)
public abstract class NativeOrbManaQuoteMixin {
    @Inject(method="adjustManaCost(Lnet/minecraft/world/entity/Entity;D)I",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$checkedOrbQuote(Entity actor,double base,CallbackInfoReturnable<Integer> result){
        if(!NativeStatProjectionConfig.enabled())return;
        result.setReturnValue(com.huntersandgates.progression.CheckedNativeMana.checkedCeil(
                base*net.solocraft.util.OrbOfAvariceManager.manaCostMultiplier(actor)));
    }
}

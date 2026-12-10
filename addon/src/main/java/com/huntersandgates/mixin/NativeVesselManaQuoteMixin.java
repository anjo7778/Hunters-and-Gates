package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.util.VesselManaScaling"},remap=false)
public abstract class NativeVesselManaQuoteMixin {
    @Inject(method="strengthScaledCost(Lnet/minecraft/world/entity/Entity;ID)I",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$checkedVesselQuote(Entity actor,int base,double weight,CallbackInfoReturnable<Integer> result){
        if(!NativeStatProjectionConfig.enabled())return;
        var state=actor==null?null:actor.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElse(null);
        if(state==null||!NativeStatProjectionConfig.validStat(state.Strength)||base<=0||!Double.isFinite(weight)||weight<0){
            result.setReturnValue(com.huntersandgates.progression.CheckedNativeMana.rejected());return;
        }
        double bonus=Math.min(4,Math.pow(state.Strength/50,.9)*weight);
        result.setReturnValue(com.huntersandgates.progression.CheckedNativeMana.checkedCeil(base*(1+bonus)));
    }
}

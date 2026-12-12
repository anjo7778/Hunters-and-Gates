package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.procedures.DetectEyeSpawnProcedure"},remap=false)
public abstract class NativeDetectEyeManaMixin {
    @Inject(method="execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$checkedDetection(net.minecraft.world.level.LevelAccessor world,double x,double y,double z,Entity actor,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo result){
        if(NativeStatProjectionConfig.enabled()&&!NativePaymentGuard.payable(actor,net.solocraft.util.OrbOfAvariceManager.adjustManaCost(actor,200)))result.cancel();
    }
}

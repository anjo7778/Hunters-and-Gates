package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.util.TankerSkillManager"},remap=false)
public abstract class NativeTankerManaMixin {
    @Inject(method="beaconCost(DID)I",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$checkedBeaconQuote(double maximum,int floor,double fraction,CallbackInfoReturnable<Integer> result){
        if(!NativeStatProjectionConfig.enabled())return;
        if(!Double.isFinite(maximum)||maximum<0||floor<=0||!Double.isFinite(fraction)||fraction<=0){
            result.setReturnValue(com.huntersandgates.progression.CheckedNativeMana.rejected());return;
        }
        result.setReturnValue(com.huntersandgates.progression.CheckedNativeMana.checkedCeil(Math.max(floor,Math.max(1000,maximum)*fraction)));
    }
    @Inject(method="canAfford(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$checkedTankerPreflight(ServerPlayer actor,String skill,CallbackInfoReturnable<Boolean> result){
        if(NativeStatProjectionConfig.enabled()&&!NativePaymentGuard.payable(actor,net.solocraft.util.TankerSkillManager.manaCost(actor,skill)))result.setReturnValue(false);
    }
    @Inject(method="commitCast(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Ljava/lang/Runnable;Ljava/lang/Runnable;)Z",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$checkedTankerCommit(ServerPlayer actor,String skill,Runnable state,Runnable feedback,CallbackInfoReturnable<Boolean> result){
        if(NativeStatProjectionConfig.enabled()&&!NativePaymentGuard.payable(actor,net.solocraft.util.TankerSkillManager.manaCost(actor,skill)))result.setReturnValue(false);
    }
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method="manaCost(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;)I",
            at=@At(value="FIELD",target="Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;Mana:D",opcode=org.objectweb.asm.Opcodes.GETFIELD),require=1,allow=1)
    private static double hg$nativeCostBasis(net.solocraft.network.SololevelingModVariables.PlayerVariables state,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Double> original,@com.llamalad7.mixinextras.sugar.Local(argsOnly=true)Entity actor){
        return NativeStatProjectionConfig.enabled()?net.solocraft.util.ManaRules.costBasis(actor):original.call(state);
    }
}

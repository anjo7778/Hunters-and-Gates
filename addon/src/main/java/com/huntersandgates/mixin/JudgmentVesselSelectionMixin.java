package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.JudgmentVesselClaim;
import com.huntersandgates.families.sans.JudgmentHall;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.util.JobChangeQuestManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserve the native packet, selection authorization and claim owner. */
@Mixin(value=JobChangeQuestManager.class,remap=false)
abstract class JudgmentVesselSelectionMixin {
    @Shadow private static void closeSelection(ServerPlayer player){throw new AssertionError();}

    @Inject(method="sendSelectionState(Lnet/minecraft/server/level/ServerPlayer;)V",at=@At("HEAD"),cancellable=true,require=1)
    private static void huntersgates$deferOwnedHallSelection(ServerPlayer player,CallbackInfo callback){
        if(!JudgmentHall.ownsLiveSession(player)&&!JudgmentVesselClaim.preparing(player))return;
        // Preserve the native close packet and its client handling. Native
        // quest recovery keeps ticking and resumes its ordinary open packets
        // once neither the exact live Hall nor opted-in preparation owns it.
        closeSelection(player);callback.cancel();
    }

    @WrapMethod(method="selectVessel(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Ljava/lang/String;)V")
    private static void huntersgates$soulWarden(ServerPlayer player,String type,String identity,Operation<Void> original){
        JudgmentVesselClaim.select(player,type,identity,()->original.call(player,type,identity));
    }
}

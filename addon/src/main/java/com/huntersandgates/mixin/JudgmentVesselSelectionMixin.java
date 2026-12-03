package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.JudgmentVesselClaim;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.util.JobChangeQuestManager;
import org.spongepowered.asm.mixin.Mixin;

/** Preserve the native packet, selection authorization and claim owner. */
@Mixin(value=JobChangeQuestManager.class,remap=false)
abstract class JudgmentVesselSelectionMixin {
    @WrapMethod(method="selectVessel(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Ljava/lang/String;)V")
    private static void huntersgates$soulWarden(ServerPlayer player,String type,String identity,Operation<Void> original){
        JudgmentVesselClaim.select(player,type,identity,()->original.call(player,type,identity));
    }
}

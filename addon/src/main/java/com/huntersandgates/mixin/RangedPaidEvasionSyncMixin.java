package com.huntersandgates.mixin;

import com.huntersandgates.platform.extensions.FamilyExecution;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only native packet relative-offset reads inside an already paid private
 * evasion synchronization. No position/velocity/ACK/teleport ID write. All
 * ordinary native teleports call their original reads unchanged. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class RangedPaidEvasionSyncMixin {
    @WrapOperation(method="teleport(DDDFFLjava/util/Set;)V",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;getX()D"),require=1,expect=1,allow=1)
    private double huntersgates$paidOriginX(ServerPlayer player,Operation<Double> original){
        return FamilyExecution.nativeEvasionRelativeOrigin(player,0,original.call(player));
    }
    @WrapOperation(method="teleport(DDDFFLjava/util/Set;)V",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;getY()D"),require=1,expect=1,allow=1)
    private double huntersgates$paidOriginY(ServerPlayer player,Operation<Double> original){
        return FamilyExecution.nativeEvasionRelativeOrigin(player,1,original.call(player));
    }
    @WrapOperation(method="teleport(DDDFFLjava/util/Set;)V",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;getZ()D"),require=1,expect=1,allow=1)
    private double huntersgates$paidOriginZ(ServerPlayer player,Operation<Double> original){
        return FamilyExecution.nativeEvasionRelativeOrigin(player,2,original.call(player));
    }
}

package com.huntersandgates.mixin;

import com.huntersandgates.monarch.Alpha2NativeMonarchClaims;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.util.VesselManager;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=VesselManager.class,remap=false)
abstract class Alpha2NativeMonarchAssignmentMixin {
    @WrapMethod(method="assignPlayer(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/util/VesselManager$VesselDefinition;ZZ)Lnet/solocraft/util/VesselManager$AssignmentResult;")
    private static VesselManager.AssignmentResult huntersgates$originalBuiltInOwner(ServerPlayer player,VesselManager.VesselDefinition definition,
            boolean enforceLimit,boolean grantEntitlements,Operation<VesselManager.AssignmentResult> original){
        return Alpha2NativeMonarchClaims.assign(player,definition,enforceLimit,grantEntitlements,
                ()->original.call(player,definition,enforceLimit,grantEntitlements));
    }
    @WrapMethod(method="reconcileExistingPlayer(Lnet/minecraft/server/level/ServerPlayer;)V")
    private static void huntersgates$exactExistingBuiltInOwner(ServerPlayer player,Operation<Void> original){
        Alpha2NativeMonarchClaims.reconcile(player,()->original.call(player));
    }
}

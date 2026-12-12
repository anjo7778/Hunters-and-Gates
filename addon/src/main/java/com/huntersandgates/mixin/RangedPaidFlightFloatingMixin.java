package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.ranged.RangedCombatRuntime;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Recognize only the original currently funded Sans motion source at the
 * pinned native floating check. Native packet collision/speed/position/input,
 * all other bodies, and original server settings remain unchanged. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class RangedPaidFlightFloatingMixin {
    @Shadow public ServerPlayer player;
    @WrapOperation(method="handleMovePlayer",at=@At(value="INVOKE",target="Lnet/minecraft/server/MinecraftServer;isFlightAllowed()Z"),require=1,expect=1,allow=1)
    private boolean huntersgates$actualPaidPersonalSupport(MinecraftServer server,Operation<Boolean> original){
        return original.call(server)||RangedCombatRuntime.supportsPaidPersonalFlight(player);
    }
}

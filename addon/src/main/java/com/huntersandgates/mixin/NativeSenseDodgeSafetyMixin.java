package com.huntersandgates.mixin;

import com.huntersandgates.power.PowerCombat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.solocraft.procedures.SenseEffectProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Keep the native rare-dodge roll and cancellation, but never place its
 * original body inside blocked or unavailable terrain. No alternate endpoint
 * or ground requirement replaces the donor's chosen cardinal displacement. */
@Mixin(value = SenseEffectProcedure.class, remap = false)
public abstract class NativeSenseDodgeSafetyMixin {
    @WrapOperation(method = "execute(Lnet/neoforged/bus/api/ICancellableEvent;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;teleportTo(DDD)V", remap = false),
            remap = false, require = 4, allow = 4)
    private static void huntersgates$guardNativeSenseEntity(Entity entity, double x, double y, double z,
            Operation<Void> original) {
        if (!(entity instanceof ServerPlayer player) || huntersgates$nativeSenseDestination(player, x, y, z))
            original.call(entity, x, y, z);
    }

    @WrapOperation(method = "execute(Lnet/neoforged/bus/api/ICancellableEvent;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;teleport(DDDFF)V", remap = false),
            remap = false, require = 4, allow = 4)
    private static void huntersgates$guardNativeSenseListener(ServerGamePacketListenerImpl connection,
            double x, double y, double z, float yaw, float pitch, Operation<Void> original) {
        // Both donor writes use the same original coordinate arguments. The
        // explicit listener write must also refuse a blocked chosen endpoint.
        if (huntersgates$nativeSenseDestination(connection.player, x, y, z))
            original.call(connection, x, y, z, yaw, pitch);
    }

    @Unique
    private static boolean huntersgates$nativeSenseDestination(ServerPlayer player, double x, double y, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return false;
        var body = player.getBoundingBox().move(x - player.getX(), y - player.getY(), z - player.getZ());
        return PowerCombat.isLoadedAndUnobstructed(player.serverLevel(), player, body);
    }
}

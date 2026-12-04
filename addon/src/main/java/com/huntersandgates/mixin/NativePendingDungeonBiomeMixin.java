package com.huntersandgates.mixin;

import com.huntersandgates.integration.NativeGatePreparation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.IsInDungeonProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = IsInDungeonProcedure.class, remap = false)
public abstract class NativePendingDungeonBiomeMixin {
    @Inject(method = "lambda$execute$0(ZLnet/minecraft/world/entity/Entity;Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private static void huntersgates$retainAcceptedPreparation(boolean inDungeonBiome, Entity entity,
            SololevelingModVariables.PlayerVariables variables, CallbackInfo callback) {
        if (!inDungeonBiome && variables.dungeoning && entity instanceof ServerPlayer player
                && NativeGatePreparation.retainsPreparedState(player)) callback.cancel();
    }
}

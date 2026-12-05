package com.huntersandgates.mixin;

import com.huntersandgates.evolution.time.ManualWaitServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Records only the actual outcome of original FoodData regeneration; native heal and exhaustion run unchanged. */
@Mixin(FoodData.class)
public abstract class NativeFoodRecoveryMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;heal(F)V"), require = 2)
    private void huntersgates$foodHealing(Player player, float amount) {
        float before = player.getHealth();
        player.heal(amount);
        if (player instanceof ServerPlayer owner) ManualWaitServer.observedNativeFoodHealing(owner, before, player.getHealth());
    }
}

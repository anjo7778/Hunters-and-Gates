package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeDivineHealthEvidence;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public abstract class NativeDivinePlayerDamageMixin {
    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
    private void huntersgates$actualPartyPlayerWound(Player player, float health, Operation<Void> original, DamageSource source, float amount) {
        float before = player.getHealth(); original.call(player, health);
        NativeDivineHealthEvidence.nativeDamage(player, source, before, player.getHealth());
    }
}

package com.huntersandgates.food.mixin;

import com.huntersandgates.food.FoodRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Scales only newly requested exhaustion, never the accumulated vanilla food state. */
@Mixin(Player.class)
public abstract class FoodExhaustionMixin {
    @ModifyVariable(method="causeFoodExhaustion", at=@At("HEAD"), argsOnly=true)
    private float huntersgates$foodExhaustion(float value) {
        return (Object)this instanceof ServerPlayer player ? FoodRuntime.exhaustion(player,value) : value;
    }
}

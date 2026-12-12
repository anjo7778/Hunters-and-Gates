package com.huntersandgates.monarch.god.mixin;

import com.huntersandgates.monarch.god.NativeGodCombat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class NativeGodMeleeMixin {
    @WrapOperation(method="attack(Lnet/minecraft/world/entity/Entity;)V",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1,allow=1)
    private boolean huntersgates$retainOriginalMelee(Entity target,DamageSource source,float amount,Operation<Boolean> original) {
        // The original attack/critical events have finished. Only this exact
        // native primary hit is in scope; their callbacks cannot borrow it.
        try(var scope=NativeGodCombat.nativeMelee((Player)(Object)this,target,source,amount)) {
            return original.call(target,source,amount);
        }
    }
}

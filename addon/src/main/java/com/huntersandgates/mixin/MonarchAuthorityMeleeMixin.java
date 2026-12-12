package com.huntersandgates.mixin;

import com.huntersandgates.monarch.MonarchAuthorityDamage;
import com.huntersandgates.progression.PowerMasteryEvents;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observe the whole primary hurt, including reentrant native callbacks. */
@Mixin(Player.class)
abstract class MonarchAuthorityMeleeMixin {
    @WrapOperation(method="attack(Lnet/minecraft/world/entity/Entity;)V",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1,allow=1)
    private boolean huntersgates$observeOriginalAuthorityMelee(Entity target,DamageSource source,float amount,Operation<Boolean> original){
        try(var capture=MonarchAuthorityDamage.melee((Player)(Object)this,target)){
            boolean hit=original.call(target,source,amount);
            if(hit&&capture!=null)PowerMasteryEvents.nativeMonarchMelee(capture);
            return hit;
        }
    }
}

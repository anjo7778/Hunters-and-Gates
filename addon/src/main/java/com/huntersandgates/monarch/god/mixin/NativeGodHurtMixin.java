package com.huntersandgates.monarch.god.mixin;

import com.huntersandgates.monarch.god.NativeGodCombat;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets="fr.saruki.slrdungeons.entity.mob.DungeonMobEntity",remap=false)
abstract class NativeGodHurtMixin {
    @WrapMethod(method="hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",require=1)
    private boolean huntersgates$bindOriginalDamage(DamageSource source,float amount,Operation<Boolean> original) {
        try(var scope=NativeGodCombat.nativeHit((DungeonMobEntity)(Object)this,source,amount)) { return original.call(source,amount); }
    }
}

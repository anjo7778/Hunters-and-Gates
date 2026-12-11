package com.huntersandgates.monarch.god.mixin;

import com.huntersandgates.monarch.god.NativeGodCombat;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Seven-Monarch original damage operator only. Raw damage callers and ordinary
 * summon attacks do not acquire an original positive native cast receipt. */
@Mixin(value=PowerTargets.class,remap=false)
abstract class NativeGodMonarchHitMixin {
    @WrapOperation(method="hit(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;FLcom/huntersandgates/platform/PowerCatalog$Step;Lcom/huntersandgates/platform/PowerEngine$StepLease;)Z",
            at=@At(value="INVOKE",target="Lcom/huntersandgates/integration/NativeHunterAccess;hurt(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;F)Z"),
            require=1,allow=1,remap=false)
    private static boolean huntersgates$retainOriginalMonarchHit(Entity owner,Entity target,float amount,
            Operation<Boolean> original,@Local(argsOnly=true) PowerEngine.StepLease lease) {
        try(var scope=NativeGodCombat.paidMonarchHit((LivingEntity)owner,(LivingEntity)target,lease,amount)) {
            return original.call(owner,target,amount);
        }
    }
}

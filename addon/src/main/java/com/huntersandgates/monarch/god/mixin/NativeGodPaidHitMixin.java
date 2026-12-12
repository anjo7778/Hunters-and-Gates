package com.huntersandgates.monarch.god.mixin;

import com.huntersandgates.monarch.god.NativeGodCombat;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=FamilyExecution.class,remap=false)
abstract class NativeGodPaidHitMixin {
    @WrapOperation(method="hitExposure",at=@At(value="INVOKE",target="Lcom/huntersandgates/integration/NativeHunterAccess;hurt(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;F)Z"),
            require=1,allow=1,remap=false)
    private boolean huntersgates$retainOriginalPaidHit(Entity owner,Entity target,float amount,Operation<Boolean> original) {
        try(var scope=NativeGodCombat.paidHit((FamilyExecution)(Object)this,owner,target,amount)) {
            return original.call(owner,target,amount);
        }
    }
}

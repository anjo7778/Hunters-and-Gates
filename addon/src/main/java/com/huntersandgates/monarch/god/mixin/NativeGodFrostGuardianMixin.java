package com.huntersandgates.monarch.god.mixin;

import com.huntersandgates.entity.FrostConstructEntity;
import com.huntersandgates.monarch.MonarchFrostState;
import com.huntersandgates.monarch.god.NativeGodCombat;
import com.huntersandgates.platform.PowerEngine;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve Frost's assistance attribution and real guardian/source custody. */
@Mixin(value=MonarchFrostState.class,remap=false)
abstract class NativeGodFrostGuardianMixin {
    @Shadow @Final private PowerEngine.StepLease lease;

    @WrapOperation(method="tick",at=@At(value="INVOKE",
            target="Lcom/huntersandgates/integration/NativeHunterAccess;hurt(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;F)Z"),
            require=1,allow=1,remap=false)
    private boolean huntersgates$retainOriginalGuardianHit(Entity owner,Entity target,float amount,Operation<Boolean> original,
            // Production compilation retains type frames, not debug local
            // names. The original hurt has one live FrostConstructEntity local.
            @Local(ordinal=0) FrostConstructEntity guardian) {
        try(var scope=NativeGodCombat.paidFrostGuardian((MonarchFrostState)(Object)this,(LivingEntity)owner,
                guardian,(LivingEntity)target,lease,amount)) {
            return original.call(owner,target,amount);
        }
    }
}

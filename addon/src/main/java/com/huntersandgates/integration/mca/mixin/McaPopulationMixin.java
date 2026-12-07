package com.huntersandgates.integration.mca.mixin;

import com.huntersandgates.integration.mca.McaPopulationBridge;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Candidate exact-ABI automatic admission hook; ordinary entities execute the original. */
@Pseudo
@Mixin(targets = "net.conczin.mca.server.SpawnQueue", remap = false)
public abstract class McaPopulationMixin {
    @Inject(method = "addVillager(Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void huntersgates$preserveCanonicalPopulation(Entity entity, CallbackInfoReturnable<Boolean> result) {
        if (McaPopulationBridge.excludesFromAutomaticConversion(entity)) result.setReturnValue(false);
    }
}

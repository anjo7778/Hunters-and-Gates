package com.huntersandgates.integration.mca.mixin;

import com.huntersandgates.integration.mca.McaPopulationBridge;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Decline automatic replacement; let the original server admission checks run. */
@Pseudo
@Mixin(targets = "net.conczin.mca.server.SpawnQueue", remap = false)
public abstract class McaOwnedPopulationMixin {
    @Inject(method = "addVillager(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"),
            cancellable = true, require = 1, remap = false)
    private void hg$preserveOwnedCivilian(Entity entity, CallbackInfoReturnable<Boolean> result) {
        if (McaPopulationBridge.preserves(entity)) result.setReturnValue(false);
    }
}

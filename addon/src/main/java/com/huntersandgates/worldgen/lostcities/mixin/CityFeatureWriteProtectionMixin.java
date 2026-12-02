package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.CityConstructionProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Covers native region writes and OreFeature's explicitly checked direct-section writes. */
@Mixin(WorldGenRegion.class)
public abstract class CityFeatureWriteProtectionMixin {
    @Inject(method = "ensureCanWrite", at = @At("HEAD"), cancellable = true, require = 1)
    private void huntersgates$preserveBuiltVolume(BlockPos position, CallbackInfoReturnable<Boolean> callback) {
        if (CityConstructionProtection.prevents((WorldGenRegion) (Object) this, position)) callback.setReturnValue(false);
    }
}

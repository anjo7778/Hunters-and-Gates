package com.huntersandgates.city.infrastructure.mixin;

import com.huntersandgates.city.infrastructure.ModernFeatureCoordinator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.BulkSectionAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native ore/air-exposure and Lost Cities bulk access bypass chunk block getters. */
@Mixin(BulkSectionAccess.class)
public abstract class ModernBulkSectionReadBoundsMixin {
    @Shadow @Final private LevelAccessor level;
    @Inject(method="getSection",at=@At("HEAD"),cancellable=true,require=1)
    private void huntersgates$checkMutableSection(BlockPos position,CallbackInfoReturnable<LevelChunkSection> callback){
        // This API takes world coordinates even on a cache hit. Ordinary biome
        // palette/structure metadata section access does not use this path.
        var frozen=ModernFeatureCoordinator.frozenSection(level,position);
        if(frozen!=null)callback.setReturnValue(frozen);
    }
}

package com.huntersandgates.city.infrastructure.mixin;

import com.huntersandgates.city.infrastructure.ModernFeatureCoordinator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkAccess.class)
public abstract class ModernChunkAccessReadBoundsMixin {
    @Inject(method="getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I",at=@At("HEAD"),cancellable=true,require=1)
    private void huntersgates$readHeight(Heightmap.Types type,int x,int z,CallbackInfoReturnable<Integer> callback){var frozen=ModernFeatureCoordinator.frozenRead((ChunkAccess)(Object)this);if(frozen!=null)callback.setReturnValue(frozen.height(type,x,z));}
    @Inject(method="getBlockEntityNbt",at=@At("HEAD"),cancellable=true,require=1)
    private void huntersgates$readEntityNbt(BlockPos position,CallbackInfoReturnable<CompoundTag> callback){var frozen=ModernFeatureCoordinator.frozenRead((ChunkAccess)(Object)this);if(frozen!=null)callback.setReturnValue(frozen.blockEntityNbt(position));}
}

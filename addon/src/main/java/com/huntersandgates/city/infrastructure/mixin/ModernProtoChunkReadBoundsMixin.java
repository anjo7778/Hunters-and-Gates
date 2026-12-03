package com.huntersandgates.city.infrastructure.mixin;

import com.huntersandgates.city.infrastructure.ModernFeatureCoordinator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Check direct native chunk access as well as WorldGenRegion's delegating API. */
@Mixin(ProtoChunk.class)
public abstract class ModernProtoChunkReadBoundsMixin {
    @Inject(method="getBlockState",at=@At("HEAD"),cancellable=true,require=1)
    private void huntersgates$readBlock(BlockPos position,CallbackInfoReturnable<BlockState> callback){var frozen=ModernFeatureCoordinator.frozenRead((ProtoChunk)(Object)this);if(frozen!=null)callback.setReturnValue(frozen.blockState(position));}
    @Inject(method="getFluidState",at=@At("HEAD"),cancellable=true,require=1)
    private void huntersgates$readFluid(BlockPos position,CallbackInfoReturnable<FluidState> callback){var frozen=ModernFeatureCoordinator.frozenRead((ProtoChunk)(Object)this);if(frozen!=null)callback.setReturnValue(frozen.fluidState(position));}
    @Inject(method="getBlockEntity",at=@At("HEAD"),cancellable=true,require=1)
    private void huntersgates$readEntity(BlockPos position,CallbackInfoReturnable<BlockEntity> callback){var frozen=ModernFeatureCoordinator.frozenRead((ProtoChunk)(Object)this);if(frozen!=null)callback.setReturnValue(ModernFeatureCoordinator.frozenBlockEntity(frozen,position));}
    @Inject(method="setBlockState",at=@At("HEAD"),require=1)
    private void huntersgates$writeBlock(BlockPos position,BlockState state,boolean moving,CallbackInfoReturnable<BlockState> callback){ModernFeatureCoordinator.checkChunkWrite(((ProtoChunk)(Object)this).getPos());}
}

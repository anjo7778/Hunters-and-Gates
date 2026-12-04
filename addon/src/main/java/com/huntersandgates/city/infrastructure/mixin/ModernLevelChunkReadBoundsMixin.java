package com.huntersandgates.city.infrastructure.mixin;

import com.huntersandgates.city.infrastructure.ModernFeatureCoordinator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class ModernLevelChunkReadBoundsMixin {
    @Inject(method="getBlockState",at=@At("HEAD"),cancellable=true,require=1)
    private void huntersgates$readBlock(BlockPos position,CallbackInfoReturnable<BlockState> callback){var frozen=ModernFeatureCoordinator.frozenRead((LevelChunk)(Object)this);if(frozen!=null)callback.setReturnValue(frozen.blockState(position));}
    @Inject(method="getFluidState(III)Lnet/minecraft/world/level/material/FluidState;",at=@At("HEAD"),cancellable=true,require=1)
    private void huntersgates$readFluid(int x,int y,int z,CallbackInfoReturnable<FluidState> callback){var frozen=ModernFeatureCoordinator.frozenRead((LevelChunk)(Object)this);if(frozen!=null)callback.setReturnValue(frozen.fluidState(new BlockPos(x,y,z)));}
    @Inject(method="getBlockEntity(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/chunk/LevelChunk$EntityCreationType;)Lnet/minecraft/world/level/block/entity/BlockEntity;",at=@At("HEAD"),cancellable=true,require=1)
    private void huntersgates$readEntity(BlockPos position,LevelChunk.EntityCreationType creation,CallbackInfoReturnable<BlockEntity> callback){var frozen=ModernFeatureCoordinator.frozenRead((LevelChunk)(Object)this);if(frozen!=null)callback.setReturnValue(ModernFeatureCoordinator.frozenBlockEntity(frozen,position));}
    @Inject(method="setBlockState",at=@At("HEAD"),require=1)
    private void huntersgates$writeBlock(BlockPos position,BlockState state,boolean moving,CallbackInfoReturnable<BlockState> callback){ModernFeatureCoordinator.checkChunkWrite(((LevelChunk)(Object)this).getPos());}
}

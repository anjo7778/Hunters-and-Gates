package com.huntersandgates.cityprovider.mixin;
import com.huntersandgates.cityprovider.NativeProceduralAdmission;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
/** All unrelated generation is unchanged. The original shifted region has already supplied final world coordinates. */
@Mixin(WorldGenRegion.class)
public abstract class NativeRegionBuildingWriteMixin {
    @WrapOperation(method="setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/chunk/ChunkAccess;setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;"),require=1)
    private BlockState hg$finalDecoratedBlock(ChunkAccess chunk,BlockPos at,BlockState state,boolean moving,Operation<BlockState> original){
        NativeProceduralAdmission.beforeWrite(at,state);return original.call(chunk,at,state,moving);
    }
}

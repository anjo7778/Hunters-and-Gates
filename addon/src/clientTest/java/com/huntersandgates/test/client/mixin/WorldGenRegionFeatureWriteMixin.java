package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.CityFeatureWriteTrace;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Isolated city audit only: observe the original successful write, without an extra read. */
@Mixin(WorldGenRegion.class)
public abstract class WorldGenRegionFeatureWriteMixin {
    @Shadow private Supplier<String> currentlyGenerating;

    @Redirect(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/ChunkAccess;setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;"),
            require = 1)
    private BlockState huntersgatesTest$observeFeatureWrite(ChunkAccess chunk, BlockPos position, BlockState state, boolean moving) {
        BlockState previous = chunk.setBlockState(position, state, moving);
        CityFeatureWriteTrace.record((WorldGenRegion) (Object) this, chunk, position, previous, state, currentlyGenerating);
        return previous;
    }
}

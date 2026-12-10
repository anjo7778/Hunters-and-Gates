package com.huntersandgates.mixin;

import com.huntersandgates.citylife.MunicipalNaturalDepositProvenance;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Retire the witness of an actually changed original cell; never cancel a
 * player's mutation, place resources, issue loot or create a city state. */
@Mixin(LevelChunk.class)
public abstract class MunicipalNaturalMutationMixin {
    @Inject(method="setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",at=@At("HEAD"))
    private void hg$retireOriginalNaturalCell(BlockPos at,BlockState next,boolean moving,CallbackInfoReturnable<BlockState> callback){
        var chunk=(LevelChunk)(Object)this;
        if(chunk.getLevel() instanceof ServerLevel level)
            MunicipalNaturalDepositProvenance.beforeMutation(level,chunk,at,chunk.getBlockState(at),next);
    }
}

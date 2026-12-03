package com.huntersandgates.mixin;

import com.huntersandgates.endgame.PrivateSanctuary;
import com.huntersandgates.endgame.SanctuaryLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Runtime chunk writes are denied in the protected pilot, including indirect block
 * mutation outside player placement events. Native chunk generation is not replaced. */
@Mixin(LevelChunk.class)
public abstract class SanctuaryBlockMixin {
    @Inject(method="setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
        at=@At("HEAD"),cancellable=true)
    private void hg$denySanctuaryWrite(BlockPos pos,BlockState state,boolean moving,CallbackInfoReturnable<BlockState> callback){
        if(((LevelChunk)(Object)this).getLevel() instanceof ServerLevel level
            &&PrivateSanctuary.isSanctuary(level)&&!SanctuaryLayout.writing(level))callback.setReturnValue(null);
    }
}

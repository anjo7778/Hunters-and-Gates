package com.huntersandgates.mixin;

import com.huntersandgates.society.commerce.TimberService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Read/retire only. Native world mutation, protection hooks and drops retain their owners. */
@Mixin(LevelChunk.class)
public abstract class TimberOriginalMutationMixin {
    @Inject(method="setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",at=@At("HEAD"))
    private void hg$retireOriginalTimber(BlockPos pos,BlockState next,boolean moving,CallbackInfoReturnable<BlockState> callback){
        var chunk=(LevelChunk)(Object)this;
        if(!ModList.get().isLoaded("hunter_society")||!(chunk.getLevel() instanceof ServerLevel level)
                ||level!=level.getServer().overworld()||!level.getServer().isSameThread())return;
        var old=chunk.getBlockState(pos);
        if(!old.equals(next)&&old.is(Blocks.OAK_LOG))TimberService.originalChanged(level,pos);
    }
}

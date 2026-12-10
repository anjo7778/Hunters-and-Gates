package com.huntersandgates.mixin;

import com.huntersandgates.destruction.DestructionService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe real edits, including place-then-remove, commands and other mods. */
@Mixin(LevelChunk.class)
public abstract class DestructionBlockMutationMixin {
    @Inject(method="setBlockState",at=@At("RETURN"))
    private void huntersgates$destructionEdit(BlockPos pos,BlockState replacement,boolean moving,CallbackInfoReturnable<BlockState> result) {
        BlockState previous=result.getReturnValue();
        if(previous!=null&&previous!=replacement&&((LevelChunk)(Object)this).getLevel() instanceof ServerLevel level){
            DestructionService.externalMutation(level,pos);
            if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))
                com.huntersandgates.citylife.MunicipalForestryNative.mutated(level,pos,previous,replacement);
        }
    }
}

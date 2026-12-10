package com.huntersandgates.cityprovider.mixin;
import com.huntersandgates.cityprovider.NativeProceduralAdmission;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
/** Receives original substituted states and positions including InitialBlocks.yShift. */
@Mixin(value=InitialBlocks.class,remap=false)
public abstract class NativeInitialBuildingWriteMixin {
    @WrapOperation(method="put",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/chunk/ChunkAccess;setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",remap=true),require=1)
    private BlockState hg$finalInitialBlock(ChunkAccess chunk,BlockPos at,BlockState state,boolean moving,Operation<BlockState> original){
        NativeProceduralAdmission.beforeWrite(at,state);return original.call(chunk,at,state,moving);
    }
}

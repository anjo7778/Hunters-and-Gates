package com.huntersandgates.mixin;

import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.GateDepositPlan;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe native loaded server chunk mutations. No cancellation, loot, or extraction. */
@Mixin(LevelChunk.class)
public abstract class GateOriginalOreMutationMixin {
    private static final Set<String> hg$oreIds=Arrays.stream(GateDepositPlan.Metal.values())
        .map(GateDepositPlan.Metal::oreId).collect(Collectors.toUnmodifiableSet());

    @Inject(method="setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",at=@At("HEAD"))
    private void hg$retireOriginalOre(BlockPos pos,BlockState next,boolean moving,CallbackInfoReturnable<BlockState> callback){
        var chunk=(LevelChunk)(Object)this;
        if(!(chunk.getLevel() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||level.dimension().equals(Level.OVERWORLD)||level.dimension().equals(Level.NETHER)
            ||level.dimension().equals(Level.END))return;
        var previous=chunk.getBlockState(pos);
        if(previous.equals(next)||!hg$oreIds.contains(BuiltInRegistries.BLOCK.getKey(previous.getBlock()).toString()))return;
        GateDepositLedger.get(level.getServer()).retireOriginal(level.dimension().location().toString(),
            new GateDepositPlan.Cell(pos.getX(),pos.getY(),pos.getZ()));
    }
}

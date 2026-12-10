package com.huntersandgates.society.mixin;
import com.huntersandgates.citylife.MunicipalForestryNative;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LeavesBlock.class)
public abstract class CityForestryLeavesMixin {
    @Inject(method="tick",at=@At("HEAD"))
    private void hg$beforeUpdate(BlockState state,ServerLevel level,BlockPos pos,RandomSource random,CallbackInfo ci){if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))MunicipalForestryNative.beforeLeaf(level,pos,state,false);}
    @Inject(method="tick",at=@At("RETURN"))
    private void hg$afterUpdate(BlockState state,ServerLevel level,BlockPos pos,RandomSource random,CallbackInfo ci){if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))MunicipalForestryNative.afterLeaf(level,pos,false);}
    @Inject(method="randomTick",at=@At("HEAD"))
    private void hg$beforeDecay(BlockState state,ServerLevel level,BlockPos pos,RandomSource random,CallbackInfo ci){if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))MunicipalForestryNative.beforeLeaf(level,pos,state,true);}
    @Inject(method="randomTick",at=@At("RETURN"))
    private void hg$afterDecay(BlockState state,ServerLevel level,BlockPos pos,RandomSource random,CallbackInfo ci){if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))MunicipalForestryNative.afterLeaf(level,pos,true);}
}

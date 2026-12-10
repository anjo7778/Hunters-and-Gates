package com.huntersandgates.society.mixin;
import com.huntersandgates.citylife.MunicipalForestryNative;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(TreeGrower.class)
public abstract class CityForestryGrowthMixin {
    @Inject(method="growTree",at=@At("HEAD"))
    private void hg$before(ServerLevel level,ChunkGenerator generator,BlockPos pos,BlockState state,RandomSource random,CallbackInfoReturnable<Boolean> ci){
        if((Object)this==TreeGrower.OAK&&net.neoforged.fml.ModList.get().isLoaded("hunter_society"))MunicipalForestryNative.beforeGrowth(level,pos,state);
    }
    @Inject(method="growTree",at=@At("RETURN"))
    private void hg$after(ServerLevel level,ChunkGenerator generator,BlockPos pos,BlockState state,RandomSource random,CallbackInfoReturnable<Boolean> ci){
        if((Object)this==TreeGrower.OAK&&net.neoforged.fml.ModList.get().isLoaded("hunter_society"))MunicipalForestryNative.afterGrowth(level,pos,ci.getReturnValueZ());
    }
}

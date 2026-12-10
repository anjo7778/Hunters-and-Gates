package com.huntersandgates.society.mixin;
import com.huntersandgates.citylife.MunicipalForestryNative;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(SaplingBlock.class)
public abstract class CityForestrySaplingMixin {
    @Inject(method="advanceTree",at=@At("HEAD"))
    private void hg$before(ServerLevel level,BlockPos pos,BlockState state,RandomSource random,CallbackInfo ci){
        if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))MunicipalForestryNative.beforeSaplingStage(level,pos,state);
    }
    @Inject(method="advanceTree",at=@At("RETURN"))
    private void hg$after(ServerLevel level,BlockPos pos,BlockState state,RandomSource random,CallbackInfo ci){
        if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))MunicipalForestryNative.afterSaplingStage(level,pos);
    }
}

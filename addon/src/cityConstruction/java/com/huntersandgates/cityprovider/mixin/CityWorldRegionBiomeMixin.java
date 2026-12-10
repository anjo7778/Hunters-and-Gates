package com.huntersandgates.cityprovider.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.worldgen.ShiftedRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Full native profile only: a decoration worker must read its prepared region, never request a live FULL chunk. */
@Mixin(value=RealBlocks.class,remap=false)
public abstract class CityWorldRegionBiomeMixin {
    @WrapOperation(method={"getBiomeHolder","getBiomeKey","isSwampBiome","coldEnoughToSnow"},
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"),require=4)
    private Holder<Biome> huntersgates$generationBiome(ServerLevel live,BlockPos authored,Operation<Holder<Biome>> original){
        var region=((RealBlocks)(Object)this).getWorld();
        if(!(region instanceof WorldGenRegion))return original.call(live,authored);
        return region.getBiome(authored.offset(0,ShiftedRegion.shiftOf(region),0));
    }
    @WrapOperation(method="coldEnoughToSnow",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/biome/Biome;coldEnoughToSnow(Lnet/minecraft/core/BlockPos;)Z"),require=1)
    private boolean huntersgates$actualSnowHeight(Biome biome,BlockPos authored,Operation<Boolean> original){
        var region=((RealBlocks)(Object)this).getWorld();
        return original.call(biome,region instanceof WorldGenRegion?authored.offset(0,ShiftedRegion.shiftOf(region),0):authored);
    }
}

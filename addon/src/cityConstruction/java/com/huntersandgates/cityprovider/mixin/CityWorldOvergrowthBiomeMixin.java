package com.huntersandgates.cityprovider.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.Overgrowth;
import me.daddychurchill.CityWorld.worldgen.ShiftedRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The native vegetation helper must use the same generation-local biome view as its block writes. */
@Mixin(value=Overgrowth.class,remap=false)
public abstract class CityWorldOvergrowthBiomeMixin {
    @WrapOperation(method="biomeLeaves",at=@At(value="INVOKE",
            target="Lnet/minecraft/server/level/ServerLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"),require=1)
    private static Holder<Biome> huntersgates$generationBiome(ServerLevel live,BlockPos authored,Operation<Holder<Biome>> original,
            ServerLevelAccessor region,BlockPos requested,Odds odds){
        if(!(region instanceof WorldGenRegion))return original.call(live,authored);
        return region.getBiome(authored.offset(0,ShiftedRegion.shiftOf(region),0));
    }
}

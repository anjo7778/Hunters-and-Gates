package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesCompatibility;
import mcjty.lostcities.config.LostCityProfile;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.IDimensionInfo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mcjty.lostcities.worldgen.lost.City", remap = false)
public abstract class CityFactorMixin {
    @Inject(method = "getCityFactor(Lmcjty/lostcities/varia/ChunkCoord;Lmcjty/lostcities/worldgen/IDimensionInfo;Lmcjty/lostcities/config/LostCityProfile;)F",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void hg$countrySiteFactor(ChunkCoord coord, IDimensionInfo provider, LostCityProfile profile,
                                            CallbackInfoReturnable<Float> callback) {
        if (!LostCitiesCompatibility.PROFILE.equals(profile.getName())) return;
        // Native client preview providers have no server world. No preview or
        // missing/quarantined plan can authorize world generation.
        WorldGenLevel world = provider.getWorld();
        ServerLevel level = world == null ? null : world.getLevel();
        float factor = level != null && Level.OVERWORLD.equals(coord.dimension())
                && Level.OVERWORLD.equals(level.dimension())
                ? WorldCityServer.cityFactor(level, coord.chunkX(), coord.chunkZ()) : 0;
        callback.setReturnValue(factor);
    }
}

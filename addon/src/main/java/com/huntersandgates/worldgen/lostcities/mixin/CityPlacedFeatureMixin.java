package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.CityConstructionProtection;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mcjty.lostcities.worldgen.LostCityFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Typed feature scopes include nested selectors and always restore context after exceptions. */
@Mixin(PlacedFeature.class)
public abstract class CityPlacedFeatureMixin {
    @Shadow @Final private Holder<ConfiguredFeature<?, ?>> feature;

    @WrapMethod(method = "placeWithContext", require = 1)
    private boolean huntersgates$protectConstruction(PlacementContext context, RandomSource random, BlockPos position,
                                                    Operation<Boolean> original) {
        try (var scope = CityConstructionProtection.enter(context.getLevel(), feature.value().feature() instanceof LostCityFeature)) {
            boolean placed = original.call(context, random, position);
            scope.throwIfConstructionFailed();
            return placed;
        }
    }
}

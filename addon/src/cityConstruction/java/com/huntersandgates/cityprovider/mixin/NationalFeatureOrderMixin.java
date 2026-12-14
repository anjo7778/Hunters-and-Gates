package com.huntersandgates.cityprovider.mixin;

import com.huntersandgates.cityprovider.NationalFeatureOrder;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkGenerator.class)
public abstract class NationalFeatureOrderMixin {
    // NeoForge 21.1.259. Only the input to FeatureSorter, never the source's own memoized set.
    @WrapOperation(method="lambda$new$2(Lnet/minecraft/world/level/biome/BiomeSource;Ljava/util/function/Function;)Ljava/util/List;",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/level/biome/BiomeSource;possibleBiomes()Ljava/util/Set;"),
            require=1,allow=1,remap=false)
    private static Set<Holder<Biome>> hg$stableFeatureSeeds(BiomeSource source, Operation<Set<Holder<Biome>>> original) {
        var members=original.call(source);
        return source instanceof NationalFeatureOrder.Source owner && owner.hg$orderedFeatures()
                ? NationalFeatureOrder.ordered(members) : members;
    }
}

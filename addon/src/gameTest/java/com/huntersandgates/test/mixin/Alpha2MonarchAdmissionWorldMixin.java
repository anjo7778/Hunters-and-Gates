package com.huntersandgates.test.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.WorldLoader;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Test-only native world construction. A real scoped profile cannot pass its
 * original settlement admission on the framework's ordinary flat test world.
 * No production gate, claim, profile field or terrain result is replaced. */
@Mixin(GameTestServer.class)
abstract class Alpha2MonarchAdmissionWorldMixin {
    private static boolean enabled(){return Boolean.getBoolean("huntersgates.alpha2MonarchAdmissionTests");}

    @ModifyExpressionValue(method="lambda$create$1",at=@At(value="FIELD",
            target="Lnet/minecraft/world/level/levelgen/presets/WorldPresets;FLAT:Lnet/minecraft/resources/ResourceKey;"))
    private static ResourceKey<WorldPreset> huntersgates$originalNormalPreset(ResourceKey<WorldPreset> original){
        return enabled()?WorldPresets.NORMAL:original;
    }

    @ModifyExpressionValue(method="lambda$create$1",at=@At(value="FIELD",
            target="Lnet/minecraft/gametest/framework/GameTestServer;WORLD_OPTIONS:Lnet/minecraft/world/level/levelgen/WorldOptions;"))
    private static WorldOptions huntersgates$qualifiedNewWorldSeed(WorldOptions original){
        return enabled()?new WorldOptions(9L,true,false):original;
    }

    /** The ordinary framework deliberately discards every supplied dimension
     * by baking an empty registry. This separately configured encounter needs
     * the actual shipped stems through the original native creation path.
     * Selector-only and ordinary GameTest profiles keep their existing input. */
    @ModifyArg(method="lambda$create$1",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/levelgen/WorldDimensions;bake(Lnet/minecraft/core/Registry;)Lnet/minecraft/world/level/levelgen/WorldDimensions$Complete;"),index=0)
    private static Registry<LevelStem> huntersgates$originalSuppliedDimensions(Registry<LevelStem> original,
            @Local(argsOnly=true) WorldLoader.DataLoadContext context){
        return enabled()&&Boolean.getBoolean("huntersgates.alpha2LastJudgmentTests")
                ?context.datapackDimensions().registryOrThrow(Registries.LEVEL_STEM):original;
    }
}

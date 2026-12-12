package com.huntersandgates.test.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.dedicated.DedicatedServerProperties;
import net.minecraft.server.players.PlayerList;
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

    /** Main already owns this original properties file. The framework's bare
     * PlayerList otherwise leaves both distances at Java's zero default before
     * ServerLevel constructs its native chunk managers. Apply the same two
     * public setters used by DedicatedPlayerList to this original list, before
     * any level or actor exists; ordinary GameTest profiles remain unchanged. */
    @ModifyArg(method="initServer",at=@At(value="INVOKE",
            target="Lnet/minecraft/gametest/framework/GameTestServer;setPlayerList(Lnet/minecraft/server/players/PlayerList;)V"),index=0)
    private PlayerList huntersgates$originalNativePlayerDistances(PlayerList original){
        if(!enabled())return original;
        var properties=DedicatedServerProperties.fromFile(original.getServer().getFile("server.properties"));
        int previousView=original.getViewDistance(),previousSimulation=original.getSimulationDistance();
        original.setViewDistance(properties.viewDistance);
        original.setSimulationDistance(properties.simulationDistance);
        System.out.println("HG_ALPHA2_NATIVE_PLAYER_LIST_SETTINGS "+new com.google.gson.Gson().toJson(java.util.Map.of(
                "schema",1,"properties_file","server.properties","properties_owner","DedicatedServerProperties.fromFile",
                "configured_view_distance",properties.viewDistance,"configured_simulation_distance",properties.simulationDistance,
                "previous_view_distance",previousView,"previous_simulation_distance",previousSimulation,
                "actual_view_distance",original.getViewDistance(),"actual_simulation_distance",original.getSimulationDistance())));
        return original;
    }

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

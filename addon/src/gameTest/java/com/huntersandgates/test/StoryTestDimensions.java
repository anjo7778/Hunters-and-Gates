package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.solocraft.util.CartenonTempleManager;

/** Decode the actual shipped dimensions omitted by GameTestServer's flat preset.
 * No substitute terrain, encounter data or native progression is installed.
 * Registered levels are owned and closed by this disposable MinecraftServer.
 */
final class StoryTestDimensions {
    private StoryTestDimensions() {}

    static GameTestHelper prepare(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ensure(server, CartenonTempleManager.CARTENON_DIMENSION);
        ensure(server, ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("sololeveling:dungeon_dimension_d")));
        ensure(server, com.huntersandgates.story.quest.CampaignQuestService.DIMENSION);
        return helper;
    }

    private static void ensure(MinecraftServer server, ResourceKey<Level> dimension) {
        if (server.getLevel(dimension) != null) return;
        try {
            LevelStem stem;
            var resource = dimension.location().withPrefix("dimension/").withSuffix(".json");
            try (var reader = server.getResourceManager().getResource(resource).orElseThrow().openAsReader()) {
                stem = LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()),
                        JsonParser.parseReader(reader)).getOrThrow();
            }
            var world = server.getWorldData();
            var level = new ServerLevel(server, (Executor) field(server, "executor"),
                    (LevelStorageSource.LevelStorageAccess) field(server, "storageSource"),
                    new DerivedLevelData(world, world.overworldData()), dimension, stem,
                    LoggerChunkProgressListener.createCompleted(), world.isDebugWorld(),
                    BiomeManager.obfuscateSeed(world.worldGenOptions().seed()), List.of(), false,
                    server.overworld().getRandomSequences());
            @SuppressWarnings("unchecked") var levels = (Map<ResourceKey<Level>, ServerLevel>) field(server, "levels");
            if (levels.putIfAbsent(dimension, level) != null) {
                level.close();
                throw new IllegalStateException("Native test dimension was concurrently replaced");
            }
            server.markWorldsDirty();
            NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot load actual shipped test dimension " + dimension.location(), failure);
        }
    }

    private static Object field(MinecraftServer server, String name) throws ReflectiveOperationException {
        var field = MinecraftServer.class.getDeclaredField(name); field.setAccessible(true); return field.get(server);
    }
}

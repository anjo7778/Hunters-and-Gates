package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import java.lang.reflect.Proxy;
import java.util.Objects;
import mcjty.lostcities.config.LandscapeType;
import mcjty.lostcities.config.LostCityProfile;
import mcjty.lostcities.data.LostData;
import mcjty.lostcities.setup.Config;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.ChunkHeightmap;
import mcjty.lostcities.worldgen.IDimensionInfo;
import mcjty.lostcities.worldgen.LostCityFeature;
import mcjty.lostcities.worldgen.lost.City;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual optional-mod isolation contracts; included only in the city runtime fixture. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesIsolationGameTests {
    private static final String BATCH = "huntersgates_lostcities_isolation";
    private static final ResourceKey<Level> CONTROL_DIMENSION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(HuntersGatesTestMod.MOD_ID, "city_factor_control"));

    private LostCitiesIsolationGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void existingWorldRejectsBindingWithoutChangingNativeOrCountryState(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().overworld();
        helper.assertTrue(LostCitiesIntegration.available(), "This contract requires the reviewed Lost Cities runtime");
        helper.assertTrue(((ServerLevelData) level.getLevelData()).isInitialized(),
                "The real GameTest overworld must already be initialized; the fixture must not fake a fresh world");
        LostData nativeSaved = LostData.getData(level);
        CompoundTag nativeBefore = nativeSaved.save(new CompoundTag(), level.registryAccess());
        boolean dirtyBefore = nativeSaved.isDirty();
        String pendingProfile = Config.profileFromClient;
        String pendingJson = Config.jsonFromClient;
        int nativeCacheRevision = LostCityFeature.globalDimensionInfoDirtyCounter;
        var countryBefore = CountryServer.data(level.getServer()).state().save();
        var powerBefore = PowerPolicyServer.policy(level.getServer());
        long powerRevision = PowerPolicyServer.revision(level.getServer());

        helper.assertTrue(!LostCitiesIntegration.bindNewWorldProfile(level),
                "An initialized overworld cannot be rebound through the new-world-only native helper");
        helper.assertTrue(nativeBefore.equals(nativeSaved.save(new CompoundTag(), level.registryAccess()))
                        && dirtyBefore == nativeSaved.isDirty(),
                "Rejected binding preserves the actual native profile, custom JSON and dirty flag");
        helper.assertTrue(Objects.equals(pendingProfile, Config.profileFromClient)
                        && Objects.equals(pendingJson, Config.jsonFromClient)
                        && nativeCacheRevision == LostCityFeature.globalDimensionInfoDirtyCounter,
                "Rejected binding must not clear a client selection or invalidate native generation caches");
        helper.assertTrue(countryBefore.equals(CountryServer.data(level.getServer()).state().save())
                        && powerBefore.equals(PowerPolicyServer.policy(level.getServer()))
                        && powerRevision == PowerPolicyServer.revision(level.getServer()),
                "Country geometry and the world's power/start policy remain unchanged");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void creationReadinessAndCancellationNeverChangeNativeSelections(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().overworld();
        helper.assertTrue(LostCitiesIntegration.available(), "This contract requires the reviewed Lost Cities runtime");
        LostData nativeSaved = LostData.getData(level);
        CompoundTag nativeBefore = nativeSaved.save(new CompoundTag(), level.registryAccess());
        boolean dirtyBefore = nativeSaved.isDirty();
        String originalProfile = Config.profileFromClient;
        String originalJson = Config.jsonFromClient;
        int nativeCacheRevision = LostCityFeature.globalDimensionInfoDirtyCounter;
        try {
            String[][] choices = {
                    {null, null},
                    {"nodamage", "{\"fixture\":\"independent-native-choice\"}"},
                    {LostCitiesIntegration.PROFILE, "{\"fixture\":\"independently-selected-owned-name\"}"}
            };
            for (String[] choice : choices) {
                Config.profileFromClient = choice[0];
                Config.jsonFromClient = choice[1];
                LostCitiesIntegration.available();
                LostCitiesIntegration.selectForNewWorld();
                LostCitiesIntegration.clearNewWorldSelection();
                helper.assertTrue(Objects.equals(choice[0], Config.profileFromClient)
                                && Objects.equals(choice[1], Config.jsonFromClient),
                        "Readiness and cancel leave null, foreign and independently chosen native selections untouched");
                helper.assertTrue(nativeCacheRevision == LostCityFeature.globalDimensionInfoDirtyCounter
                                && dirtyBefore == nativeSaved.isDirty()
                                && nativeBefore.equals(nativeSaved.save(new CompoundTag(), level.registryAccess())),
                        "Creation UI helpers cannot persist a profile or invalidate another world's native cache");
            }
        } finally {
            Config.profileFromClient = originalProfile;
            Config.jsonFromClient = originalJson;
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void transformedCityFactorFailsClosedAndPreservesForeignNativeGeneration(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().overworld();
        helper.assertTrue(LostCitiesIntegration.available(), "This contract requires the reviewed Lost Cities runtime");
        helper.assertTrue(WorldCityServer.planFor(level).isEmpty(),
                "The real dedicated fixture has no exact-owner new-world opt-in and must have no active plan");

        // A positive native recipe makes this fail if our Mixin is missing: a
        // native CITY_CHANCE=0 profile would return zero even without injection.
        LostCityProfile owned = constantPositiveProfile(LostCitiesIntegration.PROFILE);
        ChunkCoord ownCoord = new ChunkCoord(Level.OVERWORLD, 0, 0);
        float ownedFactor = City.getCityFactor(ownCoord, metadataProvider(level, owned, Level.OVERWORLD), owned);
        helper.assertTrue(ownedFactor == 0,
                "The actual injected native method denies owned-profile city generation without a published plan");

        // Use an isolated native cache key for the control recipe. The provider
        // supplies metadata only; no generator, chunks or server plan are edited.
        LostCityProfile foreign = constantPositiveProfile("huntersgates_test_native_control");
        ChunkCoord foreignCoord = new ChunkCoord(CONTROL_DIMENSION, 0, 0);
        float foreignFactor = City.getCityFactor(foreignCoord,
                metadataProvider(level, foreign, CONTROL_DIMENSION), foreign);
        helper.assertTrue(foreignFactor == 1,
                "A foreign profile still executes native city-factor calculation and retains its positive result");
        helper.assertTrue(WorldCityServer.planFor(level).isEmpty(),
                "Reading the injected method cannot activate physical city generation in the fixture world");
        helper.succeed();
    }

    private static LostCityProfile constantPositiveProfile(String name) {
        LostCityProfile profile = new LostCityProfile(name, false);
        profile.CITY_CHANCE = -1;
        profile.CITY_PERLIN_INNERSCALE = 0;
        profile.CITY_PERLIN_OFFSET = -1;
        return profile;
    }

    /**
     * A strict read-only provider double for native metadata calculation. The
     * world is real so the injected lookup reaches WorldCityServer; height and
     * biome inputs are fixed so the native control requires no chunk generation.
     */
    private static IDimensionInfo metadataProvider(ServerLevel level, LostCityProfile profile, ResourceKey<Level> dimension) {
        ChunkHeightmap height = new ChunkHeightmap(LandscapeType.DEFAULT, 71);
        height.update(71);
        var plains = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS);
        return (IDimensionInfo) Proxy.newProxyInstance(IDimensionInfo.class.getClassLoader(),
                new Class<?>[]{IDimensionInfo.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getWorld" -> level;
                    case "getType", "dimension" -> dimension;
                    case "getSeed" -> level.getSeed();
                    case "getProfile", "getOutsideProfile" -> profile;
                    case "getHeightmap" -> height;
                    case "getBiome" -> plains;
                    case "toString" -> "LostCitiesIsolationMetadataProvider";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> throw new AssertionError("Unexpected native provider operation: " + method.getName());
                });
    }
}

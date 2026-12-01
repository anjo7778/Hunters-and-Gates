package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan.Anchor;
import com.huntersandgates.transport.RoadNetworkPlan.LocalAnchors;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.huntersandgates.worldgen.lostcities.LostCitiesRoadCandidates;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import mcjty.lostcities.config.ProfileSetup;
import mcjty.lostcities.data.LostData;
import mcjty.lostcities.setup.Config;
import mcjty.lostcities.worldgen.LostCityFeature;
import mcjty.lostcities.worldgen.street.HierarchicalStreetPlanner;
import mcjty.lostcities.worldgen.street.PlannedRoadType;
import mcjty.lostcities.worldgen.street.StreetPlannerSettings;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerChunkCache;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exact optional JAR observations; excluded from runs without the city runtime. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesRoadCandidatesGameTests {
    private static final String BATCH = "huntersgates_lostcities_road_candidates";
    private static final String DIMENSION = "minecraft:overworld";
    private LostCitiesRoadCandidatesGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 160, batch = BATCH)
    public static void maximumSiteHintsMatchActualNativePlannerWithoutWorldMutation(GameTestHelper helper) {
        helper.assertTrue(LostCitiesIntegration.available(), "The exact optional native runtime must be active");
        var level = helper.getLevel().getServer().overworld();
        ChunkSnapshot chunks = snapshot(level.getChunkSource());
        LostData nativeData = LostData.getData(level);
        CompoundTag nativeBefore = nativeData.save(new CompoundTag(), level.registryAccess());
        boolean dirtyBefore = nativeData.isDirty();
        String pendingProfile = Config.profileFromClient, pendingJson = Config.jsonFromClient;
        int nativeRevision = LostCityFeature.globalDimensionInfoDirtyCounter;

        long seed = 9L;
        var countries = CountryModel.generate(seed, new CountryConfig(32, 1024, 8));
        var survey = flatSurvey(seed, countries);
        var plan = CitySitePlan.of(seed, survey.countries());
        var hints = LostCitiesRoadCandidates.candidates(seed, DIMENSION, LostCitiesIntegration.PROFILE, plan, survey);
        helper.assertTrue(hints.anchors().size() == 288 && hints.samples() > 0
                        && hints.samples() <= LostCitiesRoadCandidates.MAX_SAMPLES,
                "Every admitted maximum-count site receives five bounded hints");
        var nativePlanner = planner(seed);
        int nativeHints = 0;
        for (var site : plan.sites()) {
            var anchors = hints.anchors().get(new SiteKey(site.countryId(), site.cityId()));
            for (var anchor : List.of(anchors.junction(), anchors.north(), anchors.east(), anchors.south(), anchors.west())) {
                assertWithin(helper, site, anchor);
                if (anchor.nativeStreetCandidate()) {
                    nativeHints++;
                    var info = nativePlanner.getStreetInfo(Math.floorDiv(anchor.point().x(), 16), Math.floorDiv(anchor.point().z(), 16));
                    helper.assertTrue(info.isRoad(), "Every native hint resolves to an actual raw road in the pinned JAR");
                }
            }
            helper.assertTrue(anchors.north().point().z() == site.minChunkZ() * 16
                            && anchors.south().point().z() == site.maxChunkZ() * 16 + 15
                            && anchors.west().point().x() == site.minChunkX() * 16
                            && anchors.east().point().x() == site.maxChunkX() * 16 + 15,
                    "All entrance points lie on the corresponding complete-chunk footprint boundary");
            for (var anchor : List.of(anchors.north(), anchors.south())) if (anchor.nativeStreetCandidate()) {
                var info = nativePlanner.getStreetInfo(Math.floorDiv(anchor.point().x(), 16), Math.floorDiv(anchor.point().z(), 16));
                helper.assertTrue(info.north() && info.south(), "North/south hints continue both inward and outward in the native plan");
            }
            for (var anchor : List.of(anchors.east(), anchors.west())) if (anchor.nativeStreetCandidate()) {
                var info = nativePlanner.getStreetInfo(Math.floorDiv(anchor.point().x(), 16), Math.floorDiv(anchor.point().z(), 16));
                helper.assertTrue(info.east() && info.west(), "East/west hints continue both inward and outward in the native plan");
            }
        }
        helper.assertTrue(nativeHints > 0, "The fixture must exercise real native candidates, not only fallback points");
        var reversed = new ArrayList<>(survey.countries());
        Collections.reverse(reversed);
        var repeated = LostCitiesRoadCandidates.candidates(seed, DIMENSION, LostCitiesIntegration.PROFILE,
                CitySitePlan.of(seed, reversed), survey);
        helper.assertTrue(hints.equals(repeated), "Native hints, sample count and identity are independent of country iteration order");
        helper.assertTrue(hints.nativeStreetFingerprint().equals(
                        LostCitiesRoadCandidates.policyFingerprint(DIMENSION, LostCitiesIntegration.PROFILE)),
                "Restore can verify the same settings identity without resampling anchors");
        helper.assertTrue(chunks.equals(snapshot(level.getChunkSource()))
                        && nativeBefore.equals(nativeData.save(new CompoundTag(), level.registryAccess()))
                        && dirtyBefore == nativeData.isDirty() && nativeRevision == LostCityFeature.globalDimensionInfoDirtyCounter
                        && java.util.Objects.equals(pendingProfile, Config.profileFromClient)
                        && java.util.Objects.equals(pendingJson, Config.jsonFromClient),
                "Planning creates no chunk tickets/holders, native profile writes, pending selections or cache invalidations");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void nativeEmptyChunkUsesExplicitReservedAnchorsAndRejectedSitesHaveNoHints(GameTestHelper helper) {
        long seed = 23L;
        var nativePlanner = planner(seed);
        int emptyX = 0, emptyZ = 0;
        boolean found = false;
        for (int z = -8; z <= 8 && !found; z++) for (int x = -8; x <= 8; x++) {
            if (nativePlanner.getRoadType(x, z) == PlannedRoadType.NONE) {
                emptyX = x; emptyZ = z; found = true; break;
            }
        }
        helper.assertTrue(found, "The pinned native fixture must contain a non-road chunk");
        var countries = singleCity(emptyX * 16 + 8, emptyZ * 16 + 8, 16);
        var survey = flatSurvey(seed, countries);
        var plan = CitySitePlan.of(seed, countries);
        var hints = LostCitiesRoadCandidates.candidates(seed, DIMENSION, LostCitiesIntegration.PROFILE, plan, survey);
        LocalAnchors anchors = hints.anchors().get(new SiteKey(0, 0));
        helper.assertTrue(hints.samples() == 1
                        && List.of(anchors.junction(), anchors.north(), anchors.east(), anchors.south(), anchors.west())
                        .stream().noneMatch(Anchor::nativeStreetCandidate),
                "A one-chunk site with no native raw street reserves five anchors without fabricating a native candidate");
        var rejected = CityTerrainSurvey.unsupported(seed, countries);
        var omitted = LostCitiesRoadCandidates.candidates(seed, DIMENSION, LostCitiesIntegration.PROFILE, plan, rejected);
        helper.assertTrue(omitted.anchors().isEmpty() && omitted.samples() == 0,
                "Unsupported and unadmitted city sites never acquire native street evidence");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void maximumFootprintAndSettingsBindingRemainBounded(GameTestHelper helper) {
        long seed = 3L;
        var countries = singleCity(0, 0, 2048);
        var survey = flatSurvey(seed, countries);
        var plan = CitySitePlan.of(seed, countries);
        helper.assertTrue(plan.sites().getFirst().maxChunkX() - plan.sites().getFirst().minChunkX() + 1 == 256
                        && plan.sites().getFirst().maxChunkZ() - plan.sites().getFirst().minChunkZ() + 1 == 256,
                "The maximum-footprint fixture must actually cover 256 full chunks per side");
        var hints = LostCitiesRoadCandidates.candidates(seed, DIMENSION, LostCitiesIntegration.PROFILE,
                plan, survey);
        helper.assertTrue(hints.samples() <= LostCitiesRoadCandidates.MAX_SAMPLES_PER_SITE
                        && hints.samples() > 1000 && hints.anchors().size() == 1,
                "The maximum 256-chunk footprint edge retains the six-line query budget");
        String before = hints.nativeStreetFingerprint();
        var profile = ProfileSetup.STANDARD_PROFILES.get(LostCitiesIntegration.PROFILE);
        float original = profile.PRIMARY_ROAD_OPTIONAL_CHANCE;
        try {
            profile.PRIMARY_ROAD_OPTIONAL_CHANCE = original == .25f ? .75f : .25f;
            helper.assertTrue(!before.equals(LostCitiesRoadCandidates.policyFingerprint(DIMENSION, LostCitiesIntegration.PROFILE)),
                    "A changed actual native setting cannot reuse the persisted settings binding");
        } finally { profile.PRIMARY_ROAD_OPTIONAL_CHANCE = original; }
        helper.assertTrue(before.equals(LostCitiesRoadCandidates.policyFingerprint(DIMENSION, LostCitiesIntegration.PROFILE)),
                "Restoring the native setting restores the exact identity");
        rejects(helper, () -> LostCitiesRoadCandidates.policyFingerprint("minecraft:the_nether", LostCitiesIntegration.PROFILE));
        rejects(helper, () -> LostCitiesRoadCandidates.policyFingerprint(DIMENSION, "nodamage"));
        rejects(helper, () -> LostCitiesRoadCandidates.candidates(seed + 1, DIMENSION, LostCitiesIntegration.PROFILE,
                CitySitePlan.of(seed, countries), survey));
        helper.succeed();
    }

    private static HierarchicalStreetPlanner planner(long seed) {
        return new HierarchicalStreetPlanner(seed, DIMENSION,
                StreetPlannerSettings.fromProfile(ProfileSetup.STANDARD_PROFILES.get(LostCitiesIntegration.PROFILE)));
    }
    private static List<Country> singleCity(int x, int z, int radius) {
        return List.of(new Country(0, "Road native fixture", "Civic Assembly", "Fixture Association",
                new Bounds(-4096, -4096, 4096, 4096), List.of(new City(0, "Fixture City", x, z, radius, true)),
                CountryModel.Policy.defaults()));
    }
    private static CityTerrainSurvey.Result flatSurvey(long seed, List<Country> countries) {
        return CityTerrainSurvey.survey(seed, countries, (x, z) -> new CityTerrainSurvey.Heights(66, 66));
    }
    private static void assertWithin(GameTestHelper helper, CitySitePlan.Site site, Anchor anchor) {
        helper.assertTrue(anchor.point().x() >= site.minChunkX() * 16 && anchor.point().x() <= site.maxChunkX() * 16 + 15
                        && anchor.point().z() >= site.minChunkZ() * 16 && anchor.point().z() <= site.maxChunkZ() * 16 + 15,
                "Every hint remains inside its saved complete-chunk city footprint");
    }
    private static void rejects(GameTestHelper helper, Runnable operation) {
        boolean rejected = false;
        try { operation.run(); } catch (IllegalArgumentException expected) { rejected = true; }
        helper.assertTrue(rejected, "Foreign dimensions/profiles and changed saved geometry must be rejected");
    }
    private record ChunkSnapshot(int holders, Map<Long, List<String>> tickets) {}
    private static ChunkSnapshot snapshot(ServerChunkCache source) {
        try {
            Field field = DistanceManager.class.getDeclaredField("tickets");
            field.setAccessible(true);
            Map<?, ?> nativeTickets = (Map<?, ?>) field.get(source.chunkMap.getDistanceManager());
            Map<Long, List<String>> copy = new TreeMap<>();
            for (var entry : nativeTickets.entrySet()) copy.put((Long) entry.getKey(),
                    ((Collection<?>) entry.getValue()).stream().map(Object::toString).sorted().toList());
            return new ChunkSnapshot(source.getLoadedChunksCount(), Map.copyOf(copy));
        } catch (ReflectiveOperationException failure) { throw new AssertionError("Native ticket inspection unavailable", failure); }
    }
}

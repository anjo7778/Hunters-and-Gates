package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.CoastalSurvey;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.LostCitiesStreetReservations;
import com.huntersandgates.transport.roads.RoadAccessPlanner;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionSavedData;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.roads.RoadTerrainSampler;
import com.huntersandgates.transport.roads.RoadFurniturePlan;
import com.huntersandgates.transport.roads.HarborAccessAdmission;
import com.huntersandgates.transport.roads.RoadGradeAdmission;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.huntersandgates.worldgen.lostcities.LostCitiesRoadCandidates;
import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import mcjty.lostcities.config.ProfileSetup;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.IDimensionInfo;
import mcjty.lostcities.worldgen.lost.BuildingInfo;
import mcjty.lostcities.worldgen.lost.City;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exact native street reuse and hook dispatch. These are separate from actual-world rendered acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesRoadConstructionGameTests {
    private static final String BATCH = "huntersgates_lostcities_isolation";
    private record Fixture(CitySitePlan cities, CityTerrainSurvey.Result terrain, RoadNetworkPlan roads) {}

    @GameTest(template = "empty", timeoutTicks = 1200, batch = BATCH)
    public static void measuresOneThousandRawRoadTerrainPairsWithoutRequestingChunks(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld(); var registries = level.registryAccess();
        var settings = registries.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var generator = new NoiseBasedChunkGenerator(WorldPresets.getNormalOverworld(registries).generator().getBiomeSource(), settings);
        var random = RandomState.create(settings.value(), registries.registryOrThrow(Registries.NOISE).asLookup(), 23);
        var sampler = RoadTerrainSampler.fromGenerationInputs(generator, random, settings.value().noiseSettings().minY(), settings.value().noiseSettings().height());
        int loaded = level.getChunkSource().getLoadedChunksCount();
        for (int i = 0; i < 1000; i++) sampler.sample(1_200_000 + (i % 50) * 128, -1_200_000 + (i / 50) * 128);
        long elapsed = sampler.elapsedNanos();
        for (int i = 999; i >= 0; i--) sampler.sample(1_200_000 + (i % 50) * 128, -1_200_000 + (i / 50) * 128);
        helper.assertTrue(sampler.sampledCoordinates() == 1000 && sampler.baseHeightCalls() == 2000 && sampler.elapsedNanos() == elapsed
                        && level.getChunkSource().getLoadedChunksCount() == loaded,
                "Each distinct road coordinate uses exactly two native heights; reverse repeat performs no native work and no chunk is requested");
        var report = level.getServer().getServerDirectory().resolve("road-evidence").resolve("terrain-cost.json");
        java.nio.file.Files.createDirectories(report.toAbsolutePath().getParent());
        java.nio.file.Files.writeString(report, new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                "schema", 1, "seed", 23, "coordinates", 1000, "baseHeightCalls", 2000, "elapsedNanos", elapsed,
                "scope", "Actual native NoiseBasedChunkGenerator on detached reviewed Overworld inputs; not a full-world generation timing",
                "sampleSpacingBlocks", 128, "loadedChunksUnchanged", true)));
        com.mojang.logging.LogUtils.getLogger().info("Native road terrain benchmark: 1000 coordinates / 2000 exact height calls in {} ms", elapsed / 1_000_000.0);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1800, batch = BATCH)
    public static void boundedCoarseSurveyCalibratesDefaultAndMaximumPhysicalPlansOnActualNoise(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld(); var registries = level.registryAccess();
        var settings = registries.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var generator = new NoiseBasedChunkGenerator(WorldPresets.getNormalOverworld(registries).generator().getBiomeSource(), settings);
        var random = RandomState.create(settings.value(), registries.registryOrThrow(Registries.NOISE).asLookup(), 23);
        var results = new java.util.ArrayList<Map<String, Object>>();
        int loaded = level.getChunkSource().getLoadedChunksCount();
        for (var config : List.of(new CountryConfig(8, 4096, 3), new CountryConfig(32, 65536, 8))) {
            long started = System.nanoTime(); var f = fixture(23, config);
            var streets = LostCitiesStreetReservations.create(23, "minecraft:overworld", LostCitiesIntegration.PROFILE, f.cities(), f.terrain(), f.roads());
            var infrastructure = RoadGradeAdmission.fit(InfrastructurePlan.create(23, f.terrain().countries(), f.cities(), f.terrain(), f.roads()),
                    f.roads(), f.cities(), f.terrain(), streets, f.terrain().countries());
            var access = RoadAccessPlanner.create(f.roads(), streets, infrastructure, f.terrain().countries());
            var sampler = RoadTerrainSampler.fromGenerationInputs(generator, random, settings.value().noiseSettings().minY(), settings.value().noiseSettings().height());
            var plan = RoadConstructionPlan.create(f.roads(), f.cities(), f.terrain(), access, streets, sampler);
            var furniture = RoadFurniturePlan.create(plan, infrastructure, f.roads(), f.terrain().countries());
            long created = System.nanoTime() - started, nativeNanos = sampler.elapsedNanos();
            helper.assertTrue(sampler.sampledCoordinates() == plan.snapshot().samples().size()
                            && sampler.sampledCoordinates() <= RoadConstructionPlan.MAX_TERRAIN_SAMPLES
                            && sampler.baseHeightCalls() == 2L * sampler.sampledCoordinates(),
                    "Only the bounded, spatially distributed source measurements count as native terrain queries");
            var restored = RoadConstructionPlan.restore(plan.snapshot(), f.roads(), f.cities(), f.terrain(), access, streets);
            var restoredFurniture = RoadFurniturePlan.restore(furniture.snapshot(), restored, infrastructure, f.roads(), f.terrain().countries());
            helper.assertTrue(restored.snapshot().equals(plan.snapshot()) && restoredFurniture.snapshot().equals(furniture.snapshot()) && sampler.elapsedNanos() == nativeNanos,
                    "Reload preserves terrain sources, street signs and junction controls without resampling");
            helper.assertTrue(furniture.snapshot().signs().stream().filter(s -> s.id().startsWith("address/")).count() == infrastructure.facilities().size()
                            && furniture.snapshot().signs().size() <= RoadFurniturePlan.MAX_SIGNS && furniture.signals().size() <= RoadFurniturePlan.MAX_SIGNALS,
                    "Every maximum-size service has a native sign within the fixed national furniture bounds");
            for (var sign : furniture.snapshot().signs()) helper.assertTrue(plan.surface(sign.point().x(), sign.point().z()).orElseThrow().shoulder()
                            && plan.reserved(sign.point().x(), sign.y(), sign.point().z()),
                    "Even maximum-size sign volumes use existing reserved shoulders");
            Map<String, Object> row = new java.util.LinkedHashMap<>(); row.put("countries", config.countryCount()); row.put("countrySize", config.countrySize());
            row.put("cities", f.cities().sites().size()); row.put("facilities", infrastructure.facilities().size()); row.put("accesses", access.size());
            row.put("vertices", plan.vertices().size()); row.put("spans", plan.spans().size()); row.put("sourceCoordinates", sampler.sampledCoordinates());
            row.put("nativeLocalStreets", streets.size()); row.put("signs", furniture.snapshot().signs().size()); row.put("signals", furniture.signals().size());
            row.put("sourceHeightCalls", sampler.baseHeightCalls()); row.put("nativeNanos", nativeNanos); row.put("creationNanos", created);
            row.put("cellSize", plan.snapshot().surveyPolicy().cellSize()); results.add(row);
            com.mojang.logging.LogUtils.getLogger().info("Bounded native road plan calibration: {}", row);
        }
        helper.assertTrue(level.getChunkSource().getLoadedChunksCount() == loaded, "Neither maximum planning nor its replay may request a world chunk");
        var report = level.getServer().getServerDirectory().resolve("road-evidence").resolve("coarse-survey-cost.json");
        java.nio.file.Files.createDirectories(report.toAbsolutePath().getParent());
        java.nio.file.Files.writeString(report, new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                "schema", 1, "seed", 23, "scope", "Actual native road survey and exact registered streets over an admitted synthetic city survey; full-world startup is measured separately",
                "policy", RoadConstructionPlan.SURVEY_POLICY, "cases", results)));
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200, batch = BATCH)
    public static void harborAdmissionFreezesOnlyReachableWaterfrontsAndPreservesAllExclusionsOnReload(GameTestHelper helper) {
        for (var config : List.of(new CountryConfig(1, 1024, 8), new CountryConfig(8, 4096, 3))) for (int height : new int[]{72, 116}) {
            var f = fixture(23, config, height);
            var streets = LostCitiesStreetReservations.create(23, "minecraft:overworld", LostCitiesIntegration.PROFILE, f.cities(), f.terrain(), f.roads());
            var raw = CoastalSurvey.survey(f.terrain().countries(), f.cities(), f.terrain(), f.roads(), (x, z) -> new CityTerrainSurvey.Heights(48, 63));
            var admission = HarborAccessAdmission.admit(23, f.terrain().countries(), f.cities(), f.terrain(), f.roads(), streets, raw);
            helper.assertTrue(!raw.isEmpty() && admission.passes() <= HarborAccessAdmission.MAX_PASSES
                            && admission.accepted().size() + admission.rejected().size() == raw.size(),
                    "A bounded admission records every sampled harbor, including every unavailable route");
            var replayAdmission = HarborAccessAdmission.admit(23, f.terrain().countries(), f.cities(), f.terrain(), f.roads(), streets, raw.reversed());
            helper.assertTrue(admission.equals(replayAdmission), "Harbor admission is independent of candidate iteration order");
            var infrastructure = RoadGradeAdmission.fit(InfrastructurePlan.create(23, f.terrain().countries(), f.cities(), f.terrain(), f.roads(), admission.accepted()),
                    f.roads(), f.cities(), f.terrain(), streets, f.terrain().countries())
                    .withCoastalRejections(admission.rejected().stream().map(HarborAccessAdmission.Rejection::city).toList());
            var access = RoadAccessPlanner.create(f.roads(), streets, infrastructure, f.terrain().countries(), f.terrain());
            var physical = RoadConstructionPlan.create(f.roads(), f.cities(), f.terrain(), access, streets, (x, z) -> new CityTerrainSurvey.Heights(48, 63));
            for (var port : infrastructure.facilities().stream().filter(p -> p.kind() == FacilityKind.PORT).toList()) helper.assertTrue(
                    physical.surface(port.entrance().getX(), port.entrance().getZ()).orElseThrow().halfY() == port.entrance().getY() * 2,
                    "An accepted waterfront has a physically connected driveable grade at its immutable doorway");
            for (var rejected : admission.rejected()) helper.assertTrue(infrastructure.omissions().stream().anyMatch(o -> o.site().equals(rejected.city())
                            && o.kind() == FacilityKind.PORT && o.reason().equals("no_safe_access"))
                            && infrastructure.facilities().stream().noneMatch(p -> p.site().equals(rejected.city()) && p.kind() == FacilityKind.PORT),
                    "An unproved waterfront cannot be published as an operational port");
            var saved = InfrastructureSavedData.create(infrastructure).save(new net.minecraft.nbt.CompoundTag(), helper.getLevel().registryAccess());
            var restored = InfrastructureSavedData.load(saved, helper.getLevel().registryAccess());
            helper.assertTrue(restored.healthy() && restored.plan().coasts().equals(admission.accepted()) && restored.plan().omissions().equals(infrastructure.omissions())
                            && restored.plan().fingerprint().equals(infrastructure.fingerprint()) && saved.equals(restored.save(new net.minecraft.nbt.CompoundTag(), helper.getLevel().registryAccess())),
                    "Native checkpoint reload preserves admitted coast evidence and explicit exclusions without a new survey");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = BATCH)
    public static void denseMixedCityTiersFitBeforeSavingWithoutChangingFeasibleTiersOrSteepeningRoads(GameTestHelper helper) throws Exception {
        for (var config : List.of(new CountryConfig(1, 1024, 8), new CountryConfig(2, 1024, 1), new CountryConfig(2, 4096, 1))) for (int high : new int[]{80, 116}) {
            var countries = CountryModel.generate(23, config);
            var originals = countries.stream().flatMap(country -> country.cities().stream()).toList();
            CityTerrainSurvey.Sampler sampler = (x, z) -> {
                var nearest = originals.stream().min(java.util.Comparator.comparingLong(city -> {
                    long dx = (long) x - city.x(), dz = (long) z - city.z(); return dx * dx + dz * dz;
                })).orElseThrow();
                int y = nearest.id() % 2 == 0 ? 72 : high; return new CityTerrainSurvey.Heights(y, y);
            };
            var terrain = CityTerrainSurvey.survey(23, countries, sampler); var cities = CitySitePlan.of(23, terrain.countries());
            helper.assertTrue(terrain.admittedSiteCount() == originals.size(), "The adversarial sites are individually valid, so creation must fit their connected geometry");
            var anchors = LostCitiesRoadCandidates.candidates(23, "minecraft:overworld", LostCitiesIntegration.PROFILE, cities, terrain);
            var logical = RoadNetworkPlan.create(23, terrain.countries(), cities, terrain, anchors.anchors());
            var streets = LostCitiesStreetReservations.create(23, "minecraft:overworld", LostCitiesIntegration.PROFILE, cities, terrain, logical);
            var original = InfrastructurePlan.create(23, terrain.countries(), cities, terrain, logical);
            var fitted = RoadGradeAdmission.fit(original, logical, cities, terrain, streets, terrain.countries());
            var access = RoadAccessPlanner.create(logical, streets, fitted, terrain.countries(), terrain);
            var plan = RoadConstructionPlan.create(logical, cities, terrain, access, streets, sampler::sample);
            for (var grade : plan.snapshot().cityGrades()) {
                var decision = terrain.decisions().stream().filter(d -> d.countryId() == grade.city().countryId() && d.cityId() == grade.city().cityId()).findFirst().orElseThrow();
                helper.assertTrue(grade.groundY() <= RoadConstructionPlan.initialCityGrade(decision) && Math.floorMod(grade.groundY() - 71, 6) == 0,
                        "A dense city uses one explicit native tier shared by its saved roads and foundation hook");
                if (config.countrySize() == 4096) helper.assertTrue(grade.groundY() == RoadConstructionPlan.initialCityGrade(decision),
                        "The control keeps every original city tier when its geometry is already feasible");
            }
            for (var facility : fitted.facilities()) helper.assertTrue(
                    plan.surface(facility.entrance().getX(), facility.entrance().getZ()).orElseThrow().halfY() == facility.entrance().getY() * 2,
                    "Every frozen annex door agrees with the actual full-width physical surface");
            for (var span : plan.spans()) {
                var first = plan.vertices().get(span.from()); var second = plan.vertices().get(span.to());
                int length = Math.abs(first.point().x() - second.point().x()) + Math.abs(first.point().z() - second.point().z());
                helper.assertTrue(Math.abs(first.halfY() - second.halfY()) <= Math.max(0, length - 2 * RoadConstructionPlan.APRON) / 4,
                        "Reconciliation never weakens the proven 1:8 grade or junction aprons");
            }
            for (var spur : access) for (int i = 1; i < spur.waypoints().size(); i++) {
                var a = spur.waypoints().get(i - 1); var b = spur.waypoints().get(i);
                int length = Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()), previous = plan.surface(a.x(), a.z()).orElseThrow().halfY();
                for (int at = 1; at <= length; at++) {
                    int next = plan.surface(a.x() + Integer.signum(b.x() - a.x()) * at, a.z() + Integer.signum(b.z() - a.z()) * at).orElseThrow().halfY();
                    helper.assertTrue(Math.abs(next - previous) <= 1, "Merged driveway surfaces cannot acquire a hidden step after grade fitting"); previous = next;
                }
            }
            var saved = InfrastructureSavedData.create(fitted).save(new net.minecraft.nbt.CompoundTag(), helper.getLevel().registryAccess());
            var restored = InfrastructureSavedData.load(saved, helper.getLevel().registryAccess());
            helper.assertTrue(restored.healthy() && restored.plan().fingerprint().equals(fitted.fingerprint())
                            && RoadGradeAdmission.fit(original, logical, cities, terrain, streets, terrain.countries()).fingerprint().equals(fitted.fingerprint())
                            && RoadConstructionPlan.restore(plan.snapshot(), logical, cities, terrain, access, streets).snapshot().equals(plan.snapshot()),
                    "Final annex grades and coherent city tiers replay exactly without a terrain measurement");
            var level = helper.getLevel().getServer().overworld(); var profile = ProfileSetup.STANDARD_PROFILES.get(LostCitiesIntegration.PROFILE);
            IDimensionInfo provider = (IDimensionInfo) Proxy.newProxyInstance(IDimensionInfo.class.getClassLoader(), new Class[]{IDimensionInfo.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getWorld" -> level;
                case "getProfile" -> profile;
                default -> throw new AssertionError("A frozen native city grade must not query mutable terrain");
            });
            try (var published = new Published(level, new Fixture(cities, terrain, logical), plan)) {
                for (var city : cities.sites()) helper.assertTrue(BuildingInfo.computeCityLevel(new ChunkCoord(Level.OVERWORLD, city.centerX() >> 4, city.centerZ() >> 4), provider)
                                == (plan.cityGrade(city.countryId(), city.cityId()).orElseThrow() - 71) / 6,
                        "The actual native building foundation hook consumes the same frozen reconciled city tier");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void seaLevelPortsReceiveRealRampLengthFromLowAndHighNativeCityGrades(GameTestHelper helper) {
        for (int size : new int[]{1024, 4096}) for (int height : new int[]{72, 96, 116}) {
            var f = fixture(23, new CountryConfig(1, size, 0), height);
            var streets = LostCitiesStreetReservations.create(23, "minecraft:overworld", LostCitiesIntegration.PROFILE, f.cities(), f.terrain(), f.roads());
            var coasts = CoastalSurvey.survey(f.terrain().countries(), f.cities(), f.terrain(), f.roads(), (x, z) -> new CityTerrainSurvey.Heights(48, 63));
            var infrastructure = RoadGradeAdmission.fit(InfrastructurePlan.create(23, f.terrain().countries(), f.cities(), f.terrain(), f.roads(), coasts),
                    f.roads(), f.cities(), f.terrain(), streets, f.terrain().countries());
            var access = RoadAccessPlanner.create(f.roads(), streets, infrastructure, f.terrain().countries(), f.terrain());
            var plan = RoadConstructionPlan.create(f.roads(), f.cities(), f.terrain(), access, streets, (x, z) -> new CityTerrainSurvey.Heights(48, 63));
            helper.assertTrue(coasts.size() == 1, "The controlled wet footprint admits one actual sea-level port");
            var port = infrastructure.facilities().stream().filter(facility -> facility.kind() == FacilityKind.PORT).findFirst().orElseThrow();
            helper.assertTrue(plan.surface(port.entrance().getX(), port.entrance().getZ()).orElseThrow().halfY() == 128,
                    "A high city cannot move the waterfront or its saved sea-level doorway");
            var spur = access.stream().filter(a -> a.id().equals(port.id())).findFirst().orElseThrow();
            for (int i = 1; i < spur.waypoints().size(); i++) {
                var a = spur.waypoints().get(i - 1); var b = spur.waypoints().get(i); int previous = plan.surface(a.x(), a.z()).orElseThrow().halfY();
                int length = Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z());
                for (int at = 1; at <= length; at++) {
                    int next = plan.surface(a.x() + Integer.signum(b.x() - a.x()) * at, a.z() + Integer.signum(b.z() - a.z()) * at).orElseThrow().halfY();
                    helper.assertTrue(Math.abs(next - previous) <= 1, "A harbor switchback remains driveable through all actual intersections"); previous = next;
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void everyGeneratedFacilityAndNativeStreetJoinsOneSafePhysicalRoadGraph(GameTestHelper helper) {
        for (long seed : new long[]{9, 23}) {
            var f = fixture(seed, new CountryConfig(2, 1024, 1));
            var streets = LostCitiesStreetReservations.create(seed, "minecraft:overworld", LostCitiesIntegration.PROFILE, f.cities(), f.terrain(), f.roads());
            var infrastructure = InfrastructurePlan.create(seed, f.terrain().countries(), f.cities(), f.terrain(), f.roads());
            var access = RoadAccessPlanner.create(f.roads(), streets, infrastructure, f.terrain().countries());
            var plan = RoadConstructionPlan.create(f.roads(), f.cities(), f.terrain(), access, streets,
                    (x, z) -> new CityTerrainSurvey.Heights(72, 72));
            helper.assertTrue(!streets.isEmpty() && access.size() == infrastructure.facilities().size(),
                    "Every actual reserved facility receives an approach and native local streets are reused");
            for (var facility : infrastructure.facilities()) {
                var entrance = facility.entrance(); var surface = plan.surface(entrance.getX(), entrance.getZ()).orElseThrow();
                helper.assertTrue(surface.halfY() == entrance.getY() * 2
                                && plan.snapshot().access().stream().anyMatch(a -> a.id().equals(facility.id()) && a.entrance().x() == entrance.getX() && a.entrance().z() == entrance.getZ()),
                        "Saved facility doorway, road grade and route endpoint are identical");
            }
            for (var spur : access) for (int i = 1; i < spur.waypoints().size(); i++) {
                var a = spur.waypoints().get(i - 1); var b = spur.waypoints().get(i);
                int length = Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z());
                int dx = Integer.compare(b.x(), a.x()), dz = Integer.compare(b.z(), a.z());
                int previous = plan.surface(a.x(), a.z()).orElseThrow().halfY();
                for (int at = 1; at <= length; at++) {
                    int next = plan.surface(a.x() + dx * at, a.z() + dz * at).orElseThrow().halfY();
                    helper.assertTrue(Math.abs(next - previous) <= 1, "A facility driveway may not acquire an impassable join"); previous = next;
                }
            }
            helper.assertTrue(plan.snapshot().equals(RoadConstructionPlan.restore(plan.snapshot(), f.roads(), f.cities(), f.terrain(), access, streets).snapshot()),
                    "Reload exactly preserves all native streets, reserved driveways and grades");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = BATCH)
    public static void newWorldHooksReserveRoadsBeforeNativeBuildingsAndKeepOldCityPolicyUntouched(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld(); var f = fixture(9, new CountryConfig(1, 1024, 0));
        var streets = LostCitiesStreetReservations.create(9, "minecraft:overworld", LostCitiesIntegration.PROFILE, f.cities(), f.terrain(), f.roads());
        var plan = RoadConstructionPlan.create(f.roads(), f.cities(), f.terrain(), List.of(), streets, (x, z) -> new CityTerrainSurvey.Heights(72, 72));
        var profile = ProfileSetup.STANDARD_PROFILES.get(LostCitiesIntegration.PROFILE);
        IDimensionInfo provider = (IDimensionInfo) Proxy.newProxyInstance(IDimensionInfo.class.getClassLoader(), new Class[]{IDimensionInfo.class}, (proxy, method, args) -> switch (method.getName()) {
            case "getWorld" -> level;
            case "getProfile" -> profile;
            default -> throw new AssertionError("New-world grade hook unexpectedly queried mutable native data: " + method.getName());
        });
        var anchor = f.roads().snapshot().anchors().getFirst().anchors().junction().point(); var coordinate = new ChunkCoord(Level.OVERWORLD, anchor.x() >> 4, anchor.z() >> 4);
        var originalQueries = HookQueries.read(level, coordinate);
        try (var fixture = new Published(level, f, plan)) {
            helper.assertTrue(ModernWorldServer.enabled(level) && WorldCityServer.planFor(level).orElseThrow() == f.cities()
                            && RoadConstructionServer.planFor(level).orElseThrow() == plan,
                    "The synchronous native hooks receive the same actual plan objects through their original lookup logic");
            var observed = new java.util.concurrent.CompletableFuture<HookQueries>();
            Thread.ofPlatform().daemon(true).name("HG-native-road-hook-observer").start(() -> {
                try { observed.complete(HookQueries.read(level, coordinate)); }
                catch (Throwable failure) { observed.completeExceptionally(failure); }
            });
            helper.assertTrue(originalQueries.sameValues(observed.get(5, java.util.concurrent.TimeUnit.SECONDS)),
                    "A background thread sees only the world's original activation, plans, factor and grade while the hook scope is open");
            helper.assertTrue(City.getCityFactor(coordinate, provider, profile) == 0F,
                    "The actual native City hook must remove reserved road building occupancy before selection");
            helper.assertTrue(BuildingInfo.computeCityLevel(coordinate, provider) == 0,
                    "The actual native grade hook returns the saved city tier without any native terrain cache access");
            fixture.disable();
            helper.assertTrue(City.getCityFactor(coordinate, provider, profile) == 1F,
                    "Removing only the full-world activation restores the historical city factor exactly");
        }
        helper.assertTrue(originalQueries.sameValues(HookQueries.read(level, coordinate)),
                "Normal hook-scope cleanup restores the caller's original query inputs without changing world maps");
        var sentinel = new IllegalStateException("isolated native road-hook failure");
        boolean propagated = false;
        try (var fixture = new Published(level, f, plan)) {
            throw sentinel;
        } catch (IllegalStateException expected) {
            if (expected != sentinel) throw expected;
            propagated = true;
        }
        helper.assertTrue(propagated && originalQueries.sameValues(HookQueries.read(level, coordinate)),
                "Exceptional hook-scope cleanup preserves the exact failure and restores every original query input");
        helper.succeed();
    }

    private record HookQueries(boolean modern, CitySitePlan cities, RoadConstructionPlan roads, float factor,
                               java.util.OptionalInt grade) {
        static HookQueries read(ServerLevel level, ChunkCoord coordinate) {
            return new HookQueries(ModernWorldServer.enabled(level), WorldCityServer.planFor(level).orElse(null),
                    RoadConstructionServer.planFor(level).orElse(null), WorldCityServer.cityFactor(level, coordinate.chunkX(), coordinate.chunkZ()),
                    RoadConstructionServer.cityLevelFor(level, coordinate.chunkX(), coordinate.chunkZ()));
        }
        boolean sameValues(HookQueries other) {
            return modern == other.modern && cities == other.cities && roads == other.roads
                    && Float.compare(factor, other.factor) == 0 && grade.equals(other.grade);
        }
    }

    private static Fixture fixture(long seed, CountryConfig config) {
        return fixture(seed, config, 72);
    }
    private static Fixture fixture(long seed, CountryConfig config, int height) {
        var countries = CountryModel.generate(seed, config);
        var terrain = CityTerrainSurvey.survey(seed, countries, (x, z) -> new CityTerrainSurvey.Heights(height, height));
        var cities = CitySitePlan.of(seed, terrain.countries());
        var hints = LostCitiesRoadCandidates.candidates(seed, "minecraft:overworld", LostCitiesIntegration.PROFILE, cities, terrain);
        var roads = RoadNetworkPlan.create(seed, terrain.countries(), cities, terrain, hints.anchors());
        return new Fixture(cities, terrain, roads);
    }
    private static final class Published implements AutoCloseable {
        private final NativeRoadHookTestControl.Scope scope;
        Published(ServerLevel level, Fixture f, RoadConstructionPlan plan) throws Exception {
            Constructor<?> cityConstructor = Class.forName(WorldCityServer.class.getName() + "$ActivePlan").getDeclaredConstructor(CitySitePlan.class, CityTerrainSurvey.Result.class, CityTerrainSampler.Diagnostics.class, List.class);
            cityConstructor.setAccessible(true);
            Constructor<?> roadConstructor = Class.forName(RoadConstructionServer.class.getName() + "$Active").getDeclaredConstructor(RoadConstructionPlan.class, RoadConstructionSavedData.class, RoadConstructionServer.Diagnostics.class);
            roadConstructor.setAccessible(true);
            scope = NativeRoadHookTestControl.open(level, cityConstructor.newInstance(f.cities(), f.terrain(), null, null),
                    roadConstructor.newInstance(plan, RoadConstructionSavedData.create(plan), new RoadConstructionServer.Diagnostics(true, 0, 0)));
        }
        void disable() { scope.disableModern(); }
        @Override public void close() { scope.close(); }
    }
}

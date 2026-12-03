package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.LostCitiesStreetReservations;
import com.huntersandgates.transport.roads.RoadAccessPlanner;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.service.RailInfrastructurePlan;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.huntersandgates.worldgen.lostcities.LostCitiesRoadCandidates;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Dense actual registered city geometry must be accepted by native transit curves. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportRoadPlanGameTests {
    @GameTest(template = "empty", timeoutTicks = 600, batch = "huntersgates_native_transport_plan")
    public static void nativeRailCurvesConnectAllStopsAcrossTwoCompleteCitiesAndTheirRegions(GameTestHelper helper) throws Exception {
        for (long seed : new long[]{9, 23}) {
            var countries = CountryModel.generate(seed, new CountryConfig(2, 4096, 1));
            var terrain = CityTerrainSurvey.survey(seed, countries, (x, z) -> new CityTerrainSurvey.Heights(72, 72));
            var cities = CitySitePlan.of(seed, terrain.countries());
            var hints = LostCitiesRoadCandidates.candidates(seed, "minecraft:overworld", LostCitiesIntegration.PROFILE, cities, terrain);
            var graph = RoadNetworkPlan.create(seed, terrain.countries(), cities, terrain, hints.anchors());
            var streets = LostCitiesStreetReservations.create(seed, "minecraft:overworld", LostCitiesIntegration.PROFILE, cities, terrain, graph);
            var facilities = InfrastructurePlan.create(seed, terrain.countries(), cities, terrain, graph);
            var access = RoadAccessPlanner.create(graph, streets, facilities, terrain.countries());
            var physical = RoadConstructionPlan.create(graph, cities, terrain, access, streets, (x, z) -> new CityTerrainSurvey.Heights(72, 72));
            var rail = RailInfrastructurePlan.create(physical, facilities); var router = new RoadVehicleRoute(physical);
            var routes = new ArrayList<Map<String, Object>>();
            var trainStops = rail.stops().stream().filter(s -> s.track().getTransportMode() == org.mtr.core.data.TransportMode.TRAIN).toList();
            for (int a = 0; a < trainStops.size(); a++) for (int b = a + 1; b < trainStops.size(); b++) {
                var first = trainStops.get(a); var last = trainStops.get(b);
                var path = router.route(new Point((int) first.entrance().getX(), (int) first.entrance().getZ()),
                        new Point((int) last.entrance().getX(), (int) last.entrance().getZ())).orElseThrow();
                routes.add(Map.of("from", first.id(), "to", last.id(), "points", path.points(), "distance", path.distance()));
            }
            var report = helper.getLevel().getServer().getServerDirectory().resolve("road-evidence").resolve("native-rail-layout-" + seed + ".json");
            java.nio.file.Files.createDirectories(report.toAbsolutePath().getParent());
            java.nio.file.Files.writeString(report, new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                    "seed", seed, "facilities", facilities.facilities().size(), "stops", rail.stops().size(), "links", rail.links(),
                    "omissions", rail.omissions(), "physicalRoutes", routes)));
            var annexKinds = Set.of(FacilityKind.MILITARY_BASE, FacilityKind.RESOURCE_DEPOT);
            var annexes = facilities.facilities().stream().filter(f -> annexKinds.contains(f.kind())).toList();
            var airports = facilities.facilities().stream().filter(f -> f.kind() == FacilityKind.AIRPORT).toList();
            helper.assertTrue(cities.sites().size() == 4 && facilities.facilities().size() - annexes.size() == 140,
                    "The full four-city layout retains all 140 original facilities before country-hub annexes: "
                            + facilities.facilities().size() + " facilities, " + annexes.size() + " annexes");
            helper.assertTrue(airports.size() == 2 && airports.stream().map(InfrastructurePlan.Facility::countryId).collect(Collectors.toSet())
                            .equals(terrain.countries().stream().map(CountryModel.Country::id).collect(Collectors.toSet())),
                    "Both countries retain their own airport hub");
            for (var airport : airports) for (var kind : annexKinds) {
                helper.assertTrue(annexes.stream().filter(f -> f.site().equals(airport.site()) && f.kind() == kind).count() == 1,
                        "Each airport hub has exactly one " + kind + ": " + airport.site());
            }
            helper.assertTrue(annexes.size() == airports.size() * annexKinds.size(),
                    "The two country airport hubs add exactly four annexes to the original layout");
            var facilityIds = facilities.facilities().stream().map(InfrastructurePlan.Facility::id).collect(Collectors.toSet());
            var accessIds = access.stream().map(RoadConstructionPlan.AccessSpur::id).collect(Collectors.toSet());
            helper.assertTrue(facilityIds.size() == facilities.facilities().size() && accessIds.size() == access.size()
                            && facilityIds.equals(accessIds),
                    "Every original facility and hub annex has exactly one physical access route: "
                            + facilities.facilities().size() + " facilities, " + access.size() + " routes");
            helper.assertTrue(!rail.links().isEmpty() && rail.omissions().isEmpty(),
                    "All generated rail stations, metro stops and depots need real native route geometry: " + rail.omissions());
        }
        helper.succeed();
    }
}

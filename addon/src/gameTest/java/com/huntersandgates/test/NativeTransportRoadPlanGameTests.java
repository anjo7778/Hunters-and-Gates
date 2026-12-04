package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.FacilityKind;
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
            long originalFacilities=facilities.facilities().stream().filter(f->!f.kind().immersionAnnex()).count();
            long militaryBases=facilities.facilities().stream().filter(f->f.kind()==FacilityKind.MILITARY_BASE).count();
            long resourceDepots=facilities.facilities().stream().filter(f->f.kind()==FacilityKind.RESOURCE_DEPOT).count();
            helper.assertTrue(cities.sites().size()==4 && originalFacilities==140 && militaryBases==2 && resourceDepots==2
                            && facilities.facilities().size()==144 && access.size()==144,
                    "The full four-city proof retains all 140 original facilities and physical access to both countries' four additional immersion annexes: "
                            + "original="+originalFacilities+", military="+militaryBases+", resource="+resourceDepots+", access="+access.size());
            helper.assertTrue(access.stream().map(RoadConstructionPlan.AccessSpur::id).collect(java.util.stream.Collectors.toSet())
                            .equals(facilities.facilities().stream().map(InfrastructurePlan.Facility::id).collect(java.util.stream.Collectors.toSet())),
                    "Every original and annex facility has its own actual physical access route; a duplicate cannot replace a missing facility");
            helper.assertTrue(!rail.links().isEmpty() && rail.omissions().isEmpty(),
                    "All generated rail stations, metro stops and depots need real native route geometry: " + rail.omissions());
        }
        helper.succeed();
    }
}

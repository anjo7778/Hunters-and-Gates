package com.huntersandgates.transport.roads;

import com.huntersandgates.city.infrastructure.CoastalSurvey;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Pure, bounded admission before any infrastructure checkpoint is frozen.
 * A sampled waterfront becomes a port only after its complete access geometry
 * and the actual city/facility grade constraints have both been proven. */
public final class HarborAccessAdmission {
    public static final int MAX_PASSES = 3;
    public record Rejection(SiteKey city, String reason, String detail) {
        public Rejection {
            if (city == null || !"no_safe_access".equals(reason) || detail == null || detail.isBlank())
                throw new IllegalArgumentException("Invalid harbor access admission");
        }
    }
    public record Result(List<CoastalSurvey.Site> accepted, List<Rejection> rejected, int passes) {
        public Result { accepted = List.copyOf(accepted); rejected = List.copyOf(rejected); }
    }
    private HarborAccessAdmission() {}

    public static Result admit(long seed, List<Country> countries, CitySitePlan cities, CityTerrainSurvey.Result terrain,
                               RoadNetworkPlan roads, List<RoadConstructionPlan.LocalStreet> streets, List<CoastalSurvey.Site> rawCoasts) {
        if (rawCoasts.size() > 288 || rawCoasts.stream().map(CoastalSurvey.Site::city).distinct().count() != rawCoasts.size())
            throw new IllegalArgumentException("Harbor candidates exceed the admitted city bounds");
        if (rawCoasts.isEmpty()) return new Result(List.of(), List.of(), 0);
        List<CoastalSurvey.Site> candidates = rawCoasts.stream().sorted(Comparator.comparing(CoastalSurvey.Site::city)).toList();
        Map<SiteKey, Rejection> rejected = new TreeMap<>();
        for (int pass = 1; pass <= MAX_PASSES; pass++) {
            var facilities = InfrastructurePlan.create(seed, countries, cities, terrain, roads, candidates);
            var failed = new HashSet<SiteKey>();
            try {
                var assessment = RoadAccessPlanner.assess(roads, streets, facilities, countries);
                for (var failure : assessment.rejected()) {
                    failed.add(failure.city()); rejected.put(failure.city(), new Rejection(failure.city(), "no_safe_access", failure.detail()));
                }
                if (failed.isEmpty()) {
                    try {
                        // Terrain preferences cannot change fixed-pin feasibility.
                        // This preflight performs zero native height measurements.
                        RoadConstructionPlan.create(roads, cities, terrain, assessment.access(), streets,
                                (x, z) -> new CityTerrainSurvey.Heights(72, 72));
                        return new Result(candidates, new ArrayList<>(rejected.values()), pass);
                    } catch (RoadConstructionPlan.GradeConflictException conflict) {
                        for (var coast : candidates) if (conflict.accessIds().contains(id(coast.city()))) {
                            failed.add(coast.city()); rejected.put(coast.city(), new Rejection(coast.city(), "no_safe_access", conflict.getMessage()));
                        }
                        if (failed.isEmpty()) throw conflict; // Do not conceal an unrelated national-road problem.
                    }
                }
            } catch (RoadConstructionPlan.GradeConflictException unrelated) {
                throw unrelated;
            } catch (IllegalArgumentException sharedAccessConflict) {
                // A provisional harbor can obstruct another essential service.
                // None of those harbors is proven; remove them as one bounded
                // batch and verify the ordinary facility network on the next pass.
                if (candidates.isEmpty()) throw sharedAccessConflict;
                for (var coast : candidates) {
                    failed.add(coast.city()); rejected.put(coast.city(), new Rejection(coast.city(), "no_safe_access", sharedAccessConflict.getMessage()));
                }
            }
            candidates = candidates.stream().filter(coast -> !failed.contains(coast.city())).toList();
            if (pass == MAX_PASSES) {
                // Removing a reservation can change another driveway. Never
                // claim these remaining candidates are safe without a replay.
                for (var coast : candidates) rejected.put(coast.city(), new Rejection(coast.city(), "no_safe_access", "Access was not proven within the bounded admission passes"));
                return new Result(List.of(), new ArrayList<>(rejected.values()), pass);
            }
        }
        throw new AssertionError("Bounded harbor admission did not terminate");
    }
    private static String id(SiteKey city) { return "f/" + city.countryId() + "/" + city.cityId() + "/port/0"; }
}

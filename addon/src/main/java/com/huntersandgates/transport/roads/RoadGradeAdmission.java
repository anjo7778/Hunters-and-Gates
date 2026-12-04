package com.huntersandgates.transport.roads;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.HashSet;
import java.util.List;

/** Full-modern-only grade reconciliation before immutable reservations are
 * saved. No native height is sampled and no world or chunk is accessed. */
public final class RoadGradeAdmission {
    private RoadGradeAdmission() {}

    public static InfrastructurePlan fit(InfrastructurePlan infrastructure, RoadNetworkPlan roads, CitySitePlan cities,
                                         CityTerrainSurvey.Result terrain, List<RoadConstructionPlan.LocalStreet> streets,
                                         List<Country> countries) {
        var access = RoadAccessPlanner.create(roads, streets, infrastructure, countries, terrain);
        return fitWithAccess(infrastructure, roads, cities, terrain, streets, access);
    }

    static InfrastructurePlan fitWithAccess(InfrastructurePlan infrastructure, RoadNetworkPlan roads, CitySitePlan cities,
                                            CityTerrainSurvey.Result terrain, List<RoadConstructionPlan.LocalStreet> streets,
                                            List<RoadConstructionPlan.AccessSpur> access) {
        var nativeGrades = terrain.decisions().stream().filter(CityTerrainSurvey.Decision::admitted)
                .mapToInt(RoadConstructionPlan::initialCityGrade).distinct().toArray();
        if (nativeGrades.length == 1 && infrastructure.facilities().stream().allMatch(f -> f.groundY() == nativeGrades[0])) return infrastructure;
        var fixed = new HashSet<String>(); access.forEach(spur -> fixed.add(spur.id()));
        try {
            // Feasible surveyed city and annex tiers remain exactly as planned.
            return infrastructure.withGroundGrades(RoadConstructionPlan.fitAccessGrades(roads, cities, terrain, access, streets, fixed));
        } catch (RoadConstructionPlan.GradeConflictException conflict) {
            boolean freed = false;
            for (String id : conflict.accessIds()) if (infrastructure.facility(id).orElseThrow().kind() != FacilityKind.PORT)
                freed |= fixed.remove(id);
            if (!freed) throw conflict;
            // Only conflicting annexes become preferences. Ports and unaffected
            // doors remain exact pins; this second solve is the final bounded
            // pass and either proves every remaining pin or rejects the coast.
            return infrastructure.withGroundGrades(RoadConstructionPlan.fitAccessGrades(roads, cities, terrain, access, streets, fixed));
        }
    }
}

package com.huntersandgates.integration;

import java.util.ArrayList;
import java.util.List;

/** Read-only, source-specific plan identity checks. No native runtime or save IO. */
public final class WorldPlanAudit {
    private WorldPlanAudit() {}

    public record RoadBinding(String fingerprint, String geometry, String terrain) {}
    public record FacilityBinding(String fingerprint, String geometry, String roads) {}
    public record ConstructionBinding(String fingerprint, String geometry, String roads, String terrain) {}

    /** Null denotes an unpublished component. Legacy road plans use an empty terrain digest. */
    public record Inputs(boolean modernActive, String countryGeometry, String cityGeometry, String terrain,
                         RoadBinding roads, FacilityBinding facilities, ConstructionBinding construction) {}

    public enum Issue {
        MODERN_CITY_MISSING, MODERN_TERRAIN_MISSING, MODERN_ROADS_MISSING,
        MODERN_FACILITIES_MISSING, MODERN_CONSTRUCTION_MISSING,
        CITY_COUNTRY_GEOMETRY, TERRAIN_WITHOUT_CITY,
        ROAD_CITY_GEOMETRY, ROAD_TERRAIN,
        FACILITY_CITY_GEOMETRY, FACILITY_ROAD_GEOMETRY,
        CONSTRUCTION_CITY_GEOMETRY, CONSTRUCTION_ROAD_GEOMETRY, CONSTRUCTION_TERRAIN,
        CONSTRUCTION_WITHOUT_FACILITIES,
        NATIVE_FACILITY_PROVIDER, NATIVE_FACILITY_COUNTRY_GEOMETRY, NATIVE_FACILITY_LEGACY_CONFLICT
    }

    public static List<Issue> check(Inputs in) {
        var issues = new ArrayList<Issue>();
        if (in.modernActive()) {
            if (in.cityGeometry() == null) issues.add(Issue.MODERN_CITY_MISSING);
            if (in.terrain() == null) issues.add(Issue.MODERN_TERRAIN_MISSING);
            if (in.roads() == null) issues.add(Issue.MODERN_ROADS_MISSING);
            if (in.facilities() == null) issues.add(Issue.MODERN_FACILITIES_MISSING);
            if (in.construction() == null) issues.add(Issue.MODERN_CONSTRUCTION_MISSING);
        }
        if (in.cityGeometry() != null && !matches(in.countryGeometry(), in.cityGeometry()))
            issues.add(Issue.CITY_COUNTRY_GEOMETRY);
        if (in.terrain() != null && in.cityGeometry() == null) issues.add(Issue.TERRAIN_WITHOUT_CITY);
        var road = in.roads();
        if (road != null) {
            if (!matches(in.cityGeometry(), road.geometry())) issues.add(Issue.ROAD_CITY_GEOMETRY);
            if (!matches(in.terrain() == null ? "" : in.terrain(), road.terrain())) issues.add(Issue.ROAD_TERRAIN);
        }
        var facility = in.facilities();
        if (facility != null) {
            if (!matches(in.cityGeometry(), facility.geometry())) issues.add(Issue.FACILITY_CITY_GEOMETRY);
            if (road == null || !matches(road.fingerprint(), facility.roads())) issues.add(Issue.FACILITY_ROAD_GEOMETRY);
        }
        var construction = in.construction();
        if (construction != null) {
            if (!matches(in.cityGeometry(), construction.geometry())) issues.add(Issue.CONSTRUCTION_CITY_GEOMETRY);
            if (road == null || !matches(road.fingerprint(), construction.roads())) issues.add(Issue.CONSTRUCTION_ROAD_GEOMETRY);
            if (!matches(in.terrain(), construction.terrain())) issues.add(Issue.CONSTRUCTION_TERRAIN);
            if (facility == null) issues.add(Issue.CONSTRUCTION_WITHOUT_FACILITIES);
        }
        return List.copyOf(issues);
    }

    private static boolean matches(String expected, String actual) {
        return expected != null && expected.equals(actual);
    }
}

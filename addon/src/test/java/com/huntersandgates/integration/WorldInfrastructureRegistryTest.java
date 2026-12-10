package com.huntersandgates.integration;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.integration.WorldPlanAudit.Issue.*;
import static org.junit.jupiter.api.Assertions.*;

final class WorldInfrastructureRegistryTest {
    private static final String C = "a".repeat(64), T = "b".repeat(64), R = "c".repeat(64),
            F = "d".repeat(64), B = "e".repeat(64), OTHER = "f".repeat(64);

    @Test void consistentModernPlanLinksAndLegacyAbsenceAreDistinct() {
        assertEquals(List.of(), WorldPlanAudit.check(new WorldPlanAudit.Inputs(true, C, C, T,
                new WorldPlanAudit.RoadBinding(R, C, T), new WorldPlanAudit.FacilityBinding(F, C, R),
                new WorldPlanAudit.ConstructionBinding(B, C, R, T))));
        assertEquals(List.of(), WorldPlanAudit.check(new WorldPlanAudit.Inputs(false, null, null, null, null, null, null)));
        assertEquals(List.of(), WorldPlanAudit.check(new WorldPlanAudit.Inputs(false, C, C, null,
                new WorldPlanAudit.RoadBinding(R, C, ""), null, null)));
        assertEquals(List.of(MODERN_CITY_MISSING, MODERN_TERRAIN_MISSING, MODERN_ROADS_MISSING,
                MODERN_FACILITIES_MISSING, MODERN_CONSTRUCTION_MISSING),
                WorldPlanAudit.check(new WorldPlanAudit.Inputs(true, null, null, null, null, null, null)));
    }

    @Test void mismatchedPlansReportEveryBrokenParentLink() {
        var problems = WorldPlanAudit.check(new WorldPlanAudit.Inputs(true, OTHER, C, T,
                new WorldPlanAudit.RoadBinding(R, OTHER, OTHER),
                new WorldPlanAudit.FacilityBinding(F, OTHER, OTHER),
                new WorldPlanAudit.ConstructionBinding(B, OTHER, OTHER, OTHER)));
        assertEquals(List.of(CITY_COUNTRY_GEOMETRY, ROAD_CITY_GEOMETRY, ROAD_TERRAIN,
                FACILITY_CITY_GEOMETRY, FACILITY_ROAD_GEOMETRY, CONSTRUCTION_CITY_GEOMETRY,
                CONSTRUCTION_ROAD_GEOMETRY, CONSTRUCTION_TERRAIN), problems);
    }

    @Test void orphanConstructionAndTerrainAreNotAcceptedAsDisabledWorlds() {
        var problems = WorldPlanAudit.check(new WorldPlanAudit.Inputs(false, null, null, T, null, null,
                new WorldPlanAudit.ConstructionBinding(B, C, R, T)));
        assertEquals(List.of(TERRAIN_WITHOUT_CITY, CONSTRUCTION_CITY_GEOMETRY,
                CONSTRUCTION_ROAD_GEOMETRY, CONSTRUCTION_WITHOUT_FACILITIES), problems);
    }

    private static InfrastructurePlan.Facility facility(int x) {
        return new InfrastructurePlan.Facility("f/0/0/bus_stop/0", new SiteKey(0, 0), FacilityKind.BUS_STOP,
                new InfrastructurePlan.Footprint(x, 0, x + 15, 15), 64, Direction.NORTH,
                InfrastructurePlan.TEMPLATE_POLICY, List.of());
    }

    @Test void missingFacilityNeverConsultsProofAndReservedIsNotCommissioned() {
        var calls = new AtomicInteger();
        assertTrue(WorldInfrastructureRegistry.describeFacility(Optional.empty(), id -> {
            calls.incrementAndGet(); return true;
        }).isEmpty());
        assertEquals(0, calls.get());
        var f = facility(0);
        var reserved = WorldInfrastructureRegistry.describeFacility(Optional.of(f), id -> false).orElseThrow();
        assertFalse(reserved.commissioned());
        assertFalse(reserved.matchesCommissioned(f));
        var commissioned = WorldInfrastructureRegistry.describeFacility(Optional.of(f), id -> {
            assertEquals(f.id(), id); return true;
        }).orElseThrow();
        assertTrue(commissioned.matchesCommissioned(f));
        assertFalse(commissioned.matchesCommissioned(facility(16)), "Same ID does not authorize stale geometry");
        assertEquals(f.identity(), commissioned.facility().identity());
    }
}

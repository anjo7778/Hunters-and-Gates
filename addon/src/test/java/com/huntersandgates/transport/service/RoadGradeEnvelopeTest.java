package com.huntersandgates.transport.service;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RoadGradeEnvelopeTest {
    @Test void aFlatFrozenRoadHasNoGradeOnEitherTrafficSide() throws Exception {
        var plan = frozen(List.of(new RoadConstructionPlan.Vertex(new Point(0, 0), 160),
                        new RoadConstructionPlan.Vertex(new Point(64, 0), 160)),
                List.of(new RoadConstructionPlan.Span(0, 1)));
        var path = new RoadVehicleRoute(plan).route(new Point(0, 0), new Point(64, 0)).orElseThrow();
        assertEquals(0, RoadGradeEnvelope.measure(path));
        assertEquals(0, RoadGradeEnvelope.measure(path.reversed()));
    }

    @Test void theActualProductionOneInEightPlanHasA1250BasisPointEnvelopeInBothDirections() {
        var countries = CountryModel.generate(23, new CountryConfig(2, 1024, 1));
        var terrain = CityTerrainSurvey.survey(23, countries, (x, z) -> new CityTerrainSurvey.Heights(80, 80));
        var cities = CitySitePlan.of(23, terrain.countries());
        var roads = RoadNetworkPlan.create(23, terrain.countries(), cities, terrain);
        var plan = RoadConstructionPlan.create(roads, cities, terrain, List.of(), List.of(),
                (x, z) -> new CityTerrainSurvey.Heights(150, 160));
        var span = plan.spans().stream().filter(candidate -> {
            var a = plan.vertices().get(candidate.from()); var b = plan.vertices().get(candidate.to());
            int run = Math.abs(a.point().x() - b.point().x()) + Math.abs(a.point().z() - b.point().z())
                    - 2 * RoadConstructionPlan.APRON;
            return run > 0 && Math.abs(a.halfY() - b.halfY()) * 4 == run;
        }).findFirst().orElseThrow(() -> new AssertionError("The real production planner must provide a full 1:8 ramp"));
        var path = new RoadVehicleRoute(plan).route(plan.vertices().get(span.from()).point(),
                plan.vertices().get(span.to()).point()).orElseThrow();
        assertEquals(1250, RoadGradeEnvelope.measure(path));
        assertEquals(1250, RoadGradeEnvelope.measure(path.reversed()));
        for (double lane : new double[] {-2, 0, 2}) {
            assertEquals(1250, RoadGradeEnvelope.measure(path.distance(), at -> path.sample(at, lane).y()));
            for (long at = 1; at <= path.distance(); at++)
                assertTrue(Math.abs(path.sample(at, lane).y() - path.sample(at - 1, lane).y()) <= .5);
        }
        assertEquals(plan.snapshot(), RoadConstructionPlan.restore(plan.snapshot(), roads, cities, terrain,
                List.of(), List.of()).snapshot(), "The qualification reads the same canonical saved road geometry");
    }

    @Test void aFullBlockLedgeIsRejectedDespiteItsSmallAverageGrade() {
        assertEquals(Integer.MAX_VALUE, RoadGradeEnvelope.measure(32, at -> 80 + (at >= 16 ? 1 : 0)));
        assertEquals(Integer.MAX_VALUE, RoadGradeEnvelope.measure(32, at -> 80 - (at >= 16 ? 1 : 0)));
    }

    @Test void halfBlockStepsOnEveryBlockDoNotClaimOneInEightQualification() {
        assertEquals(5000, RoadGradeEnvelope.measure(16, at -> 80 + at * .5));
        assertEquals(5000, RoadGradeEnvelope.measure(16, at -> 80 - at * .5));
        assertTrue(RoadGradeEnvelope.measure(16, at -> 80 + at * .5) > 1250);
    }

    @Test void alternatingLedgesCannotCancelEachOtherIntoAFlatGrade() {
        assertEquals(5000, RoadGradeEnvelope.measure(16, at -> 80 + (at % 2 == 0 ? 0 : .5)));
    }

    @Test void clippedRampEndpointsRetainTheStepEnvelopeAndLengthBoundsFailBeforeSampling() {
        assertEquals(1250, RoadGradeEnvelope.measure(1, at -> 80 + at * .5));
        assertEquals(1250, RoadGradeEnvelope.measure(5, at -> 80 + (at == 5 ? .5 : 0)));
        assertEquals(Integer.MAX_VALUE, RoadGradeEnvelope.measure(16_385, at -> {
            throw new AssertionError("An over-budget route must not sample any terrain");
        }));
        assertEquals(Integer.MAX_VALUE, RoadGradeEnvelope.measure(4, at -> Double.NaN));
    }

    @Test void aFlatCenterlineCannotHideAnUnsupportedAdjacentLane() throws Exception {
        // Frozen neighboring strips expose a lane transition that a centreline
        // check misses. This is adverse geometry, not a qualified factory road.
        var plan = frozen(List.of(new RoadConstructionPlan.Vertex(new Point(0, 0), 160),
                        new RoadConstructionPlan.Vertex(new Point(64, 0), 160),
                        new RoadConstructionPlan.Vertex(new Point(0, 8), 160),
                        new RoadConstructionPlan.Vertex(new Point(64, 8), 168)),
                List.of(new RoadConstructionPlan.Span(0, 1), new RoadConstructionPlan.Span(0, 2),
                        new RoadConstructionPlan.Span(2, 3)));
        var path = new RoadVehicleRoute(plan).route(new Point(0, 0), new Point(64, 0)).orElseThrow();
        assertEquals(0, RoadGradeEnvelope.measure(path.distance(), at -> path.sample(at, 0).y()));
        assertEquals(Integer.MAX_VALUE, RoadGradeEnvelope.measure(path));
        assertEquals(Integer.MAX_VALUE, RoadGradeEnvelope.measure(path.reversed()));
    }

    private static RoadConstructionPlan frozen(List<RoadConstructionPlan.Vertex> vertices,
                                                List<RoadConstructionPlan.Span> spans) throws Exception {
        var snapshot = new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY,
                "a".repeat(64), "b".repeat(64), "c".repeat(64),
                new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY, RoadConstructionPlan.MIN_SURVEY_CELL),
                List.of(), List.of(), List.of(), List.of(), vertices, spans, "d".repeat(64));
        var constructor = RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);
        constructor.setAccessible(true);
        return constructor.newInstance(snapshot);
    }
}

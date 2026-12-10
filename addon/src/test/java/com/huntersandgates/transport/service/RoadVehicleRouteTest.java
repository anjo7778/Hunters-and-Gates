package com.huntersandgates.transport.service;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RoadVehicleRouteTest {
    private static final Point ORIGIN = new Point(0, 0), DESTINATION = new Point(1024, 0);

    @Test void existingClosuresSelectAnActualConnectedDetourAndPreserveFrozenGeometry() throws Exception {
        var plan = rectangle(); var router = new RoadVehicleRoute(plan); var snapshot = plan.snapshot();
        var direct = router.route(ORIGIN, DESTINATION).orElseThrow();
        Set<String> closed = Set.of(RoadVehicleRoute.cell(512, 0));
        var detour = router.route(ORIGIN, DESTINATION, closed).orElseThrow();
        assertEquals(1024, direct.distance()); assertEquals(2048, detour.distance());
        assertEquals(List.of(ORIGIN, new Point(0, -512), new Point(1024, -512), DESTINATION), detour.points());
        assertTrue(detour.cells().stream().noneMatch(closed::contains));
        assertEquals(snapshot, plan.snapshot());
        assertEquals(detour.points(), router.restore(detour.references()).orElseThrow().points());
    }

    @Test void midSpanRerouteBacktracksOnTheSameRoadInsteadOfSkippingAClosedSection() throws Exception {
        var plan = rectangle(); var router = new RoadVehicleRoute(plan);
        Set<String> closed = Set.of(RoadVehicleRoute.cell(512, 0));
        var rerouted = router.routeFromRoad(new Point(128, 3), DESTINATION, closed).orElseThrow();
        assertEquals(List.of(new Point(128, 0), ORIGIN, new Point(0, -512), new Point(1024, -512), DESTINATION), rerouted.points());
        assertEquals(2176, rerouted.distance()); assertTrue(rerouted.cells().stream().noneMatch(closed::contains));
        for (int at = 0; at <= rerouted.distance(); at += 16) {
            var sample = rerouted.sample(at, 0);
            assertFalse(plan.surface((int) Math.floor(sample.x()), (int) Math.floor(sample.z())).orElseThrow().shoulder());
        }
        var beyond = router.routeFromRoad(new Point(896, 0), DESTINATION, closed).orElseThrow();
        assertEquals(List.of(new Point(896, 0), DESTINATION), beyond.points());
        assertEquals(128, beyond.distance(), "A closure behind the traveler does not force a return across it");
    }

    @Test void privateMedicalMidspanRoutesRestoreBothDirectionsWithoutWeakeningOrdinaryRestore() throws Exception {
        var router=new RoadVehicleRoute(rectangle());
        Point pickup=new Point(896,0);
        var back=router.routeFromRoad(new Point(896,3),DESTINATION,Set.of()).orElseThrow();
        var out=back.reversed();
        assertEquals(List.of(pickup,DESTINATION),back.points());
        assertEquals(List.of(DESTINATION,pickup),out.points());
        assertTrue(router.restore(back.references()).isEmpty());
        assertTrue(router.restore(out.references()).isEmpty());
        assertEquals(back.fingerprint(),router.restoreMedicalPickup(back.references(),pickup,DESTINATION,pickup).orElseThrow().fingerprint());
        assertEquals(out.fingerprint(),router.restoreMedicalPickup(out.references(),DESTINATION,pickup,pickup).orElseThrow().fingerprint());
        assertTrue(router.restoreMedicalPickup(out.references(),DESTINATION,new Point(897,0),new Point(897,0)).isEmpty());
        assertTrue(router.restoreMedicalPickup(back.references(),pickup,ORIGIN,pickup).isEmpty());
        var tampered=new ArrayList<>(back.references());tampered.add("cell/99/99");
        assertTrue(router.restoreMedicalPickup(tampered,pickup,DESTINATION,pickup).isEmpty());
        var diagonal=List.of("cell/3/0","cell/4/0","point/0/896/3","point/1/1024/0");
        assertTrue(router.restoreMedicalPickup(diagonal,new Point(896,3),DESTINATION,new Point(896,3)).isEmpty());
    }

    @Test void blockedAndOffRoadStartsCannotInventAConnectionOrLoadTerrain() throws Exception {
        var router = new RoadVehicleRoute(rectangle());
        Set<String> closed = Set.of(RoadVehicleRoute.cell(512, 0), RoadVehicleRoute.cell(0, -256));
        assertTrue(router.routeFromRoad(new Point(128, 0), DESTINATION, closed).isEmpty());
        assertTrue(router.routeFromRoad(new Point(512, 0), DESTINATION, closed).isEmpty());
        assertTrue(router.routeFromRoad(new Point(128, 64), DESTINATION, Set.of()).isEmpty());
        assertTrue(router.routeFromRoad(new Point(128, RoadConstructionPlan.HALF_WIDTH + 1), DESTINATION, Set.of()).isEmpty());
        assertTrue(router.routeFromRoad(new Point(128, 0), new Point(2048, 0), Set.of()).isEmpty());
    }

    @Test void remainingRouteRetainsTheCurrentClosureCellButOmitsCellsAlreadyPassed() throws Exception {
        var path = new RoadVehicleRoute(rectangle()).route(ORIGIN, DESTINATION).orElseThrow();
        assertEquals(path.cells(), path.remainingCells(0));
        assertTrue(path.remainingCells(767.25).contains(RoadVehicleRoute.cell(512, 0)));
        assertFalse(path.remainingCells(767.5).contains(RoadVehicleRoute.cell(512, 0)));
        assertEquals(List.of(RoadVehicleRoute.cell(1024, 0)), path.remainingCells(path.distance()));
        var returning = new RoadVehicleRoute(rectangle()).route(DESTINATION, ORIGIN).orElseThrow();
        assertTrue(returning.remainingCells(256.5).contains(RoadVehicleRoute.cell(768, 0)));
        assertFalse(returning.remainingCells(256.75).contains(RoadVehicleRoute.cell(768, 0)));
    }

    @Test void anOpenApronAndCenterlineCannotCrossClosedCellsBetweenThem() throws Exception {
        Point corner = new Point(255, 255), destination = new Point(-769, 255), position = new Point(259, 259);
        var router = new RoadVehicleRoute(rectangle(corner, destination));
        Set<String> closed = Set.of(RoadVehicleRoute.cell(255, 259), RoadVehicleRoute.cell(259, 255));
        assertFalse(closed.contains(RoadVehicleRoute.cell(position.x(), position.z())));
        assertFalse(closed.contains(RoadVehicleRoute.cell(corner.x(), corner.z())));
        assertTrue(router.routeFromRoad(position, destination, Set.of()).isPresent(), "The paved turning apron is a valid ordinary starting position");
        assertTrue(router.route(corner, destination, closed).isPresent(), "The graph beyond the short lane projection remains open");
        assertTrue(router.routeFromRoad(position, destination, closed).isEmpty(), "Neither open endpoint authorizes crossing the closed cells on the apron");
    }

    @Test void oppositeCornerLanesStaySeparateAndContinuousWithoutChangingSavedRouteIdentity() throws Exception {
        var points = List.of(new Point(0, 0), new Point(64, 0), new Point(64, 64));
        var plan = connected(points); var snapshot = plan.snapshot(); var router = new RoadVehicleRoute(plan);
        var path = router.route(points.getFirst(), points.getLast()).orElseThrow();
        var reverse = router.route(points.getLast(), points.getFirst()).orElseThrow();
        var references = path.references(); var fingerprint = path.fingerprint(); var cells = path.cells();

        assertPosition(path.sample(64, 0), 64.5, .5);
        assertPosition(path.sample(64, 2), 62.5, 2.5);
        assertPosition(reverse.sample(64, 2), 66.5, -1.5);
        assertTrue(horizontalDistance(path.sample(64, 2), reverse.sample(64, 2)) > 5,
                "Opposite native lanes must not collapse onto the shared center corner");
        assertContinuous(path); assertContinuous(reverse);

        assertEquals(points, path.points()); assertEquals(128, path.distance());
        assertEquals(snapshot, plan.snapshot()); assertEquals(references, path.references());
        assertEquals(cells, path.cells()); assertEquals(fingerprint, path.fingerprint());
        var restored = router.restore(references).orElseThrow();
        assertEquals(points, restored.points()); assertEquals(fingerprint, restored.fingerprint());
        for (double along = 0; along <= path.distance(); along += .25)
            assertEquals(path.sample(along, 2), restored.sample(along, 2), "Frozen saved references retain the same lane after restore");
    }

    @Test void savedShortSCornersRetainOneBoundedLaneOffsetThroughOverlappingTransitions() throws Exception {
        var points = List.of(new Point(0, 0), new Point(0, 32), new Point(8, 32),
                new Point(8, 44), new Point(7, 44), new Point(7, 56));
        var router = new RoadVehicleRoute(connected(points));
        var path = router.route(points.getFirst(), points.getLast()).orElseThrow();
        var reverse = router.route(points.getLast(), points.getFirst()).orElseThrow();
        assertEquals(65, path.distance()); assertContinuous(path); assertContinuous(reverse);
        for (double along = 32; along <= 53; along += .125) {
            var center = path.sample(along, 0); var outward = path.sample(along, 2);
            var inward = reverse.sample(path.distance() - along, 2);
            assertTrue(horizontalDistance(center, outward) <= Math.sqrt(8) + 1e-8,
                    "The short link cannot double a shared normal and exceed the two-metre miter envelope");
            assertTrue(horizontalDistance(outward, inward) >= 4 - 1e-8,
                    "The full opposite lanes remain separated across the actual one-metre S connector");
            assertPosition(inward, path.sample(along, -2).x(), path.sample(along, -2).z());
        }
    }

    @Test void savedShortUAndItsFullApproachPreserveTheOriginalCenterTaper() throws Exception {
        var points = List.of(new Point(4, 57), new Point(4, 1), new Point(0, 1),
                new Point(0, 0), new Point(80, 0), new Point(80, 49));
        var router = new RoadVehicleRoute(connected(points));
        var path = router.route(points.getFirst(), points.getLast()).orElseThrow();
        var reverse = router.route(points.getLast(), points.getFirst()).orElseThrow();
        // Recorded center-taper positions, including the complete four/one-metre
        // cluster. A forced full miter would reverse the U's inner lane here.
        double[][] preserved = {{48, 6.5, 9.5}, {52, 5.5, 5.5}, {56, 4.5, 1.5},
                {58, 2.5, 1}, {60, .5, 1.5}, {60.5, .625, 1},
                {61, .5, .5}, {65, 4.5, 1.5}, {69, 8.5, 2.5}};
        for (var sample : preserved) assertPosition(path.sample(sample[0], 2), sample[1], sample[2]);
        assertContinuous(path); assertContinuous(reverse);
        for (double along = 0; along <= path.distance(); along += .25)
            assertPosition(reverse.sample(path.distance() - along, 2), path.sample(along, -2).x(), path.sample(along, -2).z());
    }

    @Test void approachingTaxiProtectsOnlyItsOwnSharedDepartureBeyondTheFiveBlockSpawnBox() throws Exception {
        // Translated street with the two approaches sharing the same last
        // twelve blocks. The original driveway is centered at (0.5, 0.5).
        var apartment = new Point(0, 0);
        var workshop = new Point(0, 40);
        var house = new Point(-25, 40);
        var points = List.of(apartment, new Point(-12, 0), new Point(-12, 1),
                new Point(-17, 1), new Point(-17, 40), house, workshop);
        var plan = plan(points, List.of(new RoadConstructionPlan.Span(0, 1), new RoadConstructionPlan.Span(1, 2),
                new RoadConstructionPlan.Span(2, 3), new RoadConstructionPlan.Span(3, 4),
                new RoadConstructionPlan.Span(4, 5), new RoadConstructionPlan.Span(4, 6)));
        var router = new RoadVehicleRoute(plan);
        var incoming = router.route(workshop, apartment).orElseThrow();
        var departing = router.route(apartment, house).orElseThrow();
        assertEquals(74, incoming.distance());
        assertEquals(65, departing.distance());
        var terminal = departing.sample(0, 2);
        var limit = incoming.sample(incoming.distance() - 16, 2);
        assertTrue(horizontalDistance(terminal, limit) > 5);
        assertTrue(incoming.approachesDeparture(departing, limit.distance(), limit.x(), limit.y(), limit.z()));
        // Actual stopped inbound position and progress in the same local frame.
        assertTrue(incoming.approachesDeparture(departing, 66.43266314011998, -7.06733686, terminal.y(), 1.62722018));
        assertFalse(incoming.approachesDeparture(departing, 41.5647895, -14.8522476, terminal.y(), 15.9352105));
        assertFalse(incoming.approachesDeparture(departing, 40, -7, terminal.y(), 1));
        assertFalse(incoming.approachesDeparture(departing, 67, -40, terminal.y(), 1));
        assertFalse(incoming.approachesDeparture(departing.reversed(), 67, -7, terminal.y(), 1));
        assertFalse(incoming.approachesDeparture(departing, Double.NaN, -7, terminal.y(), 1));
        assertFalse(incoming.reversed().approachesDeparture(departing, 1, -1, terminal.y(), 1));
        assertEquals(terminal, departing.sample(0, 2));
    }

    @Test void shortTerminalClustersMeetEverySharedCenterAndBothExactEndpoints() throws Exception {
        var points = List.of(new Point(0, 0), new Point(4, 0), new Point(4, 1),
                new Point(8, 1), new Point(8, 2), new Point(40, 2));
        var router = new RoadVehicleRoute(connected(points));
        for (var path : List.of(router.route(points.getFirst(), points.getLast()).orElseThrow(),
                router.route(points.getLast(), points.getFirst()).orElseThrow())) {
            assertContinuous(path);
            for (double offset : new double[] {-2, 0, 2}) {
                assertPosition(path.sample(0, offset), path.points().getFirst().x() + .5, path.points().getFirst().z() + .5);
                assertPosition(path.sample(path.distance(), offset), path.points().getLast().x() + .5, path.points().getLast().z() + .5);
                double along = 0;
                for (int i = 1; i < path.points().size() - 1; i++) {
                    var previous = path.points().get(i - 1); var corner = path.points().get(i);
                    along += Math.abs(corner.x() - previous.x()) + Math.abs(corner.z() - previous.z());
                    assertPosition(path.sample(along, offset), corner.x() + .5, corner.z() + .5);
                }
            }
        }
    }

    private static void assertContinuous(RoadVehicleRoute.Path path) {
        double along = 0, epsilon = 1e-6;
        for (int i = 1; i < path.points().size() - 1; i++) {
            var previous = path.points().get(i - 1); var corner = path.points().get(i);
            along += Math.abs(corner.x() - previous.x()) + Math.abs(corner.z() - previous.z());
            for (double offset : new double[] {-2, 0, 2}) {
                var at = path.sample(along, offset);
                assertTrue(horizontalDistance(path.sample(along - epsilon, offset), at) < 2 * epsilon,
                        "The incoming lane reaches the shared corner continuously");
                assertTrue(horizontalDistance(path.sample(along + epsilon, offset), at) < 2 * epsilon,
                        "The outgoing lane leaves the same corner continuously");
            }
        }
    }
    private static double horizontalDistance(RoadVehicleRoute.Sample a, RoadVehicleRoute.Sample b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }
    private static void assertPosition(RoadVehicleRoute.Sample actual, double x, double z) {
        assertEquals(x, actual.x(), 1e-8); assertEquals(z, actual.z(), 1e-8);
    }
    private static RoadConstructionPlan connected(List<Point> points) throws Exception {
        var spans = new ArrayList<RoadConstructionPlan.Span>();
        for (int i = 1; i < points.size(); i++) spans.add(new RoadConstructionPlan.Span(i - 1, i));
        return plan(points, spans);
    }

    private static RoadConstructionPlan rectangle() throws Exception { return rectangle(ORIGIN, DESTINATION); }
    private static RoadConstructionPlan rectangle(Point origin, Point destination) throws Exception {
        var points = List.of(origin, destination, new Point(origin.x(), origin.z() - 512), new Point(destination.x(), destination.z() - 512));
        return plan(points, List.of(new RoadConstructionPlan.Span(0, 1), new RoadConstructionPlan.Span(0, 2), new RoadConstructionPlan.Span(1, 3), new RoadConstructionPlan.Span(2, 3)));
    }
    private static RoadConstructionPlan plan(List<Point> points, List<RoadConstructionPlan.Span> spans) throws Exception {
        var snapshot = new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY, "a".repeat(64), "b".repeat(64), "c".repeat(64),
                new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY, RoadConstructionPlan.MIN_SURVEY_CELL),
                List.of(), List.of(), List.of(), List.of(), points.stream().map(point -> new RoadConstructionPlan.Vertex(point, 162)).toList(),
                spans, "d".repeat(64));
        var constructor = RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class); constructor.setAccessible(true);
        return constructor.newInstance(snapshot);
    }
}

package com.huntersandgates.food.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import com.huntersandgates.food.world.FoodRegionalCourierRoute.Goal;
import static com.huntersandgates.food.world.FoodRegionalCourierRoute.Path.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pure target decisions on the original 19-site layout's coordinates.
 * Actual loaded chunks, pathfinding and arrival belong to the native control. */
final class FoodRegionalCourierRouteTest {
    private static final BlockPos ORIGIN = new BlockPos(160, 64, -160);
    private static final List<BlockPos> FLOORS = floors();
    private static final BlockPos DOCK = FLOORS.get(5).offset(12, 1, -2);
    private static final BlockPos TRANSFER = new BlockPos(ORIGIN.getX() - 2, DOCK.getY(), DOCK.getZ());
    private static final BlockPos TERMINAL = TRANSFER.west(20);
    private static List<BlockPos> floors() {
        var result = new ArrayList<BlockPos>();
        for (int i = 0; i < 19; i++) result.add(ORIGIN.offset(i % 4 * 23, 0, i / 4 * 23));
        return List.copyOf(result);
    }
    private static FoodRegionalCourierRoute.Step next(Vec3 actual, FoodRegionalCourierRoute.Goal goal) {
        return FoodRegionalCourierRoute.next(ORIGIN, FLOORS, DOCK, TERMINAL, actual, goal);
    }
    private static Vec3 at(BlockPos position) { return Vec3.atBottomCenterOf(position); }

    @Test void aSavedTerminalLegResumesOriginalLanesFromAnOlderSourceBody() {
        var first = next(at(DOCK), Goal.TERMINAL);
        assertEquals(DISTRICT, first.path()); assertEquals(TRANSFER, first.target()); assertFalse(first.finalDestination());
        var last = next(at(TRANSFER), Goal.TERMINAL);
        assertEquals(LOCAL, last.path()); assertEquals(TERMINAL, last.target()); assertTrue(last.finalDestination());
        assertTrue(at(DOCK).distanceToSqr(at(TERMINAL)) > 24 * 24,
                "The original short walker alone cannot resume this native rollback");
    }

    @Test void atOriginAndLoadingMayRenewTheSameStoppedLocalTarget() {
        var actual = at(TERMINAL).add(3, 0, 0);
        var step = next(actual, Goal.TERMINAL);
        assertEquals(LOCAL, step.path()); assertEquals(TERMINAL, step.target()); assertTrue(step.finalDestination());
    }

    @Test void homeAndReturnDockWalkBackThroughTransferWhenTheBodyIsStillAtTheTerminal() {
        var first = next(at(TERMINAL), Goal.DOCK);
        assertEquals(LOCAL, first.path()); assertEquals(TRANSFER, first.target()); assertFalse(first.finalDestination());
        var last = next(at(TRANSFER), Goal.DOCK);
        assertEquals(DISTRICT, last.path()); assertEquals(DOCK, last.target()); assertTrue(last.finalDestination());
        assertEquals(DOCK, next(at(DOCK), Goal.DOCK).target());
    }

    @Test void transferRetryKeepsDistrictAndExternalLocalTravelSeparate() {
        var inside = next(at(FLOORS.get(18).offset(8, 1, -2)), Goal.TRANSFER);
        assertEquals(DISTRICT, inside.path()); assertEquals(TRANSFER, inside.target()); assertTrue(inside.finalDestination());
        var outside = next(at(TERMINAL), Goal.TRANSFER);
        assertEquals(LOCAL, outside.path()); assertEquals(TRANSFER, outside.target()); assertTrue(outside.finalDestination());
    }

    @Test void aForeignGapOrDistantBodyCannotTurnIntoAnUnboundedDistrictWalk() {
        // The gap behind a building is not one of the front/left lane rectangles.
        var gap = FLOORS.get(3).offset(10, 1, 17);
        for (var actual : List.of(at(gap), at(DOCK.above(25)), at(TERMINAL.west(25))))
            assertEquals(BLOCKED, next(actual, Goal.DOCK).path(), actual.toString());
        assertEquals(BLOCKED, next(new Vec3(Double.NaN, 65, 0), Goal.DOCK).path());
        var roof = next(at(DOCK.above(5)), Goal.DOCK);
        assertEquals(LOCAL, roof.path()); assertEquals(DOCK, roof.target());
        assertTrue(at(DOCK.above(5)).distanceToSqr(at(roof.target())) <= 24 * 24,
                "Nearby vertical positions still require the bounded native local walker, never a long district route");
    }

    @Test void exactLocalDistanceRemainsTwentyFourAndCannotExpandTheEnrolledTerminalLeg() {
        var boundary = at(TRANSFER.west(24));
        assertEquals(LOCAL, next(boundary, Goal.DOCK).path());
        var nextLeg = next(boundary.add(-.001, 0, 0), Goal.DOCK);
        assertEquals(LOCAL, nextLeg.path()); assertEquals(TERMINAL, nextLeg.target());
        assertTrue(boundary.add(-.001, 0, 0).distanceToSqr(at(nextLeg.target())) <= 24 * 24);
        var outerBoundary = at(TERMINAL.west(24));
        assertEquals(LOCAL, next(outerBoundary, Goal.DOCK).path());
        assertEquals(BLOCKED, next(outerBoundary.add(-.001, 0, 0), Goal.DOCK).path());
        assertEquals(BLOCKED, FoodRegionalCourierRoute.next(ORIGIN, FLOORS, DOCK, TRANSFER.west(25), at(DOCK), Goal.TERMINAL).path());
        assertEquals(BLOCKED, FoodRegionalCourierRoute.next(ORIGIN, FLOORS, DOCK.east(), TERMINAL, at(DOCK), Goal.TERMINAL).path(),
                "A changed source dock is not a coordinate from the existing plan");
    }

    @Test void actualFrontAndConnectingLanesRemainEligibleAcrossTheFullLayout() {
        for (int i = 0; i < FLOORS.size(); i++) {
            var floor = FLOORS.get(i);
            assertEquals(DISTRICT, next(at(floor.offset(12, 1, -2)), Goal.DOCK).path());
            if (i >= 4) assertEquals(DISTRICT, next(at(floor.offset(-2, 1, -10)), Goal.DOCK).path());
        }
    }

    @Test void anOlderLocalBodyCanReturnOnlyToItsExactOriginalDockWithinTwentyFourBlocks() {
        var origin = new BlockPos(0, 64, 0); var floors = List.of(origin);
        var dock = origin.offset(12, 1, -2); var transfer = origin.offset(-2, 1, -2); var terminal = transfer.west(11);
        var boundary = at(dock.east(24));
        assertTrue(boundary.distanceToSqr(at(transfer)) > 24 * 24 && boundary.distanceToSqr(at(terminal)) > 24 * 24);
        for (var goal : Goal.values()) {
            var step = FoodRegionalCourierRoute.next(origin, floors, dock, terminal, boundary, goal);
            assertEquals(LOCAL, step.path()); assertEquals(dock, step.target());
            assertEquals(goal == Goal.DOCK, step.finalDestination());
            assertEquals(goal == Goal.DOCK ? 1.3 : 1.4, FoodRegionalCourierRoute.arrivalRadius(goal, step));
            assertEquals(BLOCKED, FoodRegionalCourierRoute.next(origin, floors, dock, terminal, boundary.add(.001, 0, 0), goal).path());
        }
        assertEquals(BLOCKED, FoodRegionalCourierRoute.next(origin, floors, dock.east(), terminal, boundary, Goal.DOCK).path(),
                "A nearby coordinate that is not the original source dock cannot become a recovery endpoint");
    }

    @Test void aDockRetryCannotStopAtTheTransferRadiusBoundaryOrCreditAnIntermediateArrival() {
        var origin = new BlockPos(0, 64, 0); var floors = List.of(origin);
        var dock = origin.offset(12, 1, -2); var transfer = origin.offset(-2, 1, -2); var terminal = transfer.west(11);
        var outside = at(dock.east(12));
        var first = FoodRegionalCourierRoute.next(origin, floors, dock, terminal, outside, Goal.TERMINAL);
        assertEquals(dock, first.target()); assertFalse(first.finalDestination());
        var boundary = FoodRegionalCourierRoute.next(origin, floors, dock, terminal, at(transfer.east(24)), Goal.TERMINAL);
        assertEquals(LOCAL, boundary.path()); assertEquals(transfer, boundary.target()); assertFalse(boundary.finalDestination());
        var lane = FoodRegionalCourierRoute.next(origin, floors, dock, terminal, at(origin.offset(19, 1, -2)), Goal.TERMINAL);
        assertEquals(DISTRICT, lane.path()); assertEquals(transfer, lane.target()); assertFalse(lane.finalDestination());
        var arrived = FoodRegionalCourierRoute.next(origin, floors, dock, terminal, at(transfer), Goal.TERMINAL);
        assertEquals(LOCAL, arrived.path()); assertEquals(terminal, arrived.target()); assertTrue(arrived.finalDestination());
    }

    @Test void anExistingTerminalLegTakesPrecedenceOverTheOutlyingDockFallback() {
        var origin = new BlockPos(0, 64, 0); var floors = List.of(origin);
        var dock = origin.offset(12, 1, -2); var transfer = origin.offset(-2, 1, -2); var terminal = transfer.east(20);
        var actual = at(dock.east(24));
        assertTrue(actual.distanceToSqr(at(transfer)) > 24 * 24);
        for (var goal : Goal.values()) {
            var step = FoodRegionalCourierRoute.next(origin, floors, dock, terminal, actual, goal);
            assertEquals(LOCAL, step.path()); assertEquals(terminal, step.target());
            assertEquals(goal == Goal.TERMINAL, step.finalDestination(),
                    "The known terminal is only an intermediate return target for HOME or transfer");
        }
    }

    @Test void anExactTwentyFourBlockLegCannotStopInsideTheIntermediateTerminalArrivalRadius() {
        var origin = new BlockPos(2, 64, 2); var floors = List.of(origin);
        var dock = origin.offset(12, 1, -2); var transfer = origin.offset(-2, 1, -2); var terminal = transfer.east(24);
        var actual = at(terminal).add(1.3, 0, 0);
        for (var goal : List.of(Goal.TRANSFER, Goal.DOCK)) {
            var join = FoodRegionalCourierRoute.next(origin, floors, dock, terminal, actual, goal);
            assertEquals(LOCAL, join.path()); assertFalse(join.finalDestination());
            assertTrue(actual.distanceToSqr(at(join.target())) > 1.4 * 1.4 && actual.distanceToSqr(at(join.target())) <= 24 * 24);
            assertTrue(Math.sqrt(join.target().distSqr(transfer)) + 1.4 <= 24,
                    "Every native arrival at the in-leg join is inside the next unchanged local envelope");
        }
    }

    @Test void anExactTwentyFourBlockLegCannotStopInsideTheIntermediateDistrictTransferArrivalRadius() {
        var origin = new BlockPos(2, 64, 2); var floors = List.of(origin);
        var dock = origin.offset(12, 1, -2); var transfer = origin.offset(-2, 1, -2); var terminal = transfer.west(24);
        var actual = at(transfer).add(1.2, 0, 0);
        var join = FoodRegionalCourierRoute.next(origin, floors, dock, terminal, actual, Goal.TERMINAL);
        assertEquals(LOCAL, join.path()); assertFalse(join.finalDestination());
        assertTrue(actual.distanceToSqr(at(join.target())) > 1.4 * 1.4 && actual.distanceToSqr(at(join.target())) <= 24 * 24);
        assertTrue(Math.sqrt(join.target().distSqr(terminal)) + 1.4 <= 24);
        assertEquals(terminal, FoodRegionalCourierRoute.next(origin, floors, dock, terminal, at(join.target()), Goal.TERMINAL).target());
    }

    @Test void aLowerApproachMustActuallyJoinAnOriginalLaneInsteadOfRepeatingIntermediateArrival() {
        var lowerTransfer = at(TRANSFER).add(0, -1, 0);
        var transferJoin = next(lowerTransfer, Goal.DOCK);
        assertLaneJoin(lowerTransfer, transferJoin);
        var lowerDock = at(DOCK).add(0, -1, 0);
        assertLaneJoin(lowerDock, next(lowerDock, Goal.TERMINAL));
    }

    @Test void anEastTerminalKeepsTheSameNewTransferForOutboundAndSavedHomeResumption() {
        var transfer = ORIGIN.offset(88, 1, 21); var terminal = transfer.east(20);
        var outbound = FoodRegionalCourierRoute.next(ORIGIN, FLOORS, DOCK, terminal, at(DOCK), Goal.TERMINAL);
        assertEquals(DISTRICT, outbound.path()); assertEquals(transfer, outbound.target()); assertFalse(outbound.finalDestination());
        var load = FoodRegionalCourierRoute.next(ORIGIN, FLOORS, DOCK, terminal, at(transfer), Goal.TERMINAL);
        assertEquals(LOCAL, load.path()); assertEquals(terminal, load.target()); assertTrue(load.finalDestination());
        var returning = FoodRegionalCourierRoute.next(ORIGIN, FLOORS, DOCK, terminal, at(terminal), Goal.DOCK);
        assertEquals(LOCAL, returning.path()); assertEquals(transfer, returning.target()); assertFalse(returning.finalDestination());
        var home = FoodRegionalCourierRoute.next(ORIGIN, FLOORS, DOCK, terminal, at(transfer), Goal.DOCK);
        assertEquals(DISTRICT, home.path()); assertEquals(DOCK, home.target()); assertTrue(home.finalDestination());
    }

    @Test void aNorthTerminalReturnsThroughItsOriginalFrontLaneAndARealLowerApproachJoin() {
        var transfer = ORIGIN.offset(35, 1, -2); var terminal = transfer.north(20);
        var outbound = FoodRegionalCourierRoute.next(ORIGIN, FLOORS, DOCK, terminal, at(DOCK), Goal.TRANSFER);
        assertEquals(DISTRICT, outbound.path()); assertEquals(transfer, outbound.target()); assertTrue(outbound.finalDestination());
        var actual = at(transfer).add(0, -1, 0);
        var join = FoodRegionalCourierRoute.next(ORIGIN, FLOORS, DOCK, terminal, actual, Goal.DOCK);
        assertLaneJoin(actual, join);
    }

    @Test void exactTwentyFourBlockEastApproachesStillRequireAnIntermediatePhysicalJoin() {
        var transfer = ORIGIN.offset(88, 1, 21); var terminal = transfer.east(24);
        var actual = at(terminal).add(1.3, 0, 0);
        var join = FoodRegionalCourierRoute.next(ORIGIN, FLOORS, DOCK, terminal, actual, Goal.DOCK);
        assertEquals(LOCAL, join.path()); assertFalse(join.finalDestination());
        assertTrue(actual.distanceToSqr(at(join.target())) > 1.4 * 1.4 && actual.distanceToSqr(at(join.target())) <= 24 * 24);
        assertTrue(Math.sqrt(join.target().distSqr(transfer)) + 1.4 <= 24);
    }

    private static void assertLaneJoin(Vec3 actual, FoodRegionalCourierRoute.Step join) {
        assertEquals(LOCAL, join.path()); assertFalse(join.finalDestination());
        assertTrue(actual.distanceToSqr(at(join.target())) > 1.4 * 1.4 && actual.distanceToSqr(at(join.target())) <= 24 * 24,
                "An outlying body must receive an actual bounded movement target, not an already-satisfied arrival");
        assertTrue(FLOORS.stream().anyMatch(f -> join.target().equals(f.offset(8, 1, -2)) || join.target().equals(f.offset(12, 1, -2))),
                "Only original front-lane waypoints admit the body into district routing");
    }
}

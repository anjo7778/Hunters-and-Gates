package com.huntersandgates.food.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Actual loaded terrain and navigation remain separate native gates. */
final class FoodRegionalTransferTest {
    private static final BlockPos ORIGIN = new BlockPos(160, 64, -160);
    private static final List<BlockPos> FLOORS = floors(19);
    private static final BlockPos WAREHOUSE_DOCK = FLOORS.get(5).offset(12, 1, -2);
    private static final BlockPos AGRICULTURAL_DOCK = FLOORS.get(6).offset(12, 1, -2);
    private static final BlockPos LEGACY = ORIGIN.offset(-2, 1, 21);

    private static List<BlockPos> floors(int count) {
        var result = new ArrayList<BlockPos>();
        for (int i = 0; i < count; i++) result.add(ORIGIN.offset(i % 4 * 23, 0, i / 4 * 23));
        return List.copyOf(result);
    }

    private static BlockPos select(BlockPos terminal) {
        return FoodRegionalTransfer.select(ORIGIN, FLOORS, WAREHOUSE_DOCK, terminal).orElseThrow();
    }

    @Test void aPreviouslyEnrolledWestPointWinsEvenWhenAnotherOriginalLaneIsCloser() {
        var terminal = LEGACY.north(20);
        assertEquals(LEGACY, select(terminal));
        assertEquals(LEGACY, FoodRegionalTransfer.select(ORIGIN, FLOORS, AGRICULTURAL_DOCK, terminal).orElseThrow());
        assertEquals(LEGACY, select(LEGACY.west(24)));
        assertTrue(FoodRegionalTransfer.select(ORIGIN, FLOORS, WAREHOUSE_DOCK, LEGACY.west(25)).isEmpty());
    }

    @Test void anEastTerminalUsesTheExistingRightmostRowLaneWithoutMovingTheWarehouse() {
        var edge = ORIGIN.offset(88, 1, 21);
        assertEquals(edge, select(edge.east(20)));
        assertEquals(edge, FoodRegionalTransfer.select(ORIGIN, FLOORS, AGRICULTURAL_DOCK, edge.east(20)).orElseThrow());
        assertEquals(ORIGIN.offset(35, 1, 21), WAREHOUSE_DOCK);
    }

    @Test void aNorthTerminalUsesTheOriginalTopFrontLaneIncludingItsSiteJoins() {
        for (int x : new int[]{20, 35, 43, 66, 80}) {
            var edge = ORIGIN.offset(x, 1, -2);
            assertEquals(edge, select(edge.north(20)));
        }
    }

    @Test void theMissingFourthSiteInTheLastRowCannotCreateAnEasternPerimeter() {
        var lastEdge = ORIGIN.offset(65, 1, 90);
        assertEquals(lastEdge, select(lastEdge.east(20)));
        assertTrue(FoodRegionalTransfer.select(ORIGIN, FLOORS, WAREHOUSE_DOCK,
                ORIGIN.offset(100, 1, 90)).isEmpty(), "There is no fourth-site east lane in the last original row");
    }

    @Test void theExternalLimitIncludesHeightAndCannotBeExpandedByAnotherLane() {
        var edge = ORIGIN.offset(88, 1, 21);
        assertEquals(edge, select(edge.east(24)));
        assertTrue(FoodRegionalTransfer.select(ORIGIN, FLOORS, WAREHOUSE_DOCK, edge.east(24).above()).isEmpty());
        assertTrue(FoodRegionalTransfer.select(ORIGIN, FLOORS, WAREHOUSE_DOCK, edge.east(25)).isEmpty());
        assertEquals(edge, select(edge.east(23).above()));
    }

    @Test void anotherWestRowUsesItsOriginalFrontWaypointWithoutAnInventedDiagonal() {
        var edge = ORIGIN.offset(-2, 1, 90);
        assertEquals(edge, select(edge.west(20)));
        assertEquals(edge, select(edge.west(20).north(11)), "Keep the original row waypoint rather than a mid-building spine projection");
    }

    @Test void selectionIsStableAcrossFloorOrderingAndRejectsAChangedSourceDock() {
        var terminal = ORIGIN.offset(111, 1, 21);
        var expected = select(terminal);
        var reversed = new ArrayList<>(FLOORS); Collections.reverse(reversed);
        assertEquals(expected, FoodRegionalTransfer.select(ORIGIN, reversed, WAREHOUSE_DOCK, terminal).orElseThrow());
        var tied = ORIGIN.offset(88, 1, 90);
        assertEquals(ORIGIN.offset(65, 1, 90), select(tied), "Equal distances use coordinates, not floor iteration order");
        assertEquals(select(tied), FoodRegionalTransfer.select(ORIGIN, reversed, WAREHOUSE_DOCK, tied).orElseThrow());
        assertTrue(FoodRegionalTransfer.select(ORIGIN, FLOORS, WAREHOUSE_DOCK.east(), terminal).isEmpty());
        assertTrue(FoodRegionalTransfer.select(ORIGIN, FLOORS, WAREHOUSE_DOCK.above(), terminal).isEmpty());
        assertTrue(FoodRegionalTransfer.select(ORIGIN, List.of(), WAREHOUSE_DOCK, terminal).isEmpty());
    }
}

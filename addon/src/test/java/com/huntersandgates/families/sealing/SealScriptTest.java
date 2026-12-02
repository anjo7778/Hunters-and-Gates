package com.huntersandgates.families.sealing;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class SealScriptTest {
    private static SealScript graph() { return new SealScript(new int[]{-1, 0, 0, 1, 1, 2}, 2); }
    @Test void breakingPrerequisiteReleasesOnlyItsDescendants() {
        var graph = graph();
        assertEquals((1 << 1) | (1 << 3) | (1 << 4), graph.breakAnchor(1));
        assertFalse(graph.active(3)); assertFalse(graph.active(4)); assertTrue(graph.active(2)); assertTrue(graph.active(5));
        assertEquals(0, graph.breakAnchor(1));
    }
    @Test void breakingRootReleasesWholeNetwork() {
        var graph = graph(); assertEquals(63, graph.breakAnchor(0)); assertEquals(0, graph.activeMask()); assertFalse(graph.repair(0));
    }
    @Test void brokenExpressionsCannotPromoteTheirRouterIntoABinding() {
        var graph = graph(); graph.breakAnchor(3); graph.breakAnchor(4);
        assertTrue(graph.active(1)); assertFalse(graph.expression(1)); assertFalse(graph.spend(1));
        assertFalse(graph.spend(0)); assertTrue(graph.expression(5)); assertTrue(graph.spend(5));
        assertEquals(1 << 5, graph.spentMask());
    }
    @Test void repairDoesNotRechargeSpentExpressionsOrDescendants() {
        var graph = graph(); assertTrue(graph.spend(3)); assertFalse(graph.spend(3)); graph.breakAnchor(1);
        assertTrue(graph.repair(1)); assertFalse(graph.active(3)); assertTrue(graph.repair(3));
        assertTrue(graph.active(3)); assertFalse(graph.available(3)); assertEquals(0, graph.repairsRemaining());
        assertFalse(graph.repair(4));
    }
    @Test void repairRequiresAnActivePrerequisiteAndNeverConsumesBudgetOnFailure() {
        var graph = graph(); graph.breakAnchor(1); assertFalse(graph.repair(3)); assertEquals(2, graph.repairsRemaining());
        assertFalse(graph.repair(2)); assertEquals(2, graph.repairsRemaining());
    }
    @Test void callerCannotMutateTheAuthoredGraph() {
        int[] source = {-1, 0, 1}; var graph = new SealScript(source, 0); source[2] = 0;
        graph.breakAnchor(1); assertFalse(graph.active(2)); assertEquals(1, graph.parent(2));
    }
    @Test void cyclesMultipleRootsAndFutureParentsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new SealScript(new int[]{-1, 1}, 0));
        assertThrows(IllegalArgumentException.class, () -> new SealScript(new int[]{-1, -1}, 0));
        assertThrows(IllegalArgumentException.class, () -> new SealScript(new int[]{-1, 2, 1}, 0));
        assertThrows(IllegalArgumentException.class, () -> new SealScript(new int[]{0}, 0));
    }
    @Test void graphAndRepairCapacityCannotGrowWithoutBound() {
        assertThrows(IllegalArgumentException.class, () -> new SealScript(new int[9], 0));
        assertThrows(IllegalArgumentException.class, () -> new SealScript(new int[0], 0));
        assertThrows(IllegalArgumentException.class, () -> new SealScript(new int[]{-1}, 3));
        assertThrows(IllegalArgumentException.class, () -> new SealScript(null, 0));
    }
    @Test void unrecognizedNodeIndicesFailClosed() {
        var graph = graph(); assertThrows(IllegalArgumentException.class, () -> graph.spend(-1));
        assertThrows(IllegalArgumentException.class, () -> graph.repair(6));
    }
}

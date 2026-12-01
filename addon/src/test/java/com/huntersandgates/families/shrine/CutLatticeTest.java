package com.huntersandgates.families.shrine;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CutLatticeTest {
    @Test void focusingTradesCoverageForOneNarrowLine() {
        assertEquals(1, CutLattice.cuts(CutLattice.Pattern.LINE).size());
        assertEquals(5, CutLattice.cuts(CutLattice.Pattern.SPLIT).size());
        var line = CutLattice.cuts(CutLattice.Pattern.LINE).getFirst();
        assertEquals(line.from().x(), line.to().x());
        assertEquals(16, line.to().z());
    }

    @Test void missedCutsAndPatternChangesCannotGenerateAllocation() {
        int remaining = 24;
        for (int i = 0; i < 8; i++) remaining = CutLattice.remainingAfter(remaining, i % 2 == 0 ? 5 : 1);
        assertEquals(0, remaining);
        assertEquals(0, CutLattice.remainingAfter(0, 5));
        assertThrows(IllegalArgumentException.class, () -> CutLattice.remainingAfter(25, 1));
        assertThrows(IllegalArgumentException.class, () -> CutLattice.remainingAfter(24, 6));
    }

    @Test void everyPatternHasFiniteNonzeroGeometryInsideItsDeclaredRange() {
        for (var pattern : CutLattice.Pattern.values()) {
            var cuts = CutLattice.cuts(pattern);
            assertTrue(cuts.size() <= 5);
            for (var cut : cuts) {
                assertNotEquals(cut.from(), cut.to());
                for (var point : new CutLattice.Point[]{cut.from(), cut.to()})
                    assertTrue(Double.isFinite(point.x() + point.y() + point.z())
                            && point.x()*point.x() + point.y()*point.y() + point.z()*point.z() <= 24*24);
            }
            assertThrows(UnsupportedOperationException.class, () -> cuts.clear());
        }
    }
}

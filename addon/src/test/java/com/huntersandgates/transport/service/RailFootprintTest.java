package com.huntersandgates.transport.service;

import java.util.ArrayList;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RailFootprintTest {
    private record Hit(long key, double distanceSquared, int height) {}

    private static void compare(double px, double pz) {
        // Original full 19 by 19 search, including the support and deck ties.
        var expected = new ArrayList<Hit>();
        for (int z=(int)Math.floor(pz-9); z<=(int)Math.floor(pz+9); z++) {
            for (int x=(int)Math.floor(px-9); x<=(int)Math.floor(px+9); x++) {
                double d=(px-x-.5)*(px-x-.5)+(pz-z-.5)*(pz-z-.5);
                boolean beam=(Math.floorMod(x,16)<=1 || Math.floorMod(z,16)<=1)
                        && d>3.5*3.5 && d<=8.5*8.5;
                if (d>3.5*3.5 && !beam) continue;
                expected.add(new Hit(((long)x<<32)|(z&0xffffffffL),d,84));
            }
        }
        var actual = new ArrayList<Hit>();
        RailCurvePlanner.RailFootprint.visit(px,pz,84,(key,d,h)->actual.add(new Hit(key,d,h)));
        assertEquals(expected, actual, () -> "Actual deck or support footprint changed at "+px+", "+pz);
    }

    @Test void coversAllGridOffsetsBothSidesOfBoundariesAndOriginalVisitOrder() {
        for (int x=-8; x<8; x++) for (int z=-8; z<8; z++) {
            for (double px : boundaries(x)) for (double pz : boundaries(z)) compare(px,pz);
        }
    }

    private static double[] boundaries(int n) {
        return new double[]{Math.nextDown((double)n), n, Math.nextUp((double)n),
                Math.nextDown(n+.5), n+.5, Math.nextUp(n+.5), Math.nextDown(n+1.)};
    }

    @Test void sweepAtLargeCoordinatesAndActualElevatedCrossing() {
        compare(475718.5, -145406.5);
        var random = new SplittableRandom(9L);
        for (int i=0; i<5000; i++)
            compare(random.nextDouble(-2_000_000,2_000_000), random.nextDouble(-2_000_000,2_000_000));
    }

    @Test void invalidCoordinateMustNeverDescribeAnEmptySafeCrossing() {
        for(double bad : new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () ->
                RailCurvePlanner.RailFootprint.visit(bad,0,84,(key,d,h)->fail()));
            assertThrows(IllegalArgumentException.class, () ->
                RailCurvePlanner.RailFootprint.visit(0,bad,84,(key,d,h)->fail()));
        }
    }
}

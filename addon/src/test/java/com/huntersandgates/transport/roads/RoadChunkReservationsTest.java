package com.huntersandgates.transport.roads;

import java.util.ArrayList;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RoadChunkReservationsTest {
    private record Rectangle(long minX, long minZ, long maxX, long maxZ) {
        boolean overlaps(int x, int z) {
            long lowX = (long) x * 16, lowZ = (long) z * 16;
            return minX <= lowX + 15 && maxX >= lowX && minZ <= lowZ + 15 && maxZ >= lowZ;
        }
    }
    @Test void chunkQueriesMatchIndependentRectangleIntersectionIncludingNegativeSeamsAndNestedCorridors() {
        var builder = new RoadChunkReservations.Builder(7);
        var rectangles = new ArrayList<Rectangle>(); var random = new Random(7102408);
        for (int i = 0; i < 300; i++) {
            int fixed = random.nextInt(8192) - 4096, first = random.nextInt(8192) - 4096;
            int last = first + random.nextInt(1024);
            if (i % 3 == 0) {
                builder.horizontal(fixed, first, last); rectangles.add(new Rectangle(first, fixed-7, last, fixed+7));
            } else if (i % 3 == 1) {
                builder.vertical(fixed, first, last); rectangles.add(new Rectangle(fixed-7, first, fixed+7, last));
            } else {
                builder.junction(first, fixed); rectangles.add(new Rectangle(first-7, fixed-7, first+7, fixed+7));
            }
        }
        for (int seam : new int[]{-32,-17,-16,-1,0,15,16,31}) {
            builder.horizontal(seam, -128, 128); rectangles.add(new Rectangle(-128,seam-7,128,seam+7));
            builder.horizontal(seam, -8, 8); rectangles.add(new Rectangle(-8,seam-7,8,seam+7));
            builder.junction(seam,seam); rectangles.add(new Rectangle(seam-7,seam-7,seam+7,seam+7));
        }
        var index = builder.build();
        for (int i = 0; i < 30_000; i++) {
            int x = random.nextInt(640) - 320, z = random.nextInt(640) - 320;
            assertEquals(rectangles.stream().anyMatch(r -> r.overlaps(x,z)), index.contains(x,z), x+","+z);
        }
    }
    @Test void completeLongCorridorsRemainIntervalsAndDoNotFillTheirSurroundingRectangle() {
        var builder = new RoadChunkReservations.Builder(7);
        builder.horizontal(-1,-29_000_000,29_000_000); builder.vertical(-1,-29_000_000,29_000_000);
        var index = builder.build();
        for (int along : new int[]{-1_812_500,-8192,-1,0,8192,1_812_499}) {
            assertTrue(index.contains(along,-1)); assertTrue(index.contains(along,0));
            assertTrue(index.contains(-1,along)); assertTrue(index.contains(0,along));
        }
        assertFalse(index.contains(500,500)); assertFalse(index.contains(-500,-500));
        assertFalse(index.contains(1_812_501,0)); assertFalse(index.contains(-1_812_501,0));
    }
    @Test void freezingDoesNotShareLaterBuilderMutations() {
        var builder = new RoadChunkReservations.Builder(7); builder.horizontal(0,0,15);
        var first = builder.build(); builder.junction(1000,1000); var second = builder.build();
        assertTrue(first.contains(0,0)); assertFalse(first.contains(62,62)); assertTrue(second.contains(62,62));
        assertThrows(IllegalArgumentException.class, () -> new RoadChunkReservations.Builder(16));
    }
}

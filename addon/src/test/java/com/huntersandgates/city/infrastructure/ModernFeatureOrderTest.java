package com.huntersandgates.city.infrastructure;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder.Coordinate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModernFeatureOrderTest {
    @Test
    void negativeCoordinatesUseTheSameNinePhasesAndSamePhaseFootprintsDoNotInteract() {
        assertEquals("canonical_native_modern_features_v1", ModernFeatureOrder.POLICY);
        for (int z = -6; z <= 6; z++) for (int x = -6; x <= 6; x++) {
            int phase = ModernFeatureOrder.phase(x, z);
            assertTrue(phase >= 0 && phase < 9);
            assertEquals(phase, ModernFeatureOrder.phase(x + 3, z - 3));
            var phases = new HashSet<Integer>();
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                phases.add(ModernFeatureOrder.phase(x + dx, z + dz));
            }
            assertEquals(Set.of(0, 1, 2, 3, 4, 5, 6, 7, 8), phases);
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                if (dx != 0 || dz != 0) assertNotEquals(phase, ModernFeatureOrder.phase(x + dx, z + dz),
                        "Overlapping 3-by-3 native mutable regions must have different phases");
            }
        }
        assertEquals(8, ModernFeatureOrder.phase(-1, -1));
        assertEquals(0, ModernFeatureOrder.phase(-3, -3));
        assertEquals(4, ModernFeatureOrder.phase(Integer.MIN_VALUE, Integer.MAX_VALUE));
    }

    @Test
    void dependenciesCoverEveryOverlappingLowerPhaseMutableRegionInCanonicalOrder() {
        assertTrue(ModernFeatureOrder.dependencies(0, 0).isEmpty());
        assertEquals(List.of(new Coordinate(0, 0), new Coordinate(3, 0)), ModernFeatureOrder.dependencies(1, 0));
        assertEquals(List.of(new Coordinate(0, 0), new Coordinate(3, 0), new Coordinate(1, 0), new Coordinate(4, 0)),
                ModernFeatureOrder.dependencies(2, 0));
        for (int z = -3; z <= 3; z++) for (int x = -3; x <= 3; x++) {
            var origin = new Coordinate(x, z);
            var dependencies = ModernFeatureOrder.dependencies(x, z);
            assertSortedUnique(dependencies);
            for (int otherZ = z - 4; otherZ <= z + 4; otherZ++) {
                for (int otherX = x - 4; otherX <= x + 4; otherX++) {
                    var other = new Coordinate(otherX, otherZ);
                    boolean lowerPhase = other.phase() < origin.phase();
                    boolean mutableRegionsIntersect = intersectsMutableRegion(origin, other);
                    assertEquals(lowerPhase && mutableRegionsIntersect, dependencies.contains(other),
                            () -> "Required read/write ordering between " + origin + " and " + other);
                }
            }
        }
    }

    @Test
    void allNineOriginResiduesHaveFiniteClosedTopologicalOrdersWithTheProvedSizes() {
        int[] expectedSizes = {1, 3, 6, 19, 27, 36, 73, 90, 108};
        for (int translation : new int[]{-1_500_000, -3, 0, 6, 1_500_000}) {
            for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
                var origin = new Coordinate(x + translation, z - translation);
                var closure = ModernFeatureOrder.closureForOrigin(origin.x(), origin.z());
                assertEquals(expectedSizes[origin.phase()], closure.size(), "Exhaustive residue bound");
                assertEquals(origin, closure.getLast());
                assertClosedTopological(closure);
                for (var dependency : closure) assertTrue(distance(origin, dependency) <= 16,
                        "At most eight strict phase decreases of distance two are possible");
            }
        }
    }

    @Test
    void eachTargetHasExactly108OriginsAndDoesNotDependOnWorldOrRoadNetworkSize() {
        for (int translation : new int[]{Integer.MIN_VALUE + 32, -1_875_000, -30, 0, 30, 1_875_000, Integer.MAX_VALUE - 32}) {
            for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
                var target = new Coordinate(translation + x, z);
                var incoming = ModernFeatureOrder.incomingWriters(target.x(), target.z());
                assertEquals(9, incoming.size());
                assertEquals(8, incoming.getLast().phase());
                var actual = ModernFeatureOrder.orderedWritersForTarget(target.x(), target.z());
                assertEquals(108, actual.size());
                assertEquals(ModernFeatureOrder.MAX_WRITERS_PER_TARGET, actual.size());
                var independentUnion = new HashSet<Coordinate>();
                for (var writer : incoming) independentUnion.addAll(ModernFeatureOrder.closureForOrigin(writer.x(), writer.z()));
                assertEquals(independentUnion, new HashSet<>(actual), "The phase-eight shortcut includes every incoming writer's prerequisites");
                assertClosedTopological(actual);
                for (var origin : actual) assertTrue(distance(target, origin) <= ModernFeatureOrder.MAX_TARGET_DISTANCE);
            }
        }
    }

    @Test
    void translatedTargetsHaveTheSameRelativeGraphIncludingAcrossZero() {
        var baseline = ModernFeatureOrder.orderedWritersForTarget(-1, 1);
        for (var shift : List.of(new Coordinate(-30, 300), new Coordinate(3, -3), new Coordinate(900_000, -1_200_000))) {
            var translated = ModernFeatureOrder.orderedWritersForTarget(-1 + shift.x(), 1 + shift.z());
            assertEquals(baseline.stream().map(point -> new Coordinate(point.x() + shift.x(), point.z() + shift.z())).toList(), translated);
        }
    }

    @Test
    void differentExplorationAndReadyDependencyOrdersProduceIdenticalMutableFeatureContents() {
        var requested = List.of(new Coordinate(-11, -4), new Coordinate(0, 0), new Coordinate(7, 1), new Coordinate(96, 96));
        var forward = simulateFeatures(requested, 17);
        var reversed = new ArrayList<>(requested);
        Collections.reverse(reversed);
        assertEquals(forward, simulateFeatures(reversed, 41));
        for (int seed = 0; seed < 6; seed++) {
            var shuffled = new ArrayList<>(requested);
            Collections.shuffle(shuffled, new Random(seed));
            assertEquals(forward, simulateFeatures(shuffled, seed),
                    "Overlapping features observe the same earlier native block state in every exploration order");
        }
    }

    @Test
    void signedChunkPackingAndImmutableResultsPreserveTheirContracts() {
        for (var coordinate : List.of(new Coordinate(Integer.MIN_VALUE, Integer.MAX_VALUE),
                new Coordinate(Integer.MAX_VALUE, Integer.MIN_VALUE), new Coordinate(-1, 0), new Coordinate(0, -1))) {
            assertEquals(coordinate.x(), (int) coordinate.key());
            assertEquals(coordinate.z(), (int) (coordinate.key() >> 32));
        }
        assertThrows(UnsupportedOperationException.class, () -> ModernFeatureOrder.dependencies(2, 2).clear());
        assertThrows(UnsupportedOperationException.class, () -> ModernFeatureOrder.closureForOrigin(2, 2).clear());
        assertThrows(UnsupportedOperationException.class, () -> ModernFeatureOrder.incomingWriters(0, 0).clear());
        assertThrows(UnsupportedOperationException.class, () -> ModernFeatureOrder.orderedWritersForTarget(0, 0).clear());
    }

    @Test
    void requiredOutOfRangeDependenciesFailWithoutWrappingOrClippingTheGraph() {
        for (var target : List.of(new Coordinate(Integer.MIN_VALUE, 0), new Coordinate(Integer.MAX_VALUE, 0),
                new Coordinate(0, Integer.MIN_VALUE), new Coordinate(0, Integer.MAX_VALUE))) {
            assertThrows(IllegalArgumentException.class, () -> ModernFeatureOrder.incomingWriters(target.x(), target.z()));
            assertThrows(IllegalArgumentException.class, () -> ModernFeatureOrder.orderedWritersForTarget(target.x(), target.z()));
        }
        assertThrows(IllegalArgumentException.class, () -> ModernFeatureOrder.dependencies(Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> ModernFeatureOrder.closureForOrigin(Integer.MAX_VALUE - 2, 2));
        assertThrows(IllegalArgumentException.class, () -> ModernFeatureOrder.closureForOrigin(Integer.MIN_VALUE + 2, 2));
        assertTrue(ModernFeatureOrder.dependencies(Integer.MIN_VALUE + 2, 0).isEmpty(),
                "A phase-zero origin has no prerequisites to overflow");
    }

    private static void assertSortedUnique(List<Coordinate> coordinates) {
        assertEquals(coordinates.size(), new HashSet<>(coordinates).size());
        for (int i = 1; i < coordinates.size(); i++) assertTrue(coordinates.get(i - 1).compareTo(coordinates.get(i)) < 0);
    }

    private static void assertClosedTopological(List<Coordinate> closure) {
        assertSortedUnique(closure);
        var earlier = new HashSet<Coordinate>();
        for (var origin : closure) {
            assertTrue(earlier.containsAll(ModernFeatureOrder.dependencies(origin.x(), origin.z())),
                    "Every prerequisite is present and runs before its dependent origin");
            earlier.add(origin);
        }
    }

    private static boolean intersectsMutableRegion(Coordinate a, Coordinate b) {
        // Independent rectangle intersection rather than the graph's distance predicate.
        return (long) a.x() - 1 <= (long) b.x() + 1 && (long) b.x() - 1 <= (long) a.x() + 1
                && (long) a.z() - 1 <= (long) b.z() + 1 && (long) b.z() - 1 <= (long) a.z() + 1;
    }

    private static long distance(Coordinate a, Coordinate b) {
        return Math.max(Math.abs((long) a.x() - b.x()), Math.abs((long) a.z() - b.z()));
    }

    private static Map<Coordinate, Long> simulateFeatures(List<Coordinate> targets, long seed) {
        var completed = new HashSet<Coordinate>();
        var blocks = new HashMap<Coordinate, Long>();
        var random = new Random(seed);
        for (var target : targets) {
            var incoming = new ArrayList<>(ModernFeatureOrder.incomingWriters(target.x(), target.z()));
            Collections.shuffle(incoming, random);
            for (var origin : incoming) executeFeature(origin, completed, blocks, random);
        }
        return blocks;
    }

    private static void executeFeature(Coordinate origin, Set<Coordinate> completed, Map<Coordinate, Long> blocks, Random random) {
        if (completed.contains(origin)) return;
        var prerequisites = new ArrayList<>(ModernFeatureOrder.dependencies(origin.x(), origin.z()));
        Collections.shuffle(prerequisites, random);
        for (var prerequisite : prerequisites) executeFeature(prerequisite, completed, blocks, random);
        // Model a native feature which reads its whole mutable region before choosing
        // what to place. This would expose an unordered neighboring writer, even when
        // both origins have individually deterministic seeds.
        long decision = origin.key();
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
            var cell = new Coordinate(origin.x() + dx, origin.z() + dz);
            decision = Long.rotateLeft(decision, 13) ^ blocks.getOrDefault(cell, cell.key() * 0x9e3779b97f4a7c15L);
        }
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
            var cell = new Coordinate(origin.x() + dx, origin.z() + dz);
            blocks.put(cell, decision ^ Long.rotateLeft(cell.key(), 29));
        }
        completed.add(origin);
    }
}

package com.huntersandgates.navigation;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class GateNavigationTest {
    private static final UUID GATE = UUID.fromString("b6869efc-1213-4fa0-b28d-e39a36d4da0f");
    private static final String OVERWORLD = "minecraft:overworld";

    private static GateNavigation.Target target(int x, int y, int z) {
        return new GateNavigation.Target(GATE, OVERWORLD, x, y, z);
    }

    @Test void guidanceUsesTheRecordedIntegerEntranceAndMinecraftYaw() {
        record Case(int x, int z, String cardinal, double bearing) {}
        var cases = new Case[] {
                new Case(0, 10, "S", 0), new Case(-10, 10, "SW", 45),
                new Case(-10, 0, "W", 90), new Case(-10, -10, "NW", 135),
                new Case(0, -10, "N", -180), new Case(10, -10, "NE", -135),
                new Case(10, 0, "E", -90), new Case(10, 10, "SE", -45)
        };
        for (var example : cases) {
            var result = GateNavigation.guidance(target(example.x(), 64, example.z()), 0, 64, 0, 0);
            assertEquals(example.cardinal(), result.cardinal());
            assertEquals(example.bearing(), result.relativeYaw(), 0.000001);
            assertEquals(0, result.elevation());
        }
        var atEntrance = GateNavigation.guidance(target(12, 64, -37), 12, 64, -37, 119);
        assertEquals(0, atEntrance.blocks(), "A block-center offset would point past the recorded entrance");
        assertEquals("Here", atEntrance.cardinal());
        assertEquals(0.0, atEntrance.relativeYaw());
    }

    @Test void cameraRotationWrapsWithoutChangingTheWorldBearing() {
        var east = target(20, 64, 0);
        for (float yaw : new float[] {-810, -450, -90, 270, 630}) {
            var result = GateNavigation.guidance(east, 0, 64, 0, yaw);
            assertEquals("E", result.cardinal());
            assertEquals(0.0, result.relativeYaw(), 0.000001);
        }
        for (float yaw : new float[] {-360, 0, 360, 720}) {
            assertEquals(-180.0, GateNavigation.guidance(target(0, 64, -20), 0, 64, 0, yaw).relativeYaw());
        }
        assertEquals(90.0, GateNavigation.guidance(east, 0, 64, 0, -180).relativeYaw());
        assertEquals(-90.0, GateNavigation.guidance(east, 0, 64, 0, 0).relativeYaw());
    }

    @Test void horizontalDistanceAndElevationRemainSeparateAtArrivalAndWorldEdges() {
        var above = GateNavigation.guidance(target(3, 90, 4), 0, 64, 0, 0);
        assertEquals(5, above.blocks());
        assertEquals(26, above.elevation());
        var here = GateNavigation.guidance(target(0, 64, 0), 0.1, 100, 0.1, 180);
        assertEquals("Here", here.cardinal());
        assertEquals(0, here.blocks());
        assertEquals(0.0, here.relativeYaw());
        assertEquals(-36, here.elevation());
        assertNotEquals("Here", GateNavigation.guidance(target(0, 64, 0), 0.5, 64, 0, 0).cardinal());
        var worldEdge = GateNavigation.guidance(target(30_000_000, 30_000_000, 30_000_000),
                -30_000_000, -30_000_000, -30_000_000, 0);
        assertEquals(84_852_814, worldEdge.blocks());
        assertEquals(60_000_000, worldEdge.elevation());
        assertEquals("SE", worldEdge.cardinal());
    }

    @Test void aDimensionChangeOrInactiveAssignmentSuppressesGuidance() {
        var destination = target(100, 72, -250);
        for (var status : GateNavigation.Status.values()) {
            var view = new GateNavigation.View(true, status, status == GateNavigation.Status.NONE ? null : destination);
            boolean shouldGuide = status == GateNavigation.Status.REGISTERED || status == GateNavigation.Status.LAST_KNOWN;
            assertEquals(shouldGuide, GateNavigation.canGuide(view, OVERWORLD), status.name());
            assertFalse(GateNavigation.canGuide(view, "minecraft:the_nether"), status.name());
            assertFalse(GateNavigation.canGuide(new GateNavigation.View(false, view.status(), view.target()), OVERWORLD));
        }
        assertFalse(GateNavigation.canGuide(null, OVERWORLD));
        assertFalse(GateNavigation.canGuide(GateNavigation.View.empty(true), OVERWORLD));
        assertFalse(GateNavigation.canGuide(new GateNavigation.View(true, GateNavigation.Status.REGISTERED, destination), null));
    }

    @Test void incompleteAndTerminalAssignmentsCannotAccidentallyBecomeDestinations() {
        for (var status : new GateNavigation.Status[] {GateNavigation.Status.PREPARING, GateNavigation.Status.ENTERED,
                GateNavigation.Status.CLEARED, GateNavigation.Status.UNAVAILABLE}) {
            var view = new GateNavigation.View(true, status, null);
            assertFalse(GateNavigation.canGuide(view, OVERWORLD));
        }
        assertThrows(IllegalArgumentException.class,
                () -> new GateNavigation.View(true, GateNavigation.Status.REGISTERED, null));
        assertThrows(IllegalArgumentException.class,
                () -> new GateNavigation.View(true, GateNavigation.Status.LAST_KNOWN, null));
        assertThrows(IllegalArgumentException.class,
                () -> new GateNavigation.View(true, GateNavigation.Status.NONE, target(1, 2, 3)));
        assertEquals(new GateNavigation.View(false, GateNavigation.Status.NONE, null), GateNavigation.View.empty(false));
    }

    @Test void malformedCoordinatesAndDimensionsAreRejectedBeforeTheyReachTheHud() {
        for (int invalid : new int[] {30_000_001, -30_000_001, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class, () -> target(invalid, 0, 0));
            assertThrows(IllegalArgumentException.class, () -> target(0, invalid, 0));
            assertThrows(IllegalArgumentException.class, () -> target(0, 0, invalid));
        }
        for (String dimension : new String[] {"", "overworld", "Minecraft:overworld", "minecraft:",
                "minecraft:the nether", "minecraft:overworld\n", "a:" + "b".repeat(159)}) {
            assertThrows(IllegalArgumentException.class, () -> new GateNavigation.Target(GATE, dimension, 0, 0, 0));
        }
        assertDoesNotThrow(() -> new GateNavigation.Target(GATE, "a:" + "b".repeat(158), -30_000_000, 0, 30_000_000));
        assertThrows(IllegalArgumentException.class, () -> new GateNavigation.Target(GATE, null, 0, 0, 0));
        assertThrows(NullPointerException.class, () -> new GateNavigation.Target(null, OVERWORLD, 0, 0, 0));
    }

    @Test void nonFiniteClientPositionsNeverProduceAnArrow() {
        var destination = target(1, 2, 3);
        for (double invalid : new double[] {Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> GateNavigation.guidance(destination, invalid, 0, 0, 0));
            assertThrows(IllegalArgumentException.class, () -> GateNavigation.guidance(destination, 0, invalid, 0, 0));
            assertThrows(IllegalArgumentException.class, () -> GateNavigation.guidance(destination, 0, 0, invalid, 0));
        }
        for (float invalid : new float[] {Float.NaN, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class, () -> GateNavigation.guidance(destination, 0, 0, 0, invalid));
    }
}

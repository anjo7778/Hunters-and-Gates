package com.huntersandgates.families.gravity;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.families.gravity.GravityFieldMath.*;

class GravityFieldMathTest {
    @Test void axesAndNativeResistanceHaveDistinctBoundedEffects() {
        Point relative = new Point(4, 0, 0);
        assertTrue(force(relative, Axis.ATTRACT, .2, 0, 0, 3).x() < 0);
        assertTrue(force(relative, Axis.REPEL, .2, 0, 0, 3).x() > 0);
        assertEquals(new Point(0, .2, 0), force(relative, Axis.LIFT, .2, 0, 0, 3));
        assertEquals(new Point(0, -.2, 0), force(relative, Axis.SLAM, .2, 0, 0, 3));
        for (Axis axis : Axis.values()) assertEquals(Point.ZERO, force(relative, axis, .2, 1, 0, 3));
        assertEquals(.05, force(relative, Axis.REPEL, .2, .75, 0, 3).length(), 1e-12);
        assertEquals(.01, force(relative, Axis.LIFT, .2, 0, 2.99, 3).y(), 1e-12);
        assertEquals(Point.ZERO, force(relative, Axis.LIFT, .2, 0, 3, 3));
        assertEquals(0, force(new Point(2, -2, 0), Axis.ATTRACT, .2, 0, 3, 3).y());
        assertEquals(0, force(new Point(2, 2, 0), Axis.REPEL, .2, 0, 3, 3).y());
    }

    @Test void repeatedStackingAndAxisChangesNeverAccumulateRunawayVelocity() {
        Point velocity = Point.ZERO;
        for (int tick = 0; tick < 10000; tick++) {
            for (Axis axis : Axis.values()) {
                velocity = velocity(velocity, force(new Point(2, .2, -3), axis, .25, .1, 0, 3));
                assertTrue(velocity.length() <= MAX_SPEED + 1e-12);
            }
        }
        assertEquals(MAX_ACCELERATION, velocity(Point.ZERO, new Point(1000, 1000, 1000)).length(), 1e-12);
        assertEquals(MAX_SPEED, velocity(new Point(20, 0, 0), new Point(.25, 0, 0)).length(), 1e-12);
    }

    @Test void orientedAnchorsAndNearestSelectionDoNotMultiplyFields() {
        for (int index = 0; index < 3; index++) {
            Point forward = anchor(index, 3, new Point(0, 0, 1));
            Point right = anchor(index, 3, new Point(1, 0, 0));
            assertEquals(forward.z(), right.x(), 1e-12);
            assertEquals(-forward.x(), right.z(), 1e-12);
        }
        List<Point> anchors = List.of(new Point(-2, 0, 0), new Point(2, 0, 0), new Point(0, 1.5, 0));
        assertEquals(0, nearest(new Point(-1.9, 0, 0), anchors));
        assertEquals(1, nearest(new Point(1.9, 0, 0), anchors));
        assertEquals(2, nearest(Point.ZERO, anchors));
        assertEquals(0, nearest(Point.ZERO, List.of(new Point(-2, 0, 0), new Point(2, 0, 0), new Point(0, 3, 0))));
    }

    @Test void hostileConfigurationAndNonFiniteInputsFailClosed() {
        for (double malformed : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
            for (Axis axis : Axis.values()) assertEquals(Point.ZERO,
                    force(new Point(2, 1, 0), axis, .25, nativeResistance(malformed), 0, 3));
        assertEquals(0, nativeResistance(-.1));
        assertEquals(1, nativeResistance(1.1));
        assertThrows(IllegalArgumentException.class, () -> new Point(Double.NaN, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Point(0, Double.POSITIVE_INFINITY, 0));
        assertThrows(IllegalArgumentException.class, () -> force(Point.ZERO, Axis.LIFT, .251, 0, 0, 3));
        assertThrows(IllegalArgumentException.class, () -> force(Point.ZERO, Axis.LIFT, .2, -.1, 0, 3));
        assertThrows(IllegalArgumentException.class, () -> force(Point.ZERO, Axis.LIFT, .2, 0, Double.NaN, 3));
        assertThrows(IllegalArgumentException.class, () -> force(Point.ZERO, Axis.LIFT, .2, 0, 0, 4));
        assertThrows(IllegalArgumentException.class, () -> Point.ZERO.clamp(-1));
        assertThrows(IllegalArgumentException.class, () -> anchor(0, 64, Point.ZERO));
        assertThrows(IllegalArgumentException.class, () -> nearest(Point.ZERO, List.of()));
        assertTrue(force(new Point(1e200, 0, 0), Axis.ATTRACT, .2, 0, 0, 3).length() <= .25);
    }
}

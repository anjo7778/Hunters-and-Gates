package com.huntersandgates.monarch;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonarchVoidDragRulesTest {
    @Test void stationaryUnmarkedImmuneAndMalformedTargetsCannotSpend() {
        var drag = new MonarchVoidDragRules();
        var target = UUID.randomUUID();
        assertEquals(0, drag.quote(target, 1.99, .04, 0));
        assertEquals(0, drag.quote(target, 2, .0024, 0));
        assertEquals(0, drag.quote(target, 2, .04, 1));
        assertEquals(0, drag.quote(target, 2, .04, 10));
        assertEquals(0, drag.quote(null, 3, .04, 0));
        assertEquals(0, drag.quote(target, Double.NaN, .04, 0));
        assertEquals(0, drag.quote(target, 2, Double.POSITIVE_INFINITY, 0));
        assertEquals(0, drag.quote(target, 2, .04, Double.NaN));
        assertFalse(drag.commit(target, 2, .04, 1));
        assertEquals(3, drag.remaining());
    }

    @Test void resistanceReducesHorizontalBrakeAndEachTargetConsumesOnlyOnce() {
        var drag = new MonarchVoidDragRules();
        var first = UUID.randomUUID();
        assertEquals(.6, drag.quote(first, 2, .0025, 0), .000001);
        assertEquals(.3, drag.quote(first, 2, .04, .5), .000001);
        assertEquals(.6, drag.quote(first, 2, .04, -1), .000001);
        assertTrue(drag.commit(first, 2, .04, .5));
        assertFalse(drag.commit(first, 5, .04, 0));
        assertEquals(2, drag.remaining());
        assertTrue(drag.commit(UUID.randomUUID(), 2, .04, 0));
        assertTrue(drag.commit(UUID.randomUUID(), 2, .04, 0));
        assertEquals(0, drag.remaining());
        assertFalse(drag.commit(UUID.randomUUID(), 20, 10, 0));
        assertEquals(3, new MonarchVoidDragRules().remaining());
    }
}

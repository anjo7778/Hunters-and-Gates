package com.huntersandgates.city.infrastructure;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AwakeningSettlementPolicyTest {
    @Test void nativeLongRouteDistanceCannotWrapIntoLocalWalkingAdmission() {
        assertTrue(AwakeningSettlementPolicy.walkingDistance(1L));
        assertTrue(AwakeningSettlementPolicy.walkingDistance(AwakeningSettlementPolicy.MAX_WALK_DISTANCE));
        for (long distance : new long[]{-1L, 0L, AwakeningSettlementPolicy.MAX_WALK_DISTANCE + 1L,
                (1L << 32) + 1L, Long.MAX_VALUE})
            assertFalse(AwakeningSettlementPolicy.walkingDistance(distance), "Native distance " + distance);
    }
}

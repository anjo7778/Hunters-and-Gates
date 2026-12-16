package com.huntersandgates.citylife;

import com.huntersandgates.destruction.DestructionLedger.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RetailRepairReviewTest {
    private final Key hall = new Key("minecraft:overworld",5);
    private final Key desk = new Key("minecraft:overworld",6);
    private final RetailRepairReview review = new RetailRepairReview(
            Map.of("shop",Set.of(hall,desk),"diner",Set.of(hall)));

    private static Entry damage(Key cell, Status state) {
        return new Entry(11,new UUID(1,1),new UUID(2,2),cell,"minecraft:stone","minecraft:air",1,2,state);
    }

    @Test void oneShopCannotApproveTheOtherSideOfASharedEntrance() {
        var door = damage(hall,Status.DAMAGED);
        var checked = new HashSet<String>();
        assertFalse(review.allows(door,(site,e) -> site.equals("shop")));
        assertFalse(review.allows(door,(site,e) -> site.equals("diner")));
        assertTrue(review.allows(door,(site,e) -> e == door && checked.add(site)));
        assertEquals(Set.of("shop","diner"),checked);
        assertTrue(review.allows(damage(desk,Status.DAMAGED),(site,e) -> site.equals("shop")));
    }

    @Test void noCachedApprovalBetweenFundingAndPlacement() {
        var at = damage(desk,Status.DAMAGED);
        var approved = new AtomicBoolean(true);
        assertTrue(review.allows(at,(site,e) -> approved.get()));
        approved.set(false);
        assertFalse(review.allows(at,(site,e) -> approved.get()));
        assertFalse(review.allows(at,null));
        for (var s : Status.values()) if (s != Status.DAMAGED)
            assertFalse(review.allows(damage(desk,s),(site,e) -> fail("terminal or unconfirmed")));
    }

    @Test void otherCellsAndDimensionsKeepTheirExistingRepairChecks() {
        assertTrue(review.allows(damage(new Key("minecraft:the_nether",5),Status.DAMAGED),null));
        assertTrue(review.allows(damage(new Key("minecraft:overworld",8),Status.DAMAGED),null));
        assertThrows(IllegalArgumentException.class,() -> new RetailRepairReview(Map.of("shop",Set.of())));
    }
}

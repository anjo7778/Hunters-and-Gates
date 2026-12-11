package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Stable historical inventory is separate from current native job ownership. */
final class RangedNativeOwnershipTest {
    @Test void nativeShadowRouteRetainsItsOwnerWithoutErasingHistoricalInventory(){
        assertEquals(71,RangedLegacyRoutes.legacyIds().size());
        assertTrue(RangedLegacyRoutes.nativeShadowOwned("sans_dimensional_shortcut"));
        assertEquals(RangedLegacyRoutes.Destination.ARCHIVE,
                RangedLegacyRoutes.route("sans_dimensional_shortcut").orElseThrow().destination());
        assertEquals(Set.of("sans_dimensional_shortcut"),RangedLegacyRoutes.legacyIds().stream()
                .filter(RangedLegacyRoutes::nativeShadowOwned).collect(java.util.stream.Collectors.toSet()));
    }
    @Test void retiredOrUnknownRootsCannotBorrowTheNativeShadowException(){
        for(String id:java.util.List.of("sans_gaster_colossus","sans_soul_drain","sans_causality_lock",
                "sans_bone_wall","sans_osteoforge","sans_infinite_corridor")){
            assertFalse(RangedLegacyRoutes.nativeShadowOwned(id));
            assertEquals(RangedLegacyRoutes.Destination.ARCHIVE,RangedLegacyRoutes.route(id).orElseThrow().destination());
        }
        assertFalse(RangedLegacyRoutes.nativeShadowOwned(null));
        assertFalse(RangedLegacyRoutes.nativeShadowOwned("sans_dimensional_shortcut_extra"));
        assertTrue(RangedLegacyRoutes.route("sans_dimensional_shortcut_extra").isEmpty());
    }
}

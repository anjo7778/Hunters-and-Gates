package com.huntersandgates.integration.auras;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuraColorRefreshTest {
    @Test void unchangedNativeColorOrInactiveAuraNeverRequestsAnEnable() {
        var observation = new AuraColorRefresh();
        assertFalse(observation.observe("huntersgates:soul_warden", "BLUE", false));
        assertFalse(observation.observe("huntersgates:soul_warden", "BLUE", true));
        assertFalse(observation.observe("huntersgates:void", "PURPLE", false));
        assertFalse(observation.observe("huntersgates:void", "PURPLE", true));
        // The native prediction is false while an off request awaits its server acknowledgment.
        assertFalse(observation.observe("huntersgates:creation", "YELLOW", false));
        assertFalse(observation.observe("huntersgates:creation", "YELLOW", true));
    }

    @Test void effectiveNativeColorChangesRefreshOnlyAcrossTheMappedIdentityBoundary() {
        var observation = new AuraColorRefresh();
        assertFalse(observation.observe("", "BLUE", true));
        assertFalse(observation.observe("", "WHITE", true));
        assertTrue(observation.observe("huntersgates:void", "PURPLE", true));
        assertFalse(observation.observe("huntersgates:void", "PURPLE", true));
        // A native forced WHITE setting wins; changing mapped identity with that same effective color sends nothing.
        assertTrue(observation.observe("huntersgates:void", "WHITE", true));
        assertFalse(observation.observe("huntersgates:creation", "WHITE", true));
        assertTrue(observation.observe("", "BLUE", true));
        assertFalse(observation.observe("", "PURPLE", true));
    }

    @Test void newPlayerOrWorldCannotReusePreviousConnectionColor() {
        var observation = new AuraColorRefresh();
        assertFalse(observation.observe("huntersgates:void", "PURPLE", true));
        observation.reset();
        assertFalse(observation.observe("huntersgates:creation", "YELLOW", true));
        assertFalse(observation.observe("huntersgates:creation", "YELLOW", true));
    }
}

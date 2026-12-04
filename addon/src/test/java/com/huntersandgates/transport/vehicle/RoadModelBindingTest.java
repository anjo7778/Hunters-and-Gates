package com.huntersandgates.transport.vehicle;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.transport.vehicle.RoadModelBinding.*;

final class RoadModelBindingTest {
    @Test void originalSixModelsRetainTheirProvider() {
        for (String frame : new String[]{"city_car", "city_taxi", "delivery_van",
                "freight_truck", "city_bus", "ambulance"}) {
            assertEquals(Provider.AUTOMOBILITY, provider("huntersgates:" + frame));
        }
    }

    @Test void otherProvidersAndUnknownModelsDoNotBecomeRoadFrames() {
        for (String key : new String[]{"mtr:light_rail_3r_rht", "simpleplanes:plane",
                "huntersgates:unknown", "automobility:unknown", "huntersgates_mts:bad", ""}) {
            assertEquals(Provider.OTHER, provider(key));
            assertFalse(automobility(key));
        }
        assertEquals(Provider.OTHER, provider(null));
    }

    @Test void stableMtsIdsBindTheExactNativeKeyAndStayWithinSaveBounds() {
        String id = mtsModelId("fixture/pack/sedan/variant");
        assertTrue(id.length() <= 128);
        assertEquals(id, mtsModelId("fixture/pack/sedan/variant"));
        assertEquals(Provider.MTS, provider(id));
        assertFalse(automobility(id));
        assertTrue(matchesMts(id, "fixture/pack/sedan/variant"));
        assertFalse(matchesMts(id, "fixture/pack/sedan/other"));
        assertNotEquals(id, mtsModelId("fixture/pack/Sedan/variant"));
        assertFalse(matchesMts("huntersgates:city_car", "fixture/pack/sedan/variant"));
    }

    @Test void invalidNativeKeysCannotMintAProviderBinding() {
        for (String key : new String[]{"", " ", " bad", "bad ", "a\nb",
                "x".repeat(193), "\ud800"}) {
            assertThrows(IllegalArgumentException.class, () -> mtsModelId(key));
        }
        assertThrows(IllegalArgumentException.class, () -> mtsModelId(null));
    }
}

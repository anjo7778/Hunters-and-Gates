package com.huntersandgates.integration.auras;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MonarchAuraStylesTest {
    @Test void existingContributedIdentityContractUsesOnlyTheFiveReviewedNativePresets() {
        var expected = Map.of("huntersgates:soul_warden", "BLUE", "huntersgates:plague", "BLOOD",
                "huntersgates:iron_body", "WHITE", "huntersgates:creation", "YELLOW", "huntersgates:void", "PURPLE");
        assertEquals(expected, MonarchAuraStyles.mappings());
        expected.forEach((identity, palette) -> assertEquals(Optional.of(palette), MonarchAuraStyles.palette(identity)));
        assertThrows(UnsupportedOperationException.class,
                () -> MonarchAuraStyles.mappings().put("huntersgates:unearned", "RED"));
    }

    @Test void nativeVesselsFamiliesDisplayNamesAndNearMatchesNeverBecomeCustomMonarchs() {
        for (String original : new String[]{"sololeveling:ashborn", "sololeveling:antares", "sololeveling:sillad",
                "sololeveling:rakan", "sololeveling:baran", "sans", "poison", "creation", "void",
                "Monarch of Creation", "huntersgates:soul_warden_copy", "other:soul_warden",
                "huntersgates:Soul_Warden", " huntersgates:soul_warden", "huntersgates:soul_warden ", ""})
            assertTrue(MonarchAuraStyles.palette(original).isEmpty(), original);
        assertTrue(MonarchAuraStyles.palette(null).isEmpty());
    }
}

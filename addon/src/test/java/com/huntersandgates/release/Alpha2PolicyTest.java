package com.huntersandgates.release;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class Alpha2PolicyTest {
    private static final String[] SCOPED = {Alpha1Policy.AWAKENING, Alpha1Policy.MONARCHS};
    private static final String[] OTHER_JOBS = {
            "destruction", "judgment", "frost", "evolution", "plague", "iron_body", "creation", "void"
    };

    @Test void exactProfileIdentifiersRemainDistinctAndRequireExplicitSelection() {
        assertEquals("legacy", Alpha1Policy.configured("legacy"));
        assertEquals("alpha1-awakening-v1", Alpha1Policy.configured("alpha1-awakening-v1"));
        assertEquals("alpha2-age-of-monarchs-v1", Alpha1Policy.configured("alpha2-age-of-monarchs-v1"));
        assertNotEquals(Alpha1Policy.AWAKENING, Alpha1Policy.MONARCHS);
        for (Object invalid : new Object[]{null, true, 1, 1.0, new StringBuilder(Alpha1Policy.MONARCHS),
                "", "unknown", "alpha2", "alpha2-age-of-monarchs-v2", "ALPHA2-AGE-OF-MONARCHS-V1",
                " alpha2-age-of-monarchs-v1", "alpha2-age-of-monarchs-v1 ", "alpha2-age-of-monarchs-v1\n",
                " legacy", "alpha1-awakening-v1 "}) {
            assertFalse(Alpha1Policy.valid(invalid), String.valueOf(invalid));
            assertThrows(IllegalStateException.class, () -> Alpha1Policy.configured(invalid), String.valueOf(invalid));
        }
    }

    @Test void bothScopedProfilesRetainTheReducedRuntimeAndAcquisitionGuards() {
        for (String profile : SCOPED) {
            assertTrue(Alpha1Policy.reducedRuntime(profile), profile);
            assertTrue(Alpha1Policy.scopedAcquisitions(profile), profile);
        }
        for (String profile : new String[]{Alpha1Policy.LEGACY, "unknown", "", null}) {
            assertFalse(Alpha1Policy.reducedRuntime(profile), String.valueOf(profile));
            assertFalse(Alpha1Policy.scopedAcquisitions(profile), String.valueOf(profile));
        }
    }

    @Test void alpha2AddsOnlyTheExactNineNativeJobsAndAlpha1RetainsItsOriginalShadowRestriction() {
        for (String profile : SCOPED) {
            assertTrue(Alpha1Policy.permitsNewAdvancement(profile, "shadow"), profile);
            assertEquals(Alpha1Policy.MONARCHS.equals(profile),Alpha1Policy.permitsNewAdvancement(profile,"judgment"));
            for (String id : OTHER_JOBS)
                assertEquals(Alpha1Policy.MONARCHS.equals(profile),Alpha1Policy.permitsNewAdvancement(profile, id), profile + ":" + id);
            for (String id : new String[]{"sans", "authority", "god", "sololeveling:ashborn", "unknown", "", "Shadow", "shadow ", null})
                assertFalse(Alpha1Policy.permitsNewAdvancement(profile, id), profile + ":" + id);
        }
        for (String invalid : new String[]{"unknown", " alpha2-age-of-monarchs-v1", null})
            assertFalse(Alpha1Policy.permitsNewAdvancement(invalid, "shadow"));
    }

    @Test void judgmentScopeCannotStandInForAnotherIdentityOrALaterEarnedAward() {
        assertTrue(Alpha1Policy.permitsNewAdvancement(Alpha1Policy.MONARCHS,"judgment"));
        for(String id:new String[]{"Judgment"," judgment","judgment ","judgment\n","huntersgates:soul_warden",
                "sans","last_judgment","partial_authority","complete_authority","transcendence","god","divine"})
            assertFalse(Alpha1Policy.permitsNewAdvancement(Alpha1Policy.MONARCHS,id),id);
        assertFalse(Alpha1Policy.permitsNewNpcAdvancement(Alpha1Policy.MONARCHS,"judgment"));
    }

    @Test void noNewNpcJobIsOpenedByTheDevelopmentProfile() {
        for (String profile : SCOPED) {
            assertFalse(Alpha1Policy.permitsNewNpcAdvancement(profile, "shadow"), profile);
            for (String id : OTHER_JOBS) assertFalse(Alpha1Policy.permitsNewNpcAdvancement(profile, id), profile + ":" + id);
            assertFalse(Alpha1Policy.permitsNewNpcAdvancement(profile, null));
        }
        assertFalse(Alpha1Policy.permitsNewNpcAdvancement("unknown", "shadow"));
        assertFalse(Alpha1Policy.permitsNewNpcAdvancement(null, "shadow"));
    }

    @Test void legacyAdmissionAndUnmarkedWorldBehaviorStayUnchanged() {
        for (String id : OTHER_JOBS) {
            assertTrue(Alpha1Policy.permitsNewAdvancement(Alpha1Policy.LEGACY, id));
            assertTrue(Alpha1Policy.permitsNewNpcAdvancement(Alpha1Policy.LEGACY, id));
        }
        assertDoesNotThrow(() -> Alpha1Policy.requireCompatible(Alpha1Policy.LEGACY, null, false, false));
        assertDoesNotThrow(() -> Alpha1Policy.requireCompatible(Alpha1Policy.LEGACY, null, true, true));
    }

    @Test void freshDevelopmentWorldAndItsOwnMarkerCanOpen() {
        assertDoesNotThrow(() -> Alpha1Policy.requireCompatible(Alpha1Policy.MONARCHS, null, false, false));
        assertDoesNotThrow(() -> Alpha1Policy.requireCompatible(Alpha1Policy.MONARCHS, Alpha1Policy.MONARCHS, true, true));
        assertDoesNotThrow(() -> Alpha1Policy.requireCompatible(Alpha1Policy.MONARCHS, Alpha1Policy.MONARCHS, false, true));
    }

    @Test void profileChangesNeverConvertAnExistingMarker() {
        for (String saved : SCOPED) {
            for (String configured : new String[]{Alpha1Policy.LEGACY, Alpha1Policy.AWAKENING, Alpha1Policy.MONARCHS}) {
                if (saved.equals(configured)) continue;
                assertThrows(IllegalStateException.class,
                        () -> Alpha1Policy.requireCompatible(configured, saved, true, true), saved + " -> " + configured);
            }
        }
    }

    @Test void unmarkedInitializedOrOlderWorldDataCannotBeAdopted() {
        for (String profile : SCOPED) {
            assertThrows(IllegalStateException.class, () -> Alpha1Policy.requireCompatible(profile, null, true, false));
            assertThrows(IllegalStateException.class, () -> Alpha1Policy.requireCompatible(profile, null, false, true));
            assertThrows(IllegalStateException.class, () -> Alpha1Policy.requireCompatible(profile, null, true, true));
        }
    }

    @Test void unknownOrNoncanonicalMarkersAndSelectionsFailBeforeCompatibility() {
        for (String invalid : new String[]{"legacy", "alpha2-age-of-monarchs-v2", "alpha2-age-of-monarchs-v1 ",
                " alpha1-awakening-v1", "", "unknown"}) {
            assertThrows(IllegalStateException.class,
                    () -> Alpha1Policy.requireCompatible(Alpha1Policy.MONARCHS, invalid, false, false), invalid);
        }
        for (String invalid : new String[]{null, "unknown", "alpha2-age-of-monarchs-v1 ", " legacy"}) {
            assertThrows(IllegalStateException.class,
                    () -> Alpha1Policy.requireCompatible(invalid, Alpha1Policy.MONARCHS, true, true));
        }
    }
}

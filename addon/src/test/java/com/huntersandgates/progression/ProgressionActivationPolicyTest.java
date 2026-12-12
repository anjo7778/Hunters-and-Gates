package com.huntersandgates.progression;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProgressionActivationPolicyTest {
    @Test void installedWorldsRequirePersistedAdoptionRegardlessOfThePreviewSwitch() {
        assertFalse(ProgressionActivationPolicy.enabled(false,true,false));
        assertFalse(ProgressionActivationPolicy.enabled(false,true,true));
        assertTrue(ProgressionActivationPolicy.enabled(true,true,false));
        assertTrue(ProgressionActivationPolicy.enabled(true,true,true));
    }
    @Test void disposableDevelopmentFixturesRetainAnExplicitDefaultOffPreview() {
        assertFalse(ProgressionActivationPolicy.enabled(false,false,false));
        assertTrue(ProgressionActivationPolicy.enabled(false,false,true));
        assertTrue(ProgressionActivationPolicy.enabled(true,false,false));
        assertTrue(ProgressionActivationPolicy.enabled(true,false,true));
    }
}

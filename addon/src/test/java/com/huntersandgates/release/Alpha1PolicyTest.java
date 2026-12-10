package com.huntersandgates.release;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class Alpha1PolicyTest {
    @Test void freshWorldAndSameProfileReopenAreAccepted() {
        assertDoesNotThrow(() -> Alpha1Policy.requireCompatible(Alpha1Policy.AWAKENING, null, false, false));
        assertDoesNotThrow(() -> Alpha1Policy.requireCompatible(Alpha1Policy.AWAKENING, Alpha1Policy.AWAKENING, true, true));
    }
    @Test void legacyIsUnchangedWithoutOptIn() {
        assertDoesNotThrow(() -> Alpha1Policy.requireCompatible(Alpha1Policy.LEGACY, null, true, true));
        assertTrue(Alpha1Policy.permitsNewAdvancement(Alpha1Policy.LEGACY, "judgment"));
    }
    @Test void oldWorldCannotBeSilentlyConvertedEvenWithAnUninitializedLevel() {
        assertThrows(IllegalStateException.class, () -> Alpha1Policy.requireCompatible(Alpha1Policy.AWAKENING, null, true, false));
        assertThrows(IllegalStateException.class, () -> Alpha1Policy.requireCompatible(Alpha1Policy.AWAKENING, null, false, true));
    }
    @Test void unknownMarkersAndProfileChangesRefuseBeforeGameplay() {
        assertThrows(IllegalStateException.class, () -> Alpha1Policy.requireCompatible(Alpha1Policy.LEGACY, Alpha1Policy.AWAKENING, true, true));
        assertThrows(IllegalStateException.class, () -> Alpha1Policy.requireCompatible(Alpha1Policy.AWAKENING, "alpha1-awakening-v2", true, true));
        assertThrows(IllegalStateException.class, () -> Alpha1Policy.requireCompatible("unknown", null, false, false));
    }
    @Test void newAdvancementSelectionIsClosedAndShadowUsesNativeProgression() {
        assertTrue(Alpha1Policy.permitsNewAdvancement(Alpha1Policy.AWAKENING, "shadow"));
        for (String id : new String[]{"judgment", "frost", "destruction", "evolution", "plague", "iron_body", "creation", "void", "unknown", "", "Shadow"})
            assertFalse(Alpha1Policy.permitsNewAdvancement(Alpha1Policy.AWAKENING, id), id);
        assertFalse(Alpha1Policy.permitsNewAdvancement(Alpha1Policy.AWAKENING, null));
        assertFalse(Alpha1Policy.permitsNewAdvancement("unknown", "shadow"));
    }
}

package com.huntersandgates.currency;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CurrencySelectionTest {
    @Test void anUnmarkedWorldPreservesItsNativeWalletRegardlessOfInstalledMods() {
        assertEquals(CreditsLedger.Backend.LEGACY, CurrencySelection.initial(CurrencySelection.PRESERVE));
        assertEquals(CreditsLedger.Backend.LEGACY, CurrencySelection.initial("legacy"));
        var marker = new CreditsLedger(CurrencySelection.initial(CurrencySelection.PRESERVE));
        assertTrue(marker.accounts().isEmpty()); assertTrue(marker.receipts().isEmpty());
        assertTrue(marker.matches(CurrencySelection.configured("preserve", marker.backend())));
    }

    @Test void preserveRetainsEveryExistingAuthorityIncludingPreviouslySelectedCredits() {
        for (var backend : CreditsLedger.Backend.values()) {
            assertEquals(backend, CurrencySelection.configured("preserve", backend));
            var marker = new CreditsLedger(backend);
            assertTrue(marker.matches(CurrencySelection.configured("preserve", backend)));
        }
    }

    @Test void explicitNewWorldSelectionDoesNotDependOnBackendAvailability() {
        assertEquals(CreditsLedger.Backend.BUILTIN, CurrencySelection.initial("builtin"));
        assertEquals(CreditsLedger.Backend.LIGHTMANS_CURRENCY, CurrencySelection.initial("lightmanscurrency"));
        // A missing provider is handled as unavailable by runtime, never changed to legacy or builtin.
        assertEquals(CreditsLedger.Backend.LIGHTMANS_CURRENCY,
                CurrencySelection.configured("lightmanscurrency", CreditsLedger.Backend.LIGHTMANS_CURRENCY));
    }

    @Test void anExplicitConflictingConfigIsVisibleAndCannotMatchTheSavedOwner() {
        for (var original : CreditsLedger.Backend.values()) for (var changed : CreditsLedger.Backend.values()) {
            var marker = new CreditsLedger(original);
            assertEquals(changed == original, marker.matches(CurrencySelection.configured(changed.id(), original)));
            assertEquals(original, marker.backend(), "Resolving configuration never mutates or converts a saved ledger");
        }
    }

    @Test void nativeWorldCreationChoiceRequiresCompatibleServerConfiguration() {
        for (var requested : CreditsLedger.Backend.values()) {
            assertTrue(CurrencySelection.acceptsFreshSelection("preserve", requested));
            for (var configured : CreditsLedger.Backend.values())
                assertEquals(configured == requested, CurrencySelection.acceptsFreshSelection(configured.id(), requested));
        }
    }

    @Test void malformedSettingsCannotSelectLegacyByAccident() {
        assertTrue(CurrencySelection.validSetting("preserve"));
        for (var backend : CreditsLedger.Backend.values()) assertTrue(CurrencySelection.validSetting(backend.id()));
        for (String bad : new String[]{"", "automatic", "PRESERVE", "BUILTIN", " lightmanscurrency", "legacy "}) {
            assertFalse(CurrencySelection.validSetting(bad));
            assertThrows(IllegalArgumentException.class, () -> CurrencySelection.initial(bad));
            assertThrows(IllegalArgumentException.class, () -> CurrencySelection.configured(bad, CreditsLedger.Backend.LEGACY));
        }
        assertFalse(CurrencySelection.validSetting(null)); assertFalse(CurrencySelection.validSetting(0));
        assertThrows(NullPointerException.class, () -> CurrencySelection.configured("preserve", null));
    }
}

package com.huntersandgates.currency;

import com.huntersandgates.currency.client.CurrencyClientLabels;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CurrencyClientLabelsTest {
    @AfterEach void reset() { CurrencyClientLabels.reset(); }
    @Test void serverUnitAndDisconnectCannotLeakAcrossConnections() {
        CurrencyClientLabels.reset();
        assertFalse(CurrencyClientLabels.isCredits()); assertEquals("Gold", CurrencyClientLabels.unit());
        CurrencyClientLabels.acceptServerUnit(true);
        assertTrue(CurrencyClientLabels.isCredits()); assertEquals("Credits", CurrencyClientLabels.unit());
        assertEquals("Cr", CurrencyClientLabels.shortUnit());
        CurrencyClientLabels.reset();
        assertFalse(CurrencyClientLabels.isCredits()); assertEquals("Gold", CurrencyClientLabels.unit());
        assertEquals("Gold", CurrencyClientLabels.shortUnit());
    }
    @Test void eachPublicTemplateUsesTheCurrentServerUnitAtCallTime() {
        String template = "Setup: 500 Credits; upkeep: 25 Credits";
        CurrencyClientLabels.acceptServerUnit(true);
        assertEquals(template, CurrencyClientLabels.text(template));
        CurrencyClientLabels.acceptServerUnit(false);
        assertEquals("Setup: 500 Gold; upkeep: 25 Gold", CurrencyClientLabels.text(template));
        CurrencyClientLabels.acceptServerUnit(true);
        assertEquals(template, CurrencyClientLabels.text(template));
    }
    @Test void privateSystemTextAndUnrelatedWordsAreNeverRewritten() {
        String text = "Credits account; private System Gold stays separate; CreditsCounter";
        CurrencyClientLabels.acceptServerUnit(false);
        assertEquals("Gold account; private System Gold stays separate; CreditsCounter", CurrencyClientLabels.text(text));
        CurrencyClientLabels.acceptServerUnit(true);
        assertEquals(text, CurrencyClientLabels.text(text));
        assertEquals("", CurrencyClientLabels.text(null));
    }
}

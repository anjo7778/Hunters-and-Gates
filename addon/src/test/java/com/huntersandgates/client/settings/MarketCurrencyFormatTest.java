package com.huntersandgates.client.settings;

import com.huntersandgates.currency.client.CurrencyClientLabels;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MarketCurrencyFormatTest {
    @AfterEach void reset() { CurrencyClientLabels.reset(); }
    private MarketInspectionData.Entry lot(String unit) {
        return new MarketInspectionData.Entry("auction:test", "Bread", "minecraft:bread", 1, 0, 0,
                List.of("Reserve 12 " + unit + " · funded bid 16", "Closes on society day 21"), false);
    }
    @Test void legacyAndCreditsServerQuotesKeepTheirExactNumbers() {
        for (String unit : new String[]{"gold", "Gold", "Credits"}) {
            var terms = lot(unit).auction();
            assertNotNull(terms); assertEquals(12, terms.reserve());
            assertEquals(16, terms.fundedBid()); assertEquals(21, terms.closes());
        }
    }
    @Test void parsingDoesNotFreezeTheFirstConnectionsDisplayUnit() {
        CurrencyClientLabels.acceptServerUnit(false);
        assertNotNull(lot("Credits").auction());
        CurrencyClientLabels.acceptServerUnit(true);
        assertNotNull(lot("gold").auction());
        CurrencyClientLabels.reset();
        assertNotNull(lot("Credits").auction());
    }
    @Test void unknownCurrencyDoesNotInventAuctionTerms() {
        assertNull(lot("diamonds").auction());
        assertNull(lot("Gold Credits").auction());
    }
}

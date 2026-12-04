package com.huntersandgates.society.commerce;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RegionalPricePressureTest {
    @Test void allBoundedObservedBooksHaveSafeMonotonicQuotes() {
        for (int lots = 0; lots <= 512; lots++) for (int funded = 0; funded <= lots; funded++) {
            var pressure = new RegionalPricePressure(lots, funded);
            assertTrue(pressure.percent() >= 75 && pressure.percent() <= 130);
            if (funded > 0) assertTrue(pressure.percent() >= new RegionalPricePressure(lots, funded - 1).percent());
            for (long nativeValue : new long[]{1, 100, 500, RegionalPricePressure.MAX_PRICE}) {
                long quote = pressure.quote(nativeValue);
                assertTrue(quote >= 1 && quote <= RegionalPricePressure.MAX_PRICE);
                if (funded == 0) assertTrue(quote <= nativeValue);
            }
        }
        assertEquals(1000, new RegionalPricePressure(0, 0).quote(1000));
        assertEquals(1300, new RegionalPricePressure(1, 1).quote(1000));
        assertThrows(IllegalArgumentException.class, () -> new RegionalPricePressure(1, 2));
    }
}

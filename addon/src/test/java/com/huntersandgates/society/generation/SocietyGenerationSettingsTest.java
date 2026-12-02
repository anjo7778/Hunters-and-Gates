package com.huntersandgates.society.generation;

import java.util.Arrays;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;
import static com.huntersandgates.society.generation.SocietyGenerationSettings.*;

class SocietyGenerationSettingsTest {
    @Test void roundTripsEverySettingWithExtremeSeeds() {
        for (Mode mode : Mode.values()) for (Era era : Era.values())
            for (Population population : Population.values()) for (EventIntensity intensity : EventIntensity.values())
                for (int flags = 0; flags < 16; flags++)
                    for (long seed : new long[]{Long.MIN_VALUE, -1, 0, 1, Long.MAX_VALUE}) {
                        var value = new SocietyGenerationSettings(new SocietyGenerationPlan(1, mode, seed, era, population),
                                (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0, intensity, (flags & 8) != 0);
                        assertEquals(value, decode(value.encode()));
                        assertArrayEquals(value.encode(), decode(value.encode()).encode());
                    }
    }

    @Test void versionOneBinaryContractIsFrozen() {
        var value = new SocietyGenerationSettings(original(7L, 0L, Era.VETERAN, Population.LARGE),
                true, false, true, EventIntensity.LOW, true);
        assertEquals("48475347000000010000000100000000000000000103020d01",
                HexFormat.of().formatHex(value.encode()));
    }

    @Test void malformedUnknownAndFutureRecordsFailClosed() {
        byte[] valid = new SocietyGenerationSettings(original(7L, 0L, Era.VETERAN, Population.LARGE),
                true, false, true, EventIntensity.LOW, true).encode();
        assertThrows(IllegalArgumentException.class, () -> decode(null));
        for (int n = 0; n < valid.length; n++) {
            byte[] truncated = Arrays.copyOf(valid, n);
            assertThrows(IllegalArgumentException.class, () -> decode(truncated));
        }
        assertThrows(IllegalArgumentException.class, () -> decode(Arrays.copyOf(valid, valid.length + 1)));
        for (int i : new int[]{0, 7, 11, 20, 21, 22, 23, 24}) {
            byte[] malformed = valid.clone(); malformed[i] = (byte) 0xff;
            assertThrows(IllegalArgumentException.class, () -> decode(malformed));
        }
        assertArrayEquals(valid, decode(valid).encode());
    }
}

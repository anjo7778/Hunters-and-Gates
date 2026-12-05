package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientReceiptClockTest {
    @Test void nativeWorldTimeCorrectionsCannotDropAFreshSteadyEye() {
        var clock = new ClientReceiptClock();
        var receipt = clock.received();
        // The actual failed rendered receipt arrived at tick 9201, followed by
        // a native draw at tick 9200. Also cover larger corrections and wrap.
        for (long worldTick : new long[]{9201, 9200, 9180, 0, Long.MAX_VALUE, Long.MIN_VALUE}) {
            clock.advance();
            var cue = SansEyePulse.selectForSettings(null, clock.fresh(receipt, 45),
                    0xE6FF303D, SansEyeSettings.Side.LEFT,
                    (int) Math.floorMod(worldTick, 120L), 1);
            assertNotNull(cue, "A world-time correction must not discard decoded settings");
            assertTrue(cue.steady());
            assertEquals((int) Math.floorMod(worldTick, 120L), cue.age(),
                    "The existing native world phase still owns the shimmer");
            for (double partial : new double[]{0, .5, 1})
                assertTrue(SansEyePulse.opacity(cue, partial) >= .749999);
        }
    }

    @Test void missingHeartbeatsExpireAtTheOriginalBounds() {
        var clock = new ClientReceiptClock();
        var receipt = clock.received();
        for (int age = 0; age <= 81; age++) {
            assertEquals(age <= 45, clock.fresh(receipt, 45), "Steady age " + age);
            assertEquals(age <= 80, clock.fresh(receipt, 80), "Retention age " + age);
            clock.advance();
        }
        // Neither a replacement packet nor its later expiry revives the old one.
        var replacement = clock.received();
        assertTrue(clock.fresh(replacement, 45));
        assertFalse(clock.fresh(receipt, 80));
        for (int age = 0; age < 46; age++) clock.advance();
        assertFalse(clock.fresh(replacement, 45));
    }

    @Test void pauseAndRefreshKeepTheirOwnReceiptAges() {
        var clock = new ClientReceiptClock();
        var receipt = clock.received();
        for (int tick = 0; tick < 45; tick++) clock.advance();
        // Paused clients do not advance this clock, even while rendering frames.
        for (int frame = 0; frame < 1000; frame++) assertTrue(clock.fresh(receipt, 45));
        var refreshed = clock.received();
        clock.advance();
        assertFalse(clock.fresh(receipt, 45));
        assertTrue(clock.fresh(refreshed, 45));
        var cast = new SansEyePulse.Cue(SansEyePulse.Kind.BLASTER, 0xE6FF303D, 39, 40, 12);
        var withoutSteady = SansEyePulse.selectForSettings(cast, clock.fresh(receipt, 45),
                0xE6FF303D, SansEyeSettings.Side.RIGHT, 0, 1);
        assertFalse(withoutSteady.steady());
        assertEquals(cast.age(), withoutSteady.age());
        assertEquals(cast.lifetime(), withoutSteady.lifetime());
        assertEquals(cast.sourceId(), withoutSteady.sourceId());
        assertEquals(0, SansEyePulse.opacity(withoutSteady, 1),
                "Receipt freshness cannot extend the native cast lifetime");
    }

    @Test void worldAndConnectionResetCannotReuseAPriorSessionReceipt() {
        var clock = new ClientReceiptClock();
        var prior = clock.received();
        var independent = new ClientReceiptClock();
        assertFalse(independent.fresh(prior, 80));
        clock.reset();
        assertFalse(clock.fresh(prior, 80));
        var current = clock.received();
        assertTrue(clock.fresh(current, 0));
        assertFalse(clock.fresh(prior, 80), "An equal tick in a new session is not the old message");
        clock.advance();
        assertFalse(clock.fresh(current, 0));
        assertFalse(clock.fresh(null, 80));
        assertThrows(IllegalArgumentException.class, () -> clock.fresh(current, -1));
    }
}

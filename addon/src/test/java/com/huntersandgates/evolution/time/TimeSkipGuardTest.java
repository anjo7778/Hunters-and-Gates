package com.huntersandgates.evolution.time;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TimeSkipGuardTest {
    @Test void disabledOfflinePolicyDoesNotTurnAYearAwayIntoAnAward() {
        var result = TimeSkipGuard.offline(OfflineProgressionPolicy.disabled(), 365L * 24 * 60 * 60 * 1000);
        assertFalse(result.allowed()); assertEquals("offline_disabled", result.code());
    }

    @Test void everyEnabledOfflineModeRequiresAnExplicitPositiveFiniteCalendarCap() {
        for (var mode : new OfflineProgressionPolicy.Mode[]{OfflineProgressionPolicy.Mode.PASSIVE, OfflineProgressionPolicy.Mode.LIMITED, OfflineProgressionPolicy.Mode.FULL}) {
            assertThrows(IllegalArgumentException.class, () -> new OfflineProgressionPolicy(mode, null));
            assertThrows(IllegalArgumentException.class, () -> new OfflineProgressionPolicy(mode, BigDecimal.ZERO));
            assertThrows(IllegalArgumentException.class, () -> new OfflineProgressionPolicy(mode, new BigDecimal("-1")));
            assertThrows(IllegalArgumentException.class, () -> new OfflineProgressionPolicy(mode, new BigDecimal("1e999")));
            var valid = new OfflineProgressionPolicy(mode, new BigDecimal("2.50"));
            assertEquals(new BigDecimal("2.5"), valid.maximumCalendarDays());
            assertEquals("domain_adapters_pending", TimeSkipGuard.offline(valid, 1000000).code());
        }
    }

    @Test void manualRequestsRemainDeniedUntilTheirActualWorldAdaptersExist() {
        for (var activity : TimeSkipGuard.Activity.values()) {
            assertEquals("invalid_duration", TimeSkipGuard.manual(activity, 0).code());
            var result = TimeSkipGuard.manual(activity, 365L * 100 * 24000);
            assertFalse(result.allowed()); assertEquals("domain_adapters_pending", result.code());
        }
    }

    @Test void clockRollbackIsNotConvertedToPositiveOfflineProgress() {
        assertEquals("invalid_interval", TimeSkipGuard.offline(OfflineProgressionPolicy.disabled(), -1).code());
    }
}

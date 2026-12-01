package com.huntersandgates.society;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class NativePowerMigrationTest {
    @Test
    void captureConvertsRemainingDurationFromTheSourceClockOnce() {
        assertEquals(9300, NativePowerMigration.overworldDeadline(2300, 2000, 9000));
        assertEquals(0, NativePowerMigration.overworldDeadline(1999, 2000, 9000));
        assertEquals(0, NativePowerMigration.overworldDeadline(2000, 2000, 9000));
        assertEquals(300, NativePowerMigration.overworldDeadline(9300, 9000, 0));
    }

    @Test
    void captureCannotWrapOrAcceptCorruptClocks() {
        assertEquals(Long.MAX_VALUE, NativePowerMigration.overworldDeadline(Long.MAX_VALUE, 0, 500));
        assertEquals(Long.MAX_VALUE, NativePowerMigration.overworldDeadline(500, 0, Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> NativePowerMigration.overworldDeadline(-1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> NativePowerMigration.overworldDeadline(5, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> NativePowerMigration.overworldDeadline(5, 0, -1));
    }
}

package com.huntersandgates.test;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class NativeWeaponSalaryAuditTest {
    private final Object owner = new Object();
    private final Map<String, Long> economics = Map.of("salary", 2466L, "purchases", 1L);
    private final Map<String, Long> payments = Map.of("original-sale", 20L);

    private NativeWeaponSalaryAudit.Snapshot sample(long cycle, long gold) {
        return new NativeWeaponSalaryAudit.Snapshot(100 + cycle, cycle, cycle, true,
                gold, 2466, 0, owner, economics, payments);
    }

    @Test void independentlyObservedSalaryRetainsExactPrincipalAndSellerPayment() {
        var audit = new NativeWeaponSalaryAudit();
        assertTrue(audit.readyForClaim(0, 980));
        assertFalse(audit.readyForClaim(20, 980));
        assertTrue(audit.conserves(20, 980));
        assertFalse(audit.conserves(20, 3446));
        assertFalse(audit.conserves(19, 981));
        audit.observe(true, sample(8, 980));
        assertFalse(audit.conserves(20, 980));
        audit.observe(false, sample(8, 3446));
        assertEquals(2466L, audit.credits());
        assertTrue(audit.conserves(20, 3446));
        assertFalse(audit.conserves(20, 3447));
        assertFalse(audit.conserves(19, 3447));
        audit.observe(true, sample(9, 3446));
        audit.observe(false, sample(9, 3446));
        assertTrue(audit.conserves(20, 3446));
        audit.observe(true, sample(10, 3446));
        audit.observe(false, sample(10, 5912));
        assertTrue(audit.conserves(20, 5912));
        audit.observe(true, sample(10, 5912));
        assertFalse(audit.conserves(20, 5912));
    }

    @Test void unexplainedAmountsAndMissingNativeMethodBoundariesFailClosed() {
        var wrong = new NativeWeaponSalaryAudit();
        wrong.observe(true, sample(8, 980));
        wrong.observe(false, sample(8, 3445));
        assertFalse(wrong.conserves(20, 3445));
        var missing = new NativeWeaponSalaryAudit();
        missing.observe(false, sample(8, 3446));
        assertFalse(missing.conserves(20, 3446));
        var unavailable = new NativeWeaponSalaryAudit();
        unavailable.invalidate();
        assertFalse(unavailable.conserves(20, 980));
        var alteredBeforeEnter = new NativeWeaponSalaryAudit();
        alteredBeforeEnter.observe(true, sample(8, 981));
        alteredBeforeEnter.observe(false, sample(8, 3447));
        assertFalse(alteredBeforeEnter.conserves(20, 3447));
    }

    @Test void identityEscrowCycleAndEconomicChangesCannotBeTreatedAsSalary() {
        for (var invalid : java.util.List.of(
                new NativeWeaponSalaryAudit.Snapshot(108, 8, 8, true, 3446, 2466, 0, owner, economics, Map.of()),
                new NativeWeaponSalaryAudit.Snapshot(108, 8, 8, true, 3446, 2466, 0, new Object(), economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(108, 8, 8, false, 3446, 2466, 0, owner, economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(109, 8, 8, true, 3446, 2466, 0, owner, economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(108, 8, 8, true, 3446, 2466, 20, owner, economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(108, 8, 8, true, 3446, 2466, 0, owner,
                        Map.of("salary", 2466L, "purchases", 2L), payments))) {
            var audit = new NativeWeaponSalaryAudit();
            audit.observe(true, sample(8, 980));
            audit.observe(false, invalid);
            assertFalse(audit.conserves(20, 3446));
        }
    }
}

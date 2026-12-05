package com.huntersandgates.policy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PowerOwnershipTest {
    private static final UUID ID = new UUID(18, 27);
    private static final PowerHolder PLAYER = PowerHolder.player(ID);
    private static final PowerHolder NATIVE = PowerHolder.nativeHunter(ID);
    private static final PowerHolder ENTITY = PowerHolder.entityHunter(ID);

    @Test void identityKindsDoNotCollideAndLegacyUniqueConflictsRemainVisible() {
        var ledger = new PowerOwnership();
        assertTrue(ledger.observe(PLAYER, "sans"));
        assertFalse(ledger.observe(PLAYER, "sans"));
        assertTrue(ledger.uniqueAvailable(PLAYER, "sans"));
        assertFalse(ledger.uniqueAvailable(NATIVE, "sans"));
        assertTrue(ledger.observe(NATIVE, "sans"));
        assertTrue(ledger.observe(ENTITY, "sans"));
        assertEquals(3, ledger.holderCount("sans"));
        assertFalse(ledger.uniqueAvailable(PLAYER, "sans"));
        assertEquals("sans", ledger.soleFamily(PLAYER).orElseThrow());
        assertEquals(PLAYER, PowerHolder.parse(PLAYER.key()));
        assertEquals(NATIVE, PowerHolder.parse(NATIVE.key()));
    }

    @Test void explicitReassignmentReleasesOnlyThatHoldersPriorClaims() {
        var ledger = new PowerOwnership();
        ledger.observe(PLAYER, "sans");
        ledger.observe(NATIVE, "sans");
        ledger.observe(PLAYER, "future_family");
        assertTrue(ledger.soleFamily(PLAYER).isEmpty());
        assertTrue(ledger.replace(PLAYER, "lightning"));
        assertEquals(1, ledger.holderCount("sans"));
        assertEquals(0, ledger.holderCount("future_family"));
        assertEquals(1, ledger.holderCount("lightning"));
        assertFalse(ledger.replace(PLAYER, "lightning"));
        assertTrue(ledger.uniqueAvailable(NATIVE, "sans"));
    }

    @Test void provenPresenceTransferWorksAtCapacityAndRetainsConflictingMetadata() {
        var ledger = new PowerOwnership(2);
        ledger.observe(ENTITY, "sans");
        ledger.observe(ENTITY, "retired_family");
        ledger.observe(PLAYER, "lightning");
        assertFalse(ledger.transfer(ENTITY, NATIVE, "kinetic"));
        assertTrue(ledger.transfer(ENTITY, NATIVE, "sans"));
        assertFalse(ledger.hasHolder(ENTITY));
        assertEquals(java.util.Set.of("sans", "retired_family"), ledger.families(NATIVE));
        assertEquals(1, ledger.holderCount("sans"));
        assertEquals(2, ledger.snapshot().size());
        assertThrows(IllegalArgumentException.class, () -> ledger.transfer(PLAYER, NATIVE, "lightning"));
    }

    @Test void capacityFailuresAreAtomicForObserveReplaceAndTransfer() {
        var ledger = new PowerOwnership(1);
        ledger.observe(PLAYER, "sans");
        var before = ledger.snapshot();
        assertThrows(IllegalStateException.class, () -> ledger.observe(NATIVE, "lightning"));
        assertThrows(IllegalStateException.class, () -> ledger.replace(NATIVE, "lightning"));
        assertEquals(before, ledger.snapshot());
        assertTrue(ledger.replace(PLAYER, "lightning"));
        var conflict = new PowerOwnership();
        for (int i = 0; i < PowerOwnership.MAX_FAMILIES_PER_HOLDER; i++) conflict.observe(NATIVE, "family_" + i);
        conflict.observe(ENTITY, "sans");
        var conflicted = conflict.snapshot();
        assertThrows(IllegalStateException.class, () -> conflict.transfer(ENTITY, NATIVE, "sans"));
        assertEquals(conflicted, conflict.snapshot());
    }

    @Test void malformedHolderAndFamilyIdentifiersCannotMutateTheIndex() {
        var ledger = new PowerOwnership();
        assertThrows(IllegalArgumentException.class, () -> ledger.observe(PLAYER, "../../other"));
        assertThrows(NullPointerException.class, () -> ledger.observe(null, "sans"));
        assertThrows(NullPointerException.class, () -> ledger.replace(null, "sans"));
        assertThrows(NullPointerException.class, () -> ledger.transfer(null, NATIVE, "sans"));
        assertThrows(NullPointerException.class, () -> ledger.transfer(ENTITY, null, "sans"));
        assertThrows(IllegalArgumentException.class, () -> PowerHolder.parse("PLAYER:1-1-1-1-1"));
        assertThrows(IllegalArgumentException.class, () -> PowerHolder.parse("ADMIN:" + ID));
        assertTrue(ledger.snapshot().isEmpty());
    }

    @Test void failedMutationsAndExternalSnapshotsCannotChangeTheCurrentHoldingIdentity() {
        var ledger = new PowerOwnership(1); ledger.observe(NATIVE, "divine_energy");
        var identity = ledger.identity(NATIVE); var families = ledger.families(NATIVE); var snapshot = ledger.snapshot();
        assertThrows(IllegalStateException.class, () -> ledger.observe(PLAYER, "lightning"));
        assertThrows(IllegalStateException.class, () -> ledger.replace(PLAYER, "lightning"));
        assertThrows(IllegalArgumentException.class, () -> ledger.replace(NATIVE, "invalid/id"));
        assertThrows(UnsupportedOperationException.class, () -> families.add("lightning"));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.get(NATIVE).clear());
        assertSame(identity, ledger.identity(NATIVE)); assertEquals(snapshot, ledger.snapshot());
        ledger.observe(NATIVE, "lightning");
        assertNotSame(identity, ledger.identity(NATIVE));
        assertEquals(java.util.Set.of("divine_energy"), families);
        assertEquals(java.util.Set.of("divine_energy"), snapshot.get(NATIVE));
    }
}

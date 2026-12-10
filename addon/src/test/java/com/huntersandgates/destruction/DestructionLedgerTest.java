package com.huntersandgates.destruction;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.destruction.DestructionLedger.*;

/** Regression contracts for ownership, later edits and real native transfer receipts. */
final class DestructionLedgerTest {
    private static final UUID INCIDENT = new UUID(1, 1), OTHER = new UUID(1, 2), ACTOR = new UUID(2, 1);
    private static final UUID FUNDER = new UUID(3, 1), PAYMENT = new UUID(4, 1), REFUND = new UUID(4, 2);
    private static final String WALL = "{Name:\"minecraft:stone_bricks\"}", AIR = "{Name:\"minecraft:air\"}";
    private static Key key(int position) { return new Key("minecraft:overworld", position); }
    private static Entry damage(DestructionLedger ledger, UUID incident, int position) {
        Entry entry = ledger.stageDamage(incident, ACTOR, key(position), WALL, AIR, 10).orElseThrow();
        assertTrue(ledger.confirmDamage(entry.id())); return ledger.entry(entry.id()).orElseThrow();
    }
    private static DestructionLedger reload(DestructionLedger ledger) {
        byte[] snapshot = ledger.encode(); var restored = DestructionLedger.decode(snapshot);
        assertArrayEquals(snapshot, restored.encode()); return restored;
    }

    @Test void journalOwnsBeforeMutationAndFailedMutationReleasesOnlyItsUncommittedClaim() {
        var ledger = new DestructionLedger();
        assertTrue(ledger.entry(key(1)).isEmpty());
        var entry = ledger.stageDamage(INCIDENT, ACTOR, key(1), WALL, AIR, 10).orElseThrow();
        assertEquals(Status.STAGED, entry.status());
        assertTrue(ledger.stageDamage(OTHER, new UUID(6, 1), key(1), "replacement", AIR, 11).isEmpty());
        assertEquals(WALL, ledger.activeEntry(key(1)).orElseThrow().original());
        assertFalse(ledger.markRestored(entry.id()));
        assertTrue(ledger.cancelDamage(entry.id()));
        assertFalse(ledger.confirmDamage(entry.id()));
        assertTrue(ledger.entry(key(1)).isEmpty());
        var next = ledger.stageDamage(INCIDENT, ACTOR, key(1), WALL, AIR, 12).orElseThrow();
        assertTrue(next.id() > entry.id());
        assertTrue(ledger.confirmDamage(next.id()));
        assertFalse(ledger.confirmDamage(next.id()));
        assertFalse(ledger.cancelDamage(next.id()));
        assertEquals(1, reload(ledger).progress(INCIDENT).damaged());
    }

    @Test void fundingRequestsCannotOutliveCanceledUncommittedDamage() {
        var ledger = new DestructionLedger();
        var staged = ledger.stageDamage(INCIDENT, ACTOR, key(1), WALL, AIR, 10).orElseThrow();
        assertTrue(ledger.createRepairJob(INCIDENT, FUNDER).isEmpty(), "Only confirmed destruction may acquire a funded repair request");
        assertTrue(ledger.cancelDamage(staged.id()));
        assertTrue(reload(ledger).entries().isEmpty());
        assertTrue(ledger.jobs().isEmpty());
    }

    @Test void laterPlaceAndRemoveKeepsPermanentConflictEvenWhenTheWorldBecomesAirAgain() {
        var ledger = new DestructionLedger(); Entry original = damage(ledger, INCIDENT, 1);
        assertTrue(ledger.externalEdit(key(1), 20)); // Player places a new wall.
        assertFalse(ledger.externalEdit(key(1), 21)); // Player mines that new wall.
        ledger = reload(ledger);
        assertEquals(Status.CONFLICT, ledger.entry(original.id()).orElseThrow().status());
        assertTrue(ledger.activeEntry(key(1)).isEmpty());
        assertFalse(ledger.markRestored(original.id()));
        assertEquals(new Progress(0, 0, 0, 1), ledger.progress(INCIDENT));
        var newDisaster = ledger.stageDamage(OTHER, ACTOR, key(1), "new_building", AIR, 30).orElseThrow();
        assertTrue(newDisaster.id() > original.id());
        assertTrue(ledger.confirmDamage(newDisaster.id()));
        assertEquals("new_building", ledger.activeEntry(key(1)).orElseThrow().original());
        assertEquals(1, ledger.progress(INCIDENT).conflicts());
    }

    @Test void restorationIsConsumedOnceAndANewAttackGetsANewSnapshot() {
        var ledger = new DestructionLedger(); Entry first = damage(ledger, INCIDENT, 1);
        assertTrue(ledger.markRestored(first.id()));
        assertFalse(ledger.markRestored(first.id()));
        assertFalse(ledger.markConflict(first.id(), 30));
        var second = ledger.stageDamage(INCIDENT, ACTOR, key(1), "redecorated_wall", AIR, 40).orElseThrow();
        assertTrue(ledger.confirmDamage(second.id()));
        assertEquals(1, ledger.progress(INCIDENT).restored());
        assertEquals(1, ledger.progress(INCIDENT).damaged());
        assertEquals("redecorated_wall", reload(ledger).activeEntry(key(1)).orElseThrow().original());
    }

    @Test void partialDamageSurvivesReloadButCannotTransferIntoReplacementMaterials() {
        var ledger = new DestructionLedger();
        assertFalse(ledger.accumulate(key(1), WALL, 3, 10, 1));
        ledger = reload(ledger);
        assertFalse(ledger.accumulate(key(1), WALL, 3, 10, 2));
        assertEquals(6, ledger.fracture(key(1)).orElseThrow().damage());
        assertFalse(ledger.accumulate(key(1), "new_wall", 3, 10, 3));
        assertEquals(3, ledger.fracture(key(1)).orElseThrow().damage());
        assertTrue(ledger.externalEdit(key(1), 4));
        assertTrue(ledger.fracture(key(1)).isEmpty());
        assertFalse(ledger.accumulate(key(1), WALL, 6, 10, 5));
        assertTrue(ledger.accumulate(key(1), WALL, 4, 10, 6));
        assertTrue(ledger.fracture(key(1)).isEmpty());
        damage(ledger, INCIDENT, 1);
        assertFalse(ledger.accumulate(key(1), AIR, 100, 1, 11), "An active repair claim owns the cell");
    }

    @Test void oldFracturesExpireAndClockRollbackDoesNotAddDamage() {
        var ledger = new DestructionLedger();
        assertFalse(ledger.accumulate(key(1), WALL, 7, 10, 30));
        assertFalse(ledger.accumulate(key(1), WALL, 7, 10, 29));
        assertEquals(7, ledger.fracture(key(1)).orElseThrow().damage());
        assertFalse(ledger.accumulate(key(1), WALL, 5, 10, 30 + FRACTURE_MEMORY_TICKS));
        assertEquals(5, ledger.fracture(key(1)).orElseThrow().damage());
        assertEquals(0, ledger.expireFractures(30 + FRACTURE_MEMORY_TICKS * 2, 0));
        assertEquals(1, ledger.expireFractures(30 + FRACTURE_MEMORY_TICKS * 2, 1));
    }

    @Test void boundedFractureExpiryRotatesPastFreshRecordsAndReclaimsCapacity() {
        var ledger = new DestructionLedger();
        for (int i = 0; i < MAX_FRACTURES; i++)
            assertFalse(ledger.accumulate(key(i), WALL, 1, 10, i < 32 ? FRACTURE_MEMORY_TICKS : 0));
        assertFalse(ledger.accumulate(key(MAX_FRACTURES), WALL, 1, 10, FRACTURE_MEMORY_TICKS));
        assertTrue(ledger.fracture(key(MAX_FRACTURES)).isEmpty());
        var first = ledger.expireFracturesBounded(FRACTURE_MEMORY_TICKS, 32);
        assertEquals(32, first.inspected());
        assertTrue(first.expired().isEmpty(), "Fresh keys do not cause an unbounded scan for expired ones");
        var second = ledger.expireFracturesBounded(FRACTURE_MEMORY_TICKS, 32);
        assertEquals(32, second.inspected()); assertEquals(32, second.expired().size());
        assertEquals(key(32), second.expired().getFirst().key());
        assertTrue(ledger.fracture(key(0)).isPresent());
        assertFalse(ledger.accumulate(key(MAX_FRACTURES), WALL, 1, 10, FRACTURE_MEMORY_TICKS));
        assertTrue(ledger.fracture(key(MAX_FRACTURES)).isPresent());
        assertEquals(0, ledger.expireFracturesBounded(FRACTURE_MEMORY_TICKS, 0).inspected());
        assertEquals(MAX_FRACTURES - 31, reload(ledger).fractures().size());
    }

    @Test void duplicateAttackCallbacksRemainRejectedThroughSaveAndReload() {
        var ledger = new DestructionLedger(); var attack = new UUID(9, 1);
        assertTrue(ledger.acceptAttack(attack, 20));
        ledger = reload(ledger);
        assertFalse(ledger.acceptAttack(attack, 20));
        assertFalse(ledger.acceptAttack(attack, 1199));
        assertFalse(ledger.acceptAttack(new UUID(9, 2), 19));
        assertTrue(ledger.acceptAttack(attack, 20 + ATTACK_MEMORY_TICKS));
        assertFalse(reload(ledger).acceptAttack(attack, 20 + ATTACK_MEMORY_TICKS));
    }

    @Test void fullDedupWindowRejectsNewWorkInsteadOfDroppingRecentProtection() {
        var ledger = new DestructionLedger();
        for (int i = 0; i < MAX_ATTACKS; i++) assertTrue(ledger.acceptAttack(new UUID(10, i), 10));
        assertFalse(ledger.acceptAttack(new UUID(11, 1), 11));
        assertFalse(ledger.acceptAttack(new UUID(10, 0), 11));
        assertTrue(ledger.acceptAttack(new UUID(11, 1), 10 + ATTACK_MEMORY_TICKS));
        assertTrue(reload(ledger).acceptAttack(new UUID(11, 2), 11 + ATTACK_MEMORY_TICKS));
    }

    @Test void nativeFundingReceiptsCannotBeDuplicatedSpentAcrossIncidentsOrRefundedTwice() {
        var ledger = new DestructionLedger(); Entry first = damage(ledger, INCIDENT, 1), foreign = damage(ledger, OTHER, 2);
        var job = ledger.createRepairJob(INCIDENT, FUNDER).orElseThrow();
        assertEquals(job.id(), ledger.createRepairJob(INCIDENT, FUNDER).orElseThrow().id());
        assertFalse(ledger.canSpendRepair(job.id(), first.id(), 1));
        assertTrue(ledger.canRecordCredit(job.id(), PAYMENT, 5));
        assertTrue(ledger.recordCredit(job.id(), PAYMENT, 5)); // Native adapter has acknowledged payment.
        assertFalse(ledger.recordCredit(job.id(), PAYMENT, 5));
        assertFalse(ledger.canSpendRepair(job.id(), foreign.id(), 1));
        assertFalse(ledger.canSpendRepair(job.id(), first.id(), 6));
        ledger = reload(ledger);
        assertTrue(ledger.spendRepair(job.id(), first.id(), 2));
        assertFalse(ledger.spendRepair(job.id(), first.id(), 2));
        assertEquals(2, ledger.job(job.id()).orElseThrow().spent());
        assertEquals(Status.RESTORED, ledger.entry(first.id()).orElseThrow().status());
        assertFalse(ledger.canRecordRefund(job.id(), REFUND, 3), "A live job cannot race a refund");
        assertTrue(ledger.closeRepair(job.id()));
        assertFalse(ledger.recordCredit(job.id(), new UUID(4, 3), 5));
        assertFalse(ledger.canRecordRefund(job.id(), REFUND, 4));
        assertTrue(ledger.recordRefund(job.id(), REFUND, 3));
        assertFalse(ledger.recordRefund(job.id(), REFUND, 3));
        assertEquals(0, reload(ledger).job(job.id()).orElseThrow().available());
    }

    @Test void fundingCannotMakeConflictedCellsRestorable() {
        var ledger = new DestructionLedger(); Entry entry = damage(ledger, INCIDENT, 1);
        var job = ledger.createRepairJob(INCIDENT, FUNDER).orElseThrow();
        assertTrue(ledger.recordCredit(job.id(), PAYMENT, 20));
        assertTrue(ledger.externalEdit(key(1), 12));
        assertFalse(ledger.canSpendRepair(job.id(), entry.id(), 1));
        assertFalse(ledger.spendRepair(job.id(), entry.id(), 1));
        assertEquals(20, ledger.job(job.id()).orElseThrow().available());
        assertFalse(ledger.acknowledgeIncident(INCIDENT), "Unsettled native funds must stay recoverable");
        assertTrue(ledger.closeRepair(job.id()));
        assertFalse(ledger.acknowledgeIncident(INCIDENT));
        assertTrue(ledger.recordRefund(job.id(), REFUND, 20));
        assertTrue(ledger.acknowledgeIncident(INCIDENT));
        assertTrue(ledger.jobs().isEmpty()); assertTrue(ledger.entries().isEmpty());
        assertFalse(ledger.hasReceipt(PAYMENT));
        reload(ledger);
    }

    @Test void repairCursorAndStableRequestIdentitySurviveReplay() {
        var ledger = new DestructionLedger(); Entry first = damage(ledger, INCIDENT, 1), second = damage(ledger, INCIDENT, 2);
        Entry foreign = damage(ledger, OTHER, 3);
        var beforeRequest = reload(ledger);
        var job = ledger.createRepairJob(INCIDENT, FUNDER).orElseThrow();
        assertEquals(job.id(), beforeRequest.createRepairJob(INCIDENT, FUNDER).orElseThrow().id());
        assertTrue(ledger.advanceRepairCursor(job.id(), second.id()));
        assertFalse(ledger.advanceRepairCursor(job.id(), foreign.id()));
        assertEquals(second.id(), reload(ledger).job(job.id()).orElseThrow().cursor());
        assertTrue(ledger.advanceRepairCursor(job.id(), first.id()), "A loaded-region scan may wrap fairly");
        assertTrue(ledger.closeRepair(job.id()));
        assertFalse(ledger.advanceRepairCursor(job.id(), 0));
        var newRequest = ledger.createRepairJob(INCIDENT, FUNDER).orElseThrow();
        assertNotEquals(job.id(), newRequest.id());
    }

    @Test void freshDamageInACompletedIncidentCreatesANewFunderJobAfterReload() {
        var ledger = new DestructionLedger(); Entry first = damage(ledger, INCIDENT, 1);
        var oldJob = ledger.createRepairJob(INCIDENT, FUNDER).orElseThrow();
        assertTrue(ledger.recordCredit(oldJob.id(), PAYMENT, 1));
        assertTrue(ledger.spendRepair(oldJob.id(), first.id(), 1));
        assertTrue(ledger.closeRepair(oldJob.id()));
        assertTrue(ledger.createRepairJob(INCIDENT, FUNDER).isEmpty());
        ledger = reload(ledger);
        damage(ledger, INCIDENT, 1);
        var newJob = ledger.createRepairJob(INCIDENT, FUNDER).orElseThrow();
        assertNotEquals(oldJob.id(), newJob.id());
        assertFalse(newJob.closed());
        assertEquals(0, newJob.available());
        assertEquals(newJob.id(), reload(ledger).createRepairJob(INCIDENT, FUNDER).orElseThrow().id());
    }

    @Test void changingWorldModePreservesExistingDamageAndRepairWork() {
        var ledger = new DestructionLedger(); Entry entry = damage(ledger, INCIDENT, 1);
        var job = ledger.createRepairJob(INCIDENT, FUNDER).orElseThrow();
        ledger.policy(ledger.policy().withMode(DestructionPolicy.Mode.REALISTIC));
        ledger.policy(ledger.policy().withMode(DestructionPolicy.Mode.OFF));
        ledger = reload(ledger);
        assertEquals(Status.DAMAGED, ledger.entry(entry.id()).orElseThrow().status());
        assertTrue(ledger.job(job.id()).isPresent());
        assertEquals(DestructionPolicy.Mode.OFF, ledger.policy().mode());
    }

    @Test void entryAndPayloadCapsRejectBeforeUnsaveableMutationIsAdmitted() {
        var ledger = new DestructionLedger();
        for (int i = 0; i < MAX_ENTRIES; i++) damage(ledger, INCIDENT, i);
        assertTrue(ledger.stageDamage(INCIDENT, ACTOR, key(MAX_ENTRIES), WALL, AIR, 10).isEmpty());
        assertEquals(MAX_ENTRIES, reload(ledger).entries().size());
        var large = new DestructionLedger(); String before = "a".repeat(MAX_STRING_BYTES), after = "b".repeat(MAX_STRING_BYTES);
        int admitted = 0;
        while (admitted < MAX_ENTRIES && large.stageDamage(INCIDENT, ACTOR, key(admitted), before, after, 0).isPresent()) admitted++;
        assertTrue(admitted > 0 && admitted < MAX_ENTRIES);
        assertTrue(large.encode().length <= MAX_BYTES);
        assertEquals(admitted, reload(large).entries().size());
    }

    @Test void allAdmittedEntriesCanBePaidWithoutReceiptCapacityDeadlock() {
        var ledger = new DestructionLedger();
        for (int i = 0; i < MAX_ENTRIES; i++) damage(ledger, INCIDENT, i);
        var primary = ledger.createRepairJob(INCIDENT, FUNDER).orElseThrow();
        for (int i = 0; i < MAX_JOBS - 1; i++) {
            var failed = ledger.createRepairJob(INCIDENT, new UUID(31, i)).orElseThrow();
            assertTrue(ledger.recordCredit(failed.id(), new UUID(32, i), 1));
            assertTrue(ledger.closeRepair(failed.id()));
            assertTrue(ledger.recordRefund(failed.id(), new UUID(33, i), 1));
        }
        for (Entry entry : ledger.entries()) {
            assertTrue(ledger.recordCredit(primary.id(), new UUID(34, entry.id()), 1));
            assertTrue(ledger.spendRepair(primary.id(), entry.id(), 1));
        }
        assertEquals(MAX_ENTRIES, ledger.progress(INCIDENT).restored());
        assertEquals(0, ledger.progress(INCIDENT).pending());
        assertEquals(MAX_ENTRIES, ledger.job(primary.id()).orElseThrow().spent());
        assertTrue(ledger.closeRepair(primary.id()));
        ledger = reload(ledger);
        assertTrue(ledger.acknowledgeIncident(INCIDENT));
        assertTrue(ledger.entries().isEmpty()); assertTrue(ledger.jobs().isEmpty());
        reload(ledger);
    }

    @Test void damageByteLimitPreservesSpaceForEveryRepairReceipt() {
        var ledger = new DestructionLedger();
        String before = "a".repeat(MAX_STRING_BYTES), after = "b".repeat(MAX_STRING_BYTES);
        int admitted = 0;
        while (admitted < MAX_ENTRIES) {
            var entry = ledger.stageDamage(INCIDENT, ACTOR, key(admitted), before, after, 0);
            if (entry.isEmpty()) break;
            assertTrue(ledger.confirmDamage(entry.orElseThrow().id())); admitted++;
        }
        assertTrue(admitted > 0 && admitted < MAX_ENTRIES);
        var job = ledger.createRepairJob(INCIDENT, FUNDER).orElseThrow();
        for (Entry entry : ledger.entries()) {
            assertTrue(ledger.recordCredit(job.id(), new UUID(35, entry.id()), 1));
            assertTrue(ledger.spendRepair(job.id(), entry.id(), 1));
        }
        assertEquals(admitted, ledger.progress(INCIDENT).restored());
        assertEquals(0, ledger.progress(INCIDENT).pending());
        assertTrue(ledger.encode().length <= MAX_BYTES);
        assertEquals(admitted, reload(ledger).progress(INCIDENT).restored());
    }

    @Test void exhaustingPaymentReceiptsLeavesRoomToRefundEveryUnspentJob() {
        var ledger = new DestructionLedger(); damage(ledger, INCIDENT, 1);
        var first = ledger.createRepairJob(INCIDENT, FUNDER).orElseThrow();
        var second = ledger.createRepairJob(INCIDENT, new UUID(36, 1)).orElseThrow();
        assertTrue(ledger.recordCredit(second.id(), new UUID(37, 0), 1));
        int credits = 0;
        while (credits < MAX_RECEIPTS && ledger.canRecordCredit(first.id(), new UUID(38, credits), 1)) {
            assertTrue(ledger.recordCredit(first.id(), new UUID(38, credits), 1)); credits++;
        }
        assertEquals(MAX_RECEIPTS - 3, credits);
        assertFalse(ledger.canRecordCredit(first.id(), new UUID(38, credits), 1));
        assertTrue(ledger.closeRepair(first.id())); assertTrue(ledger.closeRepair(second.id()));
        ledger = reload(ledger);
        assertFalse(ledger.canRecordRefund(first.id(), new UUID(39, 1), 1), "A partial refund cannot consume the final full-refund slot");
        assertTrue(ledger.recordRefund(first.id(), new UUID(39, 1), credits));
        assertTrue(ledger.recordRefund(second.id(), new UUID(39, 2), 1));
        assertEquals(0, reload(ledger).job(first.id()).orElseThrow().available());
        assertEquals(0, ledger.job(second.id()).orElseThrow().available());
    }

    @Test void acknowledgingOneIncidentCannotEraseAnotherIncidentsLatestCell() {
        var ledger = new DestructionLedger(); Entry old = damage(ledger, INCIDENT, 1);
        assertFalse(ledger.acknowledgeIncident(INCIDENT));
        ledger.markRestored(old.id());
        Entry next = damage(ledger, OTHER, 1);
        assertTrue(ledger.acknowledgeIncident(INCIDENT));
        assertEquals(next.id(), ledger.activeEntry(key(1)).orElseThrow().id());
        reload(ledger);
    }

    @Test void codecRejectsUnknownSchemaTrailingDataTruncationAndInvalidPolicyWithoutRepairingPayload() {
        var ledger = new DestructionLedger(); damage(ledger, INCIDENT, 1); byte[] original = ledger.encode();
        byte[] future = original.clone(); ByteBuffer.wrap(future).putInt(4, SCHEMA + 1);
        assertThrows(IllegalArgumentException.class, () -> decode(future));
        assertThrows(IllegalArgumentException.class, () -> decode(Arrays.copyOf(original, original.length - 1)));
        assertThrows(IllegalArgumentException.class, () -> decode(Arrays.copyOf(original, original.length + 1)));
        byte[] badMode = original.clone(); badMode[32] = 99;
        assertThrows(IllegalArgumentException.class, () -> decode(badMode));
        byte[] badBoolean = original.clone(); badBoolean[33] = 2;
        assertThrows(IllegalArgumentException.class, () -> decode(badBoolean));
        byte[] negativeEntries = original.clone(); ByteBuffer.wrap(negativeEntries).putInt(54, -1);
        assertThrows(IllegalArgumentException.class, () -> decode(negativeEntries));
        assertArrayEquals(original, ledger.encode());
    }

    @Test void invalidStatesDamageAndDimensionsCannotEnterTheLedger() {
        var ledger = new DestructionLedger();
        assertThrows(IllegalArgumentException.class, () -> new Key("Overworld", 1));
        assertThrows(IllegalArgumentException.class, () -> ledger.stageDamage(INCIDENT, ACTOR, key(1), WALL, WALL, 1));
        assertThrows(IllegalArgumentException.class, () -> ledger.stageDamage(INCIDENT, ACTOR, key(1), "\ud800", AIR, 1));
        assertThrows(IllegalArgumentException.class, () -> ledger.stageDamage(INCIDENT, ACTOR, key(1), " ", AIR, 1));
        assertThrows(IllegalArgumentException.class, () -> ledger.accumulate(key(1), WALL, Double.NaN, 10, 1));
        assertThrows(IllegalArgumentException.class, () -> ledger.accumulate(key(1), WALL, 2, Double.POSITIVE_INFINITY, 1));
        assertThrows(IllegalArgumentException.class, () -> ledger.accumulate(key(1), WALL, 2, 10, -1));
        assertTrue(ledger.entries().isEmpty()); assertTrue(ledger.fractures().isEmpty());
    }
}

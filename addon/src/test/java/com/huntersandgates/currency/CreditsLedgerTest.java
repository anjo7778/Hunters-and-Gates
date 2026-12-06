package com.huntersandgates.currency;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CreditsLedgerTest {
    private static final UUID OWNER = UUID.fromString("64c5751b-f2ee-485d-b5bd-9451ad22f388");
    private static final UUID OTHER = UUID.fromString("c69db025-70c5-4e0d-b65c-d18606d27253");
    private CreditsLedger ledger() { return new CreditsLedger(CreditsLedger.Backend.BUILTIN); }
    private CreditsLedger.Receipt receipt(boolean paid) {
        return new CreditsLedger.Receipt("guild_disband:" + OWNER, OWNER, 50, "Native treasury", paid);
    }
    @Test void newOwnersHaveZeroWithoutReadSideEffects() {
        var ledger = ledger();
        assertEquals(0, ledger.balance(OWNER)); assertTrue(ledger.accounts().isEmpty()); assertEquals(0, ledger.revision());
        assertTrue(ledger.add(OWNER, 0)); assertTrue(ledger.spend(OWNER, 0));
        assertTrue(ledger.accounts().isEmpty()); assertEquals(0, ledger.revision());
    }
    @Test void invalidAmountsNeverChangeFundsOrRevision() {
        var ledger = ledger(); assertTrue(ledger.add(OWNER, 37)); long revision = ledger.revision();
        for (long amount : new long[]{-1, Long.MIN_VALUE, Long.MAX_VALUE, CreditsLedger.MAX_BALANCE + 1}) {
            assertFalse(ledger.add(OWNER, amount)); assertFalse(ledger.spend(OWNER, amount));
            assertFalse(ledger.canAdd(OWNER, amount)); assertFalse(ledger.canSpend(OWNER, amount));
        }
        assertEquals(37, ledger.balance(OWNER)); assertEquals(revision, ledger.revision());
    }
    @Test void exactCapAndInsufficientFundsAreCheckedBeforeMutation() {
        var ledger = ledger(); assertTrue(ledger.add(OWNER, CreditsLedger.MAX_BALANCE));
        assertFalse(ledger.add(OWNER, 1)); assertFalse(ledger.spend(OTHER, 1));
        assertEquals(CreditsLedger.MAX_BALANCE, ledger.balance(OWNER)); assertEquals(0, ledger.balance(OTHER));
        assertTrue(ledger.spend(OWNER, CreditsLedger.MAX_BALANCE)); assertEquals(0, ledger.balance(OWNER));
        assertFalse(ledger.spend(OWNER, 1)); assertTrue(ledger.add(OWNER, 1));
    }
    @Test void identitySurvivesRestoreAndCallerCannotModifySnapshot() {
        var ledger = ledger(); ledger.add(OWNER, 97); ledger.add(OTHER, 23); ledger.spend(OWNER, 8);
        var restored = CreditsLedger.restore(ledger.backend(), ledger.revision(), ledger.accounts(), ledger.receipts());
        assertEquals(89, restored.balance(UUID.fromString(OWNER.toString())));
        assertEquals(23, restored.balance(OTHER)); assertEquals(ledger.revision(), restored.revision());
        assertThrows(UnsupportedOperationException.class, () -> restored.accounts().put(OWNER, 1L));
    }
    @Test void backendSelectionNeverChangesOrMirrorsExternalFunds() {
        var external = new CreditsLedger(CreditsLedger.Backend.LIGHTMANS_CURRENCY);
        assertTrue(external.matches(CreditsLedger.Backend.LIGHTMANS_CURRENCY));
        assertFalse(external.matches(CreditsLedger.Backend.BUILTIN));
        assertFalse(external.add(OWNER, 1)); assertFalse(external.spend(OWNER, 0)); assertTrue(external.accounts().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> CreditsLedger.restore(external.backend(), 0, Map.of(OWNER, 1L), List.of()));
        assertThrows(IllegalArgumentException.class, () -> CreditsLedger.Backend.parse("automatic"));
        assertThrows(IllegalArgumentException.class, () -> CreditsLedger.Backend.parse("BUILTIN"));
    }
    @Test void legacyMarkerCannotCreateBalancesOrCreditsLiabilities() {
        var legacy = new CreditsLedger(CreditsLedger.Backend.LEGACY);
        assertTrue(legacy.matches(CreditsLedger.Backend.LEGACY));
        assertFalse(legacy.matches(CreditsLedger.Backend.BUILTIN));
        assertFalse(legacy.canAdd(OWNER, 10)); assertFalse(legacy.add(OWNER, 10));
        assertFalse(legacy.canSpend(OWNER, 0)); assertFalse(legacy.spend(OWNER, 0));
        assertFalse(legacy.canRecord(receipt(false))); assertFalse(legacy.record(receipt(false)));
        assertFalse(legacy.canSettleReceipt());
        assertTrue(legacy.accounts().isEmpty()); assertTrue(legacy.receipts().isEmpty());
        assertEquals(0, legacy.revision());
        var restored = CreditsLedger.restore(legacy.backend(), legacy.revision(), legacy.accounts(), legacy.receipts());
        assertEquals(CreditsLedger.Backend.LEGACY, restored.backend());
        assertThrows(IllegalArgumentException.class, () -> CreditsLedger.restore(legacy.backend(), 0, Map.of(OWNER, 1L), List.of()));
        assertThrows(IllegalArgumentException.class, () -> CreditsLedger.restore(legacy.backend(), 0, Map.of(), List.of(receipt(false))));
        assertThrows(IllegalArgumentException.class, () -> CreditsLedger.restore(legacy.backend(), 1, Map.of(), List.of()));
    }
    @Test void rejectedNativePayoutRemainsOwnedPendingAndReplayCannotMintIt() {
        var ledger = ledger(); var pending = receipt(false);
        assertTrue(ledger.record(pending)); assertEquals(List.of(pending), ledger.pending(OWNER));
        assertTrue(ledger.pending(OTHER).isEmpty()); assertEquals(0, ledger.balance(OWNER));
        var restored = CreditsLedger.restore(ledger.backend(), ledger.revision(), ledger.accounts(), ledger.receipts());
        assertFalse(restored.record(pending)); assertTrue(restored.markPaid(pending.id()));
        assertFalse(restored.markPaid(pending.id())); assertFalse(restored.record(pending));
        assertTrue(restored.pending(OWNER).isEmpty()); assertTrue(restored.receipt(pending.id()).paid());
        assertEquals(0, restored.balance(OWNER), "A receipt is never a second spendable balance");
    }
    @Test void corruptRestoresRejectBalancesDuplicateReceiptsAndFutureRevisionOverflow() {
        assertThrows(IllegalArgumentException.class, () -> CreditsLedger.restore(CreditsLedger.Backend.BUILTIN, 0, Map.of(OWNER, -1L), List.of()));
        assertThrows(IllegalArgumentException.class, () -> CreditsLedger.restore(CreditsLedger.Backend.BUILTIN, 0, Map.of(OWNER, CreditsLedger.MAX_BALANCE + 1), List.of()));
        assertThrows(IllegalArgumentException.class, () -> CreditsLedger.restore(CreditsLedger.Backend.BUILTIN, -1, Map.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> CreditsLedger.restore(CreditsLedger.Backend.BUILTIN, 0, Map.of(), List.of(receipt(false), receipt(false))));
        var exhausted = CreditsLedger.restore(CreditsLedger.Backend.BUILTIN, Long.MAX_VALUE, Map.of(OWNER, 3L), List.of());
        assertFalse(exhausted.add(OWNER, 1)); assertFalse(exhausted.spend(OWNER, 1)); assertFalse(exhausted.record(receipt(false)));
        assertEquals(3, exhausted.balance(OWNER));
    }
    @Test void existingPaidReceiptsStayTombstonedAcrossReload() {
        var ledger = ledger(); assertTrue(ledger.record(receipt(true)));
        var restored = CreditsLedger.restore(ledger.backend(), ledger.revision(), ledger.accounts(), ledger.receipts());
        assertFalse(restored.canRecord(receipt(false))); assertFalse(restored.record(receipt(false)));
        assertTrue(restored.pending(OWNER).isEmpty()); assertEquals(0, restored.balance(OWNER));
    }
    @Test void nativeSettlementReservesEveryRevisionBeforeCreditingMoney() {
        var oneLeft = CreditsLedger.restore(CreditsLedger.Backend.BUILTIN, Long.MAX_VALUE - 1, Map.of(OWNER, 3L), List.of());
        assertTrue(oneLeft.canAdd(OWNER, 50)); assertTrue(oneLeft.canRecord(receipt(false)));
        assertFalse(oneLeft.canSettleReceipt(), "Individually valid operations cannot consume the same last revision twice");
        assertTrue(oneLeft.record(receipt(false)), "A rejected committed payout can still retain the final pending receipt");
        assertEquals(3, oneLeft.balance(OWNER)); assertFalse(oneLeft.canSettleReceipt());
        assertEquals(List.of(receipt(false)), oneLeft.pending(OWNER));
        var twoLeft = CreditsLedger.restore(CreditsLedger.Backend.BUILTIN, Long.MAX_VALUE - 2, Map.of(OWNER, 3L), List.of());
        assertTrue(twoLeft.canSettleReceipt()); assertTrue(twoLeft.add(OWNER, 50)); assertTrue(twoLeft.record(receipt(true)));
        assertEquals(53, twoLeft.balance(OWNER)); assertEquals(Long.MAX_VALUE, twoLeft.revision());
        var external = CreditsLedger.restore(CreditsLedger.Backend.LIGHTMANS_CURRENCY, Long.MAX_VALUE - 1, Map.of(), List.of());
        assertTrue(external.canSettleReceipt(), "The external bank owns its own credit; the marker ledger needs one receipt revision");
        assertTrue(external.record(receipt(true))); assertTrue(external.accounts().isEmpty());
    }
}

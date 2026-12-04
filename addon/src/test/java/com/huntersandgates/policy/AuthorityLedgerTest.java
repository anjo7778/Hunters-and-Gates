package com.huntersandgates.policy;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.AuthorityLedger.*;
import static org.junit.jupiter.api.Assertions.*;

final class AuthorityLedgerTest {
    private final Key owner = new Key(PowerHolder.nativeHunter(UUID.randomUUID()), "gravity");
    private static Source source(long tick) { return new Source(UUID.randomUUID(), "native_boss_room", "original_marker", tick); }

    @Test void nativeInstanceAndOriginalDropCanIssueOnlyOneAuthenticFragment() {
        var ledger = new AuthorityLedger(); var source = source(10); var drop = UUID.randomUUID();
        var issued = ledger.discover(owner, source, drop).orElseThrow();
        assertEquals(Custody.GROUND, issued.custody());
        assertTrue(ledger.discover(owner, source, UUID.randomUUID()).isEmpty());
        assertTrue(ledger.discover(new Key(PowerHolder.nativeHunter(UUID.randomUUID()), "time"),
                new Source(source.instance(), "changed_room", "changed_marker", 20), UUID.randomUUID()).isEmpty());
        assertTrue(ledger.discover(owner, source(11), drop).isEmpty());
        assertEquals(1, ledger.fragments().size()); assertFalse(ledger.sourceAvailable(source.instance()));
        assertThrows(UnsupportedOperationException.class, () -> ledger.fragments().clear());
    }

    @Test void possessionAndAttunementDoNotGrantAuthorityOrPermitReplay() {
        var ledger = new AuthorityLedger(); var ground = ledger.discover(owner, source(10), UUID.randomUUID()).orElseThrow();
        assertTrue(ledger.attune(ground, 20, true).isEmpty(), "A ground item is not custody");
        var stored = ledger.store(ground).orElseThrow();
        assertTrue(ledger.store(ground).isEmpty(), "The original pickup callback cannot be replayed");
        var attuned = ledger.attune(stored, 20, false).orElseThrow();
        assertEquals(Stage.NONE, attuned.stage());
        assertEquals(Custody.CONSUMED, ledger.fragment(ground.identity()).orElseThrow().custody());
        assertTrue(ledger.attune(stored, 21, true).isEmpty(), "A copied original cannot pay twice");
        assertTrue(ledger.certify(attuned, Stage.PARTIAL, 20).isEmpty(), "Certification must follow attunement");
        var earned = ledger.certify(attuned, Stage.PARTIAL, 21).orElseThrow();
        assertEquals(Stage.PARTIAL, earned.stage());
        assertTrue(ledger.certify(attuned, Stage.PARTIAL, 22).isEmpty(), "A stale certification cannot replace its committed result");
    }

    @Test void completeNeedsLaterDistinctSourceExplicitPermissionAndLaterCertification() {
        var ledger = new AuthorityLedger();
        var first = ledger.store(ledger.discover(owner, source(10), UUID.randomUUID()).orElseThrow()).orElseThrow();
        var pending = ledger.attune(first, 20, false).orElseThrow();
        var second = ledger.store(ledger.discover(owner, source(21), UUID.randomUUID()).orElseThrow()).orElseThrow();
        assertTrue(ledger.attune(second, 22, true).isEmpty(), "Partial must actually be earned first");
        var partial = ledger.certify(pending, Stage.PARTIAL, 23).orElseThrow();
        assertTrue(ledger.attune(second, 24, false).isEmpty());
        assertEquals(Custody.STORED, ledger.fragment(second.identity()).orElseThrow().custody(), "Denied Complete permission preserves the real item");
        assertTrue(ledger.attune(second, 23, true).isEmpty(), "The later route cannot use an earlier moment");
        var fullPending = ledger.attune(second, 24, true).orElseThrow();
        assertEquals(Stage.PARTIAL, fullPending.stage());
        assertEquals(partial.partial(), fullPending.partial());
        assertTrue(ledger.certify(fullPending, Stage.COMPLETE, 24).isEmpty());
        var full = ledger.certify(fullPending, Stage.COMPLETE, 25).orElseThrow();
        assertEquals(Stage.COMPLETE, full.stage());
        var third = ledger.store(ledger.discover(owner, source(26), UUID.randomUUID()).orElseThrow()).orElseThrow();
        assertTrue(ledger.attune(third, 27, true).isEmpty());
        assertEquals(Custody.STORED, ledger.fragment(third.identity()).orElseThrow().custody());
    }

    @Test void authenticProvenanceAndGrantHistorySurviveModelRestoration() {
        var ledger = new AuthorityLedger();
        var original = ledger.store(ledger.discover(owner, source(1), UUID.randomUUID()).orElseThrow()).orElseThrow();
        var pending = ledger.attune(original, 2, false).orElseThrow(); ledger.certify(pending, Stage.PARTIAL, 3).orElseThrow();
        var restored = new AuthorityLedger(ledger.fragments().values(), ledger.grants().values());
        assertEquals(ledger.fragments(), restored.fragments()); assertEquals(ledger.grants(), restored.grants());
        assertFalse(restored.sourceAvailable(original.source().instance()));
        assertTrue(restored.store(original).isEmpty());
    }

    @Test void forgedCrossReferencesAndOrphanConsumptionAreRejectedBeforeRestore() {
        var ledger = new AuthorityLedger(); var ground = ledger.discover(owner, source(10), UUID.randomUUID()).orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> new AuthorityLedger(List.of(ground),
                List.of(new Grant(owner, new Attunement(ground.identity(), 11, 12), null))));
        var stored = ledger.store(ground).orElseThrow(); var pending = ledger.attune(stored, 11, false).orElseThrow();
        var consumed = ledger.fragment(ground.identity()).orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> new AuthorityLedger(List.of(consumed), List.of()));
        var impostor = new Key(PowerHolder.nativeHunter(UUID.randomUUID()), owner.family());
        assertThrows(IllegalArgumentException.class, () -> new AuthorityLedger(List.of(consumed),
                List.of(new Grant(impostor, pending.partial(), null))));
        assertThrows(IllegalArgumentException.class, () -> new AuthorityLedger(List.of(consumed),
                List.of(new Grant(owner, new Attunement(consumed.identity(), 9, -1), null))));
    }

    @Test void playerOrReplaceableEntityCannotMasqueradeAsNativeHunterOwner() {
        assertThrows(IllegalArgumentException.class, () -> new Key(PowerHolder.player(owner.holder().id()), owner.family()));
        assertThrows(IllegalArgumentException.class, () -> new Key(PowerHolder.entityHunter(owner.holder().id()), owner.family()));
        assertThrows(IllegalArgumentException.class, () -> new Attunement(UUID.randomUUID(), 5, 5));
    }
}

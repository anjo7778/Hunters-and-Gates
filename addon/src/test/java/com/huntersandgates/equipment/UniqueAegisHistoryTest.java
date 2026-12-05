package com.huntersandgates.equipment;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.equipment.UniqueAegisHistory.*;
import static org.junit.jupiter.api.Assertions.*;

class UniqueAegisHistoryTest {
    private static UUID id(long value) { return new UUID(0x1234, value); }
    private static final Actor A = new Actor(ActorKind.PLAYER, id(1));
    private static final Actor B = new Actor(ActorKind.PLAYER, id(2));
    private static final UUID ITEM = id(10), INSTANCE = id(11), ADOPTION = id(12);
    private static Mark mark(Actor owner, long revision) { return new Mark(ITEM, owner.id(), id(100 + revision), revision, 500); }
    private static Baseline baseline(Mark mark) { return new Baseline(Stage.RELIC, ITEM, mark.owner(), mark.token(), mark.revision(), mark.readyAt(), INSTANCE); }
    private static State adopted() { return State.adopt(ADOPTION, 42, 10, 20, 200, baseline(mark(A, 0))); }
    private static Observation handoff(long revision, long cycle, long tick) {
        var from = revision % 2 == 1 ? A : B; var to = revision % 2 == 1 ? B : A;
        return new Observation(Kind.PLAYER_HANDOFF, ITEM, from, to, mark(from, revision - 1), mark(to, revision), List.of(), 0, INSTANCE, cycle, tick, 0);
    }
    private static CompoundTag write(State state) { return (CompoundTag) UniqueAegisHistory.write(new Snapshot(state, null)); }
    private static CompoundTag save(UniqueAegisLedger ledger) { return ledger.save(new CompoundTag(), null); }
    private static UniqueAegisLedger ledger() {
        var ledger = new UniqueAegisLedger();
        var discovery = ledger.discover(A.id(), INSTANCE, "native:boss", "native_marker").orElseThrow();
        ledger.issue(A.id(), discovery).orElseThrow(); return ledger;
    }
    private static UniqueAegisLedger adoptedLedger() {
        var ledger = ledger();
        assertTrue(ledger.adoptHistory(State.adopt(ADOPTION, 42, 10, 20, 200,
                Baseline.of(ledger.discovery().orElse(null), ledger.current().orElse(null)))));
        return ledger;
    }

    @Test void absentDoesNotMigrateOriginalCanonicalLedgerOrInventHistory() {
        var empty = new UniqueAegisLedger(); var original = save(empty);
        assertEquals(2, original.getInt("schema")); assertFalse(original.contains(KEY));
        assertEquals(original, save(UniqueAegisLedger.load(original, null)));
        var issued = ledger(); var bytes = save(issued);
        assertEquals(Status.ABSENT, issued.history().status());
        assertEquals(bytes, save(UniqueAegisLedger.load(bytes, null))); assertFalse(bytes.contains(KEY));
    }
    @Test void originalSchemaOneClaimKeepsNoInventedDiscoveryAndNoAdoption() {
        var legacy = save(ledger()); legacy.putInt("schema", 1); legacy.remove("discovery");
        var loaded = UniqueAegisLedger.load(legacy, null);
        assertTrue(loaded.healthy()); assertTrue(loaded.issued()); assertTrue(loaded.discovery().isEmpty());
        assertEquals(Status.ABSENT, loaded.history().status());
        var canonical = legacy.copy(); canonical.putInt("schema", 2);
        assertEquals(canonical, save(loaded));
    }
    @Test void explicitAdoptionHasOnlyCurrentBaselineAndCanonicalSchemaThree() {
        var ledger = adoptedLedger(); var tag = save(ledger);
        assertEquals(3, tag.getInt("schema")); assertEquals(0, ledger.history().state().receipts().size());
        assertEquals(Stage.RELIC, ledger.history().state().adoptionBaseline().stage());
        assertFalse(ledger.adoptHistory(adopted()));
        assertEquals(tag, save(UniqueAegisLedger.load(tag, null)));
    }
    @Test void pauseConsumesNoFactsAndResumeUsesCurrentClaimWithoutBackfill() {
        var state = adopted(); assertEquals(Append.ADDED, state.append(handoff(1, 21, 210)));
        assertTrue(state.configure(false, 22, 220, baseline(mark(B, 1))));
        assertEquals(Append.PAUSED, state.append(handoff(2, 23, 230)));
        assertFalse(state.configure(false, 23, 230, baseline(mark(A, 2))));
        assertEquals(1, state.receipts().size());
        assertTrue(state.configure(true, 24, 240, baseline(mark(A, 2))));
        assertEquals(Append.CONFLICT, state.append(handoff(2, 23, 230)));
        assertEquals(Append.ADDED, state.append(handoff(3, 25, 250)));
        assertEquals(2, state.receipts().size()); assertEquals(2, state.gaps().size());
        assertEquals(GapKind.PAUSED, state.gaps().getFirst().kind());
        assertEquals(GapKind.RESUMED, state.gaps().getLast().kind());
        var saved = write(state); var reopened = UniqueAegisHistory.read(saved, baseline(mark(B, 3)));
        assertEquals(Status.RECORDING, reopened.status()); assertEquals(saved, UniqueAegisHistory.write(reopened));
    }
    @Test void observationAndPolicyClocksNeverGoBackwards() {
        var state = adopted(); assertEquals(Append.ADDED, state.append(handoff(1, 30, 300)));
        assertEquals(Append.CONFLICT, state.append(handoff(2, 29, 301)));
        assertEquals(Append.CONFLICT, state.append(handoff(2, 31, 299)));
        assertThrows(IllegalArgumentException.class, () -> state.configure(false, 29, 301, baseline(mark(B, 1))));
        assertThrows(IllegalArgumentException.class, () -> state.configure(false, 31, 299, baseline(mark(B, 1))));
        assertEquals(1, state.revision()); assertEquals(1, state.receipts().size());
    }
    @Test void receiptCountriesUseTheExactOriginalGeographyBound() {
        var row = handoff(1, 21, 210);
        assertDoesNotThrow(() -> new Observation(row.kind(), ITEM, A, B, row.before(), row.after(),
                List.of(), 0, INSTANCE, 21, 210, 31));
        assertThrows(IllegalArgumentException.class, () -> new Observation(row.kind(), ITEM, A, B, row.before(), row.after(),
                List.of(), 0, INSTANCE, 21, 210, 32));
        var state = adopted(); assertEquals(Append.ADDED, state.append(row));
        var raw = write(state); raw.getList("receipts", Tag.TAG_COMPOUND).getCompound(0).getCompound("observation").putInt("country", 32);
        var loaded = UniqueAegisHistory.read(raw, baseline(row.after()));
        assertEquals(Status.QUARANTINED, loaded.status()); assertEquals(raw, UniqueAegisHistory.write(loaded));
    }
    @Test void wardRevisionGapsDoNotInventCustodyTransfers() {
        var state = adopted(); var old = mark(A, 0);
        var ward = new Mark(ITEM, A.id(), id(444), 7, 800);
        var next = new Mark(ITEM, B.id(), id(445), 8, 800);
        assertEquals(Append.ADDED, state.append(new Observation(Kind.PLAYER_HANDOFF, ITEM, A, B, ward, next,
                List.of(), 0, INSTANCE, 21, 210, 0)));
        assertEquals(1, state.receipts().size()); assertEquals(7, state.receipts().getFirst().observation().before().revision());
        assertEquals(0, old.revision()); assertTrue(state.consistentWith(baseline(next)));
    }
    @Test void exactRepeatedObservationIsIdempotentButChangedSameRevisionIsNot() {
        var state = adopted(); var row = handoff(1, 21, 210);
        assertEquals(Append.ADDED, state.append(row)); assertEquals(Append.DUPLICATE, state.append(row));
        assertEquals(Append.CONFLICT, state.append(handoff(1, 22, 220)));
        var wrongBefore = new Mark(ITEM, B.id(), id(999), 1, 500);
        assertEquals(Append.CONFLICT, state.append(new Observation(Kind.PLAYER_HANDOFF, ITEM, B, A, wrongBefore,
                mark(A, 2), List.of(), 0, INSTANCE, 22, 220, 0)));
        assertEquals(1, state.receipts().size());
    }
    @Test void capacityPreservesReceiptsAndNativeLedgerCanStillRotate() {
        var state = adopted();
        for (int i = 1; i <= MAX_RECEIPTS; i++) assertEquals(Append.ADDED, state.append(handoff(i, 20 + i, 200 + i)));
        var original = write(state);
        assertEquals(Append.FULL, state.append(handoff(MAX_RECEIPTS + 1, 400, 600)));
        assertEquals(original, write(state));
        assertTrue(state.noteGap(GapKind.CAPACITY, 400, 600)); assertFalse(state.noteGap(GapKind.CAPACITY, 401, 601));
        assertEquals(1, state.gaps().size());
        var ledger = adoptedLedger(); var claim = ledger.current().orElseThrow();
        assertTrue(ledger.transition(claim, B.id(), claim.readyAt()).isPresent());
        assertEquals(0, ledger.history().state().receipts().size(), "A reservation cannot fabricate a completed observation");
    }
    @Test void coreAndRestorationUseOneActualLineageAndExactOriginalRoles() {
        var npc = new Actor(ActorKind.HUNTER, id(4));
        var state = State.adopt(ADOPTION, 42, 10, 20, 200, Baseline.of(null, null));
        var core = new Observation(Kind.CORE_RECOVERED, ITEM, npc, npc, null, null, List.of(id(5)), 0, INSTANCE, 21, 210, 0);
        assertEquals(Append.ADDED, state.append(core));
        var after = new Mark(ITEM, npc.id(), id(2000), 0, 0);
        var restored = new Observation(Kind.RESTORED, ITEM, npc, npc, null, after, List.of(id(5), id(6)), 0, INSTANCE, 22, 220, 0);
        assertEquals(Append.ADDED, state.append(restored));
        assertEquals(Append.CONFLICT, state.append(new Observation(Kind.CORE_RECOVERED, ITEM, npc, npc, null, null,
                List.of(id(7)), 0, INSTANCE, 23, 230, 0)));
        var actual = new Baseline(Stage.RELIC, ITEM, npc.id(), after.token(), 0, 0, INSTANCE);
        assertEquals(Status.RECORDING, UniqueAegisHistory.read(write(state), actual).status());
    }
    @Test void savedSameRevisionMustMatchActualOwnerTokenAndCooldown() {
        var state = adopted(); state.append(handoff(1, 21, 210)); var valid = write(state);
        for (var bad : List.of(new Baseline(Stage.RELIC, ITEM, A.id(), id(101), 1, 500, INSTANCE),
                new Baseline(Stage.RELIC, ITEM, B.id(), id(777), 1, 500, INSTANCE),
                new Baseline(Stage.RELIC, ITEM, B.id(), id(101), 1, 501, INSTANCE))) {
            var result = UniqueAegisHistory.read(valid, bad);
            assertEquals(Status.QUARANTINED, result.status()); assertEquals(valid, UniqueAegisHistory.write(result));
        }
    }
    @Test void malformedOptionalHistoryPreservesRawButDoesNotRevokeNativeCustody() {
        for (Consumer<CompoundTag> edit : malformedHistory()) {
            var ledger = adoptedLedger(); var nativeClaim = ledger.current().orElseThrow(); var tag = save(ledger);
            edit.accept(tag.getCompound(KEY)); var raw = tag.get(KEY).copy();
            var loaded = UniqueAegisLedger.load(tag, null);
            assertTrue(loaded.healthy()); assertEquals(nativeClaim, loaded.current().orElseThrow());
            assertEquals(Status.QUARANTINED, loaded.history().status()); assertEquals(raw, save(loaded).get(KEY));
            assertTrue(loaded.transition(nativeClaim, B.id(), nativeClaim.readyAt()).isPresent());
            assertEquals(raw, save(loaded).get(KEY)); assertFalse(loaded.adoptHistory(adopted()));
        }
    }
    @Test void arbitraryRawOptionalTagIsNotReplacedWithDefaults() {
        var ledger = adoptedLedger(); var tag = save(ledger); tag.put(KEY, StringTag.valueOf("future owner data"));
        var loaded = UniqueAegisLedger.load(tag, null);
        assertTrue(loaded.healthy()); assertEquals(Status.QUARANTINED, loaded.history().status()); assertEquals(tag, save(loaded));
    }
    @Test void unknownWholeLedgerAndOwnershipStillFailClosedWithoutDowngrade() {
        for (Consumer<CompoundTag> edit : List.<Consumer<CompoundTag>>of(
                tag -> tag.putInt("schema", 99), tag -> tag.putByte("issued", (byte) 2),
                tag -> tag.putInt("unknown_owner", 1), tag -> tag.getCompound("claim").putInt("future_bearer", 1),
                tag -> tag.getCompound("discovery").putInt("future_finder", 1),
                tag -> tag.getCompound("claim").putInt("revision", 0),
                tag -> tag.putInt("schema", 2), tag -> tag.remove(KEY))) {
            var tag = save(adoptedLedger()); edit.accept(tag);
            var loaded = UniqueAegisLedger.load(tag, null);
            assertFalse(loaded.healthy()); assertTrue(loaded.current().isEmpty()); assertEquals(tag, save(loaded));
        }
    }
    @Test void duplicateSequenceSourceIdAndFutureReceiptAreRawQuarantined() {
        var state = adopted(); state.append(handoff(1, 21, 210)); var valid = write(state);
        for (Consumer<CompoundTag> edit : List.<Consumer<CompoundTag>>of(
                tag -> ((ListTag) tag.get("receipts")).getCompound(0).putInt("sequence", 1),
                tag -> ((ListTag) tag.get("receipts")).getCompound(0).putUUID("event", id(9999)),
                tag -> ((ListTag) tag.get("receipts")).add(((ListTag) tag.get("receipts")).getCompound(0).copy()),
                tag -> ((ListTag) tag.get("receipts")).getCompound(0).getCompound("observation").putString("kind", "FUTURE_KIND"),
                tag -> ((ListTag) tag.get("receipts")).getCompound(0).getCompound("observation").putInt("tick", 210))) {
            var tag = valid.copy(); edit.accept(tag);
            var result = UniqueAegisHistory.read(tag, baseline(mark(B, 1)));
            assertEquals(Status.QUARANTINED, result.status()); assertEquals(tag, UniqueAegisHistory.write(result));
        }
    }
    @Test void actorSourceCollisionAndUnpaidSaleCannotMasqueradeAsACompleteFact() {
        assertThrows(IllegalArgumentException.class, () -> new Observation(Kind.AUCTION_SETTLED, ITEM, A, B,
                mark(A, 0), mark(B, 1), List.of(id(40), id(41)), 0, INSTANCE, 21, 210, 0));
        assertThrows(IllegalArgumentException.class, () -> new Observation(Kind.ESCROW_DEPOSITED, ITEM, A, A,
                mark(A, 0), mark(A, 1), List.of(A.id()), 0, INSTANCE, 21, 210, 0));
        assertThrows(IllegalArgumentException.class, () -> new Observation(Kind.AUCTION_SETTLED, ITEM, A, B,
                mark(A, 0), mark(B, 1), List.of(id(40), id(41)), MAX_PAID + 1, INSTANCE, 21, 210, 0));
        assertThrows(IllegalArgumentException.class, () -> new Observation(Kind.ESTATE_SETTLED, ITEM,
                new Actor(ActorKind.HUNTER, A.id()), new Actor(ActorKind.HUNTER, B.id()), mark(A, 0), mark(B, 1),
                List.of(id(40), A.id()), 0, INSTANCE, 21, 210, 0));
    }
    @Test void rawQuarantineCopiesCallerTagsAndDoesNotExposeMutableInternals() {
        var raw = new CompoundTag(); raw.putInt("schema", 999);
        var snapshot = UniqueAegisHistory.read(raw, Baseline.of(null, null));
        raw.putInt("schema", 1000); var returned = (CompoundTag) snapshot.quarantined(); returned.putInt("schema", 1001);
        assertEquals(999, ((CompoundTag) UniqueAegisHistory.write(snapshot)).getInt("schema"));
        assertThrows(UnsupportedOperationException.class, () -> adopted().receipts().clear());
    }
    @Test void pauseRevisionParityAndMissingDiscontinuityAreNotSilentlyNormalized() {
        var state = adopted(); state.configure(false, 21, 210, baseline(mark(A, 0))); var valid = write(state);
        for (Consumer<CompoundTag> edit : List.<Consumer<CompoundTag>>of(tag -> tag.putBoolean("enabled", true),
                tag -> tag.putLong("revision", 3), tag -> tag.put("gaps", new ListTag()))) {
            var bad = valid.copy(); edit.accept(bad);
            assertEquals(Status.QUARANTINED, UniqueAegisHistory.read(bad, baseline(mark(A, 0))).status());
        }
    }
    @Test void receiptsCannotReconstructRestorationAfterAnAlreadyIssuedBaseline() {
        var state = adopted(); var npc = new Actor(ActorKind.HUNTER, A.id());
        var restored = new Mark(ITEM, npc.id(), id(900), 0, 0);
        assertEquals(Append.CONFLICT, state.append(new Observation(Kind.RESTORED, ITEM, npc, npc, null, restored,
                List.of(id(50), id(51)), 0, INSTANCE, 21, 210, 0)));
        assertEquals(0, state.receipts().size());
    }
    private static List<Consumer<CompoundTag>> malformedHistory() {
        return List.of(tag -> tag.putInt("schema", 2), tag -> tag.putInt("future", 1),
                tag -> tag.putInt("seed", 42), tag -> tag.putLong("schema", 1),
                tag -> tag.putString("adoption", ADOPTION.toString()), tag -> tag.putByte("enabled", (byte) 2),
                tag -> tag.putLong("revision", -1), tag -> tag.putInt("policy_tick", 200),
                tag -> tag.getCompound("baseline").putInt("revision", 0),
                tag -> { var rows = new ListTag(); rows.add(StringTag.valueOf("not a receipt")); tag.put("receipts", rows); },
                tag -> tag.put("gaps", StringTag.valueOf("future")));
    }
}

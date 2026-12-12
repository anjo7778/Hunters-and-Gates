package com.huntersandgates.policy;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.LastJudgmentInheritanceFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

/** Explicit persistence specimens, never an earned trial or native capability.
 * The real SavedData owner must reject importing every one through generic CAS. */
final class JudgmentAscensionCodecTest {
    private static UUID proof(int n) { return new UUID(0x417363656e73696fL, n); }
    private static CompoundTag complete() {
        return JudgmentCompletionCodecTest.completeJournalSpecimen().getList("judgment_completions", Tag.TAG_COMPOUND).getCompound(0).copy();
    }
    private static ListTag roster(int room, int count, int base) {
        var rows = new ListTag();
        for (int n = 0; n < count; n++) { var row = new CompoundTag(); row.putUUID("body", proof(base + 1000 + room * 100 + n)); rows.add(row); }
        return rows;
    }
    private static CompoundTag paid(int event, int target, String ability, long at) {
        var p = new CompoundTag(); p.putUUID("event", proof(event)); p.putUUID("source", proof(event + 100_000));
        p.putUUID("cast", proof(event + 200_000)); p.putUUID("target", proof(target)); p.putString("ability", ability);
        p.putInt("mana", 12); p.putDouble("damage", 5); p.putLong("at", at); return p;
    }
    private static CompoundTag room(JudgmentAscension.Kind kind, int room, int base, long admitted) {
        var t = new CompoundTag(); t.putInt("room", room); t.put("roster", roster(room, kind.rosterSize(room), base));
        long start = admitted + 20 + room * 100; t.putLong("at", start + 30);
        var useful = new ListTag();
        for (var mechanic : JudgmentAscension.Mechanic.values()) if (JudgmentAscension.requiredMechanics(kind, room).contains(mechanic)) {
            var row = new CompoundTag(); row.putString("mechanic", mechanic.name());
            String ability = switch (mechanic) { case GASTER -> "gaster_blaster"; case BONES -> "bone_barrage"; case JUDGMENT -> "sans_final_judgment"; };
            row.put("paid", paid(base + 3000 + room * 100 + mechanic.ordinal(), base + 1000 + room * 100, ability, start + mechanic.ordinal())); useful.add(row);
        }
        t.put("useful", useful);
        if (JudgmentAscension.requiresControl(kind, room)) {
            var c = new CompoundTag(); c.putUUID("event", proof(base + 4000 + room * 100)); c.putUUID("source", proof(base + 14000 + room * 100));
            c.putUUID("cast", proof(base + 24000 + room * 100)); c.putUUID("target", proof(base + 1000 + room * 100));
            c.putInt("mana", 9); c.putLong("applied_at", start); c.putLong("moved_at", start + 1); c.putDouble("distance", .5); t.put("control", c);
        }
        if (JudgmentAscension.requiresEvasion(kind, room)) {
            var e = new CompoundTag(); e.putUUID("event", proof(base + 5000 + room * 100)); e.putUUID("hazard", proof(base + 5100 + room * 100));
            e.putUUID("attacker", proof(base + 1000 + room * 100)); e.putUUID("movement_source", proof(base + 15000 + room * 100));
            e.putUUID("movement_cast", proof(base + 25000 + room * 100)); e.putInt("movement_mana", 7); e.putInt("attack_mana", 13);
            e.putLong("moved_at", start); e.putLong("attacked_at", start + 1); e.putLong("verified_at", start + 2); e.putDouble("distance", 2); t.put("evasion", e);
        }
        var defeated = new ListTag();
        for (int n = 0; n < kind.rosterSize(room); n++) {
            var d = new CompoundTag(); d.putUUID("body", proof(base + 1000 + room * 100 + n));
            d.put("fatal", paid(base + 6000 + room * 100 + n, base + 1000 + room * 100 + n, "gaster_blaster", start + 10 + n));
            d.putUUID("death_event", proof(base + 7000 + room * 100 + n)); d.putLong("died_at", start + 10 + n);
            d.putLong("confirmed_at", start + 11 + n); defeated.add(d);
        }
        t.put("defeated", defeated); return t;
    }
    private static CompoundTag specimen(JudgmentAscension.Kind kind, JudgmentAscension.State state, int completed, int base) {
        long admitted = kind == JudgmentAscension.Kind.BEYOND_SOVEREIGN ? 400 : 800;
        long reserved = kind == JudgmentAscension.Kind.BEYOND_SOVEREIGN ? 101 : 301;
        var t = new CompoundTag(); t.putInt("schema", 1); t.putInt("rules", 1); t.putString("dimension", JudgmentAscension.DIMENSION);
        t.putUUID("owner", id(1)); t.putUUID("attempt", proof(base + 1)); t.putUUID("session", proof(base + 2)); t.putString("kind", kind.name());
        t.putUUID("completion_identity", complete().getUUID("identity")); t.putUUID("completion_receipt", complete().getCompound("completion").getUUID("receipt"));
        if (kind == JudgmentAscension.Kind.DIVINE) { t.putUUID("beyond_attempt", proof(1)); t.putUUID("beyond_return", proof(3)); }
        t.putLong("admitted_at", admitted); t.putLong("reserved_revision", reserved); t.putString("state", state.name());
        var home = new CompoundTag(); home.putString("dimension", "minecraft:overworld"); home.putDouble("x", 10.5); home.putDouble("y", 64);
        home.putDouble("z", -3.5); home.putFloat("yaw", 180); home.putFloat("pitch", 0); t.put("home", home);
        var rooms = new ListTag(); for (int n = 0; n < completed; n++) rooms.add(room(kind, n, base, admitted)); t.put("rooms", rooms);
        long previous = completed == 0 ? admitted : rooms.getCompound(completed - 1).getLong("at");
        long updated = previous, armed = -1, revision = state == JudgmentAscension.State.RESERVED && completed == 0 ? reserved : reserved + 10 + completed * 2;
        boolean active = state == JudgmentAscension.State.ARMED || state == JudgmentAscension.State.FAILED_RETURN_PENDING || state == JudgmentAscension.State.FAILED_RETURNED;
        if (active) { armed = previous + 10; updated = armed + (state == JudgmentAscension.State.ARMED ? 0 : 10); }
        t.put("roster", active ? roster(completed, kind.rosterSize(completed), base) : new ListTag()); t.putLong("armed_at", armed);
        if (state == JudgmentAscension.State.RETURNED || state == JudgmentAscension.State.FAILED_RETURNED) {
            updated += 50; revision += 20; var r = new CompoundTag(); r.putUUID("actor", id(1)); r.putUUID("attempt", proof(base + 1));
            r.putUUID("receipt", proof(base + 3)); r.putLong("at", updated); r.putLong("revision", revision); t.put("returned", r);
        }
        t.putLong("updated_at", updated); t.putLong("revision", revision); return t;
    }
    private static CompoundTag beyond() { return specimen(JudgmentAscension.Kind.BEYOND_SOVEREIGN, JudgmentAscension.State.RETURNED, 3, 0); }
    private static CompoundTag divine() { return specimen(JudgmentAscension.Kind.DIVINE, JudgmentAscension.State.RETURNED, 1, 1_000_000); }
    private static CompoundTag history(CompoundTag... ascensions) {
        var t = JudgmentCompletionCodecTest.completeJournalSpecimen(); t.putInt("schema", 4); t.putLong("revision", 1000);
        var rows = new ListTag(); for (var h : ascensions) rows.add(h.copy()); t.put("judgment_ascensions", rows); return t;
    }
    private static CompoundTag room(CompoundTag record, int room) { return record.getList("rooms", Tag.TAG_COMPOUND).getCompound(room); }
    private static CompoundTag useful(CompoundTag record, int room, int index) { return room(record, room).getList("useful", Tag.TAG_COMPOUND).getCompound(index).getCompound("paid"); }
    private static CompoundTag defeat(CompoundTag record, int room, int index) { return room(record, room).getList("defeated", Tag.TAG_COMPOUND).getCompound(index); }
    private static void rejected(CompoundTag raw) {
        var unchanged = raw.copy(); assertThrows(IllegalArgumentException.class, () -> AuthorityLedgerCodec.read(raw)); assertEquals(unchanged, raw);
    }
    private static void replaceUuid(CompoundTag t, UUID from, UUID to) {
        for (var key : List.copyOf(t.getAllKeys())) {
            if (t.hasUUID(key) && t.getUUID(key).equals(from)) t.putUUID(key, to);
            else if (t.get(key) instanceof CompoundTag child) replaceUuid(child, from, to);
            else if (t.get(key) instanceof ListTag rows) for (var raw : rows) if (raw instanceof CompoundTag child) replaceUuid(child, from, to);
        }
    }
    private static void translateIdentities(CompoundTag t, int offset) {
        for (var key : List.copyOf(t.getAllKeys())) {
            if (t.hasUUID(key)) { var id = t.getUUID(key); t.putUUID(key, new UUID(id.getMostSignificantBits(), id.getLeastSignificantBits() + offset)); }
            else if (t.get(key) instanceof CompoundTag child) translateIdentities(child, offset);
            else if (t.get(key) instanceof ListTag rows) for (var raw : rows) if (raw instanceof CompoundTag child) translateIdentities(child, offset);
        }
    }

    @Test void returnedBeyondAndDivinePreserveAllThreeOlderHistoriesAcrossNativeOwnerReopen() {
        var raw = history(beyond(), divine()); var parsed = AuthorityLedgerCodec.read(raw);
        assertEquals(raw, AuthorityLedgerCodec.write(parsed)); assertEquals(3, AuthorityLedger.Stage.values().length);
        var before = AuthorityLedgerCodec.read(JudgmentCompletionCodecTest.completeJournalSpecimen());
        assertEquals(before.progress(), parsed.progress()); assertEquals(before.transactions(), parsed.transactions()); assertEquals(before.fragments(), parsed.fragments());
        assertEquals(before.lastJudgments().get(id(2)).write(), parsed.lastJudgments().get(id(2)).write());
        assertEquals(before.judgmentCompletions().get(id(1)).write(), parsed.judgmentCompletions().get(id(1)).write());
        var owner = owner(raw); assertTrue(owner.healthy()); var saved = owner.save(new CompoundTag(), null);
        var reopened = PowerPolicySavedData.load(saved, null); assertTrue(reopened.healthy()); assertEquals(saved, reopened.save(new CompoundTag(), null));
        assertEquals(JudgmentAscension.Kind.DIVINE, reopened.authority().highestJudgmentAscension(PowerHolder.player(id(1))).orElseThrow().kind());
    }
    @Test void oldSchemasKeepTheirExactKeysAndNeverAcquireDescendantRows() {
        var old = List.of(AuthorityLedgerCodec.write(AuthorityLedgerFixtures.complete()),
                journal(AuthorityLedgerFixtures.complete(), encounter(LastJudgmentInheritance.State.RETURNED, 0)),
                JudgmentCompletionCodecTest.completeJournalSpecimen());
        for (var raw : old) {
            var read = AuthorityLedgerCodec.read(raw); assertTrue(read.judgmentAscensions().isEmpty()); assertEquals(raw, AuthorityLedgerCodec.write(read));
            assertTrue(read.highestJudgmentAscension(PowerHolder.player(id(1))).isEmpty());
        }
    }
    @Test void completeIdentityAndItsOriginalCheckpointAreBothMandatory() {
        for (String field : List.of("owner", "completion_identity", "completion_receipt")) {
            var record = beyond(); record.putUUID(field, proof(999)); rejected(history(record));
        }
        var noComplete = history(beyond()); noComplete.put("judgment_completions", new ListTag()); rejected(noComplete);
        var unfinished = history(beyond()); unfinished.getList("judgment_completions", Tag.TAG_COMPOUND).getCompound(0).remove("completion"); rejected(unfinished);
        var early = beyond(); early.putLong("reserved_revision", 100); rejected(history(early));
        var foreign = history(beyond()); foreign.getList("last_judgments", Tag.TAG_COMPOUND).clear(); rejected(foreign);
    }
    @Test void divineRequiresTheExactReturnedBeyondAndBothIndependentParentReceipts() {
        rejected(history(divine()));
        for (String field : List.of("beyond_attempt", "beyond_return", "completion_identity", "completion_receipt")) {
            var record = divine(); record.putUUID(field, proof(999)); rejected(history(beyond(), record));
        }
        var qualified = specimen(JudgmentAscension.Kind.BEYOND_SOVEREIGN, JudgmentAscension.State.QUALIFIED, 3, 0);
        rejected(history(qualified, divine()));
        var failed = specimen(JudgmentAscension.Kind.BEYOND_SOVEREIGN, JudgmentAscension.State.FAILED_RETURNED, 1, 0);
        rejected(history(failed, divine()));
        var missing = divine(); missing.remove("beyond_return"); rejected(history(beyond(), missing));
        var extra = beyond(); extra.putUUID("beyond_attempt", proof(400)); extra.putUUID("beyond_return", proof(401)); rejected(history(extra));
    }
    @Test void onlyReturnedVictoryAppearsInTheStageReadoutAndPendingCustodyRemainsVisible() {
        for (var state : JudgmentAscension.State.values()) {
            int count = state == JudgmentAscension.State.QUALIFIED || state == JudgmentAscension.State.RETURNED ? 3 : 1;
            var record = specimen(JudgmentAscension.Kind.BEYOND_SOVEREIGN, state, count, 0);
            var ledger = AuthorityLedgerCodec.read(history(record)); var nativeRow = ledger.judgmentAscensions().get(proof(1));
            assertEquals(state == JudgmentAscension.State.RETURNED, ledger.judgmentAscension(PowerHolder.player(id(1)), JudgmentAscension.Kind.BEYOND_SOVEREIGN).isPresent());
            assertEquals(state != JudgmentAscension.State.RETURNED && state != JudgmentAscension.State.FAILED_RETURNED,
                    ledger.judgmentAscensionReturnPending(PowerHolder.player(id(1))));
            if (nativeRow.returnPending()) assertSame(nativeRow, ledger.pendingJudgmentAscension(PowerHolder.player(id(1))).orElseThrow());
        }
    }
    @Test void everyAuthoredBodyRequiresItsOwnExactPaidFatalAndLaterNativeDeath() {
        var missing = beyond(); room(missing, 0).getList("defeated", Tag.TAG_COMPOUND).removeLast(); rejected(history(missing));
        var copied = beyond(); room(copied, 0).getList("defeated", Tag.TAG_COMPOUND).set(1, defeat(copied, 0, 0).copy()); rejected(history(copied));
        List<Consumer<CompoundTag>> changes = List.of(
                d -> d.putUUID("body", proof(999)), d -> d.getCompound("fatal").putUUID("target", proof(999)),
                d -> d.putLong("died_at", d.getLong("died_at") + 1), d -> d.putLong("confirmed_at", d.getLong("died_at")),
                d -> d.putLong("confirmed_at", 900), d -> d.putUUID("death_event", d.getCompound("fatal").getUUID("event")));
        for (var change : changes) { var record = beyond(); change.accept(defeat(record, 0, 0)); rejected(history(record)); }
    }
    @Test void roomOrderAndRequiredMechanicsCannotBeReplacedByDomainOrExtraRows() {
        var swapped = beyond(); var first = room(swapped, 0).copy(); swapped.getList("rooms", Tag.TAG_COMPOUND).set(0, room(swapped, 1).copy());
        swapped.getList("rooms", Tag.TAG_COMPOUND).set(1, first); rejected(history(swapped));
        var skipped = beyond(); skipped.getList("rooms", Tag.TAG_COMPOUND).remove(1); rejected(history(skipped));
        var domain = beyond(); useful(domain, 2, 1).putString("ability", "sans_judgment_domain"); rejected(history(domain));
        var wrong = beyond(); useful(wrong, 0, 1).putString("ability", "gaster_blaster"); rejected(history(wrong));
        var absent = beyond(); room(absent, 0).getList("useful", Tag.TAG_COMPOUND).removeLast(); rejected(history(absent));
        var added = beyond(); room(added, 1).getList("useful", Tag.TAG_COMPOUND).add(room(added, 0).getList("useful", Tag.TAG_COMPOUND).getFirst().copy()); rejected(history(added));
    }
    @Test void malformedRosterCannotInventADeathOrReuseTheActualOwnerAsAnOpponent() {
        var shortRoster = beyond(); room(shortRoster, 0).getList("roster", Tag.TAG_COMPOUND).removeLast(); rejected(history(shortRoster));
        var duplicate = beyond(); room(duplicate, 0).getList("roster", Tag.TAG_COMPOUND).set(1, room(duplicate, 0).getList("roster", Tag.TAG_COMPOUND).getFirst().copy()); rejected(history(duplicate));
        var actor = beyond(); replaceUuid(actor, proof(1000), id(1)); rejected(history(actor));
        var reused = beyond(); replaceUuid(room(reused, 1), proof(1100), proof(1000)); rejected(history(reused));
    }
    @Test void positiveFiniteNativePaymentAndDamageAreRequiredForEveryRetainedHit() {
        List<Consumer<CompoundTag>> changes = List.of(p -> p.putInt("mana", 0), p -> p.putInt("mana", -1),
                p -> p.putDouble("damage", 0), p -> p.putDouble("damage", Double.NaN), p -> p.putDouble("damage", Double.POSITIVE_INFINITY),
                p -> p.putLong("at", 399), p -> p.putString("ability", "sans_gaster_colossus"), p -> p.putString("ability", "invented_free_attack"));
        for (var change : changes) { var record = beyond(); change.accept(useful(record, 0, 0)); rejected(history(record)); }
        var late = beyond(); useful(late, 0, 0).putLong("at", 999); rejected(history(late));
    }
    @Test void evasionNeedsBothNativeDebitsAndAResolvedOriginalThreatAfterRealMovement() {
        List<Consumer<CompoundTag>> changes = List.of(e -> e.putInt("movement_mana", 0), e -> e.putInt("attack_mana", 0),
                e -> e.putDouble("distance", 0), e -> e.putDouble("distance", Double.NaN),
                e -> e.putLong("attacked_at", e.getLong("moved_at") - 1), e -> e.putLong("verified_at", e.getLong("attacked_at")),
                e -> e.putUUID("attacker", proof(999)), e -> e.putUUID("hazard", e.getUUID("event")));
        for (var change : changes) { var record = beyond(); change.accept(room(record, 1).getCompound("evasion")); rejected(history(record)); }
        var missing = divine(); room(missing, 0).remove("evasion"); rejected(history(beyond(), missing));
        var replay = divine(); room(replay, 0).getCompound("evasion").putUUID("hazard", room(beyond(), 1).getCompound("evasion").getUUID("hazard")); rejected(history(beyond(), replay));
    }
    @Test void sovereigntyControlRequiresUsefulOriginalMotionRatherThanAStatusToggle() {
        List<Consumer<CompoundTag>> changes = List.of(c -> c.putInt("mana", 0), c -> c.putDouble("distance", 0),
                c -> c.putDouble("distance", Double.POSITIVE_INFINITY), c -> c.putLong("moved_at", c.getLong("applied_at")),
                c -> c.putUUID("target", proof(1000)), c -> c.putLong("applied_at", 400));
        for (var change : changes) { var record = beyond(); change.accept(room(record, 1).getCompound("control")); rejected(history(record)); }
        var absent = beyond(); room(absent, 1).remove("control"); rejected(history(absent));
        var extra = beyond(); room(extra, 0).put("control", room(extra, 1).getCompound("control").copy()); rejected(history(extra));
    }
    @Test void oneOriginalPaidFatalMayAlsoBeItsExactUsefulMechanicObservation() {
        var record = beyond(); var hit = useful(record, 0, 0).copy(); var d = defeat(record, 0, 0); d.put("fatal", hit);
        d.putLong("died_at", hit.getLong("at")); d.putLong("confirmed_at", hit.getLong("at") + 1);
        assertTrue(AuthorityLedgerCodec.read(history(record)).judgmentAscensions().get(proof(1)).returnedVictory());
        d.getCompound("fatal").putDouble("damage", 6); rejected(history(record));
    }
    @Test void onePaidMultitargetSourceCanFundSeveralDistinctNativeHitsButNeverReplayEvents() {
        var record = beyond(); var first = defeat(record, 0, 0).getCompound("fatal");
        for (int n = 1; n < 8; n++) {
            var paid = defeat(record, 0, n).getCompound("fatal"); paid.putUUID("source", first.getUUID("source")); paid.putUUID("cast", first.getUUID("cast"));
        }
        assertTrue(AuthorityLedgerCodec.read(history(record)).judgmentAscensions().get(proof(1)).returnedVictory());
        var replay = record.copy(); defeat(replay, 0, 1).getCompound("fatal").putUUID("event", first.getUUID("event")); rejected(history(replay));
        var copiedAcrossRooms = beyond(); useful(copiedAcrossRooms, 2, 0).putUUID("event", useful(copiedAcrossRooms, 0, 0).getUUID("event")); rejected(history(copiedAcrossRooms));
    }
    @Test void aFailedReturnedAttemptCanRetryWithTheSameNativeSessionButFreshOriginalBodies() {
        var failed = specimen(JudgmentAscension.Kind.BEYOND_SOVEREIGN, JudgmentAscension.State.FAILED_RETURNED, 1, 0);
        var retry = specimen(JudgmentAscension.Kind.BEYOND_SOVEREIGN, JudgmentAscension.State.RESERVED, 0, 2_000_000);
        retry.putLong("admitted_at", 600); retry.putLong("updated_at", 600); retry.putLong("reserved_revision", 200); retry.putLong("revision", 200);
        retry.putUUID("session", failed.getUUID("session"));
        var ledger = AuthorityLedgerCodec.read(history(failed, retry)); assertEquals(2, ledger.judgmentAscensions().size());
        assertTrue(ledger.highestJudgmentAscension(PowerHolder.player(id(1))).isEmpty());
        assertSame(ledger.judgmentAscensions().get(proof(2_000_001)), ledger.pendingJudgmentAscension(PowerHolder.player(id(1))).orElseThrow());
        var unreturned = failed.copy(); unreturned.putString("state", "FAILED_RETURN_PENDING"); unreturned.remove("returned"); rejected(history(unreturned, retry));
        var overlap = retry.copy(); overlap.putLong("reserved_revision", failed.getLong("revision")); overlap.putLong("revision", failed.getLong("revision")); rejected(history(failed, overlap));
    }
    @Test void returnedWinsCannotBeReplayedAndUnreturnedRoomCompletionCannotUnlockAnotherAttempt() {
        var duplicate = beyond(); replaceUuid(duplicate, proof(1), proof(90001)); replaceUuid(duplicate, proof(3), proof(90003)); rejected(history(beyond(), duplicate));
        var pending = specimen(JudgmentAscension.Kind.BEYOND_SOVEREIGN, JudgmentAscension.State.QUALIFIED, 3, 0);
        var retry = specimen(JudgmentAscension.Kind.BEYOND_SOVEREIGN, JudgmentAscension.State.RESERVED, 0, 2_000_000);
        retry.putLong("admitted_at", 900); retry.putLong("updated_at", 900); retry.putLong("reserved_revision", 500); retry.putLong("revision", 500);
        rejected(history(pending, retry)); rejected(history(beyond(), retry));
        assertEquals(2, AuthorityLedgerCodec.read(history(beyond(), divine())).judgmentAscensions().size());
    }
    @Test void parentEventsBodyIdentitiesAndNativeContextsCannotBecomeNewEvidence() {
        for (UUID original : List.of(id(6), complete().getUUID("identity"), complete().getCompound("completion").getUUID("receipt"), proof(2))) {
            var record = beyond(); useful(record, 0, 0).putUUID("event", original); rejected(history(record));
        }
        var copyCast = beyond(); useful(copyCast, 0, 0).putUUID("cast", id(5)); rejected(history(copyCast));
        var oldBody = beyond(); replaceUuid(oldBody, proof(1000), complete().getCompound("victory").getCompound("fatal").getUUID("target")); rejected(history(oldBody));
        var actorSource = beyond(); useful(actorSource, 0, 0).putUUID("source", id(1)); rejected(history(actorSource));
        var foreignParent = divine(); foreignParent.putUUID("owner", id(1001)); rejected(history(beyond(), foreignParent));
    }
    @Test void independentlyValidOwnersCannotBorrowEachOthersPaidSourceCastOrSession() {
        var second = specimen(JudgmentAscension.Kind.BEYOND_SOVEREIGN, JudgmentAscension.State.RETURNED, 3, 2_000_000);
        var parent = complete(); translateIdentities(parent, 1000); second.putUUID("owner", parent.getUUID("owner"));
        second.getCompound("returned").putUUID("actor", parent.getUUID("owner"));
        second.putUUID("completion_identity", parent.getUUID("identity")); second.putUUID("completion_receipt", parent.getCompound("completion").getUUID("receipt"));
        var raw = history(beyond(), second); raw.getList("last_judgments", Tag.TAG_COMPOUND).add(encounter(LastJudgmentInheritance.State.RETURNED, 1000));
        raw.getList("judgment_completions", Tag.TAG_COMPOUND).add(parent);
        assertEquals(2, AuthorityLedgerCodec.read(raw).judgmentAscensions().size());
        for (String context : List.of("source", "cast")) {
            var copy = raw.copy(); var record = copy.getList("judgment_ascensions", Tag.TAG_COMPOUND).getCompound(1);
            useful(record, 0, 0).putUUID(context, useful(beyond(), 0, 0).getUUID(context)); rejected(copy);
        }
        var copiedSession = raw.copy(); copiedSession.getList("judgment_ascensions", Tag.TAG_COMPOUND).getCompound(1).putUUID("session", proof(2)); rejected(copiedSession);
    }
    @Test void genericPublisherCannotImportAddReplaceOrRemoveValidDescendantReadouts() {
        var state = owner(history(beyond(), divine())); var before = state.authority(); var exact = state.save(new CompoundTag(), null);
        for (var replacement : List.of(history(beyond(), divine()), history(beyond()), history())) {
            var decoded = AuthorityLedgerCodec.read(replacement);
            // Keep all three preceding histories by exact object identity. The
            // new descendant preservation rule alone must reject this import.
            var proposed = new AuthorityLedger(before.revision() + 1, before.settings(), before.fragments(), before.transactions(),
                    before.discoveries(), before.attempts(), before.progress(), 4, before.lastJudgments(), before.judgmentCompletions(), decoded.judgmentAscensions());
            assertThrows(IllegalArgumentException.class, () -> state.changeAuthority(state.revision(), before, proposed));
            assertSame(before, state.authority()); assertEquals(exact, state.save(new CompoundTag(), null));
        }
        var noDescendants = owner(history()); var initial = noDescendants.authority(); var original = noDescendants.save(new CompoundTag(), null);
        var imported = new AuthorityLedger(initial.revision() + 1, initial.settings(), initial.fragments(), initial.transactions(),
                initial.discoveries(), initial.attempts(), initial.progress(), 4, initial.lastJudgments(), initial.judgmentCompletions(), before.judgmentAscensions());
        assertThrows(IllegalArgumentException.class, () -> noDescendants.changeAuthority(noDescendants.revision(), initial, imported));
        assertEquals(original, noDescendants.save(new CompoundTag(), null));
        assertFalse(state.changeJudgmentAscension(state.revision(), before, null));
        assertThrows(IllegalArgumentException.class, () -> before.advanceJudgmentAscension(null));
        assertEquals(0, JudgmentAscension.class.getConstructors().length);
        for (var constructor : com.huntersandgates.families.sans.ranged.RangedAscensionTrials.NativeChange.class.getDeclaredConstructors())
            assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        assertEquals(exact, state.save(new CompoundTag(), null));
    }
    @Test void lawfulFragmentTransactionsCarryEveryOriginalParentAndDescendantObjectUnchanged() {
        var state = owner(history(beyond(), divine())); var before = state.authority();
        var next = before.discoverNone(new AuthorityLedger.Provenance(proof(99001), "test:native_later_boss", "minecraft:overworld", proof(99002), 2000));
        assertSame(before.lastJudgments().get(id(2)), next.lastJudgments().get(id(2)));
        assertSame(before.judgmentCompletions().get(id(1)), next.judgmentCompletions().get(id(1)));
        before.judgmentAscensions().forEach((attempt, original) -> assertSame(original, next.judgmentAscensions().get(attempt)));
        assertTrue(state.changeAuthority(state.revision(), before, next)); assertEquals(4, state.authority().schema());
        assertEquals(before.progress(), state.authority().progress()); assertEquals(before.transactions(), state.authority().transactions());
        assertSame(next.judgmentAscensions().get(proof(1_000_001)), next.highestJudgmentAscension(PowerHolder.player(id(1))).orElseThrow());
    }
    @Test void malformedDescendantPreservesAndQuarantinesTheEntireOriginalSavedOwner() {
        var raw = history(beyond(), divine()); raw.getList("judgment_ascensions", Tag.TAG_COMPOUND).getCompound(1).putUUID("beyond_return", proof(999));
        var saved = PowerPolicySavedData.newAlpha2Policy(PowerPolicy.defaults()).save(new CompoundTag(), null);
        saved.putLong("revision", 1000); saved.put(AuthorityLedgerCodec.TAG_KEY, raw); saved.putString("unrelated_original_field", "retain verbatim");
        var exact = saved.copy(); var state = PowerPolicySavedData.load(saved, null);
        assertFalse(state.healthy()); assertEquals(exact, saved); assertEquals(exact, state.save(new CompoundTag(), null));
        assertThrows(IllegalStateException.class, () -> state.changeJudgmentAscension(state.revision(), state.authority(), null));
    }
    @Test void strictFieldTypesVersionsAndRoomBoundsRejectCopiedFlagsAndUnknownHistory() {
        for (String field : List.of("level", "mastery", "god", "transcendent", "trial_mask", "stage")) {
            var record = beyond(); record.putBoolean(field, true); rejected(history(record));
        }
        var wrong = beyond(); wrong.putInt("updated_at", 700); rejected(history(wrong));
        var futureRecord = beyond(); futureRecord.putInt("rules", 2); rejected(history(futureRecord));
        var futureOwner = history(); futureOwner.putInt("schema", 5); rejected(futureOwner);
        var missing = history(); missing.remove("judgment_ascensions"); rejected(missing);
        var old = history(beyond()); old.putInt("schema", 3); rejected(old);
        var oversizedRooms = beyond(); oversizedRooms.getList("rooms", Tag.TAG_COMPOUND).add(new CompoundTag()); rejected(history(oversizedRooms));
        var wrongList = beyond(); var strings = new ListTag(); strings.add(net.minecraft.nbt.StringTag.valueOf("body")); wrongList.put("roster", strings); rejected(history(wrongList));
        var over = history(); var records = over.getList("judgment_ascensions", Tag.TAG_COMPOUND);
        for (int n = 0; n <= AuthorityLedger.MAX_JUDGMENT_ASCENSIONS; n++) records.add(new CompoundTag()); rejected(over);
    }
    @Test void unknownHomeOrTerminalTimesNeverTurnAnUnreturnedAttemptIntoAWin() {
        List<Consumer<CompoundTag>> changes = List.of(r -> r.getCompound("home").putString("dimension", "minecraft:the_nether"),
                r -> r.getCompound("home").putDouble("x", Double.NaN), r -> r.getCompound("home").putDouble("z", 30_000_000),
                r -> r.getCompound("home").putFloat("pitch", Float.POSITIVE_INFINITY), r -> r.putLong("revision", 1001),
                r -> r.getCompound("returned").putLong("at", 649), r -> r.getCompound("returned").putLong("revision", 100),
                r -> r.getCompound("returned").putUUID("receipt", useful(r, 0, 0).getUUID("event")));
        for (var change : changes) { var record = beyond(); change.accept(record); rejected(history(record)); }
        var fake = specimen(JudgmentAscension.Kind.BEYOND_SOVEREIGN, JudgmentAscension.State.ARMED, 0, 0);
        fake.putString("state", "RETURNED"); fake.put("returned", beyond().getCompound("returned").copy()); rejected(history(fake));
    }
}

package com.huntersandgates.policy;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.LastJudgmentInheritanceFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

/** Explicit history/codec specimens, never earned gameplay or a native writer.
 * Their inability to enter generic CAS is tested against the real saved owner. */
final class JudgmentCompletionCodecTest {
    private static UUID proof(int n) { return new UUID(0x436f6d706c657465L, n); }
    private static CompoundTag hit(int n, String attack, int target, long at) {
        var h = new CompoundTag(); h.putUUID("event", proof(n)); h.putUUID("target", proof(target));
        h.putUUID("cast", proof(n + 100)); h.putUUID("source", proof(n + 200)); h.putString("attack", attack);
        h.putString("ability", attack.equals("GASTER") ? "sans_gaster_blaster" : "sans_bone_barrage");
        h.putUUID("instance", proof(900)); h.putString("dimension", "sololeveling:dungeon_dimension_c");
        h.putString("dungeon", "slrdungeons:test_native_dungeon"); h.putString("encounter", "r0:hostiles");
        h.putLong("at", at); h.putDouble("damage", 3.5); return h;
    }
    private static CompoundTag achievement(String kind, int source, long renewed, CompoundTag... hits) {
        var a = new CompoundTag(); a.putString("mechanic", kind); var rows = new ListTag();
        for (var h : hits) rows.add(h); a.put("hits", rows);
        var s = new CompoundTag(); s.putUUID("source", proof(source)); s.putUUID("cast", proof(source + 100));
        s.putLong("renewed_at", renewed); s.putInt("paid_mana", 7); a.put("support", s); return a;
    }
    private static CompoundTag specimen(int achievements, boolean victory, boolean complete) {
        var t = new CompoundTag(); t.putInt("schema", 1); t.putInt("rules", 1); t.putUUID("owner", id(1));
        t.putUUID("identity", proof(1)); t.putUUID("parent_attempt", id(2)); t.putUUID("parent_return", id(8));
        t.putLong("started_at", 221); t.putLong("revision", 100); var rows = new ListTag();
        rows.add(achievement("SUSTAINED_MANIFESTATION", 500, 240, hit(10, "GASTER", 800, 250), hit(11, "BONES", 800, 270)));
        if (achievements >= 2) {
            var a = achievement("TERRITORIAL_CONTROL", 501, 280, hit(12, "GASTER", 801, 290));
            var c = new CompoundTag(); c.putUUID("event", proof(700)); c.putUUID("source", proof(701)); c.putUUID("cast", proof(702));
            c.putUUID("target", proof(801)); c.putLong("applied_at", 281); c.putLong("moved_at", 282); c.putDouble("distance", .5);
            a.put("control", c); rows.add(a);
        }
        if (achievements >= 3) rows.add(achievement("GATE_COORDINATION", 502, 300, hit(13, "GASTER", 801, 310), hit(14, "BONES", 802, 330)));
        t.put("achievements", rows);
        if (victory) {
            var v = new CompoundTag(); v.putUUID("death", proof(710)); v.put("fatal", hit(15, "GASTER", 803, 350));
            v.putLong("died_at", 350); v.putLong("confirmed_at", 351); v.putLong("cleared_at", 350);
            v.putUUID("checkpoint", proof(711)); t.put("victory", v);
        }
        if (complete) {
            var c = new CompoundTag(); c.putUUID("receipt", proof(712)); c.putLong("at", 352); c.putLong("revision", 100); t.put("completion", c);
        }
        return t;
    }
    private static CompoundTag history(CompoundTag record) {
        var t = journal(AuthorityLedgerFixtures.complete(), encounter(LastJudgmentInheritance.State.RETURNED, 0));
        t.putInt("schema", 3); var rows = new ListTag(); if (record != null) rows.add(record); t.put("judgment_completions", rows); return t;
    }
    /** Shared codec specimen only; no private native publication capability. */
    static CompoundTag completeJournalSpecimen() { return history(specimen(3, true, true)); }
    private static CompoundTag achievement(CompoundTag record, int index) { return record.getList("achievements", Tag.TAG_COMPOUND).getCompound(index); }
    private static CompoundTag hit(CompoundTag record, int row, int index) { return achievement(record, row).getList("hits", Tag.TAG_COMPOUND).getCompound(index); }
    private static void rejected(CompoundTag history) {
        var exact = history.copy(); assertThrows(IllegalArgumentException.class, () -> AuthorityLedgerCodec.read(history)); assertEquals(exact, history);
    }
    private static CompoundTag otherOwner(CompoundTag original) {
        var result = original.copy(); translateIdentities(result); return result;
    }
    private static void translateIdentities(CompoundTag tag) {
        for (var key : List.copyOf(tag.getAllKeys())) {
            if (tag.hasUUID(key)) {
                var before = tag.getUUID(key); tag.putUUID(key, new UUID(before.getMostSignificantBits(), before.getLeastSignificantBits() + 1000));
            } else if (tag.get(key) instanceof CompoundTag child) translateIdentities(child);
            else if (tag.get(key) instanceof ListTag rows) for (var row : rows)
                if (row instanceof CompoundTag child) translateIdentities(child);
        }
    }
    private static CompoundTag twoOwners(CompoundTag first, CompoundTag second) {
        var raw = journal(AuthorityLedgerFixtures.complete(), encounter(LastJudgmentInheritance.State.RETURNED, 0),
                encounter(LastJudgmentInheritance.State.RETURNED, 1000));
        raw.putInt("schema", 3); var rows = new ListTag(); rows.add(first); rows.add(second); raw.put("judgment_completions", rows); return raw;
    }

    @Test void threeMechanicsAndNativeVictoryRemainSeparateFromTheFinalCheckpoint() {
        for (int count = 1; count <= 3; count++) {
            var raw = specimen(count, false, false); var read = JudgmentCompletion.read(raw);
            assertEquals(raw, read.write()); assertFalse(read.completed()); assertTrue(read.victory().isEmpty());
            assertEquals(count == 3, read.portfolioReady());
        }
        var won = JudgmentCompletion.read(specimen(3, true, false)); assertTrue(won.portfolioReady()); assertFalse(won.completed());
        var complete = JudgmentCompletion.read(specimen(3, true, true)); assertTrue(complete.completed());
        assertEquals(0, JudgmentCompletion.class.getConstructors().length);
    }
    @Test void legacyAuthorityAndOriginalPartialRemainByteExactAcrossCompletionReopen() {
        var raw = history(specimen(3, true, true)); var expected = raw.copy(); var decoded = AuthorityLedgerCodec.read(raw);
        assertEquals(expected, AuthorityLedgerCodec.write(decoded)); assertEquals(expected, raw);
        assertEquals(AuthorityLedgerFixtures.complete().progress(), decoded.progress());
        assertEquals(AuthorityLedgerFixtures.complete().transactions(), decoded.transactions());
        assertEquals(AuthorityLedgerFixtures.complete().fragments(), decoded.fragments());
        assertEquals(encounter(LastJudgmentInheritance.State.RETURNED, 0), decoded.lastJudgments().get(id(2)).write());
        assertTrue(decoded.judgmentCompletions().get(id(1)).matches(decoded.lastJudgments().get(id(2))));
        var state = owner(raw); var saved = state.save(new CompoundTag(), null); var reopened = PowerPolicySavedData.load(saved, null);
        assertTrue(state.healthy()); assertTrue(reopened.healthy()); assertEquals(saved, reopened.save(new CompoundTag(), null));
    }
    @Test void noOldCompleteStageOrUnreturnedParentCanCreateTheNewLineage() {
        assertTrue(AuthorityLedgerFixtures.complete().judgmentCompletions().isEmpty());
        var noParent = history(specimen(3, true, true)); noParent.put("last_judgments", new ListTag()); rejected(noParent);
        for (var state : LastJudgmentInheritance.State.values()) if (state != LastJudgmentInheritance.State.RETURNED) {
            var tag = history(specimen(3, true, true)); var parents = new ListTag(); parents.add(encounter(state, 0)); tag.put("last_judgments", parents); rejected(tag);
        }
        for (String field : List.of("owner", "parent_attempt", "parent_return")) {
            var record = specimen(3, true, true); record.putUUID(field, proof(999)); rejected(history(record));
        }
    }
    @Test void firstSourceEntryOrIdleTimeCannotReplaceRealContinuingPayment() {
        for (int row = 0; row < 3; row++) {
            var record = specimen(3, true, true); achievement(record, row).getCompound("support").putInt("paid_mana", 0); rejected(history(record));
            record = specimen(3, true, true); achievement(record, row).getCompound("support").putLong("renewed_at", 220); rejected(history(record));
            record = specimen(3, true, true); achievement(record, row).getCompound("support").putLong("renewed_at", 400); rejected(history(record));
        }
    }
    @Test void copiedCastRepeatedTargetAndCrossInstancePairsCannotFillTheTwoTechniqueGoals() {
        for (int row : List.of(0, 2)) {
            var record = specimen(3, true, true); hit(record, row, 1).putUUID("cast", hit(record, row, 0).getUUID("cast")); rejected(history(record));
            record = specimen(3, true, true); hit(record, row, 1).putString("attack", hit(record, row, 0).getString("attack")); rejected(history(record));
            record = specimen(3, true, true); hit(record, row, 1).putUUID("instance", proof(901)); rejected(history(record));
        }
        var sameTarget = specimen(3, true, true); hit(sameTarget, 2, 1).putUUID("target", hit(sameTarget, 2, 0).getUUID("target")); rejected(history(sameTarget));
        var reused = specimen(3, true, true); hit(reused, 2, 0).putUUID("event", hit(reused, 0, 0).getUUID("event")); rejected(history(reused));
    }
    @Test void thirdAchievementCannotConsumeTheLastSlotWithoutThreeDistinctNativeBodies() {
        var record = specimen(3, false, false);
        hit(record, 2, 1).putUUID("target", proof(800)); // Both Gate targets remain distinct; the overall portfolio has only two.
        rejected(history(record));
        var partial = specimen(2, false, false);
        assertEquals(2, AuthorityLedgerCodec.read(history(partial)).judgmentCompletions().get(id(1)).achievements().size());
    }
    @Test void OriginalCastsCannotBecomeOtherOwnersSupportControlOrLaterEvents() {
        var first = specimen(3, true, true); var second = otherOwner(first);
        assertEquals(2, AuthorityLedgerCodec.read(twoOwners(first, second)).judgmentCompletions().size());
        List<Consumer<CompoundTag>> copies = List.of(
                r -> hit(r, 0, 0).putUUID("cast", hit(first, 0, 0).getUUID("cast")),
                r -> achievement(r, 0).getCompound("support").putUUID("cast", achievement(first, 0).getCompound("support").getUUID("cast")),
                r -> achievement(r, 1).getCompound("control").putUUID("cast", achievement(first, 1).getCompound("control").getUUID("cast")),
                r -> hit(r, 0, 0).putUUID("event", achievement(first, 0).getCompound("support").getUUID("cast")));
        for (var change : copies) { var copy = otherOwner(first); change.accept(copy); rejected(twoOwners(first, copy)); }
    }
    @Test void controlNeedsActualLaterMotionAndPromptSameBodyPaidFollowup() {
        List<Consumer<CompoundTag>> changes = List.of(
                c -> c.putUUID("target", proof(999)), c -> c.putDouble("distance", 0), c -> c.putDouble("distance", Double.NaN),
                c -> c.putLong("moved_at", 281), c -> c.putLong("moved_at", 291), c -> c.putLong("applied_at", 279));
        for (var change : changes) { var record = specimen(3, true, true); change.accept(achievement(record, 1).getCompound("control")); rejected(history(record)); }
        var late = specimen(3, true, true); hit(late, 1, 0).putLong("at", 383); rejected(history(late));
        var absent = specimen(3, true, true); achievement(absent, 1).remove("control"); rejected(history(absent));
    }
    @Test void paidFatalDeathMustFollowThePortfolioAndARealCompletedInstance() {
        List<Consumer<CompoundTag>> changes = List.of(
                v -> v.getCompound("fatal").putDouble("damage", 0), v -> v.getCompound("fatal").putDouble("damage", Double.POSITIVE_INFINITY),
                v -> v.putLong("died_at", 351), v -> v.putLong("confirmed_at", 350), v -> v.putLong("cleared_at", 349),
                v -> v.putLong("cleared_at", 352), v -> v.putUUID("death", hit(specimen(3, true, true), 0, 0).getUUID("event")));
        for (var change : changes) { var record = specimen(3, true, true); change.accept(record.getCompound("victory")); rejected(history(record)); }
        rejected(history(specimen(2, true, true))); rejected(history(specimen(3, false, true)));
        var premature = specimen(3, true, true); premature.getCompound("victory").getCompound("fatal").putLong("at", 320);
        premature.getCompound("victory").putLong("died_at", 320); rejected(history(premature));
    }
    @Test void oneFatalTechniqueHitMayAlsoHaveItsSeparateNativeDeathAndClearProof() {
        var record = specimen(3, true, true); var v = record.getCompound("victory"); v.put("fatal", hit(record, 2, 1).copy());
        v.putLong("died_at", 330); v.putLong("confirmed_at", 331); v.putLong("cleared_at", 330);
        assertTrue(AuthorityLedgerCodec.read(history(record)).judgmentCompletions().get(id(1)).completed());
        v.getCompound("fatal").putDouble("damage", 99); rejected(history(record));
    }
    @Test void copiedPartialEventsAndUnknownFlagsCannotMasqueradeAsPostPartialAchievements() {
        var copy = specimen(3, true, true); hit(copy, 0, 0).putUUID("event", id(6)); rejected(history(copy));
        copy = specimen(3, true, true); hit(copy, 0, 0).putUUID("cast", id(5)); rejected(history(copy));
        for (String field : List.of("stage", "level", "mastery", "complete", "trial_mask")) {
            var record = specimen(3, true, true); record.putString(field, "COMPLETE"); rejected(history(record));
        }
        var future = specimen(3, true, true); future.putInt("rules", 2); rejected(history(future));
        var wrongType = specimen(3, true, true); wrongType.getCompound("completion").putInt("at", 352); rejected(history(wrongType));
    }
    @Test void genericOriginalOwnerCannotImportOrReplaceEvenValidDecodedCompletionReadouts() {
        var state = owner(history(specimen(1, false, false))); assertTrue(state.healthy()); var before = state.authority();
        var original = state.save(new CompoundTag(), null);
        for (var record : List.of(specimen(1, false, false), specimen(3, true, true))) {
            var tag = history(record); tag.putLong("revision", before.revision() + 1); var next = AuthorityLedgerCodec.read(tag);
            assertThrows(IllegalArgumentException.class, () -> state.changeAuthority(state.revision(), before, next));
            assertSame(before, state.authority()); assertEquals(original, state.save(new CompoundTag(), null));
        }
        assertFalse(state.changeJudgmentCompletion(state.revision(), before, null));
        assertThrows(IllegalArgumentException.class, () -> before.advanceJudgmentCompletion(null));
        assertEquals(original, state.save(new CompoundTag(), null));
    }
    @Test void genuineFragmentTransactionsCarryExactParentAndCompletionObjectsUnchanged() {
        var state = owner(history(specimen(3, true, true))); var before = state.authority();
        var proof = new AuthorityLedger.Provenance(proof(950), "test:later_boss", "minecraft:overworld", proof(951), 1000);
        var next = before.discoverNone(proof);
        assertSame(before.lastJudgments().get(id(2)), next.lastJudgments().get(id(2)));
        assertSame(before.judgmentCompletions().get(id(1)), next.judgmentCompletions().get(id(1)));
        assertTrue(state.changeAuthority(state.revision(), before, next));
        assertEquals(3, state.authority().schema()); assertEquals(before.progress(), state.authority().progress());
    }
    @Test void malformedCompletionQuarantinesAndPreservesTheEntireOriginalOwner() {
        var raw = history(specimen(3, true, true)); raw.getList("judgment_completions", Tag.TAG_COMPOUND).getCompound(0).putUUID("parent_return", proof(999));
        var saved = PowerPolicySavedData.newAlpha2Policy(PowerPolicy.defaults()).save(new CompoundTag(), null);
        saved.putLong("revision", 100); saved.put(AuthorityLedgerCodec.TAG_KEY, raw); saved.putString("original_unrelated_owner", "unchanged");
        var exact = saved.copy(); var owner = PowerPolicySavedData.load(saved, null);
        assertFalse(owner.healthy()); assertEquals(exact, saved); assertEquals(exact, owner.save(new CompoundTag(), null));
        assertThrows(IllegalStateException.class, () -> owner.changeJudgmentCompletion(owner.revision(), owner.authority(), null));
    }
    @Test void boundedHistoryAndExactSchemaKeysAreEnforcedBeforePublication() {
        var over = history(null); var rows = over.getList("judgment_completions", Tag.TAG_COMPOUND);
        for (int i = 0; i <= AuthorityLedger.MAX_JUDGMENT_COMPLETIONS; i++) rows.add(new CompoundTag()); rejected(over);
        var old = history(specimen(1, false, false)); old.putInt("schema", 2); rejected(old);
        var future = history(null); future.putInt("schema", 5); rejected(future);
        var missing = history(null); missing.remove("judgment_completions"); rejected(missing);
        var duplicate = history(specimen(1, false, false)); duplicate.getList("judgment_completions", Tag.TAG_COMPOUND).add(specimen(1, false, false)); rejected(duplicate);
    }
}

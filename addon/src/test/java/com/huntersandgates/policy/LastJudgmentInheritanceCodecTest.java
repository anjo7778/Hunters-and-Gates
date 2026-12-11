package com.huntersandgates.policy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.LastJudgmentInheritance.State.*;
import static com.huntersandgates.policy.LastJudgmentInheritanceFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

/** Codec and original-owner rejection controls; these never claim actual boss gameplay. */
final class LastJudgmentInheritanceCodecTest {
    @Test void legacyFragmentLineageRetainsItsExactSchemaAndNoEncounterAward() {
        for (var old : List.of(AuthorityLedger.empty(), AuthorityLedgerFixtures.issued(), AuthorityLedgerFixtures.complete())) {
            var tag = AuthorityLedgerCodec.write(old); assertEquals(1, tag.getInt("schema")); assertFalse(tag.contains("last_judgments"));
            var reopened = AuthorityLedgerCodec.read(tag); assertEquals(tag, AuthorityLedgerCodec.write(reopened));
            assertTrue(reopened.lastJudgments().isEmpty());
            assertTrue(reopened.lastJudgmentInheritance(AuthorityLedgerFixtures.PLAYER).isEmpty());
            assertEquals(old.progress(), reopened.progress()); assertEquals(old.fragments(), reopened.fragments());
        }
    }

    @Test void everyBoundedJournalStateRoundTripsWithoutInventingCompletion() {
        for (var state : LastJudgmentInheritance.State.values()) {
            var tag = journal(AuthorityLedger.empty(), encounter(state, 0)); var before = tag.copy();
            var decoded = AuthorityLedgerCodec.read(tag); var original = decoded.lastJudgments().get(id(2));
            assertEquals(before, tag); assertEquals(before, AuthorityLedgerCodec.write(decoded)); assertEquals(state, original.state());
            assertEquals(state == RETURNED, decoded.lastJudgmentInheritance(PowerHolder.player(id(1))).isPresent());
            assertEquals(state == RESERVED || state == ARMED || state == DEFEATED || state == FAILED_RETURN_PENDING,
                    decoded.lastJudgmentReturnPending(PowerHolder.player(id(1))));
            assertTrue(decoded.lastJudgmentInheritance(PowerHolder.nativeHunter(id(1))).isEmpty());
            assertTrue(decoded.lastJudgmentInheritance(PowerHolder.entityHunter(id(1))).isEmpty());
            assertTrue(decoded.lastJudgmentInheritance(PowerHolder.player(id(999))).isEmpty());
            assertTrue(decoded.progress().isEmpty()); assertTrue(decoded.fragments().isEmpty());
            assertThrows(UnsupportedOperationException.class, () -> decoded.lastJudgments().clear());
        }
    }

    @Test void encounterHistoryAndExistingCompleteFragmentHistoryKeepDistinctOrigins() {
        var legacy = AuthorityLedgerFixtures.complete(); var tag = journal(legacy, encounter(RETURNED, 0));
        var decoded = AuthorityLedgerCodec.read(tag);
        assertEquals(legacy.progress(), decoded.progress()); assertEquals(legacy.fragments(), decoded.fragments());
        assertEquals(legacy.attempts(), decoded.attempts()); assertEquals(legacy.transactions(), decoded.transactions());
        assertEquals(legacy.discoveries(), decoded.discoveries());
        assertTrue(decoded.progress(PowerHolder.player(id(1)), "judgment").isEmpty());
        assertEquals(tag, AuthorityLedgerCodec.write(decoded));
    }

    @Test void genericSavedOwnerRejectsAddedRemovedAndDecodedCopiedCertificatesWithoutMutation() {
        var tag = journal(AuthorityLedger.empty(), encounter(RETURNED, 0)); var state = owner(tag); assertTrue(state.healthy());
        var original = state.authority(); var exact = state.save(new CompoundTag(), null); var changes = new ArrayList<CompoundTag>();
        // Even an identical decoded readout lacks the private native writer's capability.
        changes.add(tag.copy());
        var removed = tag.copy(); removed.put("last_judgments", new ListTag()); changes.add(removed);
        var added = tag.copy(); added.getList("last_judgments", Tag.TAG_COMPOUND).add(encounter(RETURNED, 100)); changes.add(added);
        for (var proposed : changes) {
            proposed.putLong("revision", original.revision() + 1); var decoded = AuthorityLedgerCodec.read(proposed);
            assertThrows(IllegalArgumentException.class, () -> state.changeAuthority(state.revision(), original, decoded));
            assertSame(original, state.authority()); assertEquals(exact, state.save(new CompoundTag(), null));
        }
        var noHistory = new PowerPolicySavedData(PowerPolicy.defaults(), false); var absent = noHistory.authority();
        var injected = journal(absent, encounter(RESERVED, 0)); injected.putLong("revision", 1);
        assertThrows(IllegalArgumentException.class, () -> noHistory.changeAuthority(noHistory.revision(), absent, AuthorityLedgerCodec.read(injected)));
        assertSame(absent, noHistory.authority());
    }

    @Test void legitimateFragmentTransactionsRetainExactEncounterObjectsAndContinueNormally() {
        var state = owner(journal(AuthorityLedger.empty(), encounter(RETURNED, 0))); var original = state.authority();
        var next = original.discoverNone(AuthorityLedgerFixtures.PROOF);
        assertSame(original.lastJudgments().get(id(2)), next.lastJudgments().get(id(2)));
        assertTrue(state.changeAuthority(state.revision(), original, next));
        assertFalse(state.authority().discoveries().get(AuthorityLedgerFixtures.PROOF.event()).found());
        var saved = state.save(new CompoundTag(), null); var reopened = PowerPolicySavedData.load(saved, null);
        assertTrue(reopened.healthy()); assertEquals(saved, reopened.save(new CompoundTag(), null));
        assertEquals(1, reopened.sansRangedVersion()); assertEquals(1, reopened.sharedProgressionVersion());
    }

    @Test void nativePaidDeathAndReturnCannotBeCopiedToAnotherActorBodySessionOrAttempt() {
        List<Consumer<CompoundTag>> mutations = List.of(
                t -> t.putUUID("owner", id(999)), t -> t.putUUID("boss", id(999)), t -> t.putUUID("session", id(999)),
                t -> t.putUUID("attempt", id(999)), t -> t.getCompound("death").putUUID("actor", id(999)),
                t -> t.getCompound("death").putUUID("target", id(999)), t -> t.getCompound("death").putUUID("session", id(999)),
                t -> t.getCompound("returned").putUUID("actor", id(999)), t -> t.getCompound("returned").putUUID("attempt", id(999)));
        for (var mutation : mutations) { var t = encounter(RETURNED, 0); mutation.accept(t); rejected(journal(AuthorityLedger.empty(), t)); }
    }

    @Test void originalBossCastDeathPaymentAndReturnIdentitiesCannotPayAnotherEncounter() {
        for (String key : List.of("boss", "session", "cast", "paid_event", "death_event", "receipt")) {
            var first = encounter(RETURNED, 0); var second = encounter(RETURNED, 100);
            if (key.equals("boss")) { second.putUUID(key, first.getUUID(key)); second.getCompound("death").putUUID("target", first.getUUID(key)); }
            else if (key.equals("session")) { second.putUUID(key, first.getUUID(key)); second.getCompound("death").putUUID(key, first.getUUID(key)); }
            else if (key.equals("receipt")) second.getCompound("returned").putUUID(key, first.getCompound("returned").getUUID(key));
            else second.getCompound("death").putUUID(key, first.getCompound("death").getUUID(key));
            rejected(journal(AuthorityLedger.empty(), first, second));
        }
        var legacy = AuthorityLedgerFixtures.complete(); var copy = encounter(RETURNED, 0);
        copy.getCompound("death").putUUID("paid_event", legacy.attempts().values().iterator().next().facts().keySet().iterator().next());
        rejected(journal(legacy, copy));
    }

    @Test void unreturnedHistoryBlocksRetryAndOneOwnerCannotReceiveTwoInheritances() {
        for (var prior : List.of(RESERVED, ARMED, DEFEATED, RETURNED, FAILED_RETURN_PENDING)) {
            var first = encounter(prior, 0); var second = encounter(RETURNED, 100); sameOwner(second);
            second.putLong("reserved_revision", 4); second.putLong("admitted_at", 230);
            second.getCompound("death").putLong("paid_at", 240); second.getCompound("death").putLong("died_at", 250);
            second.getCompound("death").putLong("confirmed_at", 251); second.getCompound("returned").putLong("at", 260);
            second.getCompound("returned").putLong("revision", 6);
            rejected(journal(AuthorityLedger.empty(), first, second));
        }
        var failed = encounter(FAILED_RETURNED, 0); var retry = encounter(RESERVED, 100); sameOwner(retry);
        retry.putLong("reserved_revision", 4); retry.putLong("admitted_at", 230);
        var valid = journal(AuthorityLedger.empty(), failed, retry);
        assertEquals(valid, AuthorityLedgerCodec.write(AuthorityLedgerCodec.read(valid)));
        retry.putLong("reserved_revision", 3); rejected(journal(AuthorityLedger.empty(), failed, retry));
    }

    @Test void zeroMalformedOrPrematurePaymentDeathAndReturnAreNeverCompletionProof() {
        List<Consumer<CompoundTag>> mutations = List.of(
                t -> t.getCompound("death").putInt("mana", 0), t -> t.getCompound("death").putInt("mana", -1),
                t -> t.getCompound("death").putDouble("damage", 0), t -> t.getCompound("death").putDouble("damage", Double.NaN),
                t -> t.getCompound("death").putDouble("damage", Double.POSITIVE_INFINITY), t -> t.getCompound("death").putLong("paid_at", 99),
                t -> t.getCompound("death").putLong("paid_at", 201), t -> t.getCompound("death").putLong("confirmed_at", 200),
                t -> t.getCompound("returned").putLong("at", 200), t -> t.getCompound("returned").putLong("revision", 1),
                t -> t.putLong("reserved_revision", 101), t -> t.getCompound("returned").putLong("revision", 101),
                t -> t.getCompound("home").putDouble("x", Double.NaN), t -> t.getCompound("home").putFloat("yaw", Float.POSITIVE_INFINITY),
                t -> t.getCompound("home").putString("dimension", "minecraft:the_nether"));
        for (var mutation : mutations) { var t = encounter(RETURNED, 0); mutation.accept(t); rejected(journal(AuthorityLedger.empty(), t)); }
    }

    @Test void orderedAbortedAdmissionsMayRetainTheirActualUnchangedNativeSession() {
        var failed = encounter(FAILED_RETURNED, 0); var retry = encounter(RESERVED, 100); sameOwner(retry);
        retry.putUUID("session", failed.getUUID("session"));
        retry.putLong("reserved_revision", 4); retry.putLong("admitted_at", 230);
        var tag = journal(AuthorityLedger.empty(), failed, retry); var exact = tag.copy();
        var reopened = AuthorityLedgerCodec.read(tag);
        assertEquals(exact, tag); assertEquals(exact, AuthorityLedgerCodec.write(reopened));
        assertTrue(reopened.lastJudgmentInheritance(PowerHolder.player(id(1))).isEmpty());
        assertTrue(reopened.lastJudgmentReturnPending(PowerHolder.player(id(1))));
        retry.putUUID("session", failed.getCompound("returned").getUUID("receipt"));
        rejected(journal(AuthorityLedger.empty(), failed, retry));
        retry.putUUID("session", failed.getUUID("session")); retry.putUUID("owner", id(101));
        rejected(journal(AuthorityLedger.empty(), failed, retry));
    }

    @Test void unknownOriginsVersionsStatesPhaseFlagsAndMissingProofAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> AuthorityLedgerCodec.read(null));
        List<Consumer<CompoundTag>> mutations = List.of(
                t -> t.putInt("schema", 2), t -> t.putInt("baseline", 2), t -> t.putString("origin", "native_absolute_being_boss_v1"),
                t -> t.putString("state", "COMPLETE"), t -> t.putString("dimension", "minecraft:overworld"),
                t -> t.putBoolean("six_phases", true), t -> t.putString("stage", "PARTIAL"),
                t -> t.remove("death"), t -> t.remove("returned"), t -> t.putString("owner", id(1).toString()),
                t -> t.getCompound("death").putDouble("mana", 40), t -> t.getCompound("death").putUUID("cast", id(2)));
        for (var mutation : mutations) { var t = encounter(RETURNED, 0); mutation.accept(t); rejected(journal(AuthorityLedger.empty(), t)); }
        var duplicate = encounter(RETURNED, 0); rejected(journal(AuthorityLedger.empty(), duplicate, duplicate));
        var oldWithNewTag = journal(AuthorityLedger.empty(), duplicate); oldWithNewTag.putInt("schema", 1); rejected(oldWithNewTag);
        var future = journal(AuthorityLedger.empty(), duplicate); future.putInt("schema", 3); rejected(future);
    }

    @Test void oversizedHistoryIsRefusedBeforeDecodingOrMutatingOriginalRows() {
        var t = journal(AuthorityLedger.empty()); var rows = t.getList("last_judgments", Tag.TAG_COMPOUND);
        for (int i = 0; i <= AuthorityLedger.MAX_LAST_JUDGMENTS; i++) rows.add(new CompoundTag());
        rejected(t);
    }

    @Test void malformedEncounterQuarantinesAndPreservesTheWholeOriginalWorldAndFragmentLineage() {
        var tag = journal(AuthorityLedgerFixtures.complete(), encounter(RETURNED, 0));
        tag.getList("last_judgments", Tag.TAG_COMPOUND).getCompound(0).getCompound("death").putInt("mana", 0);
        var saved = PowerPolicySavedData.newAlpha2Policy(PowerPolicy.defaults()).save(new CompoundTag(), null);
        saved.putLong("revision", 100); saved.putString("unrelated_original_metadata", "retain exactly"); saved.put(AuthorityLedgerCodec.TAG_KEY, tag);
        var exact = saved.copy(); var quarantined = PowerPolicySavedData.load(saved, null);
        assertFalse(quarantined.healthy()); assertFalse(quarantined.isDirty());
        assertEquals(exact, saved); assertEquals(exact, quarantined.save(new CompoundTag(), null));
        assertThrows(IllegalStateException.class, () -> quarantined.changeAuthority(quarantined.revision(), quarantined.authority(), AuthorityLedger.empty()));
    }

    @Test void publicReadoutsHaveNoPublicCertificateOrPaidEvidenceConstructor() {
        assertEquals(0, LastJudgmentInheritance.class.getConstructors().length);
        assertEquals(0, LastJudgmentInheritance.PaidDeath.class.getConstructors().length);
        assertEquals(0, LastJudgmentInheritance.Return.class.getConstructors().length);
    }

    @Test void missingPrivateNativeWriterCannotPublishEvenTheOriginalWorldOwner() {
        var saved = new PowerPolicySavedData(PowerPolicy.defaults(), false); var before = saved.authority();
        var exact = saved.save(new CompoundTag(), null);
        assertFalse(saved.changeLastJudgment(saved.revision(), before, null));
        assertThrows(IllegalArgumentException.class, () -> before.advanceLastJudgment(null));
        assertSame(before, saved.authority()); assertEquals(exact, saved.save(new CompoundTag(), null));
    }

    private static void sameOwner(CompoundTag t) {
        t.putUUID("owner", id(1)); if (t.contains("death")) t.getCompound("death").putUUID("actor", id(1));
        if (t.contains("returned")) t.getCompound("returned").putUUID("actor", id(1));
    }
    private static void rejected(CompoundTag t) {
        var original = t.copy(); assertThrows(IllegalArgumentException.class, () -> AuthorityLedgerCodec.read(t)); assertEquals(original, t);
    }
}

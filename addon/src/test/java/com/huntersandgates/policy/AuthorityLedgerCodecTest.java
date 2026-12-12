package com.huntersandgates.policy;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.AuthorityLedger.*;
import static com.huntersandgates.policy.AuthorityLedgerFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

final class AuthorityLedgerCodecTest {
    @Test void pendingTerminalCancelledAndEarnedHistoriesRoundTripWithoutRecoveryMutation() {
        var states = List.of(AuthorityLedger.empty(), AuthorityLedger.empty().discoverNone(PROOF), prepared(), prepared().cancel(ISSUE, 101),
                issued(), issued().prepareTransfer(id(50), FRAGMENT, 1, INVENTORY, PLAYER_LOT, 110),
                issued().prepareTransfer(id(50), FRAGMENT, 1, INVENTORY, PLAYER_LOT, 110).commit(id(50), id(51), 111),
                activeAttunement().abandonAttempt(ATTUNE, 111), earnedAttunement().prepareConsumption(CONSUME, FRAGMENT, 1, ATTUNE, 112),
                earnedAttunement().prepareConsumption(CONSUME, FRAGMENT, 1, ATTUNE, 112).commit(CONSUME, CONSUME_RECEIPT, 113),
                attuned(), partial(), complete());
        for (var state : states) {
            var saved = AuthorityLedgerCodec.write(state); var before = saved.copy(); var loaded = AuthorityLedgerCodec.read(saved);
            assertEquals(before, saved);
            assertEquals(saved, AuthorityLedgerCodec.write(loaded));
            assertEquals(state.fragments(), loaded.fragments());
            assertEquals(state.transactions(), loaded.transactions());
            assertEquals(state.attempts(), loaded.attempts());
            assertEquals(state.progress(), loaded.progress());
        }
    }

    @Test void physicalEventsDoNotAcquireInventedSpellCastIdsDuringPersistence() {
        var loaded = AuthorityLedgerCodec.read(AuthorityLedgerCodec.write(partial()));
        assertNull(loaded.attempts().get(ATTUNE).facts().get(ATTUNE_FACT.event()).nativeCast());
        assertEquals(PARTIAL_FACT.nativeCast(), loaded.attempts().get(PARTIAL).facts().get(PARTIAL_FACT.event()).nativeCast());
    }

    @Test void wrongTypesUnknownFieldsFutureSchemaAndDuplicateRecordsNeverNormalizeSilently() {
        var valid = AuthorityLedgerCodec.write(issued()); var mutations = new ArrayList<CompoundTag>();
        var future = valid.copy(); future.putInt("schema", 2); mutations.add(future);
        var revision = valid.copy(); revision.putInt("revision", 2); mutations.add(revision);
        var extra = valid.copy(); extra.putBoolean("god_granted", true); mutations.add(extra);
        var missing = valid.copy(); missing.remove("transactions"); mutations.add(missing);
        var bool = valid.copy(); bool.getCompound("settings").putByte("npc_complete", (byte) 2); mutations.add(bool);
        var wrongList = valid.copy(); var strings = new ListTag(); strings.add(StringTag.valueOf("untrusted")); wrongList.put("fragments", strings); mutations.add(wrongList);
        var duplicate = valid.copy(); duplicate.getList("fragments", 10).add(duplicate.getList("fragments", 10).getCompound(0).copy()); mutations.add(duplicate);
        var zero = valid.copy(); zero.getList("fragments", 10).getCompound(0).putUUID("id", new java.util.UUID(0, 0)); mutations.add(zero);
        var settings = valid.copy(); settings.getCompound("settings").getList("npc_access", 10).remove(0); mutations.add(settings);
        for (var malformed : mutations) assertRejectedWithoutMutation(malformed);
    }

    @Test void plausibleFinalFragmentCannotHideForeignCustodyRevisionOrMissingOriginalReceipts() {
        var valid = AuthorityLedgerCodec.write(issued()); var mutations = new ArrayList<CompoundTag>();
        var foreign = valid.copy(); foreign.getList("fragments", 10).getCompound(0).getCompound("custody").putUUID("owner", id(99)); mutations.add(foreign);
        var revision = valid.copy(); revision.getList("fragments", 10).getCompound(0).putLong("revision", 2); mutations.add(revision);
        var materialized = valid.copy(); materialized.getList("fragments", 10).getCompound(0).putBoolean("issued", false); mutations.add(materialized);
        var dangling = valid.copy(); dangling.put("transactions", new ListTag()); mutations.add(dangling);
        var missingSource = valid.copy(); missingSource.put("discoveries", new ListTag()); mutations.add(missingSource);
        var forgedConsumption = valid.copy(); forgedConsumption.getList("fragments", 10).getCompound(0).putBoolean("consumed", true); mutations.add(forgedConsumption);
        for (var malformed : mutations) assertRejectedWithoutMutation(malformed);
    }

    @Test void duplicateNativeReceiptAndBackwardCustodyHistoryAreRejected() {
        var moved = issued().prepareTransfer(id(50), FRAGMENT, 1, INVENTORY, PLAYER_LOT, 110).commit(id(50), id(51), 111);
        var duplicate = AuthorityLedgerCodec.write(moved); transaction(duplicate, id(50)).putUUID("native_receipt", ISSUE_RECEIPT);
        assertRejectedWithoutMutation(duplicate);
        var backward = AuthorityLedgerCodec.write(moved); transaction(backward, id(50)).putLong("started_at", 100);
        assertRejectedWithoutMutation(backward);
        var skip = AuthorityLedgerCodec.write(moved); transaction(skip, id(50)).putLong("expected_revision", 2);
        assertRejectedWithoutMutation(skip);
    }

    @Test void alteredHolderPostConsumptionFactsAndPrematureLaterStageCannotGrantAuthorityOnLoad() {
        var valid = AuthorityLedgerCodec.write(complete()); var mutations = new ArrayList<CompoundTag>();
        var foreign = valid.copy(); attempt(foreign, ATTUNE).putString("holder", PowerHolder.player(id(99)).key()); mutations.add(foreign);
        var replaceable = valid.copy(); attempt(replaceable, ATTUNE).putString("holder", PowerHolder.entityHunter(PLAYER.id()).key()); mutations.add(replaceable);
        var lateFact = valid.copy(); attempt(lateFact, ATTUNE).getList("facts", 10).getCompound(0).putLong("tick", 113); mutations.add(lateFact);
        var premature = valid.copy(); attempt(premature, PARTIAL).putLong("started_at", 113); mutations.add(premature);
        var god = valid.copy(); attempt(god, COMPLETE).putString("stage", "GOD"); mutations.add(god);
        var reusedFact = valid.copy(); attempt(reusedFact, PARTIAL).getList("facts", 10).getCompound(0).putUUID("event", ATTUNE_FACT.event()); mutations.add(reusedFact);
        for (var malformed : mutations) assertRejectedWithoutMutation(malformed);
    }

    @Test void saturatedLedgerStillRoundTripsItsOriginalProofs() {
        var saved = AuthorityLedgerCodec.write(complete()); saved.putLong("revision", Long.MAX_VALUE);
        var loaded = AuthorityLedgerCodec.read(saved);
        assertEquals(saved, AuthorityLedgerCodec.write(loaded));
        assertEquals(Stage.COMPLETE, loaded.progress(PLAYER, "judgment").orElseThrow().stage());
        assertThrows(IllegalStateException.class, () -> loaded.discoverNone(new Provenance(id(90), "test:boss", "minecraft:overworld", id(91), 200)));
    }

    private static CompoundTag transaction(CompoundTag root, java.util.UUID id) {
        for (var raw : root.getList("transactions", 10)) if (((CompoundTag) raw).getUUID("id").equals(id)) return (CompoundTag) raw;
        throw new AssertionError("Missing test transaction");
    }
    private static CompoundTag attempt(CompoundTag root, java.util.UUID id) {
        for (var raw : root.getList("attempts", 10)) if (((CompoundTag) raw).getUUID("id").equals(id)) return (CompoundTag) raw;
        throw new AssertionError("Missing test attempt");
    }
    private static void assertRejectedWithoutMutation(CompoundTag malformed) {
        var original = malformed.copy();
        assertThrows(IllegalArgumentException.class, () -> AuthorityLedgerCodec.read(malformed));
        assertEquals(original, malformed);
    }
}

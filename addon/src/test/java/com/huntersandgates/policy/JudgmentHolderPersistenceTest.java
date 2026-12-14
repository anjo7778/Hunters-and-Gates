package com.huntersandgates.policy;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JudgmentHolderPersistenceTest {
    private final PowerHolder holder = PowerHolder.player(UUID.randomUUID());
    private final UUID receipt = UUID.randomUUID();
    private final PowerPolicySavedData data = dedicated(holder.id());

    private static PowerPolicySavedData dedicated(UUID id) {
        return PowerPolicySavedData.newWorldPolicy(true,true,java.util.Optional.empty(),null,id.toString());
    }

    @Test void dedicatedSelectionSurvivesReopenWithoutGrantingAnything() {
        var loaded = PowerPolicySavedData.load(save(), null);
        assertTrue(loaded.healthy());
        assertTrue(loaded.judgmentSelected(holder));
        assertFalse(loaded.judgmentSelected(PowerHolder.nativeHunter(holder.id())));
        assertFalse(loaded.judgmentSelected(PowerHolder.player(UUID.randomUUID())));
        assertNull(loaded.judgmentReceipt(holder));
        assertFalse(loaded.ownership().hasHolder(holder));
        // AuthorityLedger.empty() constructs a fresh instance on every call.
        // Compare all twelve fields directly, including maps omitted by older schemas.
        var expected = AuthorityLedger.empty();
        var actual = loaded.authority();
        assertAll(
                () -> assertEquals(expected.schema(), actual.schema()),
                () -> assertEquals(expected.revision(), actual.revision()),
                () -> assertEquals(expected.settings(), actual.settings()),
                () -> assertEquals(expected.fragments(), actual.fragments()),
                () -> assertEquals(expected.transactions(), actual.transactions()),
                () -> assertEquals(expected.discoveries(), actual.discoveries()),
                () -> assertEquals(expected.attempts(), actual.attempts()),
                () -> assertEquals(expected.progress(), actual.progress()),
                () -> assertEquals(expected.lastJudgments(), actual.lastJudgments()),
                () -> assertEquals(expected.judgmentCompletions(), actual.judgmentCompletions()),
                () -> assertEquals(expected.judgmentAscensions(), actual.judgmentAscensions()),
                () -> assertEquals(expected.monarchJourneys(), actual.monarchJourneys()),
                () -> assertFalse(loaded.save(new CompoundTag(),null).contains(AuthorityLedgerCodec.TAG_KEY)));
        assertEquals("sans",loaded.policy().playerStart().familyId());
        assertThrows(IllegalArgumentException.class, () -> PowerPolicySavedData.newWorldPolicy(
                true,true,java.util.Optional.empty(),null,"1-2-3-4-5"));
    }

    @Test void creationOwnerWinsAndNoExistingWorldOptsInFromSettingsAlone() {
        var explicit = java.util.Optional.of(data.policy());
        var owner = PowerPolicySavedData.newWorldPolicy(true,true,explicit,holder.id(),UUID.randomUUID().toString());
        assertTrue(owner.judgmentSelected(holder));
        for (var old : new PowerPolicySavedData[]{
                PowerPolicySavedData.newWorldPolicy(false,true,explicit,holder.id(),""),
                PowerPolicySavedData.newWorldPolicy(true,false,explicit,holder.id(),""),
                PowerPolicySavedData.newWorldPolicy(true,true,java.util.Optional.empty(),holder.id(),""),
                PowerPolicySavedData.newAlpha2Policy(data.policy())}) {
            assertFalse(old.judgmentSelected(holder));
            assertFalse(old.recordJudgment(holder,receipt));
            assertFalse(old.save(new CompoundTag(),null).contains("judgment_candidate"));
        }
    }

    @Test void mismatchedCandidateCannotClaimAReopenedReceipt() {
        assertTrue(data.recordJudgment(holder,receipt));
        var saved=save();
        saved.putUUID("judgment_candidate",UUID.randomUUID());
        var loaded=PowerPolicySavedData.load(saved,null);
        assertFalse(loaded.healthy());
        assertNull(loaded.judgmentReceipt(holder));
        assertEquals(saved,loaded.save(new CompoundTag(),null));
    }

    private CompoundTag save() { return data.save(new CompoundTag(), null); }

    @Test void enrollmentIsPlayerExclusiveAndNeverReplacesAnExistingHolder() {
        assertFalse(data.recordJudgment(PowerHolder.nativeHunter(holder.id()), receipt));
        assertFalse(data.recordJudgment(PowerHolder.entityHunter(holder.id()), receipt));
        var old = new PowerPolicySavedData(PowerPolicy.defaults(), false);
        assertFalse(old.recordJudgment(holder, receipt));
        assertTrue(data.recordJudgment(holder, receipt));
        long after = data.revision();
        assertFalse(data.replace(holder,"fire"));
        assertFalse(data.recordJudgment(holder, UUID.randomUUID()));
        assertFalse(data.recordJudgment(PowerHolder.player(UUID.randomUUID()), UUID.randomUUID()));
        assertEquals(after, data.revision());
        assertEquals(receipt, data.judgmentReceipt(holder));
    }

    @Test void rejectsDuplicateRegistrationAndIncompleteIndexes() {
        var partial = dedicated(holder.id());
        assertTrue(partial.markIncompleteOwnership());
        assertFalse(partial.recordJudgment(holder, receipt));
        assertTrue(data.recordJudgment(holder, receipt));
        var saved = save();
        var holders = saved.getList("holdings",Tag.TAG_COMPOUND);
        var second = holders.getCompound(0).copy();
        second.putString("holder",PowerHolder.player(UUID.randomUUID()).key());
        second.putUUID("judgment_initial",UUID.randomUUID());
        holders.add(second);
        var reopened = PowerPolicySavedData.load(saved,null);
        assertFalse(reopened.healthy());
        assertEquals(saved,reopened.save(new CompoundTag(),null));
    }

    @Test void nativeHolderRoundTripRetainsUnknownFieldsAndRejectsReplayedVictory() {
        var victim = UUID.randomUUID();
        assertTrue(data.recordJudgment(holder, receipt));
        assertFalse(data.witnessJudgment(holder, UUID.randomUUID(), "elite", victim));
        assertFalse(data.witnessJudgment(holder, receipt, "made_up", victim));
        assertTrue(data.witnessJudgment(holder, receipt, "elite", victim));
        assertTrue(data.witnessJudgment(holder, receipt, "karma", victim));
        var saved = save();
        saved.getList("holdings",Tag.TAG_COMPOUND).getCompound(0).putString("other","preserved");
        var loaded = PowerPolicySavedData.load(saved, null);
        assertTrue(loaded.healthy());
        assertEquals(receipt, loaded.judgmentReceipt(holder));
        loaded.judgmentHistory(holder).remove("elite");
        assertFalse(loaded.witnessJudgment(holder, receipt, "elite", victim));
        assertFalse(loaded.witnessJudgment(holder, receipt, "apex", victim));
        assertFalse(loaded.isDirty());
        assertEquals(saved, loaded.save(new CompoundTag(), null));
    }

    @Test void oneOutcomeCannotReplaceAnotherOrIdentifyTheOwner(){
        assertTrue(data.recordJudgment(holder,receipt));
        var event=UUID.randomUUID();
        assertTrue(data.witnessJudgment(holder,receipt,"mastery_1",event));
        var clean=save();
        for(var kind:java.util.List.of("mastery_2","karma","elite","apex","gates")){
            for(var invalid:java.util.List.of(event,holder.id(),receipt,new UUID(0,0))){
                var tampered=clean.copy();
                var history=tampered.getList("holdings",Tag.TAG_COMPOUND).getCompound(0).getCompound("judgment_history");
                var forged=new CompoundTag();forged.putUUID(invalid.toString(),receipt);history.put(kind,forged);
                var reopened=PowerPolicySavedData.load(tampered,null);
                assertFalse(reopened.healthy(),kind);
                assertEquals(tampered,reopened.save(new CompoundTag(),null));
                assertFalse(data.witnessJudgment(holder,receipt,kind,invalid));
            }
        }
        assertEquals(clean,save());
    }

    @Test void associationReceiptCannotBeAnOwnerOrSentinel(){
        for(var invalid:java.util.List.of(holder.id(),new UUID(0,0))){
            var fresh=dedicated(holder.id());
            assertFalse(fresh.recordJudgment(holder,invalid));
            assertNull(fresh.judgmentReceipt(holder));
        }
    }

    @Test void evidenceHasDistinctExactBoundsAndNoImpactOnAuthority() {
        assertTrue(data.recordJudgment(holder, receipt));
        var ledger = data.authority();
        for (String kind : new String[]{"gates","apex","karma","elite","mastery_1","mastery_5"}) {
            int limit = switch (kind) { case "gates" -> 210; case "apex" -> 70; case "elite","karma" -> 64; default -> 1; };
            for (int i=0; i<limit; i++) assertTrue(data.witnessJudgment(holder, receipt, kind, UUID.randomUUID()));
            assertFalse(data.witnessJudgment(holder, receipt, kind, UUID.randomUUID()));
            assertEquals(limit, data.judgmentHistory(holder).getCompound(kind).size());
        }
        assertSame(ledger, data.authority());
        assertTrue(PowerPolicySavedData.load(save(),null).healthy());
    }

    @Test void malformedOrForeignEvidenceIsQuarantinedAndOriginalIsPreserved() {
        assertTrue(data.recordJudgment(holder, receipt));
        var id = UUID.randomUUID();
        assertTrue(data.witnessJudgment(holder, receipt, "gates", id));
        for (int fault=0; fault<5; fault++) {
            var saved = save();
            var row = saved.getList("holdings",Tag.TAG_COMPOUND).getCompound(0);
            var history = row.getCompound("judgment_history");
            switch (fault) {
                case 0 -> history.getCompound("gates").putUUID(id.toString(), UUID.randomUUID());
                case 1 -> history.getCompound("gates").putUUID("1-1-1-1-1", receipt);
                case 2 -> row.remove("judgment_initial");
                case 3 -> history.putString("gates", "malformed");
                case 4 -> row.putString("holder",PowerHolder.nativeHunter(holder.id()).key());
            }
            var expected = saved.copy();
            var loaded = PowerPolicySavedData.load(saved,null);
            assertFalse(loaded.healthy());
            assertNull(loaded.judgmentReceipt(holder));
            assertFalse(loaded.witnessJudgment(holder, receipt, "gates", UUID.randomUUID()));
            assertEquals(expected, loaded.save(new CompoundTag(),null));
        }
    }
}

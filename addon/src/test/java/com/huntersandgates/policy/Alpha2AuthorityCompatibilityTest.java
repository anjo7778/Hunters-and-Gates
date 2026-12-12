package com.huntersandgates.policy;

import com.huntersandgates.families.sans.ranged.RangedWorldVersion;
import com.huntersandgates.progression.SharedProgressionWorldPolicy;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.AuthorityLedgerFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

/** Cross-feature persistence checks; these synthetic records do not claim earned gameplay. */
final class Alpha2AuthorityCompatibilityTest {
    @Test void explicitNewAlpha2MetadataCreatesNoFamilyClaimFragmentOrTrial() {
        var state = PowerPolicySavedData.newAlpha2Policy(PowerPolicy.defaults());
        var saved = state.save(new CompoundTag(), null);
        assertEquals(2, saved.getInt("schema"));
        assertEquals(1, saved.getInt(SharedProgressionWorldPolicy.SAVED_VERSION));
        assertEquals(1, saved.getInt(RangedWorldVersion.KEY));
        assertTrue(state.ownership().snapshot().isEmpty());
        assertTrue(state.authority().fragments().isEmpty());
        assertTrue(state.authority().progress().isEmpty());
        assertFalse(saved.contains(AuthorityLedgerCodec.TAG_KEY));
        var restored = PowerPolicySavedData.load(saved, null);
        assertTrue(restored.healthy());
        assertEquals(saved, restored.save(new CompoundTag(), null));
    }

    @Test void oldWorldKeepsZeroAdoptionAndOriginalAuthorityCustodyWithoutNewProgress() {
        var state = new PowerPolicySavedData(PowerPolicy.defaults(), false);
        assertTrue(state.observe(PLAYER, "sans"));
        var saved = state.save(new CompoundTag(), null);
        var ledger = issued();
        saved.putLong("revision", Math.max(saved.getLong("revision"), ledger.revision()));
        saved.put(AuthorityLedgerCodec.TAG_KEY, AuthorityLedgerCodec.write(ledger));
        var restored = PowerPolicySavedData.load(saved, null);
        assertTrue(restored.healthy());
        assertEquals(0, restored.sharedProgressionVersion());
        assertEquals(0, restored.sansRangedVersion());
        assertEquals(saved, restored.save(new CompoundTag(), null));
        assertEquals(INVENTORY, restored.authority().fragment(FRAGMENT).orElseThrow().custody());
        assertTrue(restored.authority().progress().isEmpty());
    }

    @Test void laterAuthorityMutationKeepsBothAdoptionsAndUnrelatedOwnerExtensions() {
        var state = PowerPolicySavedData.newAlpha2Policy(PowerPolicy.defaults());
        assertTrue(state.observe(PLAYER, "sans"));
        var saved = state.save(new CompoundTag(), null);
        saved.putString("unrelated_world_extension", "retain exactly");
        saved.getList("holdings", Tag.TAG_COMPOUND).getCompound(0)
                .putString("unrelated_holder_extension", "native history");
        var restored = PowerPolicySavedData.load(saved, null);
        assertTrue(restored.healthy());
        var before = restored.authority();
        assertTrue(restored.changeAuthority(restored.revision(), before, before.discoverNone(PROOF)));
        var after = restored.save(new CompoundTag(), null);
        assertEquals(2, after.getInt("schema"));
        assertEquals(1, after.getInt(SharedProgressionWorldPolicy.SAVED_VERSION));
        assertEquals(1, after.getInt(RangedWorldVersion.KEY));
        assertEquals("retain exactly", after.getString("unrelated_world_extension"));
        assertEquals("native history", after.getList("holdings", Tag.TAG_COMPOUND)
                .getCompound(0).getString("unrelated_holder_extension"));
        var reopened = PowerPolicySavedData.load(after, null);
        assertTrue(reopened.healthy());
        assertEquals(after, reopened.save(new CompoundTag(), null));
        assertFalse(reopened.authority().discoveries().get(PROOF.event()).found());
        assertTrue(reopened.authority().progress().isEmpty());
    }

    @Test void malformedAdoptionOrAuthorityQuarantinesTheWholeOriginalCombinedRecord() {
        var state = PowerPolicySavedData.newAlpha2Policy(PowerPolicy.defaults());
        for (int variant = 0; variant < 5; variant++) {
            var saved = state.save(new CompoundTag(), null);
            var ledger = issued();
            saved.putLong("revision", ledger.revision());
            saved.put(AuthorityLedgerCodec.TAG_KEY, AuthorityLedgerCodec.write(ledger));
            saved.putString("unrelated_world_extension", "must survive rejection");
            if (variant == 0) saved.putString(RangedWorldVersion.KEY, "1");
            if (variant == 1) saved.putInt(SharedProgressionWorldPolicy.SAVED_VERSION, 0);
            if (variant == 2) saved.getCompound(AuthorityLedgerCodec.TAG_KEY).putInt("schema", 999);
            if (variant == 3) saved.getCompound(AuthorityLedgerCodec.TAG_KEY).getList("fragments", Tag.TAG_COMPOUND)
                    .getCompound(0).getCompound("custody").putUUID("owner", id(999));
            if (variant == 4) saved.putInt("schema", 1);
            var exact = saved.copy();
            var rejected = PowerPolicySavedData.load(saved, null);
            assertFalse(rejected.healthy(), "malformed combined variant " + variant);
            assertFalse(rejected.isDirty());
            assertEquals(exact, saved);
            assertEquals(exact, rejected.save(new CompoundTag(), null));
            assertThrows(IllegalStateException.class, () -> rejected.changeAuthority(
                    rejected.revision(), rejected.authority(), rejected.authority().discoverNone(PROOF)));
        }
    }
}

package com.huntersandgates.policy;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.AuthorityLedgerFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

final class AuthoritySavedDataTest {
    @Test void existingWorldWithoutAuthorityKeepsPolicyHoldingsAndNoNewTag() {
        var original = new PowerPolicySavedData(PowerPolicy.defaults(), false);
        assertTrue(original.observe(PLAYER, "sans"));
        var saved = original.save(new CompoundTag(), null);
        assertFalse(saved.contains(AuthorityLedgerCodec.TAG_KEY));
        var loaded = PowerPolicySavedData.load(saved, null);
        assertTrue(loaded.healthy());
        assertEquals(saved, loaded.save(new CompoundTag(), null));
        assertTrue(loaded.authority().fragments().isEmpty());
        assertTrue(loaded.authority().progress().isEmpty());
        assertEquals(original.revision(), loaded.revision());
        assertEquals(original.ownership().snapshot(), loaded.ownership().snapshot());
    }

    @Test void exactWorldRevisionAndOriginalSnapshotAreRequiredForEachAuthorityMutation() {
        var state = new PowerPolicySavedData(PowerPolicy.defaults(), false);
        var before = state.authority(); var none = before.discoverNone(PROOF); long revision = state.revision();
        assertFalse(state.changeAuthority(revision + 1, before, none));
        assertFalse(state.changeAuthority(revision, AuthorityLedger.empty(), none));
        assertSame(before, state.authority());
        assertTrue(state.changeAuthority(revision, before, none));
        assertEquals(revision + 1, state.revision());
        assertSame(none, state.authority());
        assertFalse(state.changeAuthority(state.revision(), none, none));
        assertFalse(state.changeAuthority(revision, before, none));
        assertThrows(IllegalArgumentException.class, () -> state.changeAuthority(state.revision(), none, complete()));
        var saved = state.save(new CompoundTag(), null); var loaded = PowerPolicySavedData.load(saved, null);
        assertTrue(loaded.healthy());
        assertEquals(saved, loaded.save(new CompoundTag(), null));
        assertFalse(loaded.authority().discoveries().get(PROOF.event()).found());
    }

    @Test void futureOrMalformedExtensionQuarantinesAndPreservesTheEntireOriginalWorldTag() {
        var original = new PowerPolicySavedData(PowerPolicy.defaults(), true);
        assertTrue(original.observe(PLAYER, "sans"));
        for (int variant = 0; variant < 5; variant++) {
            var saved = original.save(new CompoundTag(), null);
            saved.putString("future_owner_metadata", "must survive exactly");
            var authority = AuthorityLedgerCodec.write(complete());
            if (variant == 0) authority.putInt("schema", 2);
            if (variant == 1) authority.getList("fragments", 10).getCompound(0).putLong("revision", 99);
            if (variant == 2) authority.getList("attempts", 10).getCompound(0).putString("stage", "UNKNOWN");
            // Variant four has otherwise valid extension data but more mutations than its original world owner.
            if (variant == 3) saved.putString(AuthorityLedgerCodec.TAG_KEY, "wrong type");
            else saved.put(AuthorityLedgerCodec.TAG_KEY, authority);
            var exact = saved.copy(); var loaded = PowerPolicySavedData.load(saved, null);
            assertFalse(loaded.healthy());
            assertFalse(loaded.isDirty());
            assertEquals(exact, saved);
            assertEquals(exact, loaded.save(new CompoundTag(), null));
            assertThrows(IllegalStateException.class, () -> loaded.changeAuthority(loaded.revision(), loaded.authority(), prepared()));
            assertThrows(IllegalStateException.class, () -> loaded.changePolicy(PowerPolicy.defaults()));
        }
    }

    @Test void saturatedWorldRevisionRejectsAuthorityMutationWithoutLosingLegacyOrExtensionData() {
        var state = new PowerPolicySavedData(PowerPolicy.defaults(), false);
        var saved = state.save(new CompoundTag(), null); saved.putLong("revision", Long.MAX_VALUE);
        saved.put(AuthorityLedgerCodec.TAG_KEY, AuthorityLedgerCodec.write(issued()));
        var loaded = PowerPolicySavedData.load(saved, null); var exact = loaded.save(new CompoundTag(), null);
        assertTrue(loaded.healthy());
        var current = loaded.authority(); var next = current.beginAttempt(ATTUNE, PLAYER, "judgment", AuthorityLedger.Stage.ATTUNED, FRAGMENT, 110);
        assertThrows(IllegalStateException.class, () -> loaded.changeAuthority(Long.MAX_VALUE, current, next));
        assertEquals(exact, loaded.save(new CompoundTag(), null));
    }
}

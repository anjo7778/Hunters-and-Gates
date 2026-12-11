package com.huntersandgates.society.commerce;

import com.huntersandgates.monarch.AuthorityFragmentReceipt;
import com.huntersandgates.monarch.AuthorityFragmentReceiptNbt;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AuthorityFragmentPersistenceTest {
    @Test void pendingPhysicalRemovalSurvivesNativeSaveAndOrdinaryClaimPruning() {
        var state = new CommerceState(); var id = UUID.randomUUID(); var fragment = UUID.randomUUID();
        var lot = new CommerceState.Lot(id, CommerceState.Owner.player(UUID.randomUUID()), new CompoundTag(), "Original removed fragment", 4);
        lot.status = CommerceState.LotStatus.CLAIMED; lot.authorityFragment = fragment;
        lot.authorityReceipt = new AuthorityFragmentReceipt(UUID.randomUUID(), fragment, UUID.randomUUID(), 3, AuthorityFragmentReceipt.Role.REMOVED);
        state.lots.put(id, lot);
        var recovered = CommerceState.fromTag(state.toTag());
        assertEquals(lot.authorityReceipt, recovered.lot(id).authorityReceipt);
        assertFalse(recovered.pruneClaimedLots(), "An interrupted removal must retain its sole native receipt until shared custody commits");
        assertNotNull(recovered.lot(id));
        recovered.lot(id).authorityReceipt = null;
        assertTrue(recovered.pruneClaimedLots(), "After confirmed reconciliation, the existing native claimed-lot pruning resumes");
        assertNull(recovered.lot(id));
    }

    @Test void futureOrMismatchedNativeMarkersAreRejectedWithoutErasingTheInput() {
        var fragment = UUID.randomUUID();
        var receipt = new AuthorityFragmentReceipt(UUID.randomUUID(), fragment, UUID.randomUUID(), 1, AuthorityFragmentReceipt.Role.ISSUED);
        var encoded = AuthorityFragmentReceiptNbt.write(receipt);
        assertEquals(receipt, AuthorityFragmentReceiptNbt.read(encoded));
        encoded.putInt("schema", 2); var future = encoded.copy();
        assertThrows(IllegalArgumentException.class, () -> AuthorityFragmentReceiptNbt.read(encoded));
        assertEquals(future, encoded);
        var state = new CommerceState(); var stack = new CompoundTag();
        stack.putString("id", "huntersgates:authority_fragment"); stack.putInt("count", 1);
        var lot = new CommerceState.Lot(UUID.randomUUID(), CommerceState.Owner.hunter(UUID.randomUUID()), stack, "Original fragment", 0);
        lot.authorityFragment = UUID.randomUUID(); lot.authorityReceipt = receipt; state.lots.put(lot.id, lot);
        var bad = state.toTag(); var preserved = bad.copy();
        assertThrows(IllegalArgumentException.class, () -> CommerceState.fromTag(bad));
        assertEquals(preserved, bad);
        lot.authorityFragment = fragment;
        assertEquals(receipt, CommerceState.fromTag(state.toTag()).lot(lot.id).authorityReceipt);
        lot.status = CommerceState.LotStatus.CLAIMED; lot.stack = new CompoundTag();
        assertThrows(IllegalArgumentException.class, () -> CommerceState.fromTag(state.toTag()),
                "A received/issued receipt cannot masquerade as native removal");
    }

    @Test void nativePlayerReadbackRequiresOriginalInventoryAndExactReceiptJournal() {
        var expected = new CompoundTag(); expected.putUUID("UUID", UUID.randomUUID());
        var inventory = new ListTag(); var item = new CompoundTag(); item.putByte("Slot", (byte) 0);
        item.putString("id", "huntersgates:authority_fragment"); item.putInt("count", 1); inventory.add(item); expected.put("Inventory", inventory);
        var marker = new AuthorityFragmentReceipt(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 1, AuthorityFragmentReceipt.Role.ISSUED);
        var receipts = new CompoundTag(); receipts.put(marker.transaction().toString(), AuthorityFragmentReceiptNbt.write(marker));
        var nativeData = new CompoundTag(); nativeData.put(com.huntersandgates.monarch.AuthorityFragmentCustody.PLAYER_RECEIPTS, receipts);
        expected.put("NeoForgeData", nativeData);
        assertTrue(AuthorityNativeCheckpoint.matchesPlayer(expected.copy(), expected));
        var stale = expected.copy(); stale.getList("Inventory", 10).getCompound(0).putInt("count", 2);
        assertFalse(AuthorityNativeCheckpoint.matchesPlayer(stale, expected));
        stale = expected.copy(); stale.getCompound("NeoForgeData").remove(com.huntersandgates.monarch.AuthorityFragmentCustody.PLAYER_RECEIPTS);
        assertFalse(AuthorityNativeCheckpoint.matchesPlayer(stale, expected));
        stale = expected.copy(); stale.putUUID("UUID", UUID.randomUUID());
        assertFalse(AuthorityNativeCheckpoint.matchesPlayer(stale, expected));
    }
}

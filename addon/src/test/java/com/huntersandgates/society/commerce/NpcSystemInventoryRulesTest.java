package com.huntersandgates.society.commerce;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.commerce.CommerceState.*;
import static org.junit.jupiter.api.Assertions.*;

/** Persistence/invariant tests only; actual item admission and use are exercised by native producer fixtures. */
final class NpcSystemInventoryRulesTest {
    private static UUID id(long n) { return new UUID(0, n); }
    private static CommerceState state(int count) {
        var state = new CommerceState(); state.systemInventoryConfigured = true;
        for (int i = 0; i < count; i++) {
            var stack = new CompoundTag(); stack.putString("id", "minecraft:apple"); stack.putInt("count", 1);
            var lot = new Lot(id(10 + i), Owner.hunter(id(1)), stack, "Codec-only original", 4);
            lot.stockCountry = 0; lot.status = LotStatus.SYSTEM_STORED;
            lot.systemInventory = new NpcSystemInventoryRules.Custody(id(2), 100);
            state.lots.put(lot.id, lot);
        }
        return state;
    }
    @Test void untouchedCommerceRetainsOriginalSchemaAndBytes() {
        var old = new CommerceState(); var encoded = old.toTag();
        assertEquals(1, encoded.getInt("schema"));
        assertEquals(encoded, CommerceState.fromTag(encoded).toTag());
    }
    @Test void sameOriginalLotsAndPrivateCustodyRoundTripAtExactCapacity() {
        var state = state(9); var encoded = state.toTag();
        assertEquals(2, encoded.getInt("schema"));
        var loaded = CommerceState.fromTag(encoded);
        assertEquals(9, loaded.lots().size()); assertEquals(encoded, loaded.toTag());
        for (var lot : state.lots()) {
            assertEquals(lot.owner, loaded.lot(lot.id).owner);
            assertEquals(lot.stack, loaded.lot(lot.id).stack);
            assertEquals(lot.systemInventory, loaded.lot(lot.id).systemInventory);
        }
        assertThrows(IllegalArgumentException.class, () -> state(10).toTag());
    }
    @Test void activeEquipmentEscrowAndOtherCustodyCannotAlsoBePrivate() {
        invalidLot(lot -> lot.putBoolean("equipped", true));
        invalidLot(lot -> lot.putString("accessory_slot", "necklace"));
        invalidLot(lot -> lot.putBoolean("duty_armament", true));
        invalidLot(lot -> lot.putUUID("armor_view_entity", id(20)));
        invalidLot(lot -> lot.putUUID("workshop_for", id(20)));
        invalidLot(lot -> lot.putBoolean("regional_bid", true));
        invalidLot(lot -> lot.putLong("bid", 3));
        invalidLot(lot -> lot.putString("status", "STORED"));
        invalidLot(lot -> lot.remove("system_inventory"));
    }
    @Test void custodyVersionIdentityTypesAndFutureFieldsAreStrict() {
        invalidLot(lot -> lot.getCompound("system_inventory").putInt("schema", 2));
        invalidLot(lot -> lot.getCompound("system_inventory").putInt("stored_at", 100));
        invalidLot(lot -> lot.getCompound("system_inventory").putLong("stored_at", -1));
        invalidLot(lot -> lot.getCompound("system_inventory").putString("acquisition", "invalid"));
        invalidLot(lot -> lot.getCompound("system_inventory").putString("future", "unknown"));
        var legacy = state(1).toTag(); legacy.putInt("schema", 1);
        assertThrows(IllegalArgumentException.class, () -> CommerceState.fromTag(legacy));
        var future = state(1).toTag(); future.putInt("schema", 3);
        assertThrows(IllegalArgumentException.class, () -> CommerceState.fromTag(future));
    }
    @Test void withdrawalDoesNotDuplicateTheStackOrEraseAdoptedVersionHistory() {
        var state = state(1); var lot = state.lots().getFirst(); var original = lot.stack.copy();
        lot.status = LotStatus.STORED; lot.systemInventory = null;
        var loaded = CommerceState.fromTag(state.toTag());
        assertEquals(1, loaded.lots().size()); assertEquals(original, loaded.lot(lot.id).stack);
        assertEquals(2, loaded.toTag().getInt("schema")); assertNull(loaded.lot(lot.id).systemInventory);
    }
    private static void invalidLot(Consumer<CompoundTag> edit) {
        var tag = state(1).toTag(); edit.accept(tag.getList("lots", Tag.TAG_COMPOUND).getCompound(0));
        assertThrows(IllegalArgumentException.class, () -> CommerceState.fromTag(tag));
    }
}

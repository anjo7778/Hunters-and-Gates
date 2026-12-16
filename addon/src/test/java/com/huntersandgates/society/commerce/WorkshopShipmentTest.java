package com.huntersandgates.society.commerce;

import com.huntersandgates.citylife.WorkshopFreight;
import java.io.*;
import java.util.UUID;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.commerce.CommerceState.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopShipmentTest {
    static final Owner SELLER = Owner.hunter(new UUID(55, 1)), BUYER = Owner.hunter(new UUID(55, 2));
    static final UUID LOT = new UUID(55, 3);

    // Same synthetic ordered two-office survey as WorkshopFreightTest. No world mapping.
    static WorkshopFreight route() {
        String plan = "a".repeat(64), hash = "b".repeat(64);
        return new WorkshopFreight(
                new WorkshopFreight.Endpoint(plan, "test:alpha", 2, 1, "test:alpha/harbor/works/u-bench", "alpha", hash, 1),
                new WorkshopFreight.Endpoint(plan, "test:beta", 2, 2, "test:beta/center/works/u-bench", "beta", hash, 1));
    }

    static CommerceState listing() {
        var state = new CommerceState();
        var stack = new CompoundTag();
        stack.putString("id", "slrforge:armor_lining_c");
        stack.putInt("count", 2);
        var lot = new Lot(LOT, SELLER, stack, "Supply", 1);
        lot.status = LotStatus.FIXED_PRICE;
        lot.reserve = 10;
        lot.openedCycle = 1;
        lot.endsCycle = 8;
        lot.stockCountry = 2;
        state.lots.put(LOT, lot);
        return state;
    }

    static CommerceState reload(CommerceState state) throws IOException {
        var out = new ByteArrayOutputStream();
        NbtIo.write(state.toTag(), new DataOutputStream(out));
        var restored = CommerceState.fromTag(NbtIo.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray()))));
        assertEquals(state.toTag(), restored.toTag());
        return restored;
    }

    static CommerceState pending() {
        var state = listing();
        var lot = state.lot(LOT);
        lot.owner = BUYER;
        new WorkshopShipment(LOT, SELLER, BUYER, 1, route()).dispatchedTo(lot);
        return state;
    }

    @Test void sameCountryDoesNotSettleFromResidenceOrElapsedDays() throws IOException {
        var state = reload(pending());
        var lot = state.lot(LOT);
        var original = state.toTag();
        var saved = lot.workshopShipment();
        assertEquals(route(), saved.route());
        assertEquals(BUYER, saved.buyer());
        assertEquals(SELLER, saved.seller());
        assertEquals(LOT, saved.lotId());
        assertFalse(saved.deliver(state, lot, 9, null));
        RegionalFreightService.receive(null, lot, true, 9);
        RegionalFreightService.advance(null, state, lot, Long.MAX_VALUE);
        assertEquals(original, state.toTag());
        assertEquals(LotStatus.IN_TRANSIT, lot.status);
        assertEquals(1, state.lots.size());
        assertEquals(2, lot.stack.getInt("count"));
        assertTrue(state.payments.isEmpty());
    }

    @Test void noRouteMeansLegacyAndMalformedRoutesCannotFallBackToResidence() throws IOException {
        var legacy = listing();
        var lot = legacy.lot(LOT);
        lot.status = LotStatus.IN_TRANSIT;
        lot.lastActionCycle = 1;
        lot.owner = BUYER;
        assertNull(reload(legacy).lot(LOT).workshopShipment());
        var tag = pending().toTag();
        var row = tag.getList("lots", Tag.TAG_COMPOUND).getCompound(0);
        var route = row.getCompound("workshop_shipment");
        route.getCompound("destination").remove("deed");
        assertThrows(IllegalArgumentException.class, () -> CommerceState.fromTag(tag));
        route.getCompound("destination").putLong("deed", 1);
        route.putUUID("buyer", SELLER.id());
        assertThrows(IllegalArgumentException.class, () -> CommerceState.fromTag(tag));
        route.putUUID("buyer", BUYER.id());
        row.putString("status", LotStatus.STORED.name());
        assertThrows(IllegalArgumentException.class, () -> CommerceState.fromTag(tag));
        row.putString("status", LotStatus.IN_TRANSIT.name());
        assertEquals(pending().toTag(), CommerceState.fromTag(tag).toTag());
    }
}

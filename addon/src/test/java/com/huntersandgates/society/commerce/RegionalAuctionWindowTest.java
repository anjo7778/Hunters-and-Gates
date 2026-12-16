package com.huntersandgates.society.commerce;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.commerce.CommerceState.*;
import static org.junit.jupiter.api.Assertions.*;

class RegionalAuctionWindowTest {
    @Test void onlyLiveAuctionStockContributesToListingPressureAfterReload() {
        var book = new CommerceState();
        var stack = new CompoundTag();
        stack.putString("id", "minecraft:iron_chestplate");
        stack.putInt("count", 1);
        var lot = new Lot(new UUID(52, 1), Owner.hunter(new UUID(52, 2)), stack, "Chestplate", 1);
        lot.stockCountry = 0;
        lot.status = LotStatus.AUCTION;
        lot.reserve = 10;
        lot.openedCycle = 3;
        lot.endsCycle = 6;
        lot.bidder = Owner.player(new UUID(52, 3));
        lot.bids = 1;
        lot.bid = 10;
        book.lots.put(lot.id, lot);
        var loaded = CommerceState.fromTag(book.toTag()).lot(lot.id);
        assertFalse(RegionalAuctionMarket.contributes(loaded, 2));
        assertTrue(RegionalAuctionMarket.contributes(loaded, 3));
        assertTrue(RegionalAuctionMarket.contributes(loaded, 5));
        assertFalse(RegionalAuctionMarket.contributes(loaded, 6));
        assertEquals(10, loaded.bid);
        loaded.bidder = null;
        loaded.bid = 0;
        loaded.bids = 0;
        assertTrue(RegionalAuctionMarket.contributes(loaded, 5));
        loaded.status = LotStatus.FIXED_PRICE;
        assertFalse(RegionalAuctionMarket.contributes(loaded, 5));
    }
}

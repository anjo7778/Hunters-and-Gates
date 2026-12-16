package com.huntersandgates.society.commerce;

import com.huntersandgates.society.commerce.CommerceState.*;
import java.io.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CommerceSettlementTest {
    private static final Owner PLAYER = Owner.player(new UUID(1, 1));
    private static final Owner SELLER = Owner.hunter(new UUID(2, 1));
    private static final Owner GUILD = Owner.guild(new UUID(3, 1));

    private static CommerceState reload(CommerceState original) throws IOException {
        var bytes = new ByteArrayOutputStream();
        NbtIo.write(original.toTag(), new DataOutputStream(bytes));
        var loaded = CommerceState.fromTag(NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))));
        assertEquals(original.toTag(), loaded.toTag());
        return loaded;
    }

    @Test void onlyInstalledCommissionCanFinishAfterRestart() throws IOException {
        var state = new CommerceState();
        var metal = new CompoundTag();
        metal.putString("id", "huntersgates:voidsteel_ingot");
        metal.putInt("count", 1);
        var core = metal.copy();
        core.putString("id", "huntersgates:mana_crystal_ex");
        var boots = metal.copy();
        boots.putString("id", "huntersgates:voidsteel_aegis_boots");
        int days = CommerceRules.workDays(45, 3);
        var order = new Order(new UUID(6, 2), PLAYER.id(), SELLER.id(), "Voidsteel Aegis boots",
                List.of(metal, metal, metal, core, metal), List.of(boots), CommerceRules.workFee(1000, days), days, 12);
        order.profession = "BLACKSMITH";
        order.production = new IndustrialKnowledge.Key(94L, 0, boots.getString("id"), boots.getString("id"));
        order.completedWork = days - 1;
        state.orders.put(order.id, order);

        var restored = reload(state);
        var current = restored.order(order.id);
        assertFalse(restored.canWorkOrder(order, 13));
        assertFalse(restored.canWorkOrder(current, 12));
        assertTrue(restored.canWorkOrder(current, 13));
        assertEquals(PLAYER.id(), current.player);
        assertEquals(SELLER.id(), current.specialist);
        assertEquals(List.of(metal, metal, metal, core, metal), current.inputs);
        assertEquals(List.of(boots), current.outputs);
        current.outputs.clear();
        current.status = OrderStatus.CANCELLED;
        var cancelled = reload(restored);
        assertFalse(cancelled.canWorkOrder(order, 14));
        assertFalse(cancelled.canWorkOrder(cancelled.order(order.id), 14));
        assertEquals(order.inputs, cancelled.order(order.id).inputs);
        assertTrue(cancelled.order(order.id).outputs.isEmpty());
    }

    private static Payment payable(CommerceState state, Owner owner, long amount) {
        var entry = new Payment(UUID.randomUUID(), owner, amount, "Trade proceeds");
        state.payments.put(entry.id, entry);
        return entry;
    }

    private static long held(CommerceState state) {
        return state.payments().stream().mapToLong(p -> p.amount).sum();
    }

    @Test void marketActionBindsSellerPriceAndListingWindowAcrossReload() throws IOException {
        var state = new CommerceState();
        var stack = new CompoundTag();
        stack.putString("id", "minecraft:diamond_chestplate");
        stack.putInt("count", 1);
        var lot = new Lot(new UUID(6, 1), SELLER, stack, "Original consignment", 1);
        lot.status = LotStatus.FIXED_PRICE;
        lot.reserve = 70;
        lot.openedCycle = 1;
        lot.endsCycle = 4;
        state.lots.put(lot.id, lot);
        String first = lot.marketTarget();
        assertTrue(first.length() <= 80);
        state = reload(state);
        var current = state.lot(lot.id);
        assertSame(current, state.marketLot(first));
        assertFalse(current.availableForDecision(4, 4));
        assertNull(state.marketLot(lot.id.toString()));
        assertNull(state.marketLot("x".repeat(73)));
        current.status = LotStatus.STORED;
        assertNull(state.marketLot(first));
        current.status = LotStatus.FIXED_PRICE;
        current.reserve = 71;
        assertNull(state.marketLot(first));
        String changedPrice = current.marketTarget();
        current.reserve = 70;
        current.owner = Owner.hunter(new UUID(2, 2));
        assertNull(state.marketLot(first));
        current.owner = SELLER;
        current.openedCycle = 5;
        current.endsCycle = 8;
        String relisted = current.marketTarget();
        state = reload(state);
        assertNull(state.marketLot(first));
        assertNull(state.marketLot(changedPrice));
        assertSame(state.lot(lot.id), state.marketLot(relisted));
        assertEquals(stack, state.marketLot(relisted).stack);
        assertEquals(1, state.lots().size());
        assertTrue(state.payments().isEmpty());
        state.lot(lot.id).owner = PLAYER;
        assertNull(state.marketLot(relisted));
        assertSame(state.lot(lot.id), state.marketLot(lot.id.toString()));
    }

    @Test void fundedAuctionWaitsForBothHunterIdentitiesWithoutBlockingOtherClaims() throws IOException {
        var buyer = Owner.hunter(new UUID(2, 2));
        var displaced = Owner.hunter(new UUID(2, 3));
        var state = new CommerceState();
        var item = new CompoundTag();
        item.putString("id", "minecraft:diamond_chestplate");
        item.putInt("count", 1);
        var components = new CompoundTag();
        components.putInt("minecraft:damage", 37);
        item.put("components", components);
        var listing = new Lot(new UUID(4, 1), SELLER, item, "Consigned armor", 7);
        listing.status = LotStatus.AUCTION;
        listing.openedCycle = 7;
        listing.endsCycle = 9;
        listing.reserve = 20;
        listing.bidder = buyer;
        listing.bid = 30;
        listing.bids = 2;
        state.lots.put(listing.id, listing);
        var refund = payable(state, displaced, 20);
        var earlier = payable(state, SELLER, 12);
        var unrelated = payable(state, PLAYER, 11);
        var paid = new HashMap<UUID, Long>();
        for (var missing : List.of(SELLER, buyer)) {
            state = reload(state);
            var current = state.lot(listing.id);
            var checkpoint = state.toTag();
            assertFalse(state.readyToSettle(current, 9, id -> !missing.id().equals(id)));
            assertFalse(state.readyToSettle(current, 8, id -> true));
            assertFalse(state.readyToSettle(listing, 9, id -> true));
            assertEquals(checkpoint, state.toTag());
            state.deliverPending(3, payment -> {
                if (payment.owner.equals(missing)) return false;
                assertNull(paid.put(payment.id, payment.amount));
                return true;
            });
            assertEquals(item, current.stack);
            assertEquals(SELLER, current.owner);
            assertEquals(buyer, current.bidder);
            assertEquals(73, current.bid + held(state) + paid.values().stream().mapToLong(Long::longValue).sum());
        }
        state = reload(state);
        assertEquals(Map.of(refund.id, 20L, earlier.id, 12L), paid);
        assertEquals(List.of(unrelated.id), state.payments().stream().map(p -> p.id).toList());
        assertTrue(state.readyToSettle(state.lot(listing.id), 10, Set.of(SELLER.id(), buyer.id())::contains));
    }

    @Test void unbidReturnAndOfflinePlayerDoNotRequireAHunterProfile() throws IOException {
        var state = new CommerceState();
        var item = new CompoundTag();
        item.putString("id", "minecraft:iron_chestplate");
        item.putInt("count", 1);
        var lot = new Lot(UUID.randomUUID(), SELLER, item, "Stored armor", 2);
        lot.status = LotStatus.AUCTION;
        lot.reserve = 20;
        lot.openedCycle = 2;
        lot.endsCycle = 4;
        state.lots.put(lot.id, lot);
        state = reload(state);
        var current = state.lot(lot.id);
        assertTrue(state.readyToSettle(current, 4, id -> fail("No sale or new owner")));
        current.bidder = PLAYER;
        current.bid = 20;
        current.bids = 1;
        assertTrue(state.readyToSettle(current, 4, SELLER.id()::equals));
        current.status = LotStatus.STORED;
        current.bidder = null;
        current.bid = 0;
        assertFalse(state.readyToSettle(current, 4, id -> true));
    }

    @Test void manualClaimsNeverConsumeAutomaticBudgetOrChangeItemCustody() throws IOException {
        var state = new CommerceState();
        var buyer = Owner.player(new UUID(1, 2));
        var original = new CompoundTag();
        original.putString("id", "minecraft:diamond_chestplate");
        original.putInt("count", 1);
        var components = new CompoundTag();
        components.putInt("minecraft:damage", 37);
        original.put("components", components);
        var lot = new Lot(UUID.randomUUID(), buyer, original, "Purchased armor", 2);
        state.lots.put(lot.id, lot);
        for (int i = 0; i < 64; i++) payable(state, PLAYER, 1);
        var payment = payable(state, SELLER, 310);
        long before = held(state);
        var pending = state.payments().stream().limit(64).map(p -> p.id).toList();
        state = reload(state);
        var received = new HashMap<Owner, Long>();
        state.deliverPending(1, p -> {
            assertEquals(payment.id, p.id);
            received.merge(p.owner, p.amount, Long::sum);
            return true;
        });
        state = reload(state);
        state.deliverPending(32, p -> fail("Duplicate payout or automatic player claim"));
        assertEquals(Map.of(SELLER, 310L), received);
        assertEquals(before, held(state) + received.get(SELLER));
        assertEquals(pending, state.payments().stream().map(p -> p.id).toList());
        assertEquals(1, state.lots().size());
        assertEquals(original, state.lot(lot.id).stack);
        assertEquals(buyer, state.lot(lot.id).owner);
        assertEquals(LotStatus.STORED, state.lot(lot.id).status);
    }

    @Test void unavailableWalletCannotStarveGuildAndRetryOrderSurvivesReload() throws IOException {
        var state = new CommerceState();
        var delayed = payable(state, SELLER, 70);
        var manual = payable(state, PLAYER, 2);
        var guild = payable(state, GUILD, 180);
        long total = held(state);
        var paid = new HashMap<Owner, Long>();
        state.deliverPending(1, p -> {
            assertEquals(delayed.id, p.id);
            return false;
        });
        state = reload(state);
        assertEquals(total, held(state));
        assertEquals(List.of(manual.id, guild.id, delayed.id), state.payments().stream().map(p -> p.id).toList());
        for (var owner : List.of(GUILD, SELLER)) {
            state.deliverPending(1, p -> {
                assertEquals(owner, p.owner);
                assertNull(paid.put(p.owner, p.amount));
                return true;
            });
            state = reload(state);
            assertEquals(total, held(state) + paid.values().stream().mapToLong(Long::longValue).sum());
        }
        assertEquals(Map.of(GUILD, 180L, SELLER, 70L), paid);
        assertEquals(manual.id, state.payments().getFirst().id);
    }

    @Test void savedHunterQueueCannotSpendAtAnOldOrFutureQuote() throws IOException {
        for (var status : List.of(LotStatus.AUCTION, LotStatus.FIXED_PRICE)) {
            var state = new CommerceState();
            var item = new CompoundTag();
            item.putString("id", "minecraft:iron_chestplate");
            item.putInt("count", 1);
            var lot = new Lot(UUID.randomUUID(), PLAYER, item, "Local armor", 7);
            lot.status = status;
            lot.openedCycle = 8;
            lot.endsCycle = 10;
            lot.reserve = 25;
            state.lots.put(lot.id, lot);
            state.pendingHunters.add(SELLER.id());
            state.pendingCycle = 8;
            var loaded = reload(state);
            var offer = loaded.lot(lot.id);
            long queued = loaded.pendingCycle;
            assertEquals(1, loaded.pendingActors());
            assertFalse(offer.availableForDecision(7, 7));
            assertFalse(offer.availableForDecision(queued, 7));
            assertTrue(offer.availableForDecision(queued, 8));
            assertFalse(offer.availableForDecision(queued, 9));
            assertTrue(offer.availableForDecision(9, 9));
            assertFalse(offer.availableForDecision(queued, 10));
            assertFalse(offer.availableForDecision(10, 10));
            offer.status = LotStatus.STORED;
            assertFalse(offer.availableForDecision(queued, 8));
        }
    }

    @Test void fullQueueRetriesEachAutomaticPayeeOncePerRoundAndDoesNotSpin() {
        var state = new CommerceState();
        for (int i = 0; i < CommerceState.MAX_PAYMENTS; i++) payable(state, i % 2 == 0 ? PLAYER : SELLER, 1);
        var initial = state.toTag();
        state.deliverPending(0, p -> fail("No work requested"));
        assertEquals(initial, state.toTag());
        var attempted = new HashSet<UUID>();
        for (int i = 0; i < 16; i++) state.deliverPending(32, p -> {
            assertEquals(SELLER, p.owner);
            assertTrue(attempted.add(p.id));
            return false;
        });
        assertEquals(512, attempted.size());
        assertEquals(1024, held(state));
        var revision = state.changes();
        state.deliverPending(512, p -> false);
        assertEquals(revision, state.changes());
        assertEquals(1024, held(state));
    }
}

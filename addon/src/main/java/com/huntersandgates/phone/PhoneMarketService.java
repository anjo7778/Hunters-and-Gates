package com.huntersandgates.phone;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceRules;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The native commerce ledger remains the sole owner of lots, bids and items. */
final class PhoneMarketService {
    private record Offer(UUID lot, String seller, String bidder, CompoundTag exactStack, PhoneMarket.Row row) {}
    private record Lease(UUID token, UUID owner, long issued, List<Offer> offers) {}
    private static final Map<ServerPlayer, Lease> LEASES = new WeakHashMap<>();
    private PhoneMarketService() {}
    static void invalidate(ServerPlayer player) { LEASES.remove(player); }

    static PhoneMarket.View open(ServerPlayer viewer, SocietyServicesState services) {
        CountryServer.requireThread(viewer.getServer());
        invalidate(viewer);
        return snapshot(viewer, services, true, "Auction escrow. Bid at the shown minimum or claim an owned item. Inspect full item properties in the native market.");
    }

    private static PhoneMarket.View snapshot(ServerPlayer viewer, SocietyServicesState services, boolean authorize, String message) {
        var owner = CommerceState.Owner.player(viewer.getUUID());
        long cycle = Math.max(0, SocietyServices.nativeData(viewer.getServer()).getSimulationCycle());
        var lots = services.commerce().lots().stream()
                .filter(l -> l.status == CommerceState.LotStatus.AUCTION
                        || (l.status == CommerceState.LotStatus.STORED && l.owner.equals(owner)))
                .sorted(Comparator.<CommerceState.Lot>comparingInt(l -> l.owner.equals(owner) ? 0 : owner.equals(l.bidder) ? 1 : 2)
                        .thenComparingLong(l -> l.endsCycle).thenComparing(l -> l.id)).toList();
        var offers = new ArrayList<Offer>();
        for (var lot : lots) {
            if (offers.size() >= PhoneMarket.MAX_ROWS) break;
            var offer = project(viewer, lot, cycle);
            if (offer != null) offers.add(offer);
        }
        UUID token = null;
        if (authorize && offers.stream().anyMatch(o -> o.row().action() != PhoneMarket.Action.NONE)) {
            token = UUID.randomUUID();
            LEASES.put(viewer, new Lease(token, viewer.getUUID(), viewer.server.overworld().getGameTime(), List.copyOf(offers)));
        }
        return new PhoneMarket.View(true, lots.size(), offers.stream().map(Offer::row).toList(), token,
                PhoneInbox.clean(message, PhoneMarket.MAX_MESSAGE));
    }

    private static Offer project(ServerPlayer viewer, CommerceState.Lot lot, long cycle) {
        var owner = CommerceState.Owner.player(viewer.getUUID());
        boolean own = owner.equals(lot.owner), leading = owner.equals(lot.bidder);
        if (lot.status != CommerceState.LotStatus.AUCTION
                && !(own && lot.status == CommerceState.LotStatus.STORED)) return null;
        ItemStack stack;
        try { stack = ItemStack.parseOptional(viewer.server.registryAccess(), lot.stack); }
        catch (RuntimeException invalid) { return null; }
        if (stack.isEmpty()) return null; // preserve unavailable original registry data in escrow
        long next = 0, debit = 0;
        var action = PhoneMarket.Action.NONE;
        if (lot.status == CommerceState.LotStatus.STORED) action = PhoneMarket.Action.CLAIM;
        else if (cycle < lot.endsCycle) {
            if (own && lot.bidder == null) action = PhoneMarket.Action.CANCEL;
            else if (!own) {
                long required = CommerceRules.nextBid(lot.reserve, lot.bid);
                if (required > 0) {
                    next = required; debit = leading ? next - lot.bid : next;
                    action = PhoneMarket.Action.BID_MINIMUM;
                }
            }
        }
        var row = new PhoneMarket.Row(PhoneInbox.clean(lot.title, PhoneMarket.MAX_TITLE),
                PhoneInbox.clean(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), PhoneMarket.MAX_ITEM),
                stack.getCount(), stack.getDamageValue(), stack.getMaxDamage(),
                lot.status == CommerceState.LotStatus.AUCTION && cycle >= lot.endsCycle ? "AWAITING SETTLEMENT" : lot.status.name(),
                lot.reserve, lot.bid, next, debit, lot.endsCycle, own, leading, action);
        return new Offer(lot.id, lot.owner.toString(), Objects.toString(lot.bidder, ""), lot.stack.copy(), row);
    }

    static PhoneNetwork.MarketReply act(ServerPlayer viewer, PhoneNetwork.MarketRequest request) {
        CountryServer.requireThread(viewer.getServer());
        var lease = LEASES.get(viewer);
        if (lease == null || !lease.token().equals(request.token()))
            return new PhoneNetwork.MarketReply(request.token(), PhoneMarket.unavailable("Offer expired or already used. Reopen your phone."),
                    PhoneBank.unavailable("Reopen the phone to refresh your native wallet."));
        invalidate(viewer); // consume before any native mutation
        if (!lease.owner().equals(viewer.getUUID()) || !viewer.isAlive() || viewer.isSpectator() || viewer.isRemoved()
                || !(SmartphoneItem.ownedBy(viewer.getMainHandItem(), viewer) || SmartphoneItem.ownedBy(viewer.getOffhandItem(), viewer))
                || !PhoneMarket.withinLease(lease.issued(), viewer.server.overworld().getGameTime())
                || request.index() < 0 || request.index() >= lease.offers().size()) {
            return new PhoneNetwork.MarketReply(request.token(), PhoneMarket.unavailable("Offer expired. Hold your own phone and reopen the app."),
                    PhoneBank.unavailable("Reopen the phone to refresh your native wallet."));
        }
        var services = SocietyServices.state(viewer.getServer());
        if (services == null) return new PhoneNetwork.MarketReply(request.token(), PhoneMarket.unavailable("Native marketplace unavailable."),
                PhoneBank.unavailable("Native payment records unavailable."));
        var expected = lease.offers().get(request.index());
        var data = SocietyServices.nativeData(viewer.getServer());
        var nativeLot = services.commerce().lot(expected.lot());
        var current = nativeLot == null ? null : project(viewer, nativeLot, Math.max(0, data.getSimulationCycle()));
        String message;
        if (current == null || !expected.equals(current) || !PhoneMarket.sameOffer(expected.row(), current.row(), request.action())) {
            message = "Listing changed. Reopen the phone to review its new price or ownership.";
        } else {
            // No client-supplied amount, lot ID, owner or item is accepted.
            var result = switch (request.action()) {
                case BID_MINIMUM -> CommerceService.bid(viewer, data, services.commerce(), expected.lot(), expected.row().nextBid());
                case CANCEL -> CommerceService.cancelAuction(viewer, data, services.commerce(), expected.lot());
                case CLAIM -> CommerceService.claimLot(viewer, data, services.commerce(), expected.lot());
                default -> throw new IllegalStateException("Non-action was rejected");
            };
            message = result.message();
        }
        // One action per held-item open. Both apps require fresh quotes after any market request.
        PhoneBankSessions.invalidate(viewer);
        var bank = PhoneBank.view(PhoneBank.quote(viewer.getUUID(), PlayerGuildFunds.balance(viewer),
                services.commerce().payments().stream().filter(p -> p.owner.equals(CommerceState.Owner.player(viewer.getUUID())))
                        .map(p -> new PhoneBank.Receipt(viewer.getUUID(), p.id, p.amount, p.reason)).toList()),
                null, "Reopen your phone before collecting proceeds.");
        return new PhoneNetwork.MarketReply(request.token(), snapshot(viewer, services, false, message), bank);
    }
}

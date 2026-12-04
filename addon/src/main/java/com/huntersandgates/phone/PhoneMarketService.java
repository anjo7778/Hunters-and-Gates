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
public final class PhoneMarketService {
    private record Offer(UUID lot, String seller, String bidder, CompoundTag exactStack, PhoneMarket.Row row,PhoneShopService.Quote shop) {
        Offer(UUID lot,String seller,String bidder,CompoundTag exactStack,PhoneMarket.Row row){this(lot,seller,bidder,exactStack,row,null);}
    }
    private record Lease(UUID token, UUID owner, long issued, List<Offer> offers) {}
    private static final Map<ServerPlayer, Lease> LEASES = new WeakHashMap<>();
    private PhoneMarketService() {}
    static void invalidate(ServerPlayer player) { LEASES.remove(player); }

    public static PhoneMarket.View open(ServerPlayer viewer, SocietyServicesState services) {
        CountryServer.requireThread(viewer.getServer());
        invalidate(viewer);
        return snapshot(viewer, services, true, "Hunter auctions, fixed-price equipment listings and local shops. Hold an eligible main-hand item and offhand phone to list it. Shop checkout needs your bank card.");
    }

    private static PhoneMarket.View snapshot(ServerPlayer viewer, SocietyServicesState services, boolean authorize, String message) {
        var owner = CommerceState.Owner.player(viewer.getUUID());
        long cycle = Math.max(0, SocietyServices.nativeData(viewer.getServer()).getSimulationCycle());
        var lots = services.commerce().lots().stream()
                .filter(l -> l.status == CommerceState.LotStatus.AUCTION||l.status==CommerceState.LotStatus.FIXED_PRICE
                        || (l.status == CommerceState.LotStatus.STORED && l.owner.equals(owner)))
                .sorted(Comparator.<CommerceState.Lot>comparingInt(l -> l.owner.equals(owner) ? 0 : owner.equals(l.bidder) ? 1 : 2)
                        .thenComparingLong(l -> l.endsCycle).thenComparing(l -> l.id)).toList();
        var offers = new ArrayList<Offer>();
        var sale=projectSale(viewer,PhoneMarket.Action.OPEN_AUCTION);
        var fixed=projectSale(viewer,PhoneMarket.Action.OPEN_FIXED_PRICE);
        if(sale!=null)offers.add(sale);
        if(fixed!=null)offers.add(fixed);
        var shops=PhoneShopService.offers(viewer);
        for(var quote:shops)offers.add(projectShop(quote));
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
        return new PhoneMarket.View(true, lots.size()+(sale==null?0:1)+(fixed==null?0:1)+shops.size(), offers.stream().map(Offer::row).toList(), token,
                PhoneInbox.clean(message, PhoneMarket.MAX_MESSAGE));
    }

    private static Offer projectShop(PhoneShopService.Quote q){
        var stock=q.stock();
        var row=new PhoneMarket.Row(PhoneInbox.clean(stock.label(),PhoneMarket.MAX_TITLE),stock.item(),stock.available(),
                0,0,"LOCAL SHOP",0,0,0,0,0,false,false,PhoneMarket.Action.BUY_SHOP,
                new PhoneMarket.Shop(q.address(),stock.price(),q.maximum()));
        return new Offer(null,"","",null,row,q);
    }

    /** Project only bounded server-owned item facts, not arbitrary NBT, client
     * tooltips, ownership IDs, or unrecognized equipment rank metadata. */
    private static PhoneMarket.Preview preview(ItemStack stack){
        try{
            var rarity=PhoneMarket.NativeRarity.valueOf(stack.getRarity().name());
            var lines=new ArrayList<PhoneMarket.EnchantmentLine>();
            boolean partial=false;
            for(boolean stored:new boolean[]{false,true}){
                var component=stack.getOrDefault(stored?net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS:
                        net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                var keys=component.keySet().stream().sorted(Comparator.comparing(h->h.unwrapKey()
                        .map(k->k.location().toString()).orElse(""))).toList();
                for(var key:keys){
                    String id=key.unwrapKey().map(k->k.location().toString()).orElse("");
                    int level=component.getLevel(key);
                    if(lines.size()>=PhoneMarket.MAX_ENCHANTMENTS||id.isEmpty()||id.length()>PhoneMarket.MAX_ENCHANTMENT_ID
                            ||level<1||level>255){partial=true;continue;}
                    lines.add(new PhoneMarket.EnchantmentLine(id,level,stored));
                }
            }
            return new PhoneMarket.Preview(rarity,lines,partial);
        }catch(RuntimeException unavailable){return PhoneMarket.Preview.unknown();}
    }

    /** The native sell API consumes the exact main-hand stack, so a listing is available only with an owned offhand phone. */
    private static Offer projectSale(ServerPlayer viewer,PhoneMarket.Action action) {
        if(action!=PhoneMarket.Action.OPEN_AUCTION&&action!=PhoneMarket.Action.OPEN_FIXED_PRICE)return null;
        if(!SmartphoneItem.ownedBy(viewer.getOffhandItem(),viewer))return null;
        var held=viewer.getMainHandItem();
        if(!CommerceService.listingEligible(held,action==PhoneMarket.Action.OPEN_FIXED_PRICE))return null;
        var exact=(CompoundTag)held.save(viewer.server.registryAccess());
        if(exact.toString().length()>65_536)return null;
        var row=new PhoneMarket.Row(PhoneInbox.clean(held.getHoverName().getString(),PhoneMarket.MAX_TITLE),
                PhoneInbox.clean(BuiltInRegistries.ITEM.getKey(held.getItem()).toString(),PhoneMarket.MAX_ITEM),
                held.getCount(),held.getDamageValue(),held.getMaxDamage(),
                action==PhoneMarket.Action.OPEN_FIXED_PRICE?"NEW FIXED-PRICE LISTING":"NEW AUCTION",
                0,0,0,0,0,true,false,action,null,com.huntersandgates.equipment.EquipmentMarketPreview.details(held),preview(held));
        return new Offer(null,CommerceState.Owner.player(viewer.getUUID()).toString(),"",exact,row);
    }

    private static Offer project(ServerPlayer viewer, CommerceState.Lot lot, long cycle) {
        var owner = CommerceState.Owner.player(viewer.getUUID());
        boolean own = owner.equals(lot.owner), leading = owner.equals(lot.bidder);
        if (lot.status != CommerceState.LotStatus.AUCTION&&lot.status!=CommerceState.LotStatus.FIXED_PRICE
                && !(own && lot.status == CommerceState.LotStatus.STORED)) return null;
        ItemStack stack;
        try { stack = ItemStack.parseOptional(viewer.server.registryAccess(), lot.stack); }
        catch (RuntimeException invalid) { return null; }
        if (stack.isEmpty()) return null; // preserve unavailable original registry data in escrow
        long next = 0, debit = 0;
        var action = PhoneMarket.Action.NONE;
        if (lot.status == CommerceState.LotStatus.STORED) action = PhoneMarket.Action.CLAIM;
        else if(lot.status==CommerceState.LotStatus.FIXED_PRICE){
            if(own)action=PhoneMarket.Action.CANCEL_FIXED_PRICE;
            else if(cycle>=lot.openedCycle&&cycle<lot.endsCycle)action=PhoneMarket.Action.BUY_FIXED_PRICE;
        }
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
                lot.status==CommerceState.LotStatus.FIXED_PRICE&&cycle>=lot.endsCycle?"FIXED_PRICE EXPIRED":
                lot.status == CommerceState.LotStatus.AUCTION && cycle >= lot.endsCycle ? "AWAITING SETTLEMENT" : lot.status.name(),
                lot.reserve, lot.bid, next, debit, lot.endsCycle, own, leading, action,null,
                com.huntersandgates.equipment.EquipmentMarketPreview.details(stack),preview(stack));
        return new Offer(lot.id, lot.owner.toString(), Objects.toString(lot.bidder, ""), lot.stack.copy(), row);
    }

    public static PhoneNetwork.MarketReply act(ServerPlayer viewer, PhoneNetwork.MarketRequest request) {
        CountryServer.requireThread(viewer.getServer());
        var lease = LEASES.get(viewer);
        if (lease == null || !lease.token().equals(request.token()))
            return new PhoneNetwork.MarketReply(request.token(), PhoneMarket.unavailable("Offer expired or already used. Reopen your phone."),
                    PhoneBank.unavailable("Reopen the phone to refresh your native wallet."));
        invalidate(viewer); // consume before any native mutation
        if (!lease.owner().equals(viewer.getUUID()) || !viewer.isAlive() || viewer.isSpectator() || viewer.isRemoved()
                || !(SmartphoneItem.ownedBy(viewer.getMainHandItem(), viewer) || SmartphoneItem.ownedBy(viewer.getOffhandItem(), viewer))
                || !PhoneMarket.withinLease(lease.issued(), viewer.server.overworld().getGameTime())
                || request.index() < 0 || request.index() >= lease.offers().size()
                || !PhoneMarket.validRequest(request.action(),request.amount(),request.days())) {
            return new PhoneNetwork.MarketReply(request.token(), PhoneMarket.unavailable("Offer expired. Hold your own phone and reopen the app."),
                    PhoneBank.unavailable("Reopen the phone to refresh your native wallet."));
        }
        var services = SocietyServices.state(viewer.getServer());
        if (services == null) return new PhoneNetwork.MarketReply(request.token(), PhoneMarket.unavailable("Native marketplace unavailable."),
                PhoneBank.unavailable("Native payment records unavailable."));
        var expected = lease.offers().get(request.index());
        var data = SocietyServices.nativeData(viewer.getServer());
        var nativeLot = expected.lot()==null?null:services.commerce().lot(expected.lot());
        var current = expected.shop()!=null?PhoneShopService.offers(viewer).stream().filter(expected.shop()::equals)
                .findFirst().map(PhoneMarketService::projectShop).orElse(null):
                expected.lot()==null?projectSale(viewer,expected.row().action()):nativeLot==null?null:project(viewer,nativeLot,Math.max(0,data.getSimulationCycle()));
        String message;
        if (current == null || !expected.equals(current) || !PhoneMarket.sameOffer(expected.row(), current.row(), request.action())) {
            message = "Listing changed. Reopen the phone to review its new price or ownership.";
        } else if(request.action()==PhoneMarket.Action.BID_CUSTOM&&!PhoneMarket.validBid(current.row(),request.amount())){
            message="Custom bid must meet the current native minimum and maximum.";
        } else if(request.action()==PhoneMarket.Action.BUY_SHOP){
            message=PhoneShopService.purchase(viewer,expected.shop(),request.amount()).message();
        } else {
            // Only bounded user choices (amount and duration) travel from the client. Lot ID, owner and exact stack are server-owned.
            var result = switch (request.action()) {
                case BID_MINIMUM -> CommerceService.bid(viewer, data, services.commerce(), expected.lot(), expected.row().nextBid());
                case BID_CUSTOM -> CommerceService.bid(viewer,data,services.commerce(),expected.lot(),request.amount());
                case OPEN_AUCTION -> CommerceService.openAuction(viewer,data,services.commerce(),request.amount(),request.days());
                case OPEN_FIXED_PRICE -> CommerceService.openFixedPrice(viewer,data,services.commerce(),request.amount(),request.days());
                case BUY_FIXED_PRICE -> CommerceService.buyFixedPrice(viewer,data,services.commerce(),expected.lot(),expected.row().reserve());
                case CANCEL_FIXED_PRICE -> CommerceService.cancelFixedPrice(viewer,data,services.commerce(),expected.lot(),expected.row().reserve());
                case CANCEL -> CommerceService.cancelAuction(viewer, data, services.commerce(), expected.lot());
                case CLAIM -> CommerceService.claimLot(viewer, data, services.commerce(), expected.lot());
                default -> throw new IllegalStateException("Non-action was rejected");
            };
            message = result.message();
        }
        // One action per held-item open. Both apps require fresh quotes after any market request.
        PhoneBankSessions.invalidate(viewer);PhoneFinanceService.invalidate(viewer);
        var bank = PhoneBank.view(PhoneBank.quote(viewer.getUUID(), PlayerGuildFunds.balance(viewer),
                services.commerce().payments().stream().filter(p -> p.owner.equals(CommerceState.Owner.player(viewer.getUUID())))
                        .map(p -> new PhoneBank.Receipt(viewer.getUUID(), p.id, p.amount, p.reason)).toList()),
                null, "Reopen your phone before collecting proceeds.");
        return new PhoneNetwork.MarketReply(request.token(), snapshot(viewer, services, false, message), bank);
    }
}

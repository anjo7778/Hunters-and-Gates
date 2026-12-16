package com.huntersandgates.test;

import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView.Page;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.combat.HunterCombatRelationManager;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Native wallets, actual items, transformed native draw/sheath and the real society save owner. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCommerceGameTests {
    private static final String BATCH="huntersgates_society_commerce";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void missingAuctionWinnerKeepsFundedArmorUntilRecovery(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper); var seller = TestHunters.unawakened(helper);
             var other = TestHunters.unawakened(helper)) {
            seller.state().golds = 1000;
            other.state().golds = 500;
            var earlier = markedSword();
            other.player.setItemSlot(EquipmentSlot.MAINHAND, earlier.copy());
            var prior = CommerceService.openFixedPrice(other.player, f.data, f.state, 1, 3);
            helper.assertTrue(prior.ok() && CommerceService.buyFixedPrice(seller.player, f.data, f.state, prior.id(), 1).ok(),
                    "A different sale leaves a manual claim and a stored item");
            var unrelated = f.state.payments().getFirst().id;
            var displaced = f.hunter("First armor bidder", 1000);
            var winner = f.hunter("Winning armor bidder", 1000);
            var registry = net.minecraft.core.registries.BuiltInRegistries.ITEM;
            var armor = new ItemStack(registry.get(ResourceLocation.parse("huntersgates:origin_regalia_chestplate")));
            armor.setDamageValue(42);
            armor.set(DataComponents.CUSTOM_NAME, Component.literal("Escrow checkpoint"));
            seller.player.setItemSlot(EquipmentSlot.MAINHAND, armor.copy());
            var sale = CommerceService.openAuction(seller.player, f.data, f.state, 20, 2);
            helper.assertTrue(sale.ok() && seller.player.getMainHandItem().isEmpty()
                            && CommerceService.bidHunter(f.server, f.data, f.state, displaced.hunterId, sale.id(), 20).ok()
                            && CommerceService.bidHunter(f.server, f.data, f.state, winner.hunterId, sale.id(), 30).ok()
                            && displaced.marketGold == 980 && winner.marketGold == 970,
                    "The exact armor enters custody and both bids are prepaid");
            var registries = helper.getLevel().registryAccess();
            var loaded = load(f.data.save(new CompoundTag(), registries), registries);
            var absent = loaded.getHunterProfile(winner.hunterId);
            long purchases = absent.marketPurchases;
            helper.assertTrue(loaded.allHunterProfiles().remove(absent) && loaded.getHunterProfile(winner.hunterId) == null,
                    "Only the reloaded fixture loses access to the permitted buyer record");
            var storage = f.server.overworld().getDataStorage();
            var cache = ((com.huntersandgates.society.mixin.WorkshopDataStorageAccessor)(Object)storage).huntersgates$cachedData();
            String key = cache.entrySet().stream().filter(e -> e.getValue() == f.data)
                    .map(e -> e.getKey()).findFirst().orElseThrow();
            try {
                storage.set(key, loaded);
                var held = SocietyServices.state(f.server).commerce();
                long due = f.cycle + 2;
                for (int i = 0; i < 4; i++) CommerceService.advance(f.server, loaded, held, due, 1);
                var pending = held.lot(sale.id());
                helper.assertTrue(pending.status == CommerceState.LotStatus.AUCTION && pending.bid == 30
                                && CommerceState.Owner.hunter(winner.hunterId).equals(pending.bidder)
                                && pending.owner.equals(CommerceState.Owner.player(seller.player.getUUID()))
                                && ItemStack.matches(armor, ItemStack.parseOptional(registries, pending.stack))
                                && loaded.getHunterProfile(displaced.hunterId).marketGold == 1000
                                && held.payments().size() == 1 && held.payments().getFirst().id.equals(unrelated)
                                && !CommerceService.claimProceeds(seller.player, loaded, held).ok()
                                && !CommerceService.claimLot(seller.player, loaded, held, sale.id()).ok()
                                && !CommerceService.cancelAuction(seller.player, loaded, held, sale.id()).ok(),
                        "A missing winner holds the original and winning bid while the displaced bidder is refunded once");
                var restored = load(loaded.save(new CompoundTag(), registries), registries);
                storage.set(key, restored);
                var recovered = SocietyServices.state(f.server).commerce();
                helper.assertTrue(restored.getHunterProfile(winner.hunterId) == null && recovered.lot(sale.id()).bid == 30,
                        "The unpaid sale survives a second checkpoint");
                restored.putHunterProfile(absent);
                for (int i = 0; i < 4; i++) CommerceService.advance(f.server, restored, recovered, due, 1);
                var sold = recovered.lot(sale.id());
                helper.assertTrue(sold.status == CommerceState.LotStatus.STORED && sold.bidder == null && sold.bid == 0
                                && sold.owner.equals(CommerceState.Owner.hunter(winner.hunterId))
                                && ItemStack.matches(armor, ItemStack.parseOptional(registries, sold.stack))
                                && recovered.payments().size() == 2 && recovered.payments().getFirst().id.equals(unrelated)
                                && CommerceService.claimProceeds(seller.player, restored, recovered).ok()
                                && PlayerGuildFunds.balance(seller.player) == 1029
                                && !CommerceService.claimProceeds(seller.player, restored, recovered).ok(),
                        "Recovery pays the funded price once and leaves unrelated proceeds untouched");
                var replay = load(restored.save(new CompoundTag(), registries), registries);
                storage.set(key, replay);
                var finalState = SocietyServices.state(f.server).commerce();
                for (int i = 0; i < 2; i++) CommerceService.advance(f.server, replay, finalState, due, 1);
                var buyer = replay.getHunterProfile(winner.hunterId);
                helper.assertTrue(buyer.marketGold == 970 && buyer.marketPurchases == purchases + 1
                                && replay.getHunterProfile(displaced.hunterId).marketGold == 1000
                                && !CommerceService.claimProceeds(seller.player, replay, finalState).ok()
                                && finalState.payments().size() == 1 && finalState.payments().getFirst().id.equals(unrelated)
                                && CommerceService.claimProceeds(other.player, replay, finalState).ok()
                                && !CommerceService.claimProceeds(other.player, replay, finalState).ok()
                                && CommerceService.claimLot(seller.player, replay, finalState, prior.id()).ok()
                                && ItemStack.matches(earlier, seller.player.getMainHandItem())
                                && !CommerceService.claimLot(seller.player, replay, finalState, prior.id()).ok()
                                && ItemStack.matches(armor, ItemStack.parseOptional(registries, finalState.lot(sale.id()).stack))
                                && finalState.payments().isEmpty() && PlayerGuildFunds.balance(other.player) == 501
                                && PlayerGuildFunds.balance(seller.player) == 1029,
                        "Both saved claims remain collectible exactly once and all 3500 gold is accounted for");
            } finally {
                storage.set(key, f.data);
                SocietyServices.nativeData(f.server);
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void permanentBidderDeathHoldsOnlyUnsettledArmorThroughRestart(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper); var seller = TestHunters.unawakened(helper)) {
            seller.state().golds = 1000;
            var buyer = f.hunter("Original buyer", 1000);
            var purchased = markedSword();
            seller.player.setItemSlot(EquipmentSlot.MAINHAND, purchased.copy());
            var accepted = CommerceService.openFixedPrice(seller.player, f.data, f.state, 1, 3);
            helper.assertTrue(accepted.ok() && CommerceService.buyFixedPriceHunter(f.server, f.data, f.state,
                    buyer.hunterId, accepted.id(), 1).ok(), "One completed purchase awaits payment collection");
            var claim = f.state.payments().getFirst().id;
            var registry = net.minecraft.core.registries.BuiltInRegistries.ITEM;
            var armor = new ItemStack(registry.get(ResourceLocation.parse("huntersgates:origin_regalia_chestplate")));
            armor.setDamageValue(37);
            armor.set(DataComponents.CUSTOM_NAME, Component.literal("Original funded lot"));
            seller.player.setItemSlot(EquipmentSlot.MAINHAND, armor.copy());
            var auction = CommerceService.openAuction(seller.player, f.data, f.state, 20, 2);
            helper.assertTrue(auction.ok() && CommerceService.bidHunter(f.server, f.data, f.state,
                    buyer.hunterId, auction.id(), 30).ok() && buyer.marketGold == 969,
                    "A separate funded bid remains in escrow before the buyer dies");
            long purchases = buyer.marketPurchases;
            buyer.status = HunterLifeStatus.DEAD;
            com.huntersandgates.society.life.HunterMortality.remember(f.data, buyer);
            var successor = f.hunter("Original buyer", 1000);
            var registries = helper.getLevel().registryAccess();
            var storage = f.server.overworld().getDataStorage();
            var cache = ((com.huntersandgates.society.mixin.WorkshopDataStorageAccessor)(Object)storage).huntersgates$cachedData();
            String key = cache.entrySet().stream().filter(e -> e.getValue() == f.data)
                    .map(e -> e.getKey()).findFirst().orElseThrow();
            try {
                var data = f.data;
                for (int pass = 0; pass < 2; pass++) {
                    data = load(data.save(new CompoundTag(), registries), registries);
                    storage.set(key, data);
                    var state = SocietyServices.state(f.server).commerce();
                    var original = data.getHunterProfile(buyer.hunterId);
                    var replacement = data.getHunterProfile(successor.hunterId);
                    helper.assertTrue(original.status == HunterLifeStatus.DEAD
                                    && SocietyServices.state(f.server).life().person(buyer.hunterId).dead()
                                    && !CommerceService.bidHunter(f.server, data, state, replacement.hunterId,
                                            auction.id(), 40).ok(),
                            "A distinct Hunter cannot displace a dead bidder during recovery");
                    for (int i = 0; i < 4; i++) CommerceService.advance(f.server, data, state, f.cycle + 2, 1);
                    var pending = state.lot(auction.id());
                    var sold = state.lot(accepted.id());
                    var owner = CommerceState.Owner.hunter(buyer.hunterId);
                    helper.assertTrue(pending.status == CommerceState.LotStatus.AUCTION
                                    && pending.owner.equals(CommerceState.Owner.player(seller.player.getUUID()))
                                    && owner.equals(pending.bidder) && pending.bid == 30
                                    && sold.status == CommerceState.LotStatus.STORED && owner.equals(sold.owner)
                                    && state.lots().size() == 2 && original.marketPurchases == purchases
                                    && ItemStack.matches(armor, ItemStack.parseOptional(registries, pending.stack))
                                    && ItemStack.matches(purchased, ItemStack.parseOptional(registries, sold.stack)),
                            "Only the accepted lot changed hands and both originals survive the saved review");
                    helper.assertTrue(state.payments().size() == 1 - pass
                                    && (pass != 0 || state.payments().getFirst().id.equals(claim))
                                    && CommerceService.claimProceeds(seller.player, data, state).ok() == (pass == 0)
                                    && !CommerceService.claimProceeds(seller.player, data, state).ok()
                                    && PlayerGuildFunds.balance(seller.player) == 1001 && state.payments().isEmpty()
                                    && original.marketGold == 969 && replacement.marketGold == 1000,
                            "One committed payment, the original bid and three wallets conserve all 3000 gold");
                }
            } finally {
                storage.set(key, f.data);
                SocietyServices.nativeData(f.server);
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void fundedBidsConserveNativeGoldAndExactItemAcrossSave(GameTestHelper helper)throws Exception {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)) {
            seller.state().golds=10_000;
            ItemStack original=markedSword();seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var opened=CommerceService.openAuction(seller.player,f.data,f.state,20,2);
            helper.assertTrue(opened.ok()&&seller.player.getMainHandItem().isEmpty(),"Auction consumes the actual original held stack into escrow");
            var first=f.hunter("First funded bidder",1000);var second=f.hunter("Second funded bidder",1000);
            helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,first.hunterId,opened.id(),20).ok()&&first.marketGold==980,
                    "First real NPC bid deducts exactly its price from the native wallet");
            helper.assertTrue(!CommerceService.bidHunter(f.server,f.data,f.state,second.hunterId,opened.id(),20).ok()&&second.marketGold==1000,
                    "An underbid neither moves the lot nor charges the bidder");
            helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,second.hunterId,opened.id(),30).ok()&&second.marketGold==970,
                    "The next valid NPC bid has real funds in escrow");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
            var lot=f.state.lot(opened.id());
            helper.assertTrue(first.marketGold==1000&&second.marketGold==970&&lot.owner.equals(CommerceState.Owner.hunter(second.hunterId))
                            &&lot.status==CommerceState.LotStatus.STORED&&lot.bid==0&&lot.bidder==null,
                    "Settlement refunds the displaced bidder once and transfers the sole exact lot to the winner");
            helper.assertTrue(ItemStack.matches(original,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                    "Auction transfer retains custom components and original damage, not just the item registry ID");
            helper.assertTrue(CommerceService.claimProceeds(seller.player,f.data,f.state).ok()&&PlayerGuildFunds.balance(seller.player)==10_030,
                    "The seller receives the funded price in the original native player wallet");
            helper.assertTrue(!CommerceService.claimProceeds(seller.player,f.data,f.state).ok()&&!CommerceService.bidHunter(f.server,f.data,f.state,first.hunterId,opened.id(),50).ok(),
                    "Neither claiming proceeds twice nor bidding on a settled auction replays payment");
            helper.assertTrue(PlayerGuildFunds.balance(seller.player)+first.marketGold+second.marketGold==12_000&&f.state.payments().isEmpty(),
                    "Total money is exactly conserved after both escrow deliveries");
            var tag=f.data.save(new CompoundTag(),helper.getLevel().registryAccess());
            HunterSocietySavedData restored=load(tag,helper.getLevel().registryAccess());
            var recovered=((SocietyServicesCarrier)(Object)restored).hg$getServices().commerce();
            helper.assertTrue(restored.getHunterProfile(second.hunterId).marketGold==970&&recovered.lot(opened.id()).owner.equals(lot.owner)
                            &&recovered.lot(opened.id()).stack.equals(lot.stack)&&recovered.payments().isEmpty(),
                    "Native balances, the original owned item and replay state survive one actual native save/load together");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void fixedPriceHunterPurchaseUsesRealBudgetAndOriginalEquipment(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            seller.state().golds=500;
            var hunter=f.hunter("Fixed-price frontline buyer",1000);
            var original=markedSword();seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var opened=CommerceService.openFixedPrice(seller.player,f.data,f.state,1,3);
            helper.assertTrue(opened.ok(),"A real eligible original weapon is listed");
            helper.assertTrue(!CommerceService.buyFixedPriceHunter(f.server,f.data,f.state,hunter.hunterId,opened.id(),2).ok()
                    &&hunter.marketGold==1000,"Incorrect fixed-price quote cannot debit the Hunter");
            helper.assertTrue(CommerceService.buyFixedPriceHunter(f.server,f.data,f.state,hunter.hunterId,opened.id(),1).ok()
                    &&hunter.marketGold==999,"A suitable weapon fits the native Hunter budget");
            var lot=f.state.lot(opened.id());
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.hunter(hunter.hunterId))
                    &&lot.status==CommerceState.LotStatus.STORED
                    &&ItemStack.matches(original,ItemStack.parseOptional(f.server.registryAccess(),lot.stack))
                    &&f.state.payments().size()==1&&f.state.payments().getFirst().amount==1,
                    "The original component-bearing weapon enters native Hunter ownership with a funded seller payable");
            helper.assertTrue(!CommerceService.buyFixedPriceHunter(f.server,f.data,f.state,hunter.hunterId,opened.id(),1).ok()
                    &&CommerceService.claimProceeds(seller.player,f.data,f.state).ok()
                    &&hunter.marketGold+PlayerGuildFunds.balance(seller.player)==1500,
                    "No repeated purchase and no money creation");
            // A second component-distinct sword of the same registered item
            // type is not another needed weapon while the owned one is equipped.
            lot.equipped=true;
            var alternate=markedSword();alternate.setDamageValue(12);
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,alternate.copy());
            var duplicate=CommerceService.openFixedPrice(seller.player,f.data,f.state,1,3);
            helper.assertTrue(duplicate.ok(),"A second real original is independently listed");
            helper.assertTrue(!CommerceService.buyFixedPriceHunter(f.server,f.data,f.state,hunter.hunterId,duplicate.id(),1).ok()
                &&hunter.marketGold==999&&f.state.payments().isEmpty()
                &&f.state.lot(duplicate.id()).owner.equals(CommerceState.Owner.player(seller.player.getUUID()))
                &&f.state.lot(duplicate.id()).status==CommerceState.LotStatus.FIXED_PRICE
                &&ItemStack.matches(alternate,ItemStack.parseOptional(f.server.registryAccess(),f.state.lot(duplicate.id()).stack)),
                "Already-equipped item type denies a redundant purchase without moving either original or money");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void expiredHunterConsignmentCannotBuySamePriceRelisting(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper); var seller = TestHunters.unawakened(helper);
             var customer = TestHunters.unawakened(helper)) {
            seller.state().golds = 500;
            customer.state().golds = 1_000_000_000_000L;
            var trader = f.hunter("Returning reseller", 1000);
            var original = markedSword();
            seller.player.setItemSlot(EquipmentSlot.MAINHAND, original.copy());
            var sale = CommerceService.openFixedPrice(seller.player, f.data, f.state, 1, 3);
            helper.assertTrue(sale.ok() && CommerceService.buyFixedPriceHunter(f.server, f.data, f.state,
                            trader.hunterId, sale.id(), 1).ok() && CommerceService.claimProceeds(seller.player, f.data, f.state).ok()
                            && CommerceService.openHunterFixedPrice(f.server, f.data, f.state, trader.hunterId, sale.id()).ok(),
                    "The Hunter paid for and listed the actual original");
            var first = f.state.lot(sale.id());
            long price = first.reserve, before = PlayerGuildFunds.balance(customer.player), sales = trader.marketSales;
            var read = new SocietyNetwork.Request(1, 0, Page.MARKET, 0, "read", "", "");
            var page = SocietyPortal.handle(customer.player, read);
            var row = page.rows().stream().filter(r -> f.state.marketLot(r.id()) == first).findFirst().orElseThrow();
            helper.assertTrue(row.card() instanceof com.huntersandgates.society.network.SocietyView.ItemPreview
                            && row.actions().stream().anyMatch(a -> a.verb().equals("fixed_price_buy")),
                    "A real Market preview carries the consignment action");
            var registries = helper.getLevel().registryAccess();
            var loaded = load(f.data.save(new CompoundTag(), registries), registries);
            var storage = f.server.overworld().getDataStorage();
            var cache = ((com.huntersandgates.society.mixin.WorkshopDataStorageAccessor)(Object)storage).huntersgates$cachedData();
            String key = cache.entrySet().stream().filter(e -> e.getValue() == f.data)
                    .map(e -> e.getKey()).findFirst().orElseThrow();
            try {
                storage.set(key, loaded);
                var market = SocietyServices.state(f.server).commerce();
                var clock = HunterSocietySavedData.class.getDeclaredField("simulationCycle");
                clock.setAccessible(true);
                clock.setLong(loaded, first.endsCycle);
                var expired = new SocietyNetwork.Request(2, page.revision(), Page.MARKET, 0,
                        "fixed_price_buy", row.id(), Long.toString(price));
                helper.assertTrue(SocietyPortal.handle(customer.player, expired).status().equals("denied")
                                && PlayerGuildFunds.balance(customer.player) == before && market.payments().isEmpty(),
                        "The exact closing day denies payment even before office maintenance");
                CommerceService.advance(f.server, loaded, market, first.endsCycle, 1);
                var relisted = market.lot(sale.id());
                helper.assertTrue(relisted.status == CommerceState.LotStatus.STORED
                                && CommerceService.openHunterFixedPrice(f.server, loaded, market, trader.hunterId, sale.id()).ok()
                                && relisted.reserve == price && relisted.openedCycle == first.endsCycle,
                        "The same Hunter relists the same lot at the same native price");
                var renewed = SocietyPortal.handle(customer.player, read);
                var current = renewed.rows().stream().filter(r -> market.marketLot(r.id()) == relisted).findFirst().orElseThrow();
                helper.assertTrue(!row.id().equals(current.id()), "Only the Market action changes between the two listings");
                for (var stale : List.of(
                        new SocietyNetwork.Request(3, renewed.revision(), Page.MARKET, 0, "fixed_price_buy", row.id(), Long.toString(price)),
                        new SocietyNetwork.Request(4, renewed.revision(), Page.MARKET, 0, "fixed_price_buy", sale.id().toString(), Long.toString(price)),
                        new SocietyNetwork.Request(5, renewed.revision(), Page.MARKET, 0, "fixed_price_buy", current.id(), Long.toString(price + 1)))) {
                    helper.assertTrue(SocietyPortal.handle(customer.player, stale).status().equals("denied")
                                    && PlayerGuildFunds.balance(customer.player) == before && market.payments().isEmpty()
                                    && relisted.owner.equals(CommerceState.Owner.hunter(trader.hunterId))
                                    && ItemStack.matches(original, ItemStack.parseOptional(registries, relisted.stack)),
                            "Stale action, bare lot and altered price leave custody and wallet untouched");
                }
                var purchase = new SocietyNetwork.Request(6, renewed.revision(), Page.MARKET, 0,
                        "fixed_price_buy", current.id(), Long.toString(price));
                helper.assertTrue(SocietyPortal.handle(customer.player, purchase).status().equals("applied")
                                && PlayerGuildFunds.balance(customer.player) == before - price && market.payments().size() == 1
                                && market.payments().getFirst().owner.equals(CommerceState.Owner.hunter(trader.hunterId))
                                && market.payments().getFirst().amount == price && market.lots().size() == 1,
                        "One new Market action funds exactly one seller claim");
                var replay = load(loaded.save(new CompoundTag(), registries), registries);
                storage.set(key, replay);
                var saved = SocietyServices.state(f.server).commerce();
                helper.assertTrue(SocietyPortal.handle(customer.player, purchase).status().equals("denied")
                                && saved.lot(sale.id()).owner.equals(CommerceState.Owner.player(customer.player.getUUID()))
                                && CommerceService.claimLot(customer.player, replay, saved, sale.id()).ok()
                                && !CommerceService.claimLot(customer.player, replay, saved, sale.id()).ok()
                                && ItemStack.matches(original, customer.player.getMainHandItem()),
                        "Only the buyer receives the single original with its name, damage and custom data");
                for (int i = 0; i < 2; i++) CommerceService.advance(f.server, replay, saved, first.endsCycle, 1);
                var paid = replay.getHunterProfile(trader.hunterId);
                helper.assertTrue(paid.marketGold == 999 + price && paid.marketSales == sales + 1 && saved.payments().isEmpty()
                                && PlayerGuildFunds.balance(customer.player) == before - price && PlayerGuildFunds.balance(seller.player) == 501,
                        "Reload and repeated review preserve a single debit, sale and payout");
            } finally {
                storage.set(key, f.data);
                SocietyServices.nativeData(f.server);
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void npcFixedPriceResaleUsesOriginalLotAndNativeWallet(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper);var customer=TestHunters.unawakened(helper)){
            seller.state().golds=500;customer.state().golds=1_000_000_000_000L;
            var hunter=f.hunter("Native equipment reseller",1000);
            var stranger=f.hunter("Other Hunter",1000);
            var original=markedSword();seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var acquired=CommerceService.openFixedPrice(seller.player,f.data,f.state,1,3);
            helper.assertTrue(acquired.ok()&&CommerceService.buyFixedPriceHunter(f.server,f.data,f.state,hunter.hunterId,acquired.id(),1).ok()
                    &&CommerceService.claimProceeds(seller.player,f.data,f.state).ok(),"Hunter acquires the original item through funded native commerce");
            var lot=f.state.lot(acquired.id());long total=PlayerGuildFunds.balance(customer.player)+hunter.marketGold;
            helper.assertTrue(!CommerceService.openHunterFixedPrice(f.server,f.data,f.state,stranger.hunterId,lot.id).ok(),
                    "Only the native warehouse owner can list this original");
            lot.equipped=true;
            helper.assertTrue(!CommerceService.openHunterFixedPrice(f.server,f.data,f.state,hunter.hunterId,lot.id).ok(),
                    "Equipped originals cannot be listed");
            lot.equipped=false;
            var opened=CommerceService.openHunterFixedPrice(f.server,f.data,f.state,hunter.hunterId,lot.id);
            helper.assertTrue(opened.ok()&&opened.id().equals(acquired.id())&&lot.status==CommerceState.LotStatus.FIXED_PRICE
                    &&lot.reserve>0&&lot.bidder==null&&lot.bid==0&&lot.endsCycle==f.data.getSimulationCycle()+3
                    &&f.state.lots().size()==1&&hunter.marketGold==999,"NPC resale reuses the sole stored lot, derives price from native valuation and creates no gold");
            var restored=load(f.data.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
            var saved=((SocietyServicesCarrier)(Object)restored).hg$getServices().commerce().lot(lot.id);
            helper.assertTrue(saved!=null&&saved.owner.equals(CommerceState.Owner.hunter(hunter.hunterId))&&saved.status==CommerceState.LotStatus.FIXED_PRICE
                    &&saved.reserve==lot.reserve&&saved.stack.equals(lot.stack),"Hunter-owned fixed-price lot survives native save/load");
            long price=lot.reserve;long sales=hunter.marketSales;
            var publicMarket=com.huntersandgates.society.SocietyPortal.handle(customer.player,
                new com.huntersandgates.society.network.SocietyNetwork.Request(1,0,
                    com.huntersandgates.society.network.SocietyView.Page.MARKET,0,"read","",""));
            var publicListing=publicMarket.rows().stream().filter(r->f.state.marketLot(r.id())==lot).findFirst().orElseThrow();
            helper.assertTrue(publicListing.lines().contains("Fixed price · "+price+" "+com.huntersandgates.currency.WorldCredits.unitLabel(customer.player)+" total")
                &&publicListing.actions().stream().anyMatch(action->action.verb().equals("fixed_price_buy"))
                &&publicListing.actions().stream().noneMatch(action->action.verb().equals("auction_bid")),
                "Actual native Hunter's listed original is accessible through the Society market; observed lines="+publicListing.lines()
                    +"; actions="+publicListing.actions().stream().map(action->action.verb()).toList());
            helper.assertTrue(!CommerceService.buyFixedPrice(customer.player,f.data,f.state,lot.id,price+1).ok()
                    &&!CommerceService.buyFixedPriceHunter(f.server,f.data,f.state,hunter.hunterId,lot.id,price).ok()
                    &&!CommerceService.cancelFixedPrice(customer.player,f.data,f.state,lot.id,price).ok(),"Altered quote, self purchase and foreign cancellation are refused");
            helper.assertTrue(CommerceService.buyFixedPrice(customer.player,f.data,f.state,lot.id,price).ok()
                    &&lot.owner.equals(CommerceState.Owner.player(customer.player.getUUID()))&&lot.status==CommerceState.LotStatus.STORED
                    &&hunter.marketSales==sales+1&&f.state.payments().size()==1
                    &&f.state.payments().getFirst().owner.equals(CommerceState.Owner.hunter(hunter.hunterId))
                    &&f.state.payments().getFirst().amount==price&&PlayerGuildFunds.balance(customer.player)+hunter.marketGold+price==total,
                    "Player funds the native NPC seller payable exactly once");
            helper.assertTrue(!CommerceService.buyFixedPrice(customer.player,f.data,f.state,lot.id,price).ok()
                    &&CommerceService.claimLot(customer.player,f.data,f.state,lot.id).ok()
                    &&ItemStack.matches(original,customer.player.getMainHandItem()),"Original components return through the native warehouse without duplicate purchase");
            CommerceService.advance(f.server,f.data,f.state,f.cycle,8);
            helper.assertTrue(f.state.payments().isEmpty()&&PlayerGuildFunds.balance(customer.player)+hunter.marketGold==total,
                    "Native NPC wallet receives its funded proceeds exactly once");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void blacksmithProductionConsumesPaidNativeMaterialsAndListsActualRecipeResult(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var supplier=TestHunters.unawakened(helper);var customer=TestHunters.unawakened(helper)){
            supplier.state().golds=100;customer.state().golds=1_000_000_000_000L;
            var smith=f.hunter("Workshop supply smith",1000);
            helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"An existing Hunter adopts the native specialist profession");
            long cycle=f.data.getSimulationCycle();
            supplier.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_INGOT,2));
            var iron=CommerceService.openFixedPrice(supplier.player,f.data,f.state,1,7);
            supplier.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STICK,1));
            var stick=CommerceService.openFixedPrice(supplier.player,f.data,f.state,1,7);
            helper.assertTrue(iron.ok()&&stick.ok()&&supplier.player.getMainHandItem().isEmpty(),"Both actual held supply stacks enter the same native escrow");
            // Scope the disposable persisted daily queue to the original specialist, then use the actual coordinator.
            var pending=CommerceState.class.getDeclaredField("pendingHunters");pending.setAccessible(true);
            @SuppressWarnings("unchecked") var queue=(List<UUID>)pending.get(f.state);queue.clear();queue.add(smith.hunterId);
            var pendingCycle=CommerceState.class.getDeclaredField("pendingCycle");pendingCycle.setAccessible(true);pendingCycle.setLong(f.state,cycle);
            var cursor=CommerceState.class.getDeclaredField("hunterCursor");cursor.setAccessible(true);cursor.setInt(f.state,0);
            CommerceService.advance(f.server,f.data,f.state,cycle,1);
            helper.assertTrue(smith.marketGold==999&&f.state.lot(iron.id()).owner.equals(CommerceState.Owner.hunter(smith.hunterId))
                    &&f.state.lot(stick.id()).owner.equals(CommerceState.Owner.player(supplier.player.getUUID())),
                    "First actual daily decision funds one needed supply from the existing native wallet");
            CommerceService.advance(f.server,f.data,f.state,cycle,1);
            helper.assertTrue(smith.marketGold==999&&f.state.lot(stick.id()).status==CommerceState.LotStatus.FIXED_PRICE,
                    "Revisiting the committed queue on the same society day cannot repeat procurement");
            // Exercise later individual decisions directly at the real recipe/escrow boundary without
            // changing the global native clock; this is not a multi-day scheduler timing test.
            var step=CommerceService.class.getDeclaredMethod("autonomousBlacksmith",MinecraftServer.class,HunterSocietySavedData.class,
                    CommerceState.class,SocietyHunterProfile.class,long.class);step.setAccessible(true);
            step.invoke(null,f.server,f.data,f.state,smith,cycle);
            helper.assertTrue(smith.marketGold==998&&f.state.payments().size()==2
                    &&f.state.lot(stick.id()).owner.equals(CommerceState.Owner.hunter(smith.hunterId)),
                    "The next decision purchases the remaining real supply with a funded seller payable");
            var saved=load(f.data.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
            var recovered=((SocietyServicesCarrier)(Object)saved).hg$getServices().commerce();
            helper.assertTrue(recovered.lot(iron.id()).owner.equals(CommerceState.Owner.hunter(smith.hunterId))
                    &&recovered.lot(iron.id()).stack.equals(f.state.lot(iron.id()).stack)&&recovered.payments().size()==2,
                    "Purchased inputs and funded obligations survive the native checkpoint");
            int reputation=smith.professionalReputation;
            step.invoke(null,f.server,f.data,f.state,smith,cycle);
            helper.assertTrue(f.state.lot(iron.id()).status==CommerceState.LotStatus.CLAIMED&&f.state.lot(iron.id()).stack.isEmpty()
                    &&f.state.lot(stick.id()).status==CommerceState.LotStatus.CLAIMED&&f.state.lot(stick.id()).stack.isEmpty(),
                    "Production consumes both ingots and the stick exactly once");
            var output=f.state.lots().stream().filter(l->l.status==CommerceState.LotStatus.FIXED_PRICE).findFirst().orElseThrow();
            var sword=ItemStack.parseOptional(f.server.registryAccess(),output.stack);
            helper.assertTrue(output.owner.equals(CommerceState.Owner.hunter(smith.hunterId))&&sword.is(Items.IRON_SWORD)
                    &&sword.getCount()==1&&output.reserve>0&&smith.professionalReputation==Math.min(100,reputation+1)
                    &&smith.marketGold==998,"Actual registered recipe output is listed by its original maker without minting money");
            step.invoke(null,f.server,f.data,f.state,smith,cycle);
            helper.assertTrue(f.state.lots().stream().filter(l->l.status==CommerceState.LotStatus.FIXED_PRICE).count()==1,
                    "No second sword appears without fresh supply");
            helper.assertTrue(CommerceService.claimProceeds(supplier.player,f.data,f.state).ok()&&PlayerGuildFunds.balance(supplier.player)==102,
                    "Actual material supplier receives both funded proceeds");
            long total=PlayerGuildFunds.balance(customer.player)+smith.marketGold;
            helper.assertTrue(CommerceService.buyFixedPrice(customer.player,f.data,f.state,output.id,output.reserve).ok()
                    &&CommerceService.claimLot(customer.player,f.data,f.state,output.id).ok()&&ItemStack.matches(sword,customer.player.getMainHandItem()),
                    "The existing marketplace sells and delivers the crafted original without copying it");
            CommerceService.advance(f.server,f.data,f.state,cycle,1);
            helper.assertTrue(PlayerGuildFunds.balance(customer.player)+smith.marketGold==total&&f.state.payments().isEmpty(),"Final sale conserves the native wallets");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void hunterEquipmentProceedsPassUnclaimedPlayerPayment(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper);var buyer=TestHunters.unawakened(helper)){
            seller.state().golds=500;
            buyer.state().golds=1_000_000_000_000L;
            var hunter=f.hunter("Equipment trader",1000);
            var original=markedSword();
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var sale=CommerceService.openFixedPrice(seller.player,f.data,f.state,1,3);
            helper.assertTrue(sale.ok()&&CommerceService.buyFixedPriceHunter(f.server,f.data,f.state,
                    hunter.hunterId,sale.id(),1).ok(),"First sale funds a manual player claim");
            var manual=f.state.payments().getFirst();
            helper.assertTrue(CommerceService.openHunterFixedPrice(f.server,f.data,f.state,hunter.hunterId,sale.id()).ok(),
                    "Resell the same stored lot");
            long price=f.state.lot(sale.id()).reserve;
            long buyerBefore=PlayerGuildFunds.balance(buyer.player), hunterBefore=hunter.marketGold;
            helper.assertTrue(CommerceService.buyFixedPrice(buyer.player,f.data,f.state,sale.id(),price).ok()
                    &&f.state.payments().size()==2,"The second sale funds a separate Hunter payment");
            var saved=CommerceState.fromTag(f.state.toTag());
            helper.assertTrue(saved.lot(sale.id()).owner.equals(CommerceState.Owner.player(buyer.player.getUUID()))
                    &&saved.payments().size()==2&&saved.payments().getFirst().id.equals(manual.id)
                    &&ItemStack.matches(original,ItemStack.parseOptional(f.server.registryAccess(),saved.lot(sale.id()).stack)),
                    "The exact purchased item and both payees survive checkpoint");
            CommerceService.advance(f.server,f.data,f.state,f.cycle,1);
            helper.assertTrue(hunter.marketGold==hunterBefore+price&&f.state.payments().size()==1,
                    "The first automatic slot credits the Hunter behind the unclaimed player payment");
            CommerceService.advance(f.server,f.data,f.state,f.cycle,1);
            helper.assertTrue(f.state.payments().size()==1&&f.state.payments().getFirst().id.equals(manual.id)
                    &&hunter.marketGold==hunterBefore+price&&PlayerGuildFunds.balance(buyer.player)==buyerBefore-price,
                    "One delivery slot reaches the Hunter once while the player claim remains untouched");
            helper.assertTrue(CommerceService.claimProceeds(seller.player,f.data,f.state).ok()
                    &&!CommerceService.claimProceeds(seller.player,f.data,f.state).ok()
                    &&PlayerGuildFunds.balance(seller.player)==501&&f.state.payments().isEmpty(),
                    "Only the player can collect the original claim once");
            helper.assertTrue(CommerceService.claimLot(buyer.player,f.data,f.state,sale.id()).ok()
                    &&ItemStack.matches(original,buyer.player.getMainHandItem())
                    &&!CommerceService.claimLot(buyer.player,f.data,f.state,sale.id()).ok(),
                    "The buyer receives the original components once");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void fixedPriceCancellationAndExpiryReturnOriginalWithoutCharge(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper);var stranger=TestHunters.unawakened(helper)){
            seller.state().golds=500;stranger.state().golds=500;
            var original=markedSword();seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var opened=CommerceService.openFixedPrice(seller.player,f.data,f.state,100,1);
            helper.assertTrue(opened.ok()&&!CommerceService.cancelFixedPrice(stranger.player,f.data,f.state,opened.id(),100).ok()
                    &&!CommerceService.cancelAuction(seller.player,f.data,f.state,opened.id()).ok()
                    &&!CommerceService.cancelFixedPrice(seller.player,f.data,f.state,opened.id(),99).ok(),"A fixed-price lot is not a cancellable auction or foreign deed");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            helper.assertTrue(f.state.lot(opened.id()).status==CommerceState.LotStatus.STORED
                    &&!CommerceService.buyFixedPrice(stranger.player,f.data,f.state,opened.id(),100).ok()
                    &&f.state.payments().isEmpty(),"Expired original returns to seller without funded proceeds");
            helper.assertTrue(CommerceService.claimLot(seller.player,f.data,f.state,opened.id()).ok()
                    &&ItemStack.matches(original,seller.player.getMainHandItem())&&PlayerGuildFunds.balance(seller.player)==500,
                    "Expiry returns the same item and never charges");
            var second=CommerceService.openFixedPrice(seller.player,f.data,f.state,110,2);
            helper.assertTrue(second.ok()&&CommerceService.cancelFixedPrice(seller.player,f.data,f.state,second.id(),110).ok()
                    &&!CommerceService.cancelFixedPrice(seller.player,f.data,f.state,second.id(),110).ok()
                    &&CommerceService.claimLot(seller.player,f.data,f.state,second.id()).ok(),"Explicit cancellation and claim are one-time");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void markedPrintAuctionUsesNativeFundsAndRetainsExactHistoricalCopy(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            seller.state().golds=1000;
            var raw=UUID.randomUUID();
            var id=new UUID(raw.getMostSignificantBits(),raw.getLeastSignificantBits()^Math.floorMod(raw.hashCode(),4));
            var collector=f.hunter(id,"Print collector",1000);
            var feature=new com.huntersandgates.immersion.HunterPublicityService.Feature(
                    UUID.randomUUID(),"Recorded subject","E",
                    new com.huntersandgates.immersion.PublicityRules.Counts(5,0,0,0),f.cycle);
            // A controlled produced-item fixture, not a simulated native raid or publication.
            var original=com.huntersandgates.immersion.HunterPublicityService.createCommissionEdition(
                    feature,f.cycle,com.huntersandgates.immersion.PublicityOrder.Edition.MAGAZINE);
            helper.assertTrue(com.huntersandgates.immersion.PrintedCollectible.read(original)!=null
                            &&com.huntersandgates.immersion.PrintedCollectible.read(new ItemStack(Items.PAPER))==null,
                    "Only a classified historical print enters the collectible path");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var opened=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
            helper.assertTrue(opened.ok()&&seller.player.getMainHandItem().isEmpty(),"Escrow takes the actual print");
            helper.assertTrue(!CommerceService.bidHunter(f.server,f.data,f.state,collector.hunterId,opened.id(),31).ok()
                            &&collector.marketGold==1000,"A collectible above the provisional ceiling cannot debit an NPC");
            helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,collector.hunterId,opened.id(),20).ok()
                            &&collector.marketGold==980,"The same real native bid path funds a collectible");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            var lot=f.state.lot(opened.id());
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.hunter(collector.hunterId))
                            &&lot.status==CommerceState.LotStatus.STORED&&!lot.equipped
                            &&ItemStack.matches(original,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                    "Settlement transfers one exact print without equipping it");
            helper.assertTrue(CommerceService.claimProceeds(seller.player,f.data,f.state).ok()
                            &&PlayerGuildFunds.balance(seller.player)==1020,
                    "The seller receives the original funded payment");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var duplicate=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
            helper.assertTrue(duplicate.ok()&&!CommerceService.bidHunter(f.server,f.data,f.state,
                            collector.hunterId,duplicate.id(),20).ok()&&collector.marketGold==980,
                    "A collector declines a duplicate subject and edition");
            helper.assertTrue(CommerceService.cancelAuction(seller.player,f.data,f.state,duplicate.id()).ok(),
                    "Fixture removes the competing duplicate listing");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+14,8);
            helper.assertTrue(lot.status==CommerceState.LotStatus.STORED,"Print remains in the collection during its retention interval");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+15,8);
            helper.assertTrue(lot.status==CommerceState.LotStatus.AUCTION&&lot.reserve==15
                            &&ItemStack.matches(original,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                    "Later resale lists the same stored historical copy, not newly printed stock");
            var restored=CommerceState.fromTag(f.state.toTag()).lot(lot.id);
            helper.assertTrue(restored!=null&&restored.stack.equals(lot.stack)&&restored.owner.equals(lot.owner),
                    "Existing save preserves the exact collectible and ownership");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void auctionCancellationAndClaimCannotDuplicateOriginal(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper);var stranger=TestHunters.unawakened(helper)) {
            ItemStack original=markedSword();seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var opened=CommerceService.openAuction(seller.player,f.data,f.state,100,3);
            helper.assertTrue(opened.ok()&&!CommerceService.cancelAuction(stranger.player,f.data,f.state,opened.id()).ok()
                            &&!CommerceService.claimLot(stranger.player,f.data,f.state,opened.id()).ok(),
                    "Another real player cannot cancel or collect a seller's item");
            helper.assertTrue(CommerceService.cancelAuction(seller.player,f.data,f.state,opened.id()).ok()
                            &&CommerceService.claimLot(seller.player,f.data,f.state,opened.id()).ok(),
                    "An unbid auction returns the exact owned item to one inventory slot");
            helper.assertTrue(ItemStack.matches(original,seller.player.getMainHandItem())
                            &&!CommerceService.claimLot(seller.player,f.data,f.state,opened.id()).ok()
                            &&f.state.lot(opened.id()).stack.isEmpty(),
                    "Original components survive cancellation and the warehouse no longer has a redeemable copy");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void realNativeDrawSheathRetainsWearAndCannotRegrowBrokenItem(GameTestHelper helper)throws Exception {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)) {
            var buyer=f.hunter("Equipment bidder",1000);var lot=f.sellToNpc(seller,buyer,markedSword());
            var hunter=f.materialize(buyer);
            HunterEquipmentManager.setRaidReady(hunter,buyer);
            helper.assertTrue(ItemStack.matches(ItemStack.parseOptional(f.server.registryAccess(),lot.stack),hunter.getMainHandItem()),
                    "The transformed real native equipment drawer renders the exact acquired stack");
            hunter.getMainHandItem().setDamageValue(121);
            CompoundTag charged=new CompoundTag();charged.putString("serial","one-original");charged.putInt("remaining_charge",3);
            hunter.getMainHandItem().set(DataComponents.CUSTOM_DATA,CustomData.of(charged));
            CommerceService.applyOwnedEquipment(hunter);
            helper.assertTrue(hunter.getMainHandItem().getDamageValue()==121
                            &&ItemStack.parseOptional(f.server.registryAccess(),lot.stack).getDamageValue()==121,
                    "Post-tick sync captures actual wear instead of repairing it from an old saved snapshot");
            HunterEquipmentManager.clearHands(hunter);
            helper.assertTrue(hunter.getMainHandItem().isEmpty(),"The actual native sheath removes only the physical view");
            HunterEquipmentManager.setRaidReady(hunter,buyer);
            ItemStack exact=ItemStack.parseOptional(f.server.registryAccess(),lot.stack);
            helper.assertTrue(ItemStack.matches(exact,hunter.getMainHandItem())&&exact.getDamageValue()==121
                            &&exact.get(DataComponents.CUSTOM_DATA).copyTag().getInt("remaining_charge")==3,
                    "A real native redraw retains damage, consumed charges and custom ownership components");
            var decoded=CommerceState.fromTag(f.state.toTag());
            helper.assertTrue(decoded.lot(lot.id).stack.equals(lot.stack),"The mutable owned item survives a commerce checkpoint");
            buyer.mainWeaponId="minecraft:iron_sword";HunterEquipmentManager.setRaidReady(hunter,buyer);CommerceService.applyOwnedEquipment(hunter);
            helper.assertTrue(!lot.equipped&&lot.status==CommerceState.LotStatus.STORED&&ItemStack.matches(exact,ItemStack.parseOptional(f.server.registryAccess(),lot.stack))
                            &&hunter.getMainHandItem().is(Items.IRON_SWORD),
                    "A native loadout replacement stores the intact owned item instead of consuming it as a disarm");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);HunterEquipmentManager.setRaidReady(hunter,buyer);
            helper.assertTrue(lot.equipped&&ItemStack.matches(exact,hunter.getMainHandItem()),"The owned item remains usable after its native loadout replacement");
            hunter.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            HunterEquipmentManager.clearHands(hunter);
            helper.assertTrue(lot.status==CommerceState.LotStatus.CLAIMED&&lot.stack.isEmpty(),
                    "An item lost before the real native clearHands call is consumed before the view marker is removed");
            HunterEquipmentManager.setRaidReady(hunter,buyer);
            helper.assertTrue(lot.status==CommerceState.LotStatus.CLAIMED&&lot.stack.isEmpty()&&hunter.getMainHandItem().isEmpty(),
                    "A genuinely broken/consumed owned item is tombstoned instead of recreated by native draw");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void actualHunterDeathRetainsOneEstateItemAndNoPhysicalDuplicate(GameTestHelper helper) throws Exception {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)) {
            var buyer=f.hunter("Estate bidder",1000);var lot=f.sellToNpc(seller,buyer,markedSword());
            var hunter=f.materialize(buyer);HunterEquipmentManager.setRaidReady(hunter,buyer);
            hunter.getMainHandItem().setDamageValue(141);var box=hunter.getBoundingBox().inflate(6);
            hunter.setInvulnerable(false);hunter.invulnerableTime=0;
            hunter.hurt(hunter.damageSources().genericKill(),Float.MAX_VALUE);
            helper.assertTrue(!hunter.isAlive(),"The actual loaded native hunter dies in the fixture");
            var biography = SocietyServices.state(f.server).life().person(buyer.hunterId);
            helper.assertTrue(biography.dead(), "The registered physical death has reached the saved biography");
            CommerceService.recordDeath(hunter);
            var registries = helper.getLevel().registryAccess();
            var restored = load(f.data.save(new CompoundTag(), registries), registries);
            var saved = ((SocietyServicesCarrier)(Object)restored).hg$getServices().life().person(buyer.hunterId);
            helper.assertTrue(restored.getHunterProfile(buyer.hunterId).status == HunterLifeStatus.DEAD
                            && saved.dead() && saved.memories().stream().filter(m -> m.kind().equals("MEMORIAL")).count() == 1,
                    "Replaying the physical death and saving cannot revive the Hunter or duplicate the memorial");
            helper.assertTrue(ItemStack.parseOptional(f.server.registryAccess(),lot.stack).getDamageValue()==141
                            &&helper.getLevel().getEntitiesOfClass(ItemEntity.class,box,item->item.getItem().has(DataComponents.CUSTOM_DATA)
                            &&"one-original".equals(item.getItem().get(DataComponents.CUSTOM_DATA).copyTag().getString("serial"))).isEmpty(),
                    "Death captures final wear and removes the equipment view before loot, retaining one estate-owned original");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void repairUsesNativeMaterialRealLaborAndPreservesComponents(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)) {
            customer.state().golds=10_000;var smith=f.hunter("Paid smith",100);
            helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Native identity adopts specialist career");
            ItemStack original=markedSword();customer.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            customer.player.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.DIAMOND,1));
            var ordered=CommerceService.commissionRepair(customer.player,f.data,f.state,smith.hunterId);
            helper.assertTrue(ordered.ok()&&customer.player.getMainHandItem().isEmpty()&&customer.player.getOffhandItem().isEmpty(),
                    "Repair removes the real damaged sword and its actual native diamond repair material");
            var order=f.state.order(ordered.id());long cost=order.fee;
            helper.assertTrue(PlayerGuildFunds.balance(customer.player)==10_000-cost&&smith.marketGold==100,
                    "Labor fee is reserved, not minted or paid before work");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            helper.assertTrue(order.status==CommerceState.OrderStatus.READY&&order.inputs.isEmpty()&&smith.marketGold==100+cost,
                    "A finite completed work day consumes escrowed material and pays the real specialist once");
            long total=smith.marketGold+PlayerGuildFunds.balance(customer.player);
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            helper.assertTrue(smith.marketGold+PlayerGuildFunds.balance(customer.player)==total
                            &&CommerceService.claimOrder(customer.player,f.data,f.state,ordered.id()).ok(),
                    "Repeating the same day cannot replay fee payment, and the owner collects the result");
            ItemStack repaired=customer.player.getMainHandItem();
            helper.assertTrue(repaired.getDamageValue()==0&&repaired.get(DataComponents.CUSTOM_DATA).equals(original.get(DataComponents.CUSTOM_DATA))
                            &&!CommerceService.claimOrder(customer.player,f.data,f.state,ordered.id()).ok(),
                    "Repair changes damage only, preserves original custom components and yields exactly one collectable item");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void nativeCraftingCommissionConsumesIngredientsAndPaysOnlyAfterWork(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)) {
            customer.state().golds=10_000;var smith=f.hunter("Recipe smith",50);
            LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH);
            smith.professionalReputation=0;
            var growthOwner=(com.huntersandgates.society.NativeGrowthCarrier)(Object)smith;
            var careerGrowth=com.huntersandgates.society.NativeGrowthState.enroll(smith.hunterId,
                    com.huntersandgates.society.NpcGrowthProfile.HumanRank.E,
                    smith.awakeningPower,smith.powerCeiling,smith.potential,
                    smith.trainingSessions,smith.raids,smith.wins,f.cycle)
                    .adoptBounded(smith.trainingSessions,smith.raids,smith.wins);
            growthOwner.hg$setGrowth(careerGrowth);
            long innate=smith.awakeningPower,cap=smith.powerCeiling,training=smith.trainingSessions;
            int mastery=smith.level;
            helper.assertTrue(com.huntersandgates.society.NativeSocietyPresentationBridge
                    .publicProgressionLabel(f.server,smith.hunterId).equals("Apprentice Blacksmith"),
                    "A professional's public proficiency reads existing reputation and completed work");
            customer.player.getInventory().setItem(0,new ItemStack(Items.IRON_INGOT,2));
            customer.player.getInventory().setItem(1,new ItemStack(Items.STICK,1));
            var result=CommerceService.commissionRecipe(customer.player,f.data,f.state,smith.hunterId,ResourceLocation.withDefaultNamespace("iron_sword"));
            helper.assertTrue(result.ok()&&customer.player.getInventory().getItem(0).isEmpty()&&customer.player.getInventory().getItem(1).isEmpty(),
                    "The actual native recipe matches and consumes two iron ingots plus one stick into escrow");
            var order=f.state.order(result.id());
            for(int day=1;day<=order.requiredWork;day++)CommerceService.advance(f.server,f.data,f.state,f.cycle+day,8);
            helper.assertTrue(order.status==CommerceState.OrderStatus.READY&&smith.marketGold==50+order.fee
                            &&CommerceService.claimOrder(customer.player,f.data,f.state,result.id()).ok()
                            &&customer.player.getMainHandItem().is(Items.IRON_SWORD),
                    "The registered recipe's result appears only after its materials and finite paid work are consumed");
            var person=SocietyServices.state(f.server).life().person(smith.hunterId);
            helper.assertTrue(smith.xp==0 && smith.level==mastery && smith.trainingSessions==training
                            && smith.awakeningPower==innate && smith.powerCeiling==cap
                            && careerGrowth.equals(growthOwner.hg$getGrowth())
                            && person.workDays()==order.requiredWork && smith.professionalReputation==1,
                    "Paid work earns only professional practice and reputation, preserving native combat mastery and bounded raw power");
            var body=f.materialize(smith);
            helper.assertTrue(body.getCustomName()!=null
                            && body.getCustomName().getString().contains("Practiced Blacksmith")
                            && !body.getCustomName().getString().contains("Lv."),
                    "The actual native nameplate displays earned professional proficiency without a combat level");
            int work=person.workDays();
            CommerceService.advance(f.server,f.data,f.state,f.cycle+order.requiredWork,8);
            helper.assertTrue(person.workDays()==work && smith.professionalReputation==1 && smith.xp==0,
                    "A repeated completion cannot replay career practice, professional reputation or combat experience");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    public static void allNineNativeMetalRefiningCommissionsConserveMaterialFuelAndGold(GameTestHelper helper){
        for(var metal:com.huntersandgates.equipment.GateDepositPlan.Metal.values()){
            try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
                var smith=f.hunter("Metal refining specialist",50);
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Actual specialist career");
                smith.professionalReputation=100;customer.state().golds=1_000_000_000;
                var recipe=com.huntersandgates.equipment.NativeRefiningCommission.recipeId(metal);
                var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
                var raw=registry.get(ResourceLocation.parse(metal.rawId()));var ingot=registry.get(recipe);
                var original=new ItemStack(raw);
                customer.player.getInventory().setItem(0,original.copy());
                long wallet=PlayerGuildFunds.balance(customer.player);
                helper.assertTrue(!CommerceService.quoteRecipe(customer.player,f.data,f.state,smith.hunterId,recipe).available()
                    &&!CommerceService.commissionRecipe(customer.player,f.data,f.state,smith.hunterId,recipe).ok()
                    &&ItemStack.matches(customer.player.getInventory().getItem(0),original)
                    &&PlayerGuildFunds.balance(customer.player)==wallet&&f.state.orders().isEmpty(),
                    "No fuel means no order, debit or metal output: "+metal);
                customer.player.getInventory().setItem(1,new ItemStack(Items.COAL));
                var quote=CommerceService.quoteRecipe(customer.player,f.data,f.state,smith.hunterId,recipe);
                helper.assertTrue(quote.available()&&quote.fee()>0&&quote.days()>0
                    &&customer.player.getInventory().getItem(0).is(raw)&&customer.player.getInventory().getItem(1).is(Items.COAL)
                    &&PlayerGuildFunds.balance(customer.player)==wallet
                    &&com.huntersandgates.equipment.NativeRefiningCommission.find(customer.player,new ItemStack(ingot).getHoverName().getString()).filter(recipe::equals).isPresent(),
                    "Read-only exact native refining quote and output-name selection: "+metal);
                var placed=CommerceService.commissionRecipe(customer.player,f.data,f.state,smith.hunterId,recipe);
                helper.assertTrue(placed.ok()&&customer.player.getInventory().getItem(0).isEmpty()
                    &&customer.player.getInventory().getItem(1).isEmpty()
                    &&PlayerGuildFunds.balance(customer.player)==wallet-quote.fee(),"Actual raw mineral, coal and exact fee in escrow: "+metal);
                var order=f.state.order(placed.id());
                helper.assertTrue(order.inputs.size()==2&&order.outputs.size()==1
                    &&ItemStack.parseOptional(f.server.registryAccess(),order.inputs.get(0)).is(raw)
                    &&ItemStack.parseOptional(f.server.registryAccess(),order.inputs.get(1)).is(Items.COAL)
                    &&ItemStack.parseOptional(f.server.registryAccess(),order.outputs.getFirst()).is(ingot)
                    &&!CommerceService.claimOrder(customer.player,f.data,f.state,placed.id()).ok()
                    &&customer.player.getInventory().countItem(ingot)==0,"No early claim; actual native work order: "+metal);
                for(int day=1;day<=order.requiredWork;day++)CommerceService.advance(f.server,f.data,f.state,f.cycle+day,8);
                helper.assertTrue(order.status==CommerceState.OrderStatus.READY&&smith.marketGold==50+order.fee
                    &&CommerceService.claimOrder(customer.player,f.data,f.state,placed.id()).ok()
                    &&customer.player.getInventory().countItem(ingot)==1
                    &&customer.player.getInventory().countItem(raw)==0&&customer.player.getInventory().countItem(Items.COAL)==0
                    &&!CommerceService.claimOrder(customer.player,f.data,f.state,placed.id()).ok()
                    &&smith.xp==0,"One native refined ingot after paid work, no duplicate claim or combat XP: "+metal);
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void escrowValidationPrecedesNativeDebitsAndPreservesLongNamedItems(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
            var smith=f.hunter("Validation smith",50);LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH);
            ItemStack original=markedSword();original.set(DataComponents.CUSTOM_NAME,Component.literal("L".repeat(160)));
            customer.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());customer.player.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.DIAMOND));
            customer.state().golds=0;
            helper.assertTrue(!CommerceService.commissionRepair(customer.player,f.data,f.state,smith.hunterId).ok()
                            &&PlayerGuildFunds.balance(customer.player)==0&&ItemStack.matches(customer.player.getMainHandItem(),original)
                            &&customer.player.getOffhandItem().getCount()==1&&f.state.orders().isEmpty(),
                    "An unfunded commission leaves both actual input stacks and native gold untouched");
            customer.state().golds=10_000;var quote=CommerceService.quoteRepair(customer.player,f.data,f.state,smith.hunterId);
            var order=CommerceService.commissionRepair(customer.player,f.data,f.state,smith.hunterId);
            helper.assertTrue(order.ok()&&f.state.order(order.id()).description.length()==160
                            &&PlayerGuildFunds.balance(customer.player)==10_000-quote.fee()
                            &&ItemStack.matches(ItemStack.parseOptional(f.server.registryAccess(),f.state.order(order.id()).inputs.getFirst()),original),
                    "A long real item name cannot throw after payment: only its bounded display label is shortened, preserving exact escrow components");
            helper.assertTrue(CommerceService.cancelOrder(customer.player,f.data,f.state,order.id()).ok()
                            &&CommerceService.claimProceeds(customer.player,f.data,f.state).ok()
                            &&CommerceService.claimOrder(customer.player,f.data,f.state,order.id()).ok()
                            &&PlayerGuildFunds.balance(customer.player)==10_000&&ItemStack.matches(customer.player.getMainHandItem(),original),
                    "Cancelled long-name escrow refunds the exact fee and original named item once");
            var clock=HunterSocietySavedData.class.getDeclaredField("simulationCycle");clock.setAccessible(true);long before=clock.getLong(f.data);
            boolean rejected=false;
            try{clock.setLong(f.data,Long.MAX_VALUE-1);CommerceService.buyInsurance(customer.player,f.data,f.state,7);}
            catch(IllegalArgumentException expected){rejected=true;}
            finally{clock.setLong(f.data,before);}
            helper.assertTrue(rejected&&PlayerGuildFunds.balance(customer.player)==10_000&&f.state.insuranceReserve()==0
                            &&f.state.contracts().isEmpty()&&ItemStack.matches(customer.player.getMainHandItem(),original),
                    "Invalid native deadline arithmetic is rejected before a premium debit, pool mutation or material mutation");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void enchanterConsumesActualBookAndPreservesEquipmentWearAndComponents(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
            customer.state().golds=10_000;var enchanter=f.hunter("Working enchanter",50);enchanter.professionalReputation=40;
            LifeService.changeCareer(f.server,enchanter.hunterId,LifeState.Career.ENCHANTER);
            var sharpness=f.server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
            ItemStack book=new ItemStack(Items.ENCHANTED_BOOK);book.enchant(sharpness,2);ItemStack original=markedSword();
            customer.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());customer.player.setItemSlot(EquipmentSlot.OFFHAND,book);
            var quote=CommerceService.quoteEnchant(customer.player,f.data,f.state,enchanter.hunterId);
            var placed=CommerceService.commissionEnchant(customer.player,f.data,f.state,enchanter.hunterId);
            helper.assertTrue(quote.available()&&placed.ok()&&customer.player.getMainHandItem().isEmpty()&&customer.player.getOffhandItem().isEmpty()
                            &&PlayerGuildFunds.balance(customer.player)==10_000-quote.fee(),
                    "Exact quoted payment, real equipment and an actual enchanted book are reserved before work begins");
            var order=f.state.order(placed.id());for(int day=1;day<=order.requiredWork;day++)CommerceService.advance(f.server,f.data,f.state,f.cycle+day,8);
            helper.assertTrue(CommerceService.claimOrder(customer.player,f.data,f.state,placed.id()).ok(),"Funded finite enchantment work completes");
            ItemStack result=customer.player.getMainHandItem();
            helper.assertTrue(EnchantmentHelper.getEnchantmentsForCrafting(result).getLevel(sharpness)==2&&result.getDamageValue()==73
                            &&result.get(DataComponents.CUSTOM_DATA).equals(original.get(DataComponents.CUSTOM_DATA))
                            &&enchanter.marketGold==50+quote.fee()&&enchanter.xp==0,
                    "Only the real book's bounded native enchantment is applied; wear, custom components and native progression are preserved");
            var smite=f.server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SMITE);
            ItemStack incompatible=new ItemStack(Items.ENCHANTED_BOOK);incompatible.enchant(smite,1);customer.player.setItemSlot(EquipmentSlot.OFFHAND,incompatible);
            long balance=PlayerGuildFunds.balance(customer.player);
            helper.assertTrue(!CommerceService.commissionEnchant(customer.player,f.data,f.state,enchanter.hunterId).ok()
                            &&PlayerGuildFunds.balance(customer.player)==balance&&customer.player.getOffhandItem().is(Items.ENCHANTED_BOOK),
                    "Native enchantment incompatibility rejects the commission before consuming either money or book");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void alchemistUsesNativeBrewingRecipeWithActualReagentAndFuel(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
            customer.state().golds=10_000;var alchemist=f.hunter("Working alchemist",50);alchemist.professionalReputation=40;
            LifeService.changeCareer(f.server,alchemist.hunterId,LifeState.Career.ALCHEMIST);
            customer.player.setItemSlot(EquipmentSlot.MAINHAND,PotionContents.createItemStack(Items.POTION,Potions.WATER));
            customer.player.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.NETHER_WART));
            customer.player.getInventory().setItem(1,new ItemStack(Items.BLAZE_POWDER));
            var quote=CommerceService.quoteBrew(customer.player,f.data,f.state,alchemist.hunterId);
            var placed=CommerceService.commissionBrew(customer.player,f.data,f.state,alchemist.hunterId);
            helper.assertTrue(quote.available()&&placed.ok()&&customer.player.getMainHandItem().isEmpty()
                            &&customer.player.getOffhandItem().isEmpty()&&customer.player.getInventory().getItem(1).isEmpty(),
                    "Native brewing input, actual reagent and fuel all leave inventory into escrow before a potion can be produced");
            var order=f.state.order(placed.id());for(int day=1;day<=order.requiredWork;day++)CommerceService.advance(f.server,f.data,f.state,f.cycle+day,8);
            helper.assertTrue(CommerceService.claimOrder(customer.player,f.data,f.state,placed.id()).ok()
                            &&customer.player.getMainHandItem().getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY).potion().orElseThrow().equals(Potions.AWKWARD)
                            &&alchemist.marketGold==50+quote.fee()&&PlayerGuildFunds.balance(customer.player)==10_000-quote.fee(),
                    "The real brewing registry produces exactly its awkward potion and actual labor payment transfers to the alchemist");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void deceasedManagerReturnsUnusedRetainerOnce(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper); var customer = TestHunters.unawakened(helper)) {
            customer.state().golds = 10_000;
            var manager = f.hunter("Distant manager", 40);
            manager.dailySalary = 100;
            LifeService.changeCareer(f.server, manager.hunterId, LifeState.Career.RESEARCHER);
            var contract = CommerceService.hireManager(customer.player, f.data, f.state, manager.hunterId, 3);
            helper.assertTrue(contract.ok() && PlayerGuildFunds.balance(customer.player) == 9970, "A native retainer is funded");
            manager.status = HunterLifeStatus.DEAD;
            LifeService.advance(f.server, f.data, SocietyServices.state(f.server).life(), f.cycle + 1, 1);
            for (int i = 0; i < 2; i++) CommerceService.advance(f.server, f.data, f.state, f.cycle + 1, 1);
            var registries = helper.getLevel().registryAccess();
            var saved = load(f.data.save(new CompoundTag(), registries), registries);
            var storage = f.server.overworld().getDataStorage();
            var cache = ((com.huntersandgates.society.mixin.WorkshopDataStorageAccessor)(Object)storage).huntersgates$cachedData();
            String key = cache.entrySet().stream().filter(e -> e.getValue() == f.data)
                    .map(e -> e.getKey()).findFirst().orElseThrow();
            try {
                storage.set(key, saved);
                var ledger = SocietyServices.state(f.server).commerce();
                var closed = ledger.contracts().stream().filter(c -> c.id.equals(contract.id())).findFirst().orElseThrow();
                helper.assertTrue(closed.status == CommerceState.ContractStatus.EXPIRED && closed.escrow == 0
                                && ledger.payments().size() == 1 && ledger.payments().getFirst().amount == 30
                                && CommerceService.claimProceeds(customer.player, saved, ledger).ok()
                                && !CommerceService.claimProceeds(customer.player, saved, ledger).ok()
                                && saved.getHunterProfile(manager.hunterId).marketGold == 40
                                && PlayerGuildFunds.balance(customer.player) == 10_000,
                        "Only unused funds return once and the deceased manager earns no new fee");
            } finally {
                storage.set(key, f.data);
                SocietyServices.nativeData(f.server);
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void managerEarnsOnlyForActualCollectedProceedsAndRefundsIdleDays(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
            customer.state().golds=10_000;helper.getLevel().addNewPlayer(customer.player);
            var manager=f.hunter("Account manager",40);manager.dailySalary=100;LifeService.changeCareer(f.server,manager.hunterId,LifeState.Career.RESEARCHER);
            var contract=CommerceService.hireManager(customer.player,f.data,f.state,manager.hunterId,3);
            helper.assertTrue(contract.ok()&&PlayerGuildFunds.balance(customer.player)==9970,"Manager retainer is prepaid from the real native wallet");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            helper.assertTrue(manager.marketGold==40,"An idle day with no account work cannot earn gold or professional experience");
            var buyer=f.hunter("Manager's auction buyer",1000);customer.player.setItemSlot(EquipmentSlot.MAINHAND,markedSword());
            var auction=CommerceService.openAuction(customer.player,f.data,f.state,20,1);
            helper.assertTrue(auction.ok()&&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,auction.id(),20).ok(),"Real sale creates pending proceeds");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
            helper.assertTrue(PlayerGuildFunds.balance(customer.player)==9990&&manager.marketGold==50&&buyer.marketGold==980,
                    "The manager actually deposits sale proceeds and earns one 10-gold work payment from the retainer");
            helper.assertTrue(CommerceService.cancelContract(customer.player,f.data,f.state,contract.id()).ok()
                            &&CommerceService.claimProceeds(customer.player,f.data,f.state).ok()&&PlayerGuildFunds.balance(customer.player)==10010
                            &&manager.marketGold+buyer.marketGold+PlayerGuildFunds.balance(customer.player)==11040,
                    "Unused work days refund exactly; all three native wallets conserve their combined original gold");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void unavailableWorkerRefundsActualMaterialsWithoutManufacturedProduct(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)) {
            customer.state().golds=10_000;var smith=f.hunter("Interrupted smith",50);
            LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH);
            customer.player.setItemSlot(EquipmentSlot.MAINHAND,markedSword());customer.player.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.DIAMOND));
            var result=CommerceService.commissionRepair(customer.player,f.data,f.state,smith.hunterId);
            helper.assertTrue(result.ok(),"Interrupted commission begins with real resources");smith.status=HunterLifeStatus.DEAD;
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);var order=f.state.order(result.id());
            helper.assertTrue(order.status==CommerceState.OrderStatus.CANCELLED&&order.outputs.isEmpty()
                            &&CommerceService.claimProceeds(customer.player,f.data,f.state).ok()
                            &&CommerceService.claimOrder(customer.player,f.data,f.state,result.id()).ok()
                            &&PlayerGuildFunds.balance(customer.player)==10_000&&smith.marketGold==50,
                    "A deceased worker cannot produce goods: native fee and original material are refundable once");
            helper.assertTrue(customer.player.getMainHandItem().getDamageValue()==73
                            &&customer.player.getInventory().items.stream().filter(s->s.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum()==1,
                    "Cancellation returns the damaged original plus its unconsumed diamond, never a repaired duplicate");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void insurancePaysOneObservedDeathFromActualPremiumsOnly(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)) {
            customer.state().golds=1000;
            helper.assertTrue(CommerceService.buyInsurance(customer.player,f.data,f.state,7).ok()
                            &&PlayerGuildFunds.balance(customer.player)==650&&f.state.insuranceReserve()==350,
                    "A real native premium funds the entire insurer reserve");
            customer.player.setInvulnerable(false);customer.player.invulnerableTime=0;
            customer.player.hurt(customer.player.damageSources().genericKill(),Float.MAX_VALUE);
            helper.assertTrue(!customer.player.isAlive(),"The real player death event is observed");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            helper.assertTrue(CommerceService.claimProceeds(customer.player,f.data,f.state).ok()
                            &&PlayerGuildFunds.balance(customer.player)==1000&&f.state.insuranceReserve()==0,
                    "The claim can pay only 350 available gold, even though the advertised limit is higher");
            CommerceService.recordDeath(customer.player);CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
            helper.assertTrue(!CommerceService.claimProceeds(customer.player,f.data,f.state).ok(),"A paid claim cannot be replayed from another death callback or simulation day");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=40)
    public static void paidSecurityReservesRealHunterDefendsAndRefundsUnusedRetainer(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)) {
            customer.state().golds=10_000;helper.getLevel().addNewPlayer(customer.player);
            var profile=f.hunter("Contract guard",100);profile.dailySalary=75;
            var guard=f.materialize(profile);guard.setPos(customer.player.getX()+2,customer.player.getY(),customer.player.getZ());
            var quote=CommerceService.quoteSecurity(customer.player,f.data,profile.hunterId,3);
            long providerBefore=profile.marketGold;long rate=quote.fee()/3;
            var hired=CommerceService.hireSecurity(customer.player,f.data,f.state,profile.hunterId,3);
            helper.assertTrue(quote.available()&&hired.ok()&&quote.fee()>0&&PlayerGuildFunds.balance(customer.player)==10_000-quote.fee(),
                    "Actual nearby security must charge its native displayed price; quote="+quote+", hire="+hired+", balance="+PlayerGuildFunds.balance(customer.player));
            helper.assertTrue(CommerceService.securityReserved(profile.hunterId)&&!profile.isOperationallyIdle()&&!profile.isAvailable()
                            &&!profile.isAvailableForPublicContract(helper.getLevel().getGameTime()),
                    "The same native hunter cannot accept guild, public-party or independent work during paid duty");
            helper.assertTrue(!HunterCombatRelationManager.isAllianceMode(customer.player)&&HunterCombatRelationManager.isGameplayAlly(customer.player,guard),
                    "The actual native ally resolver recognizes funded security without changing the player's ally-selection mode");
            var threat=EntityType.HUSK.create(helper.getLevel());
            try {
                threat.setPos(customer.player.getX()+4,customer.player.getY(),customer.player.getZ());
                threat.setNoAi(true);threat.setNoGravity(true);helper.getLevel().addFreshEntity(threat);threat.setTarget(customer.player);
                for(int observed=1;observed<=5;observed++){guard.tickCount=20*observed;CommerceService.entityTick(guard);}
                helper.assertTrue(guard.getTarget()==threat,"The loaded paid guard targets a real monster threatening its customer");
                CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
                helper.assertTrue(profile.marketGold==providerBefore+rate,"One observed day pays exactly the quoted native daily rate from escrow");
                CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
                helper.assertTrue(profile.marketGold==providerBefore+rate&&CommerceService.cancelContract(customer.player,f.data,f.state,hired.id()).ok()
                                &&CommerceService.claimProceeds(customer.player,f.data,f.state).ok()
                                &&PlayerGuildFunds.balance(customer.player)==10_000-rate,
                        "Repeated cycles do not pay twice, and cancellation refunds both unused days exactly once");
                helper.assertTrue(!CommerceService.securityReserved(profile.hunterId)&&profile.isOperationallyIdle()
                                &&!HunterCombatRelationManager.isGameplayAlly(customer.player,guard)&&!HunterCombatRelationManager.isAllianceMode(customer.player)
                                &&!CommerceService.claimProceeds(customer.player,f.data,f.state).ok(),
                        "Released security returns to native availability with no replayable refund");
            } finally {threat.discard();}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=40)
    public static void malformedEscrowIsRejectedRatherThanInventingMoney(GameTestHelper helper) {
        CommerceState state=new CommerceState();CompoundTag future=state.toTag();future.putInt("schema",2);
        boolean rejected=false;try{CommerceState.fromTag(future);}catch(IllegalArgumentException expected){rejected=true;}
        helper.assertTrue(rejected,"Unknown future commerce schema requires enclosing save quarantine");
        CompoundTag corrupt=state.toTag();corrupt.putLong("insurance_reserve",-1);
        rejected=false;try{CommerceState.fromTag(corrupt);}catch(IllegalArgumentException expected){rejected=true;}
        helper.assertTrue(rejected,"Negative insurer reserve cannot become a fresh default balance");
        helper.succeed();
    }

    /** Trade segment only. Native clear, drop attribution and an actual willing buyer require the playtest. */
    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void paidECrystalCannotBeSoldOrCollectedFromDetachedMarket(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper); var seller = TestHunters.unawakened(helper);
             var buyer = TestHunters.unawakened(helper)) {
            seller.state().golds = 0;
            buyer.state().golds = 1000;
            var crystal = new ItemStack(com.nexshey.huntersociety.guild.GuildStorageManager.crystalForRank(1));
            var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(crystal.getItem());
            helper.assertTrue(key.toString().equals("sololeveling:mana_crystal_e"), "Native E material identity");
            var owner = CommerceState.Owner.player(seller.player.getUUID());
            long base = CommerceService.marketValue(crystal, f.data);
            long ask = CommerceService.regionalMarketValue(f.server, f.data, f.state, owner, crystal, f.cycle);
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_E_MATERIAL base={} regional={} listable={} workshopInput={}", base, ask,
                    CommerceService.listingEligible(crystal, true),
                    com.huntersandgates.equipment.WorkshopSupplyCatalog.supply(key.toString()));
            helper.assertTrue(ask > 0 && ask <= PlayerGuildFunds.balance(buyer.player), "Real quote fits finite buyer funds");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND, crystal.copy());
            var registry = helper.getLevel().registryAccess();
            var storage = f.server.overworld().getDataStorage();
            var cache = ((com.huntersandgates.society.mixin.WorkshopDataStorageAccessor)(Object)storage).huntersgates$cachedData();
            String id = cache.entrySet().stream().filter(e -> e.getValue() == f.data)
                    .map(e -> e.getKey()).findFirst().orElseThrow();
            try {
                var first = load(f.data.save(new CompoundTag(), registry), registry);
                storage.set(id, first);
                var market = SocietyServices.state(f.server).commerce();
                helper.assertTrue(!CommerceService.openFixedPrice(seller.player, f.data, f.state, ask, 3).ok()
                                && ItemStack.matches(crystal, seller.player.getMainHandItem()),
                        "A detached market cannot take the returned material");
                var listing = CommerceService.openFixedPrice(seller.player, first, market, ask, 3);
                helper.assertTrue(listing.ok() && seller.player.getMainHandItem().isEmpty()
                                && PlayerGuildFunds.balance(seller.player) == 0, "E material listing. " + listing.message());
                var second = load(first.save(new CompoundTag(), registry), registry);
                storage.set(id, second);
                var active = SocietyServices.state(f.server).commerce();
                helper.assertTrue(!CommerceService.buyFixedPrice(buyer.player, first, market, listing.id(), ask).ok()
                                && PlayerGuildFunds.balance(buyer.player) == 1000
                                && CommerceService.buyFixedPrice(buyer.player, second, active, listing.id(), ask).ok()
                                && active.payments().size() == 1 && active.payments().getFirst().owner.equals(owner)
                                && active.payments().getFirst().amount == ask && PlayerGuildFunds.balance(seller.player) == 0
                                && PlayerGuildFunds.balance(buyer.player) == 1000 - ask,
                        "Only the current market can debit the buyer and create a single funded claim");
                var third = load(second.save(new CompoundTag(), registry), registry);
                storage.set(id, third);
                var restored = SocietyServices.state(f.server).commerce();
                helper.assertTrue(CommerceService.claimProceeds(seller.player, third, restored).ok()
                                && CommerceService.claimLot(buyer.player, third, restored, listing.id()).ok()
                                && !CommerceService.claimProceeds(seller.player, second, active).ok()
                                && !CommerceService.claimLot(buyer.player, third, active, listing.id()).ok(),
                        "Detached copies cannot credit the live wallet or deliver a duplicate stack");
                var last = load(third.save(new CompoundTag(), registry), registry);
                storage.set(id, last);
                var settled = SocietyServices.state(f.server).commerce();
                long earned = PlayerGuildFunds.balance(seller.player);
                helper.assertTrue(!CommerceService.claimProceeds(seller.player, last, settled).ok()
                                && !CommerceService.claimLot(buyer.player, last, settled, listing.id()).ok()
                                && settled.payments().isEmpty() && earned == ask
                                && PlayerGuildFunds.balance(buyer.player) + earned == 1000
                                && buyer.player.getInventory().countItem(crystal.getItem()) == 1
                                && ItemStack.matches(crystal, buyer.player.getMainHandItem()),
                        "Exactly one payment and one original crystal survive repeated review");
                com.mojang.logging.LogUtils.getLogger().info("HG_E_MATERIAL_PAID earned={} hotelGap={} careGap={}",
                        earned, Math.max(0, com.huntersandgates.citylife.CityLifeState.rent("HOTEL") - earned),
                        Math.max(0, com.huntersandgates.citylife.CityMedicalResponse.FARE - earned));
            } finally {
                storage.set(id, f.data);
                SocietyServices.nativeData(f.server);
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void rankedAppraisalUsesActualNativeCrystalPricesAndSavedItemState(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)) {
            var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
            var rawPrices=new java.util.HashMap<String,Long>();
            for(String grade:List.of("e","d","c","b","a","s")){
                var crystal=new ItemStack(registry.get(ResourceLocation.parse("sololeveling:mana_crystal_"+grade)));
                helper.assertTrue(!crystal.isEmpty(),"Actual native crystal must exist: "+grade);
                long price=com.nexshey.huntersociety.market.HunterMarketManager.resaleValue(crystal,f.data.hunterMarketState());
                helper.assertTrue(price>0,"Native crystal has a positive existing resale value: "+grade+"/"+price);
                rawPrices.put(grade,price);
                helper.assertTrue(CommerceService.marketValue(crystal,f.data)==Math.min(price,CommerceState.MAX_PRICE),
                    "Existing crystal pricing is not replaced");
                com.mojang.logging.LogUtils.getLogger().info("HG_PHASE6_NATIVE_CRYSTAL_PRICE grade={} resale={}",grade,price);
            }
            var ids=new java.util.ArrayList<String>(com.huntersandgates.equipment.EquipmentMarketValue.components().keySet());
            for(var profile:com.huntersandgates.equipment.GearProfiles.all())ids.add(profile.id());
            for(String id:ids){
                var item=new ItemStack(registry.get(ResourceLocation.parse(id)));
                helper.assertTrue(!item.isEmpty(),"Appraisal profile refers to actual registered stack: "+id);
                var profile=com.huntersandgates.equipment.EquipmentMarketValue.profile(item).orElseThrow();
                long price=CommerceService.marketValue(item,f.data);
                helper.assertTrue(profile.unique()?price==0:price>0&&price<=CommerceState.MAX_PRICE,
                    "Reviewed item has bounded appraisal or explicit unique trade denial: "+id);
            }
            var sword=new ItemStack(registry.get(ResourceLocation.parse("huntersgates:argentite_sword")));
            long plain=CommerceService.marketValue(sword,f.data);
            var profile=com.huntersandgates.equipment.EquipmentMarketValue.profile(sword).orElseThrow();
            helper.assertTrue(plain==com.huntersandgates.equipment.EquipmentPriceRules.value(profile,rawPrices.get("d"),1,0,0,false,10000,false),
                "Exact real grade anchor and native quote");
            var worn=sword.copy();worn.setDamageValue(worn.getMaxDamage()/2);
            helper.assertTrue(CommerceService.marketValue(worn,f.data)<plain,"Wear reduces the reviewed item's value");
            var enhanced=sword.copy();
            CustomData.update(DataComponents.CUSTOM_DATA,enhanced,tag->{
                tag.putInt(com.huntersandgates.equipment.EquipmentReinforcement.LEVEL_KEY,3);
                tag.putInt(com.huntersandgates.equipment.EquipmentReinforcement.EVOLUTION_KEY,1);
                tag.putString(com.huntersandgates.equipment.EquipmentRunestones.SOCKET_KEY,"precision");
            });
            long premium=CommerceService.marketValue(enhanced,f.data);
            helper.assertTrue(premium>plain&&CommerceService.marketValue(ItemStack.parseOptional(f.server.registryAccess(),
                (CompoundTag)enhanced.save(f.server.registryAccess())),f.data)==premium,"Actual saved enhancements retain their premium");
            var cloak=new ItemStack(com.huntersandgates.equipment.ArtifactContent.PHANTOM_CLOAK.get());
            long fresh=CommerceService.marketValue(cloak,f.data);
            CustomData.update(DataComponents.CUSTOM_DATA,cloak,tag->tag.putInt(com.huntersandgates.equipment.PhantomCloakItem.SPENT,3));
            helper.assertTrue(CommerceService.marketValue(cloak,f.data)>0&&CommerceService.marketValue(cloak,f.data)<fresh,
                "Finite artifact's remaining charges determine its value");
            CustomData.update(DataComponents.CUSTOM_DATA,enhanced,tag->tag.putString(com.huntersandgates.equipment.EquipmentRunestones.SOCKET_KEY,"unknown"));
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,enhanced);
            helper.assertTrue(CommerceService.marketValue(enhanced,f.data)==0
                &&!CommerceService.openAuction(seller.player,f.data,f.state,1,1).ok()
                &&ItemStack.matches(enhanced,seller.player.getMainHandItem()),
                "Malformed enhancements cannot receive an auction appraisal or enter escrow");
            var aegis=new ItemStack(com.huntersandgates.equipment.ArtifactContent.ETERNAL_AEGIS.get());
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,aegis);
            helper.assertTrue(!CommerceService.openAuction(seller.player,f.data,f.state,1,1).ok()
                &&ItemStack.matches(aegis,seller.player.getMainHandItem()),"World-unique relics cannot bypass their ownership ledger");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void incompatibleXWeaponIsRelistedByNpcAtActualAppraisedReserve(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)) {
            seller.state().golds=1000;
            var mage=f.hunter("Incompatible equipment owner",1000,"Mage");
            var greatblade=new ItemStack(com.huntersandgates.equipment.EndgameMaterialContent.PRIMORDIUM_GREATBLADE.get());
            long appraisal=CommerceService.marketValue(greatblade,f.data);
            helper.assertTrue(appraisal>0&&appraisal<=CommerceState.MAX_PRICE,"Real X-grade appraisal");
            var lot=f.sellToNpc(seller,mage,greatblade);
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.hunter(mage.hunterId))&&!lot.equipped
                &&mage.marketGold==980&&CommerceService.claimProceeds(seller.player,f.data,f.state).ok(),
                "NPC owns exact incompatible gear after real funded sale");
            helper.assertTrue(lot.ownedSinceCycle==f.cycle+1,"The holding clock starts at actual settlement");
            for(int i=0;i<4;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+7,1);
            helper.assertTrue(lot.status==CommerceState.LotStatus.STORED,"Do not relist before seven days of actual ownership");
            for(int i=0;i<4&&lot.status!=CommerceState.LotStatus.AUCTION;i++)
                CommerceService.advance(f.server,f.data,f.state,f.cycle+8,1);
            helper.assertTrue(lot.status==CommerceState.LotStatus.AUCTION&&lot.reserve==appraisal
                &&!lot.equipped&&ItemStack.matches(greatblade,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                "Existing autonomous resale uses real X-grade appraisal rather than equipping unsuitable gear");
            var buyer=f.hunter("Funded exceptional equipment buyer",appraisal+100);
            helper.assertTrue(!CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,lot.id,appraisal-1).ok()
                &&buyer.marketGold==appraisal+100,"Unfunded or below-reserve bid has no side effect");
            helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,lot.id,appraisal).ok()
                &&buyer.marketGold==100,"Actual buyer prepays the entire appraised reserve");
            CommerceService.advance(f.server,f.data,f.state,lot.endsCycle,1);
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))&&mage.marketGold==980+appraisal
                &&ItemStack.matches(greatblade,ItemStack.parseOptional(f.server.registryAccess(),lot.stack))
                &&PlayerGuildFunds.balance(seller.player)+mage.marketGold+buyer.marketGold==2100+appraisal,
                "High-grade resale transfers original stack and conserved native funds");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void nonuniqueGodSwordCanBeResoldAndEquippedByNativeHunterWithoutRankGrant(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            seller.state().golds=1000;
            var mage=f.hunter("Incompatible God sword owner",1000,"Mage");
            var original=new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("huntersgates:origin_edge")));
            original.setDamageValue(137);
            original.set(DataComponents.CUSTOM_NAME,Component.literal("Discovered Origin Edge"));
            CustomData.update(DataComponents.CUSTOM_DATA,original,t->{
                t.putString("serial","hg_god_auction_fixture");
                t.putString(com.huntersandgates.equipment.EquipmentRunestones.SOCKET_KEY,"precision_omega");
            });
            long value=CommerceService.marketValue(original,f.data);
            helper.assertTrue(value>0&&value<=CommerceState.MAX_PRICE,"Ordinary nonunique God weapon has a real appraisal");
            // Controlled acquisition fixture, not evidence of a naturally discovered God drop.
            var lot=f.sellToNpc(seller,mage,original);
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.hunter(mage.hunterId))&&!lot.equipped
                &&mage.marketGold==980&&CommerceService.claimProceeds(seller.player,f.data,f.state).ok(),
                "Incompatible NPC acquires the actual item and does not equip it");
            for(int i=0;i<8&&lot.status!=CommerceState.LotStatus.AUCTION;i++)
                CommerceService.advance(f.server,f.data,f.state,f.cycle+8,8);
            helper.assertTrue(lot.status==CommerceState.LotStatus.AUCTION&&lot.reserve==value&&!lot.equipped,
                "Incompatible NPC relists God equipment at actual appraisal");
            var buyer=f.hunter("Compatible God sword owner",value+100,"Fighter");
            int originalLevel=buyer.level;double originalCeiling=buyer.powerCeiling;
            helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,lot.id,value).ok()
                &&buyer.marketGold==100,"Compatible NPC funds the actual auction");
            for(int i=0;i<8&&!lot.equipped;i++)CommerceService.advance(f.server,f.data,f.state,lot.endsCycle,8);
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))&&lot.status==CommerceState.LotStatus.STORED
                &&lot.equipped&&mage.marketGold==980+value,"Native settlement and compatible equipment choice");
            helper.assertTrue(buyer.level==originalLevel&&buyer.powerCeiling==originalCeiling,
                "Exceptional ownership never increases native level or potential ceiling");
            var hunter=f.materialize(buyer);HunterEquipmentManager.setRaidReady(hunter,buyer);
            helper.assertTrue(ItemStack.matches(original,hunter.getMainHandItem()),
                "Actual native draw uses the exact acquired God sword, including its existing rune and wear");
            hunter.getMainHandItem().setDamageValue(143);CommerceService.applyOwnedEquipment(hunter);
            HunterEquipmentManager.clearHands(hunter);HunterEquipmentManager.setRaidReady(hunter,buyer);
            helper.assertTrue(hunter.getMainHandItem().getDamageValue()==143
                &&com.huntersandgates.equipment.EquipmentRunestones.socket(hunter.getMainHandItem()).rune()
                    ==com.huntersandgates.equipment.EquipmentRunestones.Rune.PRECISION_OMEGA,
                "Native redraw retains original exceptional rune and actual wear");
            helper.assertTrue(PlayerGuildFunds.balance(seller.player)+mage.marketGold+buyer.marketGold==2100+value,
                "Actual high-grade sale conserves all native gold");
            var restored=CommerceState.fromTag(f.state.toTag());
            helper.assertTrue(restored.lot(lot.id).owner.equals(lot.owner)&&restored.lot(lot.id).stack.equals(lot.stack),
                "Exact native God gear ownership and wear persist");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void nativeNpcUpgradesOwnedSwordWithoutDuplicatingOldGear(GameTestHelper helper)throws Exception {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            seller.state().golds=1000;
            var buyer=f.hunter("Equipment upgrade owner",1000);
            int level=buyer.level;double ceiling=buyer.powerCeiling;
            var old=f.sellToNpc(seller,buyer,markedSword());
            helper.assertTrue(old.equipped,"First paid sword is selected");
            var hunter=f.materialize(buyer);HunterEquipmentManager.setRaidReady(hunter,buyer);
            hunter.getMainHandItem().setDamageValue(137);
            var worn=hunter.getMainHandItem().copy();
            var exceptional=new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("huntersgates:origin_edge")));
            exceptional.setDamageValue(107);
            exceptional.set(DataComponents.CUSTOM_NAME,Component.literal("Recovered upgrade"));
            var upgraded=f.sellToNpc(seller,buyer,exceptional);
            for(int i=0;i<8&&!upgraded.equipped;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
            helper.assertTrue(upgraded.equipped&&!old.equipped&&old.status==CommerceState.LotStatus.STORED
                &&ItemStack.matches(worn,ItemStack.parseOptional(f.server.registryAccess(),old.stack)),
                "Compatible stronger weapon captures live wear and retains one old owned lot");
            HunterEquipmentManager.setRaidReady(hunter,buyer);
            helper.assertTrue(ItemStack.matches(exceptional,hunter.getMainHandItem())&&buyer.level==level&&buyer.powerCeiling==ceiling,
                "Native draw uses actual God item without granting level or rank");
            var weaker=new ItemStack(Items.IRON_SWORD);
            var unused=f.sellToNpc(seller,buyer,weaker);
            for(int i=0;i<8;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+3,8);
            helper.assertTrue(upgraded.equipped&&!unused.equipped&&ItemStack.matches(exceptional,hunter.getMainHandItem()),
                "An inferior purchased sword cannot displace the better owned original");
            for(int i=0;i<8&&(old.status!=CommerceState.LotStatus.AUCTION||unused.status!=CommerceState.LotStatus.AUCTION);i++)
                CommerceService.advance(f.server,f.data,f.state,f.cycle+8,8);
            helper.assertTrue(old.status==CommerceState.LotStatus.AUCTION&&unused.status==CommerceState.LotStatus.AUCTION
                &&!old.equipped&&!unused.equipped&&upgraded.equipped
                &&ItemStack.matches(worn,ItemStack.parseOptional(f.server.registryAccess(),old.stack)),
                "Unused gear is relisted without selling or recreating the equipped God item");
            helper.assertTrue(CommerceService.claimProceeds(seller.player,f.data,f.state).ok()
                &&PlayerGuildFunds.balance(seller.player)+buyer.marketGold==2000,
                "Upgrade and resale listing conserve original native funds");
            var recovered=CommerceState.fromTag(f.state.toTag());
            helper.assertTrue(recovered.lot(upgraded.id).equipped&&recovered.lot(old.id).stack.equals(old.stack)
                &&recovered.lot(old.id).status==CommerceState.LotStatus.AUCTION,
                "Equipped choice and old item's exact sale escrow persist");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void storedGodGearPassesToSoleRegisteredAdultHeirWithoutMinting(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            seller.state().golds=1000;
            var parent=f.hunter("Estate parent",1000,"Mage");
            var other=f.hunter("Estate co-parent",1000,"Mage");
            var life=SocietyServices.state(f.server).life();
            life.families().configure(true,8);
            // Controlled existing-family fixture; native registration identity must match.
            var child=life.families().welcome(parent.hunterId,other.hunterId,f.cycle,"Estate heir",0,"fixture",true);
            helper.assertTrue(child!=null,"Saved dependent exists before the estate");
            var relic=new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("huntersgates:origin_edge")));
            relic.setDamageValue(117);relic.set(DataComponents.CUSTOM_NAME,Component.literal("Family Origin Edge"));
            CustomData.update(DataComponents.CUSTOM_DATA,relic,t->t.putString("serial","inherited_original"));
            var lot=f.sellToNpc(seller,parent,relic);
            helper.assertTrue(!lot.equipped&&CommerceService.claimProceeds(seller.player,f.data,f.state).ok(),"Original is stored and paid");
            com.nexshey.huntersociety.hunter.HunterStateManager.markDead(parent,f.cycle+2,0,"fixture","fixture","fixture","fixture");
            for(int i=0;i<4;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.hunter(parent.hunterId))&&lot.status==CommerceState.LotStatus.STORED,
                "No minor or civilian receives an invented Hunter inventory");
            var heir=f.hunter(child.id(),child.name(),1000,"Fighter",child.adulthoodCycle());
            helper.assertTrue(life.families().confirmNativeRegistration(heir.hunterId,child.adulthoodCycle()),"Exact existing adult identity registered");
            long when=child.adulthoodCycle();
            for(int i=0;i<4;i++)CommerceService.advance(f.server,f.data,f.state,when,8);
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.hunter(parent.hunterId)),"Living co-parent retains unresolved estate");
            helper.assertTrue(!CommerceService.purchasePrivateLot(f.server,f.data,f.state,heir.hunterId,parent.hunterId,lot.id,20).ok(),
                "Private broker cannot sell deceased person's estate");
            com.nexshey.huntersociety.hunter.HunterStateManager.markDead(other,when+1,0,"fixture","fixture","fixture","fixture");
            int rankLevel=heir.level;double ceiling=heir.powerCeiling;long gold=heir.marketGold;long xp=heir.xp;
            for(int i=0;i<8&&!lot.owner.equals(CommerceState.Owner.hunter(heir.hunterId));i++)
                CommerceService.advance(f.server,f.data,f.state,when+1,8);
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.hunter(heir.hunterId))
                &&lot.ownedSinceCycle==when+1&&ItemStack.matches(relic,ItemStack.parseOptional(f.server.registryAccess(),lot.stack))
                &&heir.marketGold==gold&&heir.level==rankLevel&&heir.powerCeiling==ceiling&&heir.xp==xp,
                "Inheritance transfers one original with no money, XP, power or rank grant");
            for(int i=0;i<8&&!lot.equipped;i++)CommerceService.advance(f.server,f.data,f.state,when+2,8);
            helper.assertTrue(lot.equipped&&f.state.lots().size()==1,"The eligible heir can select the same single item");
            var hunter=f.materialize(heir);HunterEquipmentManager.setRaidReady(hunter,heir);
            helper.assertTrue(ItemStack.matches(relic,hunter.getMainHandItem()),"Native equipment draw uses inherited original");
            var saved=CommerceState.fromTag(f.state.toTag());
            helper.assertTrue(saved.lot(lot.id).owner.equals(lot.owner)&&saved.lot(lot.id).ownedSinceCycle==when+1
                &&saved.lot(lot.id).stack.equals(lot.stack)&&saved.lots().size()==1,
                "Same owner, exact original and acquisition clock survive save/load without replay");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void reviewedNpcArmorPreferenceUsesActualNativeSlotsAndStoredOwnership(GameTestHelper helper){
        var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var policy=com.huntersandgates.equipment.GearProfiles.all();
        int checked=0;
        for(var profile:policy){
            if(!profile.armor())continue;
            var item=new ItemStack(registry.get(ResourceLocation.parse(profile.id())));
            helper.assertTrue(item.getItem() instanceof net.minecraft.world.item.ArmorItem,"Actual registered native armor");
            var slot=((net.minecraft.world.item.ArmorItem)item.getItem()).getEquipmentSlot();
            helper.assertTrue(com.huntersandgates.equipment.NpcArmorPreference.reviewedCandidate(item,slot)
                &&com.huntersandgates.equipment.NpcArmorPreference.score(item,slot)>0
                &&!com.huntersandgates.equipment.NpcArmorPreference.reviewedCandidate(item,EquipmentSlot.MAINHAND),
                "Actual native armor attributes and exact slot: "+profile.id());
            checked++;
        }
        helper.assertTrue(checked==44,"All registered armor, including discovery-only exceptional pieces");
        var component=new ItemStack(registry.get(ResourceLocation.parse("huntersgates:argentite_sword_blade")));
        var sword=new ItemStack(registry.get(ResourceLocation.parse("huntersgates:argentite_sword")));
        helper.assertTrue(!component.isEmpty()&&!CommerceService.recognizedMarketWeapon(component)
            &&CommerceService.recognizedMarketWeapon(sword),"Native gear classification excludes the actual paid sword intermediate");
        var godChest=new ItemStack(registry.get(ResourceLocation.parse("huntersgates:origin_regalia_chestplate")));
        var frostChest=new ItemStack(registry.get(ResourceLocation.parse("huntersgates:runefrost_chestplate")));
        var ironChest=new ItemStack(Items.IRON_CHESTPLATE);
        helper.assertTrue(com.huntersandgates.equipment.NpcArmorPreference.prefers(godChest,ironChest,EquipmentSlot.CHEST)
            &&!com.huntersandgates.equipment.NpcArmorPreference.prefers(ironChest,godChest,EquipmentSlot.CHEST)
            &&!com.huntersandgates.equipment.NpcArmorPreference.prefers(godChest,frostChest,EquipmentSlot.CHEST)
            &&!com.huntersandgates.equipment.NpcArmorPreference.prefers(godChest,ironChest,EquipmentSlot.LEGS),
            "Prefer a genuine stronger same-slot piece but preserve elemental protection and reject mismatched slots");
        var enhanced=new ItemStack(registry.get(ResourceLocation.parse("huntersgates:aetherium_vanguard_chestplate")));
        CustomData.update(DataComponents.CUSTOM_DATA,enhanced,t->t.putString(com.huntersandgates.equipment.EquipmentRunestones.SOCKET_KEY,"vitality"));
        helper.assertTrue(com.huntersandgates.equipment.EquipmentRunestones.socket(enhanced).valid()
            &&!com.huntersandgates.equipment.NpcArmorPreference.prefers(godChest,enhanced,EquipmentSlot.CHEST),
            "A generic higher grade must not erase an installed useful rune");
        var enchant=helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.PROTECTION);
        ironChest.enchant(enchant,1);
        helper.assertTrue(!com.huntersandgates.equipment.NpcArmorPreference.prefers(godChest,ironChest,EquipmentSlot.CHEST),
            "Unknown contextual enchantment advantage is preserved");
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            seller.state().golds=1000;
            var buyer=f.hunter("Armor candidate owner",1000,"Mage");
            var other=f.hunter("Unrelated owner",1000,"Fighter");
            var actual=godChest.copy();actual.setDamageValue(53);
            actual.set(DataComponents.CUSTOM_NAME,Component.literal("Recovered chestplate"));
            var owned=f.sellToNpc(seller,buyer,actual);
            var unrelated=f.sellToNpc(seller,other,godChest);
            var hunter=f.materialize(buyer);
            hunter.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            var original=hunter.getItemBySlot(EquipmentSlot.CHEST).copy();
            var before=f.state.toTag();long gold=buyer.marketGold;
            helper.assertTrue(CommerceService.preferredStoredArmor(hunter,EquipmentSlot.CHEST).orElseThrow().equals(owned.id)
                &&CommerceService.preferredStoredArmor(hunter,EquipmentSlot.HEAD).isEmpty()
                &&!unrelated.owner.equals(owned.owner),"Select only actual owned stored armor in the requested native slot");
            helper.assertTrue(before.equals(f.state.toTag())&&buyer.marketGold==gold
                &&ItemStack.matches(original,hunter.getItemBySlot(EquipmentSlot.CHEST))&&!owned.equipped,
                "Preference itself never creates, equips, pays or changes a stored item");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void purchasedNativeArmorUsesIndependentExactSlotLease(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Owned armor test",1000,"Fighter");
            var weapon=f.sellToNpc(seller,buyer,markedSword());
            var hunter=f.materialize(buyer);HunterEquipmentManager.setRaidReady(hunter,buyer);
            hunter.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            hunter.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
            var chest=new ItemStack(registry.get(ResourceLocation.parse("huntersgates:origin_regalia_chestplate")));
            chest.setDamageValue(73);chest.set(DataComponents.CUSTOM_NAME,Component.literal("Recovered chest"));
            var helmet=new ItemStack(registry.get(ResourceLocation.parse("huntersgates:origin_regalia_helmet")));
            helmet.setDamageValue(31);
            var chestLot=f.sellToNpc(seller,buyer,chest);
            var headLot=f.sellToNpc(seller,buyer,helmet);
            for(int i=0;i<8&&(!chestLot.equipped||!headLot.equipped);i++)
                CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
            helper.assertTrue(weapon.equipped&&chestLot.equipped&&headLot.equipped
                &&chestLot.armorSlot.equals("CHEST")&&headLot.armorSlot.equals("HEAD")
                &&hunter.getUUID().equals(chestLot.armorViewEntity)&&hunter.getUUID().equals(headLot.armorViewEntity),
                "Independent paid weapon, chest and helmet slots");
            helper.assertTrue(hunter.getItemBySlot(EquipmentSlot.CHEST).is(chest.getItem())
                &&hunter.getItemBySlot(EquipmentSlot.HEAD).is(helmet.getItem())
                &&com.huntersandgates.society.commerce.OwnedArmor.hasViewToken(hunter.getItemBySlot(EquipmentSlot.CHEST)),
                "Actual native armor slots contain leased physical gear");
            HunterEquipmentManager.setRaidReady(hunter,buyer);
            helper.assertTrue(hunter.getItemBySlot(EquipmentSlot.CHEST).is(chest.getItem())
                &&hunter.getItemBySlot(EquipmentSlot.HEAD).is(helmet.getItem()),"Native equipment refresh retains original armor");
            hunter.getItemBySlot(EquipmentSlot.CHEST).setDamageValue(91);
            com.huntersandgates.society.commerce.OwnedArmor.captureAll(hunter);
            var saved=ItemStack.parseOptional(f.server.registryAccess(),chestLot.stack);
            chest.setDamageValue(91);
            helper.assertTrue(ItemStack.matches(saved,chest)&&!com.huntersandgates.society.commerce.OwnedArmor.hasViewToken(saved),
                "Saved original retains wear and components without physical-view metadata");
            var restored=CommerceState.fromTag(f.state.toTag());
            helper.assertTrue(restored.lot(chestLot.id).armorViewEntity.equals(hunter.getUUID())
                &&restored.lot(chestLot.id).stack.equals(chestLot.stack),"Exact armor lease and wear persist");
            // Exercise the same detach routine used by the native discard hook.
            com.huntersandgates.society.commerce.OwnedArmor.detach(hunter,false);
            helper.assertTrue(chestLot.equipped&&chestLot.armorViewEntity==null&&hunter.getItemBySlot(EquipmentSlot.CHEST).isEmpty(),
                "Controlled presence detach stores original and releases physical lease");
            hunter.discard();
            var rejoined=f.materialize(buyer);
            rejoined.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            rejoined.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            for(int i=0;i<8&&chestLot.armorViewEntity==null;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+3,8);
            helper.assertTrue(rejoined.getUUID().equals(chestLot.armorViewEntity)
                &&rejoined.getItemBySlot(EquipmentSlot.CHEST).getDamageValue()==91,"Rebind only after explicit lease release");
            rejoined.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
            com.huntersandgates.society.commerce.OwnedArmor.captureAll(rejoined);
            helper.assertTrue(chestLot.status==CommerceState.LotStatus.CLAIMED&&chestLot.stack.isEmpty()
                &&!chestLot.equipped&&chestLot.armorViewEntity==null,"Broken or missing original cannot regenerate");
            helper.assertTrue(headLot.equipped&&weapon.equipped,"Lost chest does not consume independent armor or weapon");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void autonomousArmorBidsRespectActualSlotDemandAndNativeFunds(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            seller.state().golds=1000;
            var buyer=f.hunter("Autonomous armor buyer",1000,"Mage");
            var hunter=f.materialize(buyer);
            hunter.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            hunter.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
            var chest=new ItemStack(registry.get(ResourceLocation.parse("huntersgates:origin_regalia_chestplate")));
            chest.setDamageValue(42);
            chest.set(DataComponents.CUSTOM_NAME,Component.literal("Actual discovered armor"));
            var head=new ItemStack(registry.get(ResourceLocation.parse("huntersgates:origin_regalia_helmet")));
            // Invoke the same single-actor decision called by the persisted
            // queue. No synthetic money or alternate transaction path.
            var decision=CommerceService.class.getDeclaredMethod("autonomousBid",MinecraftServer.class,
                HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,long.class);
            decision.setAccessible(true);
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,chest.copy());
            var opened=CommerceService.openAuction(seller.player,f.data,f.state,20,2);
            helper.assertTrue(opened.ok(),"Actual armor escrow");
            var lot=f.state.lot(opened.id());
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,head.copy());
            var extra=CommerceService.openAuction(seller.player,f.data,f.state,20,2);
            helper.assertTrue(extra.ok(),"Actual separate armor auction");
            var pending=f.state.lot(extra.id());
            var originalPresence=buyer.presenceEntityId;
            buyer.presenceEntityId=UUID.randomUUID();
            decision.invoke(null,f.server,f.data,f.state,buyer,f.cycle);
            helper.assertTrue(lot.bidder==null&&pending.bidder==null&&buyer.marketGold==1000,
                "Unloaded/unresolved actor does not buy unseen armor");
            buyer.presenceEntityId=originalPresence;
            buyer.marketGold=60;
            decision.invoke(null,f.server,f.data,f.state,buyer,f.cycle);
            helper.assertTrue(lot.bidder==null&&pending.bidder==null&&buyer.marketGold==60,
                "Real quarter-wallet spending ceiling denies unaffordable purchases");
            buyer.marketGold=1000;
            for(long stale:new long[]{f.cycle-1,f.cycle+1}){
                decision.invoke(null,f.server,f.data,f.state,buyer,stale);
                helper.assertTrue(lot.bidder==null&&pending.bidder==null&&buyer.marketGold==1000,
                    "A decision outside the current market cycle cannot reserve funds");
            }
            decision.invoke(null,f.server,f.data,f.state,buyer,f.cycle);
            helper.assertTrue(CommerceState.Owner.hunter(buyer.hunterId).equals(lot.bidder)
                &&lot.bid==20&&buyer.marketGold==980&&pending.bidder==null,
                "Compatible actual same-slot improvement receives one real funded bid");
            decision.invoke(null,f.server,f.data,f.state,buyer,f.cycle);
            helper.assertTrue(pending.bidder==null&&buyer.marketGold==980,
                "Outstanding funded purchase blocks another autonomous reservation");
            helper.assertTrue(CommerceService.cancelAuction(seller.player,f.data,f.state,pending.id).ok(),"Unfunded helmet offer withdrawn normally");
            for(int i=0;i<8&&!lot.equipped;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
            helper.assertTrue(lot.equipped&&lot.armorSlot.equals("CHEST")&&lot.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                &&hunter.getItemBySlot(EquipmentSlot.CHEST).is(chest.getItem())
                &&CommerceService.claimProceeds(seller.player,f.data,f.state).ok(),
                "Existing settlement and owned armor maintenance equip the original paid piece");
            helper.assertTrue(PlayerGuildFunds.balance(seller.player)+buyer.marketGold==2000,
                "Native gold conserved across purchase and settlement");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,chest.copy());
            var duplicate=CommerceService.openAuction(seller.player,f.data,f.state,20,2);
            helper.assertTrue(duplicate.ok(),"Second distinct offered stack");
            // Only the new chest offer is eligible for a decision; the
            // unrelated helmet was cancelled using the real seller API.
            decision.invoke(null,f.server,f.data,f.state,buyer,f.cycle);
            helper.assertTrue(f.state.lot(duplicate.id()).bidder==null&&buyer.marketGold==980,
                "Already equipped identical armor is not an improvement");
            var restored=CommerceState.fromTag(f.state.toTag());
            helper.assertTrue(restored.lot(lot.id).owner.equals(lot.owner)&&restored.lot(lot.id).equipped,
                "Paid armor ownership survives commerce persistence");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcRecoveryArtifactsDebitRealOwnedLotAndShareSavedFamilyDeadline(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Recovery accessory owner",1000,"Fighter");
            var mercy=com.huntersandgates.equipment.CatalogArtifactContent.find("mercy_pendant").orElseThrow();
            var greater=com.huntersandgates.equipment.CatalogArtifactContent.find("lifeweaver_pendant").orElseThrow();
            var low=new ItemStack(mercy.item());var last=new ItemStack(greater.item());
            while(greater.remaining(last)>1)last=greater.spent(last);
            var lowLot=f.sellToNpc(seller,buyer,low);var highLot=f.sellToNpc(seller,buyer,last);
            var hunter=f.materialize(buyer);
            long balance=buyer.marketGold;
            hunter.setHealth(hunter.getMaxHealth());
            var before=f.state.toTag();
            helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                &&before.equals(f.state.toTag()),"Full health denies payment and cooldown");
            hunter.setHealth(Math.max(1F,Math.min(hunter.getMaxHealth()-10F,hunter.getMaxHealth()*.75F)));
            float prior=hunter.getHealth();long now=f.server.overworld().getGameTime();
            helper.assertTrue(prior<=hunter.getMaxHealth()*.8F&&hunter.getMaxHealth()-prior>=8F,
                "Fixture crosses the actual native NPC recovery threshold with enough missing health");
            boolean activated=com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter);
            helper.assertTrue(activated&&hunter.getHealth()>prior&&hunter.getHealth()<=prior+8.001F
                &&highLot.status==CommerceState.LotStatus.CLAIMED&&highLot.stack.isEmpty(),
                "Real missing-health recovery uses the stronger owned artifact's final charge: activated="+activated
                    +", before="+prior+", after="+hunter.getHealth()+"/"+hunter.getMaxHealth()
                    +", low="+lowLot.status+", high="+highLot.status+", highStack="+highLot.stack);
            helper.assertTrue(ItemStack.matches(low,ItemStack.parseOptional(f.server.registryAccess(),lowLot.stack))
                &&f.state.npcArtifactReadyAt(buyer.hunterId,greater.key())==now+greater.cooldown()
                &&greater.key().equals(mercy.key())&&buyer.marketGold==balance,
                "Other grade shares the same saved family deadline, with no extra money or item grant");
            hunter.setHealth(Math.max(1F,Math.min(hunter.getMaxHealth()-10F,hunter.getMaxHealth()*.75F)));
            prior=hunter.getHealth();
            helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                &&hunter.getHealth()==prior&&ItemStack.matches(low,ItemStack.parseOptional(f.server.registryAccess(),lowLot.stack)),
                "Another grade cannot evade the paid family cooldown");
            var restored=CommerceState.fromTag(f.state.toTag());
            helper.assertTrue(restored.npcArtifactReadyAt(buyer.hunterId,mercy.key())==now+greater.cooldown()
                &&restored.lot(highLot.id).status==CommerceState.LotStatus.CLAIMED
                &&restored.lot(lowLot.id).stack.equals(lowLot.stack),
                "Stable character deadline and exact paid inventory survive reload");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcDefensiveArtifactsUseNativeStatusAndRespectActualHazards(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Defensive accessory owner",1000,"Fighter");
            var ward=com.huntersandgates.equipment.CatalogArtifactContent.find("ember_ward").orElseThrow();
            var greater=com.huntersandgates.equipment.CatalogArtifactContent.find("inferno_ward").orElseThrow();
            var minor=f.sellToNpc(seller,buyer,new ItemStack(ward.item()));
            var major=f.sellToNpc(seller,buyer,new ItemStack(greater.item()));
            var hunter=f.materialize(buyer);
            var before=f.state.toTag();
            hunter.setRemainingFireTicks(0);
            helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                &&before.equals(f.state.toTag()),"No actual fire danger means no finite defensive charge");
            hunter.setRemainingFireTicks(100);
            long now=f.server.overworld().getGameTime();
            helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter),"Actual burning triggers paid fire protection");
            var effect=hunter.getEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE);
            helper.assertTrue(effect!=null&&effect.getDuration()==greater.effect().ticks()
                &&greater.remaining(ItemStack.parseOptional(f.server.registryAccess(),major.stack))==greater.charges()-1
                &&ward.remaining(ItemStack.parseOptional(f.server.registryAccess(),minor.stack))==ward.charges(),
                "Stronger native fire-resistance variant spends exactly one original charge");
            hunter.removeEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE);
            helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                &&f.state.npcArtifactReadyAt(buyer.hunterId,ward.key())==now+greater.cooldown(),
                "Removing a buff does not bypass the family deadline");
            var restored=CommerceState.fromTag(f.state.toTag());
            helper.assertTrue(restored.npcArtifactReadyAt(buyer.hunterId,ward.key())==now+greater.cooldown(),
                "New family deadline survives saved-state round trip");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcHostileArtifactsRequireNativeVisibleMonsterTarget(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Hostile accessory owner",1000,"Fighter");
            var bracelet=com.huntersandgates.equipment.CatalogArtifactContent.find("suppression_bracelet").orElseThrow();
            var lot=f.sellToNpc(seller,buyer,new ItemStack(bracelet.item()));
            var hunter=f.materialize(buyer);
            var foe=EntityType.HUSK.create(helper.getLevel());
            var sheep=EntityType.SHEEP.create(helper.getLevel());
            helper.assertTrue(foe!=null&&sheep!=null,"Native monster and passive entity");
            try{
                foe.setNoAi(true);foe.setNoGravity(true);
                sheep.setNoAi(true);sheep.setNoGravity(true);
                foe.setPos(hunter.getX(),hunter.getY(),hunter.getZ()+3);
                sheep.setPos(hunter.getX()+1,hunter.getY(),hunter.getZ()+2);
                helper.assertTrue(helper.getLevel().addFreshEntity(foe)&&helper.getLevel().addFreshEntity(sheep),"Real loaded target entities");
                hunter.setNoAi(false);hunter.setTarget(sheep);
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&!sheep.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),"Passive bystander never receives paid hostile effect");
                hunter.setTarget(foe);
                hunter.setNoAi(true);
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter),"No-AI actor may not use combat accessory");
                hunter.setNoAi(false);
                helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&foe.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)
                    &&bracelet.remaining(ItemStack.parseOptional(f.server.registryAccess(),lot.stack))==bracelet.charges()-1,
                    "Actual native monster target gets the bounded status after one paid charge");
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter),"No repeated hostile effect or charge");
            }finally{foe.discard();sheep.discard();}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcSupportArtifactHealsOnlyAuthenticatedAlliedHunter(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var medic=f.hunter("Artifact support owner",1000,"Healer");
            var friend=f.hunter("Registered party ally",1000,"Fighter");
            var outsider=f.hunter("Unrelated Hunter",1000,"Fighter");
            UUID group=UUID.randomUUID();medic.presenceGroupId=group;
            var definition=com.huntersandgates.equipment.CatalogArtifactContent.find("field_medic_charm").orElseThrow();
            var lot=f.sellToNpc(seller,medic,new ItemStack(definition.item()));
            var actor=f.materialize(medic);var ally=f.materialize(friend);var stranger=f.materialize(outsider);
            actor.setNoAi(false);
            ally.setPos(actor.getX(),actor.getY(),actor.getZ()+3);
            stranger.setPos(actor.getX()+1,actor.getY(),actor.getZ()+1);
            actor.setHealth(actor.getMaxHealth());
            ally.setHealth(1);stranger.setHealth(1);
            float original=ally.getHealth(),unrelated=stranger.getHealth(),self=actor.getHealth();
            var before=lot.stack.copy();
            helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(actor)&&lot.stack.equals(before),
                "Unrelated injured hunters do not authorize spending");
            friend.presenceGroupId=group;
            HunterPresenceManager.syncIdentity(friend,ally,helper.getLevel().getGameTime());
            friend.presenceEntityId=ally.getUUID();
            helper.assertTrue(com.huntersandgates.society.NativeSocietyPowerBridge.allied(actor,ally),"Actual persisted native party relation");
            helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(actor)
                &&ally.getHealth()>original&&ally.getHealth()<=original+4.001F&&stranger.getHealth()==unrelated&&actor.getHealth()==self
                &&definition.remaining(ItemStack.parseOptional(f.server.registryAccess(),lot.stack))==definition.charges()-1,
                "Only actual allied recipient receives the exact paid heal");
            helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(actor),"Shared support cooldown prevents immediate repeat");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcElementalArtifactUsesRealNativeTargetAndFiniteCharge(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Elemental accessory owner",1000,"Fighter");
            var definition=com.huntersandgates.equipment.CatalogArtifactContent.find("frostbind_sigil").orElseThrow();
            var lot=f.sellToNpc(seller,buyer,new ItemStack(definition.item()));
            var hunter=f.materialize(buyer);
            var foe=EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(foe!=null,"Native monster exists");
            try{
                foe.setNoAi(true);foe.setNoGravity(true);foe.setPos(hunter.getX(),hunter.getY(),hunter.getZ()+3);
                helper.assertTrue(helper.getLevel().addFreshEntity(foe),"Actual loaded target");
                hunter.setNoAi(false);hunter.setTarget(foe);
                foe.setTicksFrozen(foe.getTicksRequiredToFreeze());
                var before=lot.stack.copy();
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)&&before.equals(lot.stack),
                    "Already fully frozen target receives no paid effect");
                foe.setTicksFrozen(0);
                helper.assertTrue(foe.canFreeze()&&com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&foe.getTicksFrozen()==Math.min(60,foe.getTicksRequiredToFreeze())
                    &&definition.remaining(ItemStack.parseOptional(f.server.registryAccess(),lot.stack))==definition.charges()-1,
                    "Native frozen ticks change by exact bounded amount after charge debit");
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter),"Elemental deadline denies repeated activation");
            }finally{foe.discard();}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcExceptionalDispelConsumesRealOwnedRelicWithoutRemovingUnreviewedEffects(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Nullstone owner",1000,"Fighter");
            var relic=com.huntersandgates.equipment.CatalogArtifactContent.find("nullstone_relic").orElseThrow();
            helper.assertTrue(relic.discoveryOnly(),"Exceptional item remains discovery only");
            var lot=f.sellToNpc(seller,buyer,new ItemStack(relic.item()));
            var hunter=f.materialize(buyer);
            var foe=EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(foe!=null,"Actual monster");
            try{
                foe.setNoAi(true);foe.setNoGravity(true);foe.setPos(hunter.getX(),hunter.getY(),hunter.getZ()+3);
                helper.assertTrue(helper.getLevel().addFreshEntity(foe),"Loaded native enemy");
                hunter.setNoAi(false);hunter.setTarget(foe);
                var fx=net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE;
                foe.addEffect(new net.minecraft.world.effect.MobEffectInstance(fx,200,0));
                var before=lot.stack.copy();
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)&&before.equals(lot.stack)
                    &&foe.hasEffect(fx),"Unreviewed protection is not a dispel target");
                var strength=net.minecraft.world.effect.MobEffects.DAMAGE_BOOST;
                var speed=net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED;
                foe.addEffect(new net.minecraft.world.effect.MobEffectInstance(strength,200,0));
                foe.addEffect(new net.minecraft.world.effect.MobEffectInstance(speed,300,0));
                helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&!foe.hasEffect(strength)&&!foe.hasEffect(speed)&&foe.hasEffect(fx)
                    &&relic.remaining(ItemStack.parseOptional(f.server.registryAccess(),lot.stack))==relic.charges()-1,
                    "One paid charge removes only reviewed finite buffs, no innate power mutation");
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter),"Persistent family cooldown");
            }finally{foe.discard();}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void autonomousNpcArtifactPurchaseUsesRealFundsAndRejectsDuplicateFamily(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            seller.state().golds=1000;
            var buyer=f.hunter("Recovery reserve buyer",1000,"Fighter");var hunter=f.materialize(buyer);
            var d=com.huntersandgates.equipment.CatalogArtifactContent.find("mercy_pendant").orElseThrow();
            var stronger=com.huntersandgates.equipment.CatalogArtifactContent.find("lifeweaver_pendant").orElseThrow();
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(d.item()));
            var offer=CommerceService.openAuction(seller.player,f.data,f.state,20,2);
            helper.assertTrue(offer.ok(),"Actual recovery artifact deposited");
            var lot=f.state.lot(offer.id());
            var decision=CommerceService.class.getDeclaredMethod("autonomousBid",MinecraftServer.class,
                HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,long.class);
            decision.setAccessible(true);
            buyer.marketGold=60;
            decision.invoke(null,f.server,f.data,f.state,buyer,f.cycle);
            helper.assertTrue(lot.bidder==null&&buyer.marketGold==60,"Native bid ceiling is respected");
            buyer.marketGold=1000;
            decision.invoke(null,f.server,f.data,f.state,buyer,f.cycle);
            helper.assertTrue(CommerceState.Owner.hunter(buyer.hunterId).equals(lot.bidder)&&buyer.marketGold==980,"Real artifact bid funded");
            for(int i=0;i<8&&lot.status==CommerceState.LotStatus.AUCTION;i++)
                CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
            helper.assertTrue(lot.status==CommerceState.LotStatus.STORED&&!lot.equipped
                &&lot.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                &&CommerceService.claimProceeds(seller.player,f.data,f.state).ok()
                &&PlayerGuildFunds.balance(seller.player)+buyer.marketGold==2000,
                "Exact reserve transfer conserves native gold");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(stronger.item()));
            var duplicate=CommerceService.openAuction(seller.player,f.data,f.state,20,2);
            helper.assertTrue(duplicate.ok(),"Separate same-family variant offered");
            decision.invoke(null,f.server,f.data,f.state,buyer,f.cycle);
            helper.assertTrue(f.state.lot(duplicate.id()).bidder==null&&buyer.marketGold==980,
                "An existing usable recovery reserve blocks redundant purchases");
            hunter.setHealth(1);
            helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                &&d.remaining(ItemStack.parseOptional(f.server.registryAccess(),lot.stack))==d.charges()-1,
                "Purchased real reserve can pay an actual recovery effect");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcSoulAnchorPaysForOneNativeFatalHitWard(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Soul ward owner",1000,"Fighter");
            var d=com.huntersandgates.equipment.CatalogArtifactContent.find("soul_anchor").orElseThrow();
            var lot=f.sellToNpc(seller,buyer,new ItemStack(d.item()));
            var hunter=f.materialize(buyer);hunter.setNoAi(false);
            var foe=EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(foe!=null,"Real monster");
            try{
                foe.setNoAi(true);foe.setNoGravity(true);foe.setPos(hunter.getX(),hunter.getY(),hunter.getZ()+3);
                helper.assertTrue(helper.getLevel().addFreshEntity(foe),"Loaded native hostile");
                hunter.setHealth(1);hunter.setTarget(null);
                var before=lot.stack.copy();
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)&&before.equals(lot.stack),
                    "Injured but safe Hunter preserves limited ward charges");
                hunter.setTarget(foe);
                helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&com.huntersandgates.equipment.SoulAnchorWard.armedNative(hunter)
                    &&d.remaining(ItemStack.parseOptional(f.server.registryAccess(),lot.stack))==d.charges()-1,
                    "Actual finite paid ward arms against a nearby hostile");
                hunter.invulnerableTime=0;
                hunter.setInvulnerable(false);
                hunter.setAbsorptionAmount(0F);
                float beforeHit=hunter.getHealth();
                // Existing NativeSocietyKineticGameTests uses 2048 to exercise
                // the real Fighter non-reaction branch, not a synthetic damage event.
                // Keep native defensive checks intact; seed this fixture only at the actual boundary.
                var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
                boolean[] incoming={false};boolean[] cancelled={false};float[] pre={-1F};
                java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> seed=e->{
                    if(e.getEntity()==hunter&&e.getSource().getEntity()==foe){incoming[0]=true;hunter.level().random.setSeed(2048);}
                };
                java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> observe=e->{
                    if(e.getEntity()==hunter&&e.getSource().getEntity()==foe)cancelled[0]=e.isCanceled();
                };
                java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre> lethal=e->{
                    if(e.getEntity()==hunter&&e.getSource().getEntity()==foe)pre[0]=e.getNewDamage();
                };
                bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,true,
                    net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class,seed);
                bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST,true,
                    net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class,observe);
                bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,
                    net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre.class,lethal);
                boolean accepted;
                try{accepted=hunter.hurt(foe.damageSources().mobAttack(foe),10000);}
                finally{bus.unregister(seed);bus.unregister(observe);bus.unregister(lethal);}
                boolean stillArmed=com.huntersandgates.equipment.SoulAnchorWard.armedNative(hunter);
                helper.assertTrue(incoming[0]&&!cancelled[0]&&pre[0]>=beforeHit
                        &&hunter.isAlive()&&hunter.getHealth()>=1&&!stillArmed,
                    "Native eligible fatal hit spends the single ward before death: accepted="+accepted
                        +", incoming="+incoming[0]+", cancelled="+cancelled[0]+", finalBeforeWard="+pre[0]
                        +", before="+beforeHit+", after="+hunter.getHealth()+", stillArmed="+stillArmed
                        +", alive="+hunter.isAlive());
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter),
                    "Shared persistent family deadline denies rearming");
            }finally{foe.discard();com.huntersandgates.equipment.SoulAnchorWard.forgetNative(hunter);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcMonarchCrownHealsOnlyActualLiveOwnedSummonLeases(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Crown summoner owner",1000,"Mage");
            buyer.level=100;
            var carrier=(com.huntersandgates.society.NativeGrowthCarrier)(Object)buyer;
            carrier.hg$setGrowth(com.huntersandgates.society.NativeGrowthState.enroll(buyer.hunterId,
                com.huntersandgates.society.NpcGrowthProfile.HumanRank.E,100,500,50,0,0,0,0));
            carrier.hg$setPowers(new com.huntersandgates.society.NativePowerState(buyer.hunterId,"necromancy",0,java.util.Map.of())
                .observeMastery(buyer.level));
            var crown=com.huntersandgates.equipment.CatalogArtifactContent.find("monarchs_crown").orElseThrow();
            helper.assertTrue(crown.discoveryOnly(),"God crown retains its discovery-only contract");
            var lot=f.sellToNpc(seller,buyer,new ItemStack(crown.item()));
            var hunter=f.materialize(buyer);hunter.setNoAi(false);hunter.setYRot(0);hunter.setXRot(0);
            var ordinary=EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(ordinary!=null,"Actual unrelated wounded entity");
            try{
                ordinary.setNoAi(true);ordinary.setNoGravity(true);
                ordinary.setPos(hunter.getX()+2,hunter.getY(),hunter.getZ()+1);
                helper.assertTrue(helper.getLevel().addFreshEntity(ordinary),"Unrelated entity is loaded");
                ordinary.setHealth(1);var before=lot.stack.copy();
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)&&before.equals(lot.stack),
                    "No actual owned live summon means no crown activation");
                NativeSocietyMonarchFixtures.qualifyWithExplicitNpcOptIn(helper,hunter,"evolution");
                var ability=com.huntersandgates.platform.PowerCatalog.get().abilities().get("beast_summoning_1");
                helper.assertTrue(ability!=null&&com.huntersandgates.platform.PowerEngine.execute(hunter,ability),
                    "Real native registered summon operator creates valid leases");
                var summons=com.huntersandgates.platform.PowerRuntime.liveOwnedSummons(hunter);
                helper.assertTrue(!summons.isEmpty()&&summons.size()<=4,"Real existing bounded owned summons");
                summons.forEach(s->s.setHealth(1));
                int count=com.huntersandgates.platform.PowerRuntime.activeCount(hunter);
                long xp=buyer.xp;int level=buyer.level;
                helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&summons.stream().allMatch(s->s.getHealth()>1&&s.getHealth()<=9.001F)
                    &&ordinary.getHealth()==1
                    &&crown.remaining(ItemStack.parseOptional(f.server.registryAccess(),lot.stack))==crown.charges()-1,
                    "One finite God charge heals only actual owned wounded summons");
                helper.assertTrue(com.huntersandgates.platform.PowerRuntime.activeCount(hunter)==count
                    &&com.huntersandgates.platform.PowerRuntime.liveOwnedSummons(hunter).equals(summons)
                    &&buyer.xp==xp&&buyer.level==level,"No summon creation, progression or ownership alteration");
            }finally{ordinary.discard();com.huntersandgates.platform.PowerRuntime.clear(hunter);NativeSocietyMonarchFixtures.release(hunter);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcOriginalRegenerationRingUsesOriginalChargeEncoding(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Original ring owner",1000,"Fighter");
            var kind=com.huntersandgates.equipment.ArtifactActivation.Kind.REGENERATION;
            var original=new ItemStack(kind.item());original.set(DataComponents.CUSTOM_NAME,Component.literal("Family ring"));
            var lot=f.sellToNpc(seller,buyer,original);
            var hunter=f.materialize(buyer);hunter.setHealth(1);
            helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter),"Original ring activates for an injured NPC");
            var fx=hunter.getEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
            var saved=ItemStack.parseOptional(f.server.registryAccess(),lot.stack);
            helper.assertTrue(fx!=null&&fx.getDuration()==com.huntersandgates.equipment.RegenerationRingItem.DURATION_TICKS
                &&fx.getAmplifier()==com.huntersandgates.equipment.RegenerationRingItem.AMPLIFIER
                &&kind.remaining(saved)==kind.charges()-1
                &&saved.getHoverName().getString().equals("Family ring")
                &&f.state.npcArtifactReadyAt(buyer.hunterId,kind.key())>f.server.overworld().getGameTime(),
                "Original native duration, charge component, name and family cooldown remain intact");
            helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter),"No redundant charge");
        }
        helper.succeed();
    }

    /** Bounded diagnostic only: separate inter-tick economic activity from the
     * actual accessory call, without changing the original wallet assertion. */
    private static void observeVisionWallet(Fixture f,SocietyHunterProfile buyer,long initial,String stage){
        boolean foodEnabled=com.huntersandgates.food.FoodRuntime.enabled(f.server);
        var citizen=foodEnabled?com.huntersandgates.food.FoodRuntime.data(f.server).economy().citizen(buyer.hunterId):null;
        var canonical=f.data.getHunterProfile(buyer.hunterId);
        com.mojang.logging.LogUtils.getLogger().info(
                "HG_NATIVE_VISION_WALLET stage={} tick={} cycle={} actor={} initial={} actual={} canonicalSame={} canonicalGold={} commerceSame={} foodEnabled={} foodCitizen={}",
                stage,f.server.overworld().getGameTime(),f.data.getSimulationCycle(),buyer.hunterId,initial,buyer.marketGold,
                canonical==buyer,canonical==null?"missing":Long.toString(canonical.marketGold),
                SocietyServices.state(f.server).commerce()==f.state,foodEnabled,citizen);
    }

    @GameTest(template="empty",batch="equipment_npc_vision",timeoutTicks=160)
    public static void npcNightVisionPaysOnlyForActualDarkApproachingNativeThreat(GameTestHelper helper){
        var f=new Fixture(helper);var seller=TestHunters.unawakened(helper);
        var level=helper.getLevel();var foe=EntityType.HUSK.create(level);
        final boolean[] closed={false};
        Runnable cleanup=()->{if(!closed[0]){closed[0]=true;if(foe!=null)foe.discard();
            if(level.players().contains(seller.player))level.removePlayerImmediately(seller.player,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            seller.close();f.close();}};
        try{
            helper.assertTrue(foe!=null,"Real native threatening monster");
            var buyer=f.hunter("Night awareness owner",1000,"Fighter");
            var minor=com.huntersandgates.equipment.CatalogArtifactContent.find("nightglass_charm").orElseThrow();
            var major=com.huntersandgates.equipment.CatalogArtifactContent.find("eclipse_lens").orElseThrow();
            var low=f.sellToNpc(seller,buyer,new ItemStack(minor.item()));
            var high=f.sellToNpc(seller,buyer,new ItemStack(major.item()));
            var hunter=f.materialize(buyer);
            var blocks=net.minecraft.world.level.block.Blocks.STONE;
            for(int x=0;x<=7;x++)for(int z=0;z<=7;z++)for(int y=1;y<=5;y++)
                helper.setBlock(new BlockPos(x,y,z),y==1||y==5||x==0||x==7||z==0||z==7
                    ?blocks:net.minecraft.world.level.block.Blocks.AIR);
            var start=helper.absolutePos(new BlockPos(2,2,2));var threat=helper.absolutePos(new BlockPos(5,2,2));
            hunter.setPos(start.getX()+.5,start.getY(),start.getZ()+.5);
            hunter.setHealth(hunter.getMaxHealth());hunter.setOnGround(true);
            // This test advances the real native clock. Give the original
            // managed actor an actual presence anchor and nearby level player,
            // as ordinary timed native combat fixtures do. An unanchored body
            // is correctly discarded by Society reconciliation before the
            // light engine's two observation intervals have completed.
            buyer.presenceAnchored=true;buyer.presenceAmbient=false;
            buyer.presenceGroupId=UUID.randomUUID();buyer.presenceEntityId=hunter.getUUID();
            buyer.presenceExpiresTick=0;
            buyer.presenceX=hunter.getX();buyer.presenceY=hunter.getY();buyer.presenceZ=hunter.getZ();
            buyer.presenceLastSeenTick=level.getGameTime();
            seller.player.setNoGravity(true);
            seller.player.setPos(start.getX()+.5,start.getY(),start.getZ()+2.5);
            level.addNewPlayer(seller.player);
            foe.setNoAi(true);foe.setNoGravity(true);foe.setPos(threat.getX()+.5,threat.getY(),threat.getZ()+.5);
            helper.assertTrue(level.addFreshEntity(foe),"Native threat is loaded in the enclosed chamber");
            foe.setTarget(hunter);
            helper.assertTrue(foe.getTarget()==hunter,"Native mob genuinely targets the original Hunter");
            var lowBefore=low.stack.copy();var highBefore=high.stack.copy();long wallet=buyer.marketGold;
            observeVisionWallet(f,buyer,wallet,"after_paid_equipment");
            var lamp=new BlockPos(3,3,3);
            helper.setBlock(lamp,net.minecraft.world.level.block.Blocks.GLOWSTONE);
            completeNativeVisionLighting(helper,lamp);
            var night=net.minecraft.world.effect.MobEffects.NIGHT_VISION;
            helper.startSequence().thenIdle(25).thenExecute(()->{
                try{
                    observeVisionWallet(f,buyer,wallet,"after_bright_wait");
                    helper.assertTrue(level.getMaxLocalRawBrightness(BlockPos.containing(hunter.getEyePosition()))>7,
                        "Real native light engine establishes bright negative control");
                    hunter.setNoAi(false);hunter.setTarget(null);
                    helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                        &&high.stack.equals(highBefore)&&low.stack.equals(lowBefore)&&!hunter.hasEffect(night),
                        "Bright approaching threat never spends night vision");
                    observeVisionWallet(f,buyer,wallet,"after_bright_control");
                    hunter.setNoAi(true);
                    helper.setBlock(lamp,net.minecraft.world.level.block.Blocks.AIR);
                    completeNativeVisionLighting(helper,lamp);
                }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
            }).thenIdle(25).thenExecute(()->{
                try{
                    observeVisionWallet(f,buyer,wallet,"after_dark_wait");
                    helper.assertTrue(hunter.isAlive()&&!hunter.isRemoved()
                        &&level.getEntity(hunter.getUUID())==hunter&&hunter.getUUID().equals(buyer.presenceEntityId),
                        "The same real anchored Hunter survives native reconciliation during the light-engine wait");
                    helper.assertTrue(level.getMaxLocalRawBrightness(BlockPos.containing(hunter.getEyePosition()))<=7
                        &&level.getMaxLocalRawBrightness(BlockPos.containing(foe.getEyePosition()))<=7,
                        "Actual native light engine establishes dark chamber");
                    hunter.setNoAi(false);hunter.setTarget(null);foe.setTarget(null);
                    helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                        &&high.stack.equals(highBefore),"A dark but peaceful actor cannot spend the finite charge");
                    foe.setTarget(hunter);foe.setInvisible(true);
                    helper.assertTrue(foe.getTarget()==hunter&&foe.isInvisible(),"Actual native invisible target fixture: target="
                        +(foe.getTarget()==hunter)+", invisible="+foe.isInvisible()+", alive="+foe.isAlive()
                        +", removed="+foe.isRemoved()+", hunterAlive="+hunter.isAlive()+", hunterRemoved="+hunter.isRemoved());
                    helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                        &&high.stack.equals(highBefore)&&hunter.getTarget()==null,
                        "Native invisibility never becomes an accessory target");
                    foe.setInvisible(false);
                    helper.setBlock(new BlockPos(3,2,2),blocks);helper.setBlock(new BlockPos(3,3,2),blocks);
                    hunter.getSensing().tick();
                    helper.assertTrue(!com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(hunter,foe),
                        "Actual collider ray is blocked by the opaque wall");
                    helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                        &&high.stack.equals(highBefore)&&hunter.getTarget()==null,
                        "Opaque wall still denies native threat awareness");
                    observeVisionWallet(f,buyer,wallet,"after_negative_controls");
                    helper.setBlock(new BlockPos(3,2,2),net.minecraft.world.level.block.Blocks.AIR);
                    helper.setBlock(new BlockPos(3,3,2),net.minecraft.world.level.block.Blocks.AIR);
                    // Do not assume the donor/vanilla cached perception is
                    // invalidated synchronously by a same-tick wall/invisibility
                    // edit. Keep the fixture idle until the real native ticks
                    // have advanced, then run its next ordinary sensing check.
                    hunter.setNoAi(true);
                }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
            }).thenIdle(25).thenExecute(()->{
                try{
                    hunter.setNoAi(false);hunter.setTarget(null);foe.setTarget(hunter);
                    hunter.getSensing().tick();
                    helper.assertTrue(!foe.isInvisible()&&foe.getTarget()==hunter
                            &&level.getMaxLocalRawBrightness(BlockPos.containing(hunter.getEyePosition()))<=7
                            &&level.getMaxLocalRawBrightness(BlockPos.containing(foe.getEyePosition()))<=7
                            &&com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(hunter,foe)
                            &&high.stack.equals(highBefore)&&low.stack.equals(lowBefore)&&!hunter.hasEffect(night),
                        "Actual next native sensing checkpoint sees a still-dark visible approach and untouched original charges");
                    boolean attack=hunter.canAttack(foe);
                    boolean hostile=com.nexshey.huntersociety.combat.HunterThreatRules.isHostile(hunter,foe);
                    boolean detects=com.nexshey.huntersociety.combat.HunterVisibilityManager.canDetect(hunter,foe);
                    boolean nativeTarget=net.solocraft.util.MageCombatHelper.isValidTarget(hunter,foe);
                    long now=f.server.overworld().getGameTime();
                    observeVisionWallet(f,buyer,wallet,"before_actual_activation");
                    boolean activated=com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter);
                    observeVisionWallet(f,buyer,wallet,"after_actual_activation");
                    int remaining=major.remaining(ItemStack.parseOptional(f.server.registryAccess(),high.stack));
                    String actual="attack="+attack+", hostile="+hostile+", detectable="+detects+", nativeTarget="+nativeTarget
                        +", activated="+activated+", target="+(hunter.getTarget()==foe)+", status="
                        +(hunter.hasEffect(night)?hunter.getEffect(night).getDuration():-1)+", remaining="+remaining
                        +", highStatus="+high.status+", lowStatus="+low.status+", lowUnchanged="+low.stack.equals(lowBefore)
                        +", walletUnchanged="+(buyer.marketGold==wallet);
                    helper.assertTrue(activated&&hunter.getTarget()==foe&&hunter.hasEffect(night)
                        &&hunter.getEffect(night).getDuration()==major.effect().ticks()
                        &&remaining==major.charges()-1&&low.stack.equals(lowBefore)&&buyer.marketGold==wallet,
                        "Actual dark approaching hostile is noticed with one paid stronger native night-vision charge: "+actual);
                    var paid=high.stack.copy();
                    hunter.setTarget(null);
                    helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                        &&hunter.getTarget()==foe&&high.stack.equals(paid),"Active native night vision can notice again without another charge");
                    hunter.removeEffect(night);hunter.setTarget(null);
                    helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                        &&high.stack.equals(paid)&&low.stack.equals(lowBefore)
                        &&CommerceState.fromTag(f.state.toTag()).npcArtifactReadyAt(buyer.hunterId,minor.key())==now+major.cooldown(),
                        "Removing status cannot bypass the shared saved family deadline");
                }finally{cleanup.run();}
            }).thenSucceed();
        }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
    }

    private static void completeNativeVisionLighting(GameTestHelper helper,BlockPos lamp){
        // GameTest's accelerated game ticks do not await the separate native
        // lighting mailbox. Finish its actual queued work, preserving the
        // original bright/dark levels, observation intervals and game deadline.
        var level=helper.getLevel();
        var position=helper.absolutePos(lamp);
        var lighting=level.getChunkSource().getLightEngine();
        var ready=lighting.waitForPendingTasks(Math.floorDiv(position.getX(),16),Math.floorDiv(position.getZ(),16));
        level.getServer().managedBlock(()->{lighting.tryScheduleUpdate();return ready.isDone();});
        ready.join();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcNavigationJumpUsesOriginalAccessoryAndNativeVelocity(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Navigation accessory owner",1000,"Fighter");
            var minor=com.huntersandgates.equipment.CatalogArtifactContent.find("springheel_ring").orElseThrow();
            var major=com.huntersandgates.equipment.CatalogArtifactContent.find("skyrunner_band").orElseThrow();
            var low=f.sellToNpc(seller,buyer,new ItemStack(minor.item()));
            var high=f.sellToNpc(seller,buyer,new ItemStack(major.item()));
            var hunter=f.materialize(buyer);hunter.setNoAi(false);hunter.setHealth(hunter.getMaxHealth());
            var origin=helper.absolutePos(new BlockPos(2,2,2));var step=origin.east().above();
            var level=helper.getLevel();
            for(var p:List.of(origin,step))for(int dy=0;dy<5;dy++)
                level.setBlock(p.above(dy),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
            level.setBlock(origin.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
            level.setBlock(step.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
            hunter.setPos(origin.getX()+.5,origin.getY(),origin.getZ()+.5);
            hunter.setOnGround(true);hunter.fallDistance=0;hunter.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            var jump=net.minecraft.world.entity.LivingEntity.class.getDeclaredMethod("jumpFromGround");jump.setAccessible(true);
            var original=high.stack.copy();var originalLow=low.stack.copy();
            long balance=buyer.marketGold;
            hunter.getNavigation().stop();
            jump.invoke(hunter);
            double ordinary=hunter.getDeltaMovement().y;
            helper.assertTrue(ordinary>0&&original.equals(high.stack)&&originalLow.equals(low.stack),
                "Real native jump without an elevated path spends no finite charge");
            var path=new net.minecraft.world.level.pathfinder.Path(List.of(
                new net.minecraft.world.level.pathfinder.Node(origin.getX(),origin.getY(),origin.getZ()),
                new net.minecraft.world.level.pathfinder.Node(step.getX(),step.getY(),step.getZ())),step,true);
            helper.assertTrue(hunter.getNavigation().moveTo(path,1.0),"Native navigator accepts a controlled real two-node path");
            path.setNextNodeIndex(1);
            hunter.setOnGround(true);hunter.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)&&original.equals(high.stack),
                "Ordinary commerce tick cannot spend a navigation artifact in advance");
            level.setBlock(origin.above(3),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
            jump.invoke(hunter);
            helper.assertTrue(original.equals(high.stack)&&!hunter.hasEffect(net.minecraft.world.effect.MobEffects.JUMP),
                "Low ceiling refuses paid boost without canceling ordinary native jumping");
            level.setBlock(origin.above(3),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
            hunter.setOnGround(true);hunter.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            long now=f.server.overworld().getGameTime();
            jump.invoke(hunter);
            var effect=hunter.getEffect(net.minecraft.world.effect.MobEffects.JUMP);
            helper.assertTrue(effect!=null&&effect.getAmplifier()==1&&effect.getDuration()==major.effect().ticks()
                &&hunter.getDeltaMovement().y>ordinary+.1
                &&major.remaining(ItemStack.parseOptional(f.server.registryAccess(),high.stack))==major.charges()-1
                &&originalLow.equals(low.stack)&&buyer.marketGold==balance,
                "Actual native ground jump consumes stronger owned ring and computes its boosted vertical velocity");
            var charged=high.stack.copy();
            hunter.removeEffect(net.minecraft.world.effect.MobEffects.JUMP);
            hunter.setOnGround(true);hunter.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            jump.invoke(hunter);
            helper.assertTrue(charged.equals(high.stack)&&originalLow.equals(low.stack)
                &&!hunter.hasEffect(net.minecraft.world.effect.MobEffects.JUMP)
                &&CommerceState.fromTag(f.state.toTag()).npcArtifactReadyAt(buyer.hunterId,minor.key())==now+major.cooldown(),
                "Both variants share a persisted deadline and cannot spend twice");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcEmergencyBlinkPaysOnlyForClearLoadedRetreat(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Retreat accessory owner",1000,"Fighter");
            var d=com.huntersandgates.equipment.CatalogArtifactContent.find("dimensional_ring").orElseThrow();
            var lot=f.sellToNpc(seller,buyer,new ItemStack(d.item()));
            var hunter=f.materialize(buyer);hunter.setNoAi(false);
            var foe=EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(foe!=null,"Actual hostile entity");
            try{
                for(int z=0;z<=7;z++)helper.setBlock(new BlockPos(2,1,z),net.minecraft.world.level.block.Blocks.STONE);
                var p=helper.absolutePos(new BlockPos(2,2,5));
                hunter.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);
                hunter.setOnGround(true);hunter.setHealth(1);hunter.fallDistance=0;
                foe.setNoAi(true);foe.setNoGravity(true);foe.setPos(hunter.getX(),hunter.getY(),hunter.getZ()+2);
                helper.assertTrue(helper.getLevel().addFreshEntity(foe),"Loaded nearby native hostile");
                hunter.setTarget(foe);
                var before=hunter.position();var original=lot.stack.copy();
                helper.setBlock(new BlockPos(2,2,3),net.minecraft.world.level.block.Blocks.STONE);
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&before.equals(hunter.position())&&original.equals(lot.stack),"Blocked path cannot spend or teleport");
                helper.setBlock(new BlockPos(2,2,3),net.minecraft.world.level.block.Blocks.AIR);
                helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&Math.abs(hunter.position().distanceTo(before)-4)<.01
                    &&hunter.distanceToSqr(foe)>before.distanceToSqr(foe.position())
                    &&d.remaining(ItemStack.parseOptional(f.server.registryAccess(),lot.stack))==d.charges()-1,
                    "Clear supported loaded retreat uses exact native four-block displacement and one charge");
            }finally{foe.discard();}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcAccessorySelectionPersistsAndRestrictsSameSlotReserveSwaps(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Accessory loadout owner",1000,"Fighter");
            var heal=com.huntersandgates.equipment.CatalogArtifactContent.find("mercy_pendant").orElseThrow();
            var cleanse=com.huntersandgates.equipment.CatalogArtifactContent.find("clarity_pendant").orElseThrow();
            var ring=com.huntersandgates.equipment.ArtifactActivation.Kind.REGENERATION;
            var pendant=f.sellToNpc(seller,buyer,new ItemStack(heal.item()));
            var reserve=f.sellToNpc(seller,buyer,new ItemStack(cleanse.item()));
            var hunter=f.materialize(buyer);hunter.setHealth(1);
            helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                &&pendant.accessorySlot.equals("necklace")&&reserve.accessorySlot.isEmpty(),
                "The actual paid first-use necklace occupies one logical slot");
            hunter.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS,200,0));
            var before=reserve.stack.copy();
            helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                &&reserve.stack.equals(before)&&hunter.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),
                "Another necklace cannot swap immediately and consume a different family in the occupied slot");
            var second=f.sellToNpc(seller,buyer,new ItemStack(ring.item()));
            hunter.setHealth(1);
            helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                &&second.accessorySlot.equals("ring_1")&&pendant.accessorySlot.equals("necklace"),
                "Independent ring and necklace selections coexist");
            var slots=com.huntersandgates.society.commerce.NpcArtifactUse.selectedSlots(f.state,buyer.hunterId);
            helper.assertTrue(slots.size()==2&&slots.get("necklace").equals(pendant.id)&&slots.get("ring_1").equals(second.id),
                "Logical slots reference only the actual original lots");
            var restored=CommerceState.fromTag(f.state.toTag());
            helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.selectedSlots(restored,buyer.hunterId).equals(slots)
                &&restored.lot(pendant.id).stack.equals(pendant.stack),"Loadout and exact charged item persist together");
            var malformed=f.state.toTag();
            var rows=malformed.getList("lots",net.minecraft.nbt.Tag.TAG_COMPOUND);
            for(int i=0;i<rows.size();i++){
                var row=rows.getCompound(i);
                if(row.getUUID("id").equals(reserve.id)){
                    row.putString("accessory_slot","necklace");row.putLong("accessory_selected_at",0);
                }
            }
            boolean rejected=false;
            try{CommerceState.fromTag(malformed);}catch(IllegalArgumentException expected){rejected=true;}
            helper.assertTrue(rejected,"Duplicate saved accessory slots fail closed");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcCompassRecordsActualPublicGateWithoutClaimOrGeneration(GameTestHelper helper)throws Exception{
        if(!net.neoforged.fml.ModList.get().isLoaded("slrdungeons")){helper.succeed();return;}
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Gate scouting owner",1000,"Fighter");
            var compass=com.huntersandgates.equipment.CatalogArtifactContent.find("spatial_compass").orElseThrow();
            var lot=f.sellToNpc(seller,buyer,new ItemStack(compass.item()));
            var hunter=f.materialize(buyer);hunter.setNoAi(false);hunter.setTarget(null);hunter.setHealth(hunter.getMaxHealth());
            var rankType=Class.forName("fr.saruki.slrdungeons.api.DungeonRank");
            var opener=Class.forName("fr.saruki.slrdungeons.compat.solocraft.GateOpener");
            var open=opener.getMethod("openAt",net.minecraft.server.level.ServerLevel.class,BlockPos.class,float.class,ResourceLocation.class,rankType);
            var release=opener.getMethod("releaseSite",net.solocraft.entity.DatapackGateEntity.class,net.minecraft.server.level.ServerLevel.class);
            var candidate=NativeExpansionGateBindingGameTests.discover(helper,rankType).get("S");
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)helper.setBlock(new BlockPos(x,1,z),net.minecraft.world.level.block.Blocks.STONE);
            var pos=helper.absolutePos(new BlockPos(3,2,3));var search=new net.minecraft.world.phys.AABB(pos).inflate(4);
            var nativeLevel=helper.getLevel();
            var before=new java.util.HashSet<UUID>();
            nativeLevel.getEntitiesOfClass(net.solocraft.entity.DatapackGateEntity.class,search).forEach(g->before.add(g.getUUID()));
            try{
                helper.assertTrue((Boolean)open.invoke(null,nativeLevel,pos,0F,candidate.dungeon(),candidate.rank()),"Actual native gate opens");
                var gate=nativeLevel.getEntitiesOfClass(net.solocraft.entity.DatapackGateEntity.class,search)
                    .stream().filter(g->!before.contains(g.getUUID())).findFirst().orElseThrow();
                hunter.setPos(gate.getX()+1,gate.getY(),gate.getZ());hunter.tickCount=0;
                var gateBefore=gate.getPersistentData().copy();
                helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&compass.remaining(ItemStack.parseOptional(f.server.registryAccess(),lot.stack))==compass.charges()-1,
                    "Paid native compass observation consumes exactly one original charge");
                var report=f.state.scoutReport(buyer.hunterId).orElseThrow();
                helper.assertTrue(report.gate().equals(gate.getUUID())&&report.dungeon().equals(candidate.dungeon().toString())
                    &&report.x()==gate.blockPosition().getX()&&report.y()==gate.blockPosition().getY()
                    &&report.z()==gate.blockPosition().getZ()
                    &&com.huntersandgates.society.commerce.NpcArtifactScout.currentReport(f.server,buyer.hunterId).filter(report::equals).isPresent(),
                    "Exact current loaded Gate identity, binding and observed location");
                var surveyed=com.huntersandgates.society.commerce.NpcArtifactScout.publicReports(f.server);
                helper.assertTrue(surveyed.equals(List.of(report)),
                    "Public survey projection exposes only the actual paid current observation");
                var news=com.huntersandgates.society.SocietyPortal.handle(seller.player,
                    new com.huntersandgates.society.network.SocietyNetwork.Request(0,0,
                        com.huntersandgates.society.network.SocietyView.Page.NEWS,0,"read","",""));
                helper.assertTrue(news.rows().stream().anyMatch(r->r.id().equals("gate-survey-"+gate.getUUID())
                    &&r.title().contains(report.rank())&&r.lines().stream().anyMatch(line->line.contains(report.dungeon()))
                    &&r.actions().isEmpty()&&!r.title().contains(buyer.name)),
                    "Society news shows actual binding and rank without exposing the scouting owner or adding a raid action");
                helper.assertTrue(gateBefore.equals(gate.getPersistentData())
                    &&!net.solocraft.dungeon.DatapackDungeonGateHandler.isGenerated(gate)
                    &&!com.nexshey.huntersociety.gate.GateOperationsManager.isOwnedGate(gate)
                    &&!com.nexshey.huntersociety.gate.GateEntryManager.isOccupied(gate),
                    "Scouting creates no gate claim, occupancy, reward or generation");
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&CommerceState.fromTag(f.state.toTag()).scoutReport(buyer.hunterId).filter(report::equals).isPresent(),
                    "Same family cooldown and historical report persist");
                gate.getPersistentData().putBoolean("hs_gate_entry_pending",true);
                helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactScout.currentReport(f.server,buyer.hunterId).isEmpty()
                    &&com.huntersandgates.society.commerce.NpcArtifactScout.publicReports(f.server).isEmpty(),
                    "A pending native entry invalidates a current actionable and public observation");
                var refreshed=com.huntersandgates.society.SocietyPortal.handle(seller.player,
                    new com.huntersandgates.society.network.SocietyNetwork.Request(0,0,
                        com.huntersandgates.society.network.SocietyView.Page.NEWS,0,"read","",""));
                helper.assertTrue(refreshed.rows().stream().noneMatch(r->r.id().equals("gate-survey-"+gate.getUUID()))
                    &&f.state.scoutReport(buyer.hunterId).filter(report::equals).isPresent(),
                    "Refresh removes the stale public row without destroying historical paid survey evidence");
            }finally{
                for(var gate:nativeLevel.getEntitiesOfClass(net.solocraft.entity.DatapackGateEntity.class,search))
                    if(!before.contains(gate.getUUID())){try{release.invoke(null,gate,nativeLevel);}finally{gate.discard();}}
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void knownIncompatibleGodCrownIsResoldWithoutChangingOwnershipUntilSettlement(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var hunter=f.hunter("Known non-summoner",1000,"Fighter");
            var carrier=(com.huntersandgates.society.NativeGrowthCarrier)(Object)hunter;
            carrier.hg$setGrowth(com.huntersandgates.society.NativeGrowthState.enroll(hunter.hunterId,
                com.huntersandgates.society.NpcGrowthProfile.HumanRank.E,100,500,50,0,0,0,0));
            var catalog=com.huntersandgates.platform.PowerCatalog.get();
            String family=catalog.families().keySet().stream().sorted().filter(id->
                catalog.abilities().values().stream().anyMatch(a->a.family().equals(id))
                    &&catalog.abilities().values().stream().noneMatch(a->a.family().equals(id)
                        &&a.steps().stream().anyMatch(s->s.type()==com.huntersandgates.platform.PowerCatalog.Operator.SUMMON)))
                .findFirst().orElseThrow();
            carrier.hg$setPowers(new com.huntersandgates.society.NativePowerState(hunter.hunterId,family,0,java.util.Map.of()));
            var crown=com.huntersandgates.equipment.CatalogArtifactContent.find("monarchs_crown").orElseThrow();
            var original=new ItemStack(crown.item());
            original.set(DataComponents.CUSTOM_NAME,Component.literal("Recovered God relic"));
            var lot=f.sellToNpc(seller,hunter,original);
            long appraisal=CommerceService.marketValue(original,f.data),wallet=hunter.marketGold;
            helper.assertTrue(appraisal>0&&lot.ownedSinceCycle==f.cycle+1,"Actual paid discovery-only item ownership");
            for(int i=0;i<16;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+7,8);
            helper.assertTrue(lot.status==CommerceState.LotStatus.STORED,"No premature resale before seven held days");
            for(int i=0;i<16&&lot.status==CommerceState.LotStatus.STORED;i++)
                CommerceService.advance(f.server,f.data,f.state,f.cycle+8,8);
            helper.assertTrue(lot.status==CommerceState.LotStatus.AUCTION
                &&lot.reserve==appraisal&&lot.owner.equals(CommerceState.Owner.hunter(hunter.hunterId))
                &&lot.bidder==null&&hunter.marketGold==wallet
                &&ItemStack.matches(original,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                "Known unusable God artifact is relisted as the same original, not paid until another buyer settles");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcArtifactDeadlineKeysPreserveIndependentFamiliesAndRejectDuplicates(GameTestHelper helper){
        var root=new CommerceState().toTag();var rows=root.getList("npc_artifact_deadlines",Tag.TAG_COMPOUND);
        UUID hunter=UUID.randomUUID();UUID other=UUID.randomUUID();
        for(var family:List.of("guardian_pendant","catalog_spatial_compass")){
            var row=new CompoundTag();row.putUUID("hunter",hunter);
            row.putString("family",family);row.putLong("ready_at",1200);
            rows.add(row);
        }
        var independent=rows.getCompound(0).copy();independent.putUUID("hunter",other);independent.putLong("ready_at",2400);rows.add(independent);
        var loaded=CommerceState.fromTag(root);
        helper.assertTrue(loaded.npcArtifactReadyAt(hunter,"guardian_pendant")==1200
            &&loaded.npcArtifactReadyAt(hunter,"catalog_spatial_compass")==1200
            &&loaded.npcArtifactReadyAt(other,"guardian_pendant")==2400,
            "Compound identity is character plus artifact family, not just a UUID");
        var duplicate=root.copy();var duplicateRows=duplicate.getList("npc_artifact_deadlines",Tag.TAG_COMPOUND);
        duplicateRows.add(duplicateRows.getCompound(0).copy());
        boolean rejected=false;
        try{CommerceState.fromTag(duplicate);}catch(IllegalArgumentException expected){rejected=true;}
        helper.assertTrue(rejected,"Duplicate compound family deadline is rejected");
        var invalid=root.copy();invalid.getList("npc_artifact_deadlines",Tag.TAG_COMPOUND).getCompound(0).putString("family","unreviewed_fake_family");
        rejected=false;
        try{CommerceState.fromTag(invalid);}catch(IllegalArgumentException expected){rejected=true;}
        helper.assertTrue(rejected,"Unsupported artifact deadline remains quarantinable");
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void fundedRegionalAuctionCargoWaitsForLawfulTravelAndSurvivesReload(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var a=countries.country(0).cities().getFirst();var b=countries.country(1).cities().getFirst();
                var buyer=f.hunter("Regional cargo buyer",1000);
                countries.enroll(seller.player.getUUID(),true,"",a.x(),a.z(),true,null,f.cycle);
                countries.enroll(buyer.hunterId,false,"Test",b.x(),b.z(),true,null,f.cycle);
                var exact=markedSword();seller.player.setItemSlot(EquipmentSlot.MAINHAND,exact.copy());
                var opened=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                helper.assertTrue(opened.ok(),"Actual lot is placed in regional custody");
                var lot=f.state.lot(opened.id());
                countries.diplomacy(0,1,com.huntersandgates.country.CountryModel.Relation.CLOSED);
                helper.assertTrue(lot.stockCountry==0&&!CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,lot.id,20).ok()
                        &&buyer.marketGold==1000,"Closed route cannot fund a new NPC purchase");
                countries.diplomacy(0,1,com.huntersandgates.country.CountryModel.Relation.COOPERATIVE);
                helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,lot.id,20).ok()
                        &&buyer.marketGold==980,"Existing native bid funds the lawful purchase");
                countries.diplomacy(0,1,com.huntersandgates.country.CountryModel.Relation.CLOSED);
                CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
                helper.assertTrue(lot.status==CommerceState.LotStatus.IN_TRANSIT&&lot.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                        &&!lot.equipped&&lot.stockCountry==0&&lot.bid==0&&lot.freight==null
                        &&ItemStack.matches(exact,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                        "Existing funded sale settles once but the closed route retains the sole exact cargo");
                CommerceService.advance(f.server,f.data,f.state,f.cycle+5,8);
                helper.assertTrue(lot.status==CommerceState.LotStatus.IN_TRANSIT&&lot.freight==null&&lot.stockCountry==0,
                        "A closed border and elapsed days do not teleport the cargo");
                countries.diplomacy(0,1,com.huntersandgates.country.CountryModel.Relation.COOPERATIVE);
                CommerceService.advance(f.server,f.data,f.state,f.cycle+6,8);
                helper.assertTrue(lot.freight!=null&&lot.freight.workedDays()==1&&lot.status==CommerceState.LotStatus.IN_TRANSIT,
                        "One actual observed travel day advances the long route without equipping cargo");
                CompoundTag saved=f.state.toTag();
                var restored=CommerceState.fromTag(saved);
                helper.assertTrue(restored.lot(lot.id).freight.equals(lot.freight)&&saved.equals(restored.toTag()),
                        "The same cargo and exact partially completed leg survive serialization");
                var checkpoint=lot.freight;
                CommerceService.advance(f.server,f.data,f.state,f.cycle+6,8);
                helper.assertTrue(checkpoint.equals(lot.freight),"Repeating the native day cannot advance transit twice");
                for(long cycle=f.cycle+7;cycle<=f.cycle+12&&lot.status==CommerceState.LotStatus.IN_TRANSIT;cycle++)
                    CommerceService.advance(f.server,f.data,f.state,cycle,8);
                helper.assertTrue(lot.status==CommerceState.LotStatus.STORED&&lot.stockCountry==1&&lot.freight==null
                        &&buyer.marketGold==980&&ItemStack.matches(exact,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                        "Lawful arrival releases the purchased stack without charging or creating another item");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void regionalMarketUsesOnlyRealActiveFundedAuctionLots(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)) {
            var countries = com.huntersandgates.country.CountryServer.data(f.server).state();
            var citizen = countries.enroll(seller.player.getUUID(), true, "", seller.player.getX(), seller.player.getZ(),
                    true, null, f.cycle);
            int region = citizen.residence();
            seller.player.setItemSlot(EquipmentSlot.MAINHAND, markedSword());
            var opened = CommerceService.openAuction(seller.player, f.data, f.state, 20, 2);
            helper.assertTrue(opened.ok(), "Actual item enters native escrow");
            var book = com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server, f.state, f.cycle);
            var entry = book.entries(region, 12).getFirst();
            helper.assertTrue(entry.units()==1 && entry.pressure().listedLots()==1 && entry.pressure().fundedLots()==0
                    && entry.pressure().percent()==100, "Real unbid lot supplies one item without invented demand");
            var bidder=f.hunter("Regional funded bidder",1000);
            helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,bidder.hunterId,opened.id(),20).ok(),
                    "Actual native money funds the bid");
            var funded=com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,f.cycle)
                    .entries(region,12).getFirst();
            helper.assertTrue(funded.pressure().fundedLots()==1 && funded.pressure().percent()==130 && bidder.marketGold==980,
                    "Only a funded native bid raises observed pressure");
            helper.assertTrue(com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,f.cycle+2)
                    .entries(region,12).isEmpty(), "Expired offers are not counted as available supply");
        }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void regionalEquipmentAppraisalAndArtifactCargoRemainAuthoritative(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            seller.state().golds=1000;
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var a=countries.country(0).cities().getFirst();var b=countries.country(1).cities().getFirst();
                var buyer=f.hunter("Regional artifact recipient",1000);
                countries.enroll(seller.player.getUUID(),true,"",a.x(),a.z(),true,null,f.cycle);
                countries.enroll(buyer.hunterId,false,"Test",b.x(),b.z(),true,null,f.cycle);
                var d=com.huntersandgates.equipment.CatalogArtifactContent.find("mercy_pendant").orElseThrow();
                var exact=d.spent(new ItemStack(d.item()));exact.set(DataComponents.CUSTOM_NAME,Component.literal("Imported pendant"));
                long appraisal=CommerceService.marketValue(exact,f.data);
                helper.assertTrue(appraisal>0&&appraisal<CommerceService.marketValue(new ItemStack(d.item()),f.data),"Charge-aware base appraisal");
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,exact.copy());
                var opened=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                helper.assertTrue(opened.ok(),"Exact artifact in native escrow");
                var lot=f.state.lot(opened.id());
                var owner=CommerceState.Owner.player(seller.player.getUUID());
                helper.assertTrue(lot.stockCountry==0&&CommerceService.regionalMarketValue(f.server,f.data,f.state,owner,exact,f.cycle)==appraisal,
                    "Unbid local listing begins at the existing charge-adjusted value");
                countries.diplomacy(0,1,com.huntersandgates.country.CountryModel.Relation.COOPERATIVE);
                helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,lot.id,20).ok(),"Funded lawful remote purchase");
                helper.assertTrue(CommerceService.regionalMarketValue(f.server,f.data,f.state,owner,exact,f.cycle)==Math.min(CommerceState.MAX_PRICE,appraisal*130/100),
                    "Actual funded local demand adjusts the base exactly once");
                helper.assertTrue(CommerceService.regionalMarketValue(f.server,f.data,f.state,CommerceState.Owner.hunter(buyer.hunterId),exact,f.cycle)==appraisal,
                    "Remote residence has its own local book");
                var unique=new ItemStack(com.huntersandgates.equipment.ArtifactActivation.Kind.AEGIS.item());
                helper.assertTrue(CommerceService.regionalMarketValue(f.server,f.data,f.state,owner,unique,f.cycle)==0,
                    "Demand cannot revive a forbidden unique quote");
                countries.diplomacy(0,1,com.huntersandgates.country.CountryModel.Relation.CLOSED);
                CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
                var hunter=f.materialize(buyer);hunter.setHealth(1);
                helper.assertTrue(lot.status==CommerceState.LotStatus.IN_TRANSIT&&buyer.marketGold==980
                    &&!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&ItemStack.matches(exact,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                    "Undelivered original cannot grant an artifact effect");
                var restored=CommerceState.fromTag(f.state.toTag());
                helper.assertTrue(restored.lot(lot.id).status==CommerceState.LotStatus.IN_TRANSIT
                    &&restored.lot(lot.id).stack.equals(lot.stack),"Exact cargo persists");
                countries.diplomacy(0,1,com.huntersandgates.country.CountryModel.Relation.COOPERATIVE);
                for(long day=f.cycle+2;day<=f.cycle+12&&lot.status==CommerceState.LotStatus.IN_TRANSIT;day++)
                    CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(lot.status==CommerceState.LotStatus.STORED&&lot.stockCountry==1
                    &&lot.ownedSinceCycle>=f.cycle+2&&com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&d.remaining(ItemStack.parseOptional(f.server.registryAccess(),lot.stack))==d.remaining(exact)-1,
                    "Only lawful arrival permits using the original; resale age starts at access");
                helper.assertTrue(CommerceService.claimProceeds(seller.player,f.data,f.state).ok()
                    &&PlayerGuildFunds.balance(seller.player)+buyer.marketGold==2000,"Conserved native gold");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    public static void paidRegionalRefiningCreatesManufacturingEvidenceOnlyOnCompletedWork(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(606,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var smith=f.hunter("Regional refining specialist",50);smith.professionalReputation=100;
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Actual qualified specialist");
                var capital=countries.country(0).cities().getFirst();
                countries.enroll(smith.hunterId,false,"Test",capital.x(),capital.z(),true,null,f.cycle);
                customer.state().golds=1_000_000;
                var metal=com.huntersandgates.equipment.GateDepositPlan.Metal.ARGENTITE;
                var recipe=com.huntersandgates.equipment.NativeRefiningCommission.recipeId(metal);
                var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
                var raw=registry.get(ResourceLocation.parse(metal.rawId()));
                var ingot=registry.get(recipe);
                var key=new com.huntersandgates.society.commerce.IndustrialKnowledge.Key(countries.seed(),0,recipe.toString(),recipe.toString());
                customer.player.getInventory().setItem(0,new ItemStack(raw));
                customer.player.getInventory().setItem(1,new ItemStack(Items.COAL));
                var before=f.state.toTag();
                helper.assertTrue(CommerceService.quoteRecipe(customer.player,f.data,f.state,smith.hunterId,recipe).available()
                    &&before.equals(f.state.toTag())&&f.state.productionEvidence(key).isEmpty(),
                    "Read-only quotation is not manufacturing evidence");
                var accepted=CommerceService.commissionRecipe(customer.player,f.data,f.state,smith.hunterId,recipe);
                helper.assertTrue(accepted.ok(),"Real paid refining commission");
                var order=f.state.order(accepted.id());
                helper.assertTrue(key.equals(order.production)&&f.state.productionEvidence(key).isEmpty()
                    &&key.equals(CommerceState.fromTag(f.state.toTag()).order(order.id).production),
                    "Reservation survives save but produces no premature evidence");
                for(int day=1;day<=order.requiredWork;day++)
                    for(int i=0;i<16;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+day,8);
                var evidence=f.state.productionEvidence(key).orElseThrow();
                helper.assertTrue(order.status==CommerceState.OrderStatus.READY&&evidence.completedOrders()==1
                    &&evidence.firstCycle()==order.lastWorkCycle&&customer.player.getInventory().countItem(ingot)==0,
                    "One actual completed manufacturing order records regional capability");
                helper.assertTrue(CommerceService.claimOrder(customer.player,f.data,f.state,order.id).ok()
                    &&customer.player.getInventory().countItem(ingot)==1,"One original paid output");
                CommerceService.advance(f.server,f.data,f.state,order.lastWorkCycle+1,8);
                helper.assertTrue(f.state.productionEvidence(key).filter(evidence::equals).isPresent()
                    &&CommerceState.fromTag(f.state.toTag()).productionEvidence(key).filter(evidence::equals).isPresent()
                    &&f.state.productionEvidence(new com.huntersandgates.society.commerce.IndustrialKnowledge.Key(countries.seed(),1,recipe.toString(),recipe.toString())).isEmpty(),
                    "No double count after claim/replay; real region remains isolated");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    public static void autonomousRefiningLocksActualMaterialAndFuelUntilCompletedNativeWork(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(606,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var smith=f.hunter("Independent refining specialist",1000);smith.professionalReputation=100;
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Real specialist");
                var capital=countries.country(0).cities().getFirst();
                countries.enroll(smith.hunterId,false,"Test",capital.x(),capital.z(),true,null,f.cycle);
                var metal=com.huntersandgates.equipment.GateDepositPlan.Metal.ARGENTITE;
                var raw=new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(metal.rawId())));
                var ore=f.sellToNpc(seller,smith,raw);
                helper.assertTrue(ore.status==CommerceState.LotStatus.STORED&&ore.refining==null,"No fuel no production");
                // Auction the real native fuel; no synthetic stock or credit.
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.COAL,2));
                var opened=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                helper.assertTrue(opened.ok(),"Actual paid coal: original fuel escrow: "+opened.message());
                var paidFuel=CommerceService.bidHunter(f.server,f.data,f.state,smith.hunterId,opened.id(),20);
                helper.assertTrue(paidFuel.ok(),"Actual paid coal: funded bid: "+paidFuel.message());
                var fuel=f.state.lot(opened.id());
                for(int i=0;i<64&&ore.refining==null;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
                helper.assertTrue(ore.refining!=null&&fuel.status==CommerceState.LotStatus.REFINING
                    &&ore.status==CommerceState.LotStatus.REFINING&&ore.id.equals(fuel.refiningFor)
                    &&ItemStack.matches(raw,ItemStack.parseOptional(f.server.registryAccess(),ore.stack)),
                    "Lock the original raw lot and real fuel without making an early ingot");
                var key=ore.refining.production();
                int days=ore.refining.required();long start=ore.lastActionCycle;
                helper.assertTrue(f.state.productionEvidence(key).isEmpty()&&CommerceState.fromTag(f.state.toTag()).lot(ore.id).refining.equals(ore.refining),
                    "Saved work reservation is not completed evidence");
                for(int i=0;i<8;i++)CommerceService.advance(f.server,f.data,f.state,start,8);
                helper.assertTrue(ore.refining.completed()==0,"Same native day cannot accelerate work");
                long wallet=smith.marketGold;
                for(int day=1;day<=days;day++)
                    for(int i=0;i<16;i++)CommerceService.advance(f.server,f.data,f.state,start+day,8);
                helper.assertTrue(ore.status==CommerceState.LotStatus.STORED&&ore.refining==null&&fuel.refiningFor==null
                    &&ItemStack.parseOptional(f.server.registryAccess(),ore.stack).is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(key.item())))
                    &&ItemStack.parseOptional(f.server.registryAccess(),fuel.stack).getCount()==1
                    &&f.state.productionEvidence(key).orElseThrow().completedOrders()==1&&smith.marketGold==wallet,
                    "Actual native recipe yields one ingot and consumes exactly one coal, with no minted gold");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void authenticUniqueAegisAuctionTransfersLedgerAndNpcWardWithoutSecondOriginal(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.awakened(helper)){
            var storage=f.server.overworld().getDataStorage();
            var prior=com.huntersandgates.equipment.UniqueAegisLedger.get(f.server);
            var ledger=new com.huntersandgates.equipment.UniqueAegisLedger();
            storage.set(com.huntersandgates.equipment.UniqueAegisLedger.NAME,ledger);
            try{
                seller.state().golds=1000;
                var core=com.huntersandgates.test.equipment.AegisGameTestDiscoveryFixture.seed(seller.player);
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(com.huntersandgates.equipment.ArtifactContent.AEGIS_FRAME.get()));
                seller.player.setItemSlot(EquipmentSlot.OFFHAND,core);
                helper.assertTrue(com.huntersandgates.equipment.UniqueAegisService.awaken(seller.player,net.minecraft.world.InteractionHand.MAIN_HAND)
                    ==com.huntersandgates.equipment.ArtifactActivation.Result.ACTIVATED,"Authentic fixture core and real frame produce the sole lineage");
                var original=seller.player.getMainHandItem().copy();var initial=ledger.current().orElseThrow();
                helper.assertTrue(!CommerceService.openAuction(seller.player,f.data,f.state,20,1).ok(),"Ordinary unique appraisal remains unavailable");
                var opened=CommerceService.openAegisAuction(seller.player,f.data,f.state,20,1);
                helper.assertTrue(opened.ok()&&seller.player.getMainHandItem().isEmpty(),"Explicit unique custody removes actual original from hand");
                var lot=f.state.lot(opened.id());
                var escrow=ledger.current().orElseThrow();
                helper.assertTrue(lot.uniqueAegis&&escrow.identity().equals(initial.identity())&&!escrow.token().equals(initial.token())
                    &&!com.huntersandgates.equipment.UniqueAegisService.authorized(escrow,seller.player.getUUID(),original),
                    "Even the former owner's copied physical token is invalidated when escrow opens");
                var buyer=f.hunter("Unique relic buyer",1000);
                helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,lot.id,20).ok()
                    &&buyer.marketGold==980,"Real funded native bid");
                for(int i=0;i<64&&lot.status==CommerceState.LotStatus.AUCTION;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
                var current=ledger.current().orElseThrow();
                helper.assertTrue(lot.status==CommerceState.LotStatus.STORED&&lot.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                    &&lot.uniqueLastPaid==20&&current.owner().equals(buyer.hunterId)&&current.identity().equals(initial.identity())
                    &&!current.token().equals(escrow.token())
                    &&com.huntersandgates.equipment.UniqueAegisService.authorized(current,buyer.hunterId,ItemStack.parseOptional(f.server.registryAccess(),lot.stack))
                    &&CommerceService.claimProceeds(seller.player,f.data,f.state).ok()
                    &&PlayerGuildFunds.balance(seller.player)+buyer.marketGold==2000,
                    "Settlement rotates to stable NPC identity and pays the real seller once");
                var hunter=f.materialize(buyer);hunter.setNoAi(false);hunter.setHealth(1);
                var foe=EntityType.HUSK.create(helper.getLevel());helper.assertTrue(foe!=null,"Native hostile fixture");
                try{
                    foe.setNoAi(true);foe.setNoGravity(true);foe.setPos(hunter.getX(),hunter.getY(),hunter.getZ()+3);
                    helper.assertTrue(helper.getLevel().addFreshEntity(foe),"Loaded hostile");
                    hunter.setTarget(foe);
                    helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                        &&hunter.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION)
                        &&lot.accessorySlot.equals("necklace")&&lot.status==CommerceState.LotStatus.STORED,
                        "NPC uses real renewable unique ward without minting a second item");
                    var used=ledger.current().orElseThrow();
                    helper.assertTrue(used.revision()==current.revision()+1&&used.readyAt()==f.server.overworld().getGameTime()
                        +com.huntersandgates.equipment.UniqueAegisService.COOLDOWN
                        &&!used.token().equals(current.token()),"Global unique deadline and rotating token are authoritative");
                    hunter.removeEffect(net.minecraft.world.effect.MobEffects.ABSORPTION);hunter.setAbsorptionAmount(0);
                    helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter),"No repeat before world cooldown");
                    var saved=CommerceState.fromTag(f.state.toTag()).lot(lot.id);
                    var restored=com.huntersandgates.equipment.UniqueAegisLedger.load(
                        ledger.save(new CompoundTag(),f.server.registryAccess()),f.server.registryAccess());
                    helper.assertTrue(saved.uniqueAegis&&saved.stack.equals(lot.stack)&&saved.owner.equals(lot.owner)
                        &&com.huntersandgates.equipment.UniqueAegisService.authorized(restored.current().orElseThrow(),buyer.hunterId,
                            ItemStack.parseOptional(f.server.registryAccess(),saved.stack)),"Exact unique custody and deadline round trip");
                }finally{foe.discard();}
            }finally{storage.set(com.huntersandgates.equipment.UniqueAegisLedger.NAME,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void npcManaHeartRestoresOnlyActualSynchronizedNativeFatigue(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var buyer=f.hunter("Native resource accessory owner",1000);
            var kind=com.huntersandgates.equipment.ArtifactActivation.Kind.MANA_HEART;
            var original=new ItemStack(kind.item());
            var lot=f.sellToNpc(seller,buyer,original);
            var hunter=f.materialize(buyer);hunter.setNoAi(false);
            var foe=EntityType.HUSK.create(helper.getLevel());helper.assertTrue(foe!=null,"Actual native hostile");
            try{
                foe.setNoAi(true);foe.setNoGravity(true);foe.setPos(hunter.getX(),hunter.getY(),hunter.getZ()+3);
                helper.assertTrue(helper.getLevel().addFreshEntity(foe),"Loaded target");hunter.setTarget(foe);
                com.nexshey.huntersociety.combat.HunterCombatAIManager.applyProfile(hunter,buyer);
                var tag=hunter.getPersistentData();
                String resource=com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE;
                String ready=com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_GLOBAL_READY;
                helper.assertTrue(tag.getBoolean(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_AI_INITIALIZED),"Actual initialized native combat resource");
                buyer.combatFatigue=0;tag.putInt(resource,0);
                var before=lot.stack.copy();
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)&&before.equals(lot.stack),"Full capacity consumes no charge");
                buyer.combatFatigue=80;tag.putInt(resource,85);
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&before.equals(lot.stack)&&buyer.combatFatigue==80&&tag.getInt(resource)==85,"Mismatched native state fails closed");
                buyer.combatFatigue=85;long checkpoint=helper.getLevel().getGameTime()+200;
                tag.putLong(ready,checkpoint);long skills=buyer.combatSkillsUsed,major=buyer.combatMajorSkillsUsed,xp=buyer.xp;
                helper.assertTrue(com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&buyer.combatFatigue==70&&tag.getInt(resource)==70&&tag.getLong(ready)==checkpoint
                    &&buyer.combatSkillsUsed==skills&&buyer.combatMajorSkillsUsed==major&&buyer.xp==xp
                    &&kind.remaining(ItemStack.parseOptional(f.server.registryAccess(),lot.stack))==kind.charges()-1,
                    "Exactly 15 native fatigue points restored with one original charge, no cast or cooldown reset");
                helper.assertTrue(!com.huntersandgates.society.commerce.NpcArtifactUse.tick(hunter)
                    &&CommerceState.fromTag(f.state.toTag()).npcArtifactReadyAt(buyer.hunterId,kind.key())
                        ==f.server.overworld().getGameTime()+kind.cooldown(),"Original family cooldown persists");
            }finally{foe.discard();}
        }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    public static void autonomousRefiningConsumesOneUnitFromMultistackOwnedLots(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(606,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var smith=f.hunter("Multistack refining specialist",1000);smith.professionalReputation=100;
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Real specialist career");
                var capital=countries.country(0).cities().getFirst();
                countries.enroll(smith.hunterId,false,"Test",capital.x(),capital.z(),true,null,f.cycle);
                var metal=com.huntersandgates.equipment.GateDepositPlan.Metal.ARGENTITE;
                var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
                var rawItem=registry.get(ResourceLocation.parse(metal.rawId()));
                var ingot=registry.get(com.huntersandgates.equipment.NativeRefiningCommission.recipeId(metal));
                var raw=f.sellToNpc(seller,smith,new ItemStack(rawItem,3));
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.COAL,2));
                var opened=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                helper.assertTrue(opened.ok(),"Real raw stock and fuel purchased: original fuel escrow: "+opened.message());
                var paidFuel=CommerceService.bidHunter(f.server,f.data,f.state,smith.hunterId,opened.id(),20);
                helper.assertTrue(paidFuel.ok(),"Real raw stock and fuel purchased: funded bid: "+paidFuel.message());
                var fuel=f.state.lot(opened.id());
                for(int i=0;i<64&&raw.refining==null;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
                helper.assertTrue(raw.refining!=null&&fuel.refiningFor!=null,"Actual multi-unit originals reserved");
                var key=raw.refining.production();
                int work=raw.refining.required();long start=raw.lastActionCycle;
                for(int day=1;day<=work;day++)for(int i=0;i<16;i++)CommerceService.advance(f.server,f.data,f.state,start+day,8);
                helper.assertTrue(raw.status==CommerceState.LotStatus.STORED&&raw.refining==null
                    &&ItemStack.parseOptional(f.server.registryAccess(),raw.stack).getCount()==2
                    &&ItemStack.parseOptional(f.server.registryAccess(),fuel.stack).getCount()==1,
                    "One actual raw unit and one coal consumed, remaining originals preserved");
                long first=raw.lastActionCycle;
                var owner=CommerceState.Owner.hunter(smith.hunterId);
                java.util.function.ToIntFunction<CommerceState.Lot> countIngot=lot->{
                    if(!lot.owner.equals(owner)||lot.status==CommerceState.LotStatus.CLAIMED)return 0;
                    var stack=ItemStack.parseOptional(f.server.registryAccess(),lot.stack);return stack.is(ingot)?stack.getCount():0;
                };
                helper.assertTrue(f.state.lots().stream().mapToInt(countIngot).sum()==1
                    &&f.state.productionEvidence(key).orElseThrow().completedOrders()==1,"Only one actual ingot, not three");
                for(int i=0;i<16;i++)CommerceService.advance(f.server,f.data,f.state,first,8);
                helper.assertTrue(raw.refining==null&&f.state.lots().stream().mapToInt(countIngot).sum()==1,"No second job on the same native day");
                for(int i=0;i<16&&raw.refining==null;i++)CommerceService.advance(f.server,f.data,f.state,first+1,8);
                helper.assertTrue(raw.refining!=null,"Next real job starts with remaining inputs");
                int secondWork=raw.refining.required();long secondStart=raw.lastActionCycle;
                for(int day=1;day<=secondWork;day++)for(int i=0;i<16;i++)CommerceService.advance(f.server,f.data,f.state,secondStart+day,8);
                helper.assertTrue(ItemStack.parseOptional(f.server.registryAccess(),raw.stack).getCount()==1
                    &&f.state.lots().stream().mapToInt(countIngot).sum()==2
                    &&f.state.productionEvidence(key).orElseThrow().completedOrders()==2
                    &&smith.marketGold==960,"Two paid outputs, one unused raw unit, no extra money");
                long end=raw.lastActionCycle;
                for(int day=1;day<=3;day++)for(int i=0;i<16;i++)CommerceService.advance(f.server,f.data,f.state,end+day,8);
                helper.assertTrue(raw.refining==null&&f.state.lots().stream().mapToInt(countIngot).sum()==2
                    &&CommerceState.fromTag(f.state.toTag()).productionEvidence(key).orElseThrow().completedOrders()==2,
                    "No fuel means no third ingot; saved evidence is exact");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }


    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    public static void unqualifiedOwnedMetalDoesNotBlockQualifiedNativeRefining(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(606,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var smith=f.hunter("Training refining specialist",1000);
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Real specialist");
                smith.professionalReputation=0;
                var capital=countries.country(0).cities().getFirst();
                countries.enroll(smith.hunterId,false,"Test",capital.x(),capital.z(),true,null,f.cycle);
                var metals=com.huntersandgates.equipment.GateDepositPlan.Metal.values();
                var common=metals[0];var exceptional=metals[metals.length-1];
                var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
                var exceptionalRaw=new ItemStack(registry.get(ResourceLocation.parse(exceptional.rawId())));
                var commonRaw=new ItemStack(registry.get(ResourceLocation.parse(common.rawId())));
                var exceptionalRecipe=com.huntersandgates.equipment.NativeRefiningCommission.recipeId(exceptional);
                var commonRecipe=com.huntersandgates.equipment.NativeRefiningCommission.recipeId(common);
                helper.assertTrue(com.huntersandgates.equipment.NativeRefiningCommission.preview(f.server.overworld(),exceptionalRecipe,exceptionalRaw).orElseThrow().getRarity().ordinal()>0
                    &&com.huntersandgates.equipment.NativeRefiningCommission.preview(f.server.overworld(),commonRecipe,commonRaw).orElseThrow().getRarity().ordinal()==0
                    &&com.huntersandgates.equipment.NativeRefiningCommission.preview(f.server.overworld(),exceptionalRecipe,commonRaw).isEmpty()
                    &&com.huntersandgates.equipment.NativeRefiningCommission.refine(f.server.overworld(),commonRecipe,commonRaw,ItemStack.EMPTY).isEmpty(),
                    "Read-only recipe preview matches real rank, rejects wrong metal, never substitutes fuel for paid work");
                // Explicit funded purchases exercise an existing reserve acquired before a specialist is qualified.
                var high=f.sellToNpc(seller,smith,exceptionalRaw);
                var low=f.sellToNpc(seller,smith,commonRaw);
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.COAL));
                var opened=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                helper.assertTrue(opened.ok()&&CommerceService.bidHunter(f.server,f.data,f.state,smith.hunterId,opened.id(),20).ok(),"Real paid fuel");
                var fuel=f.state.lot(opened.id());
                for(int i=0;i<64&&low.refining==null;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
                helper.assertTrue(high.refining==null&&high.status==CommerceState.LotStatus.STORED
                    &&ItemStack.matches(exceptionalRaw,ItemStack.parseOptional(f.server.registryAccess(),high.stack))
                    &&low.refining!=null&&fuel.status==CommerceState.LotStatus.REFINING
                    &&low.id.equals(fuel.refiningFor),"Skip unqualified first stock; reserve exact common raw and coal");
                var key=low.refining.production();int days=low.refining.required();long start=low.lastActionCycle;
                long wallet=smith.marketGold;
                for(int day=1;day<=days;day++)for(int i=0;i<16;i++)CommerceService.advance(f.server,f.data,f.state,start+day,8);
                helper.assertTrue(ItemStack.parseOptional(f.server.registryAccess(),low.stack).is(registry.get(commonRecipe))
                    &&high.status==CommerceState.LotStatus.STORED&&high.refining==null
                    &&ItemStack.matches(exceptionalRaw,ItemStack.parseOptional(f.server.registryAccess(),high.stack))
                    &&fuel.status==CommerceState.LotStatus.CLAIMED&&fuel.stack.isEmpty()
                    &&f.state.productionEvidence(key).orElseThrow().completedOrders()==1&&smith.marketGold==wallet,
                    "One paid native product, no unauthorized high metal conversion or extra gold");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void industrialMaterialUsesOnlyExactRegisteredNativeRecipes(GameTestHelper helper){
        var server=helper.getLevel().getServer();
        ItemStack raw=new ItemStack(Items.STRING,8);
        var output=com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,raw);
        helper.assertTrue(output.is(Items.WHITE_WOOL)&&output.getCount()==2&&raw.getCount()==8,
                "Eight actual string items satisfy two registered native wool batches; preview does not consume the original");
        var slime=com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,new ItemStack(Items.SLIME_BALL,18));
        helper.assertTrue(slime.is(Items.SLIME_BLOCK)&&slime.getCount()==2,"Actual slime recipe uses all eighteen original inputs");
        helper.assertTrue(com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,new ItemStack(Items.STRING,7)).isEmpty(),
                "A partial batch cannot silently destroy leftover stock");
        raw.set(DataComponents.CUSTOM_NAME,Component.literal("Original marked materials"));
        helper.assertTrue(com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,raw).isEmpty()&&raw.getCount()==8,
                "An exact named input cannot silently lose its components");
        helper.succeed();
    }

    private static ItemStack markedSword() {
        ItemStack item=new ItemStack(Items.DIAMOND_SWORD);item.setDamageValue(73);
        item.set(DataComponents.CUSTOM_NAME,Component.literal("Unique escrow test sword"));
        CompoundTag tag=new CompoundTag();tag.putString("serial","one-original");tag.putInt("remaining_charge",4);
        item.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));return item;
    }
    private static HunterSocietySavedData load(CompoundTag tag,HolderLookup.Provider registries)throws Exception {
        var method=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);method.setAccessible(true);
        return (HunterSocietySavedData)method.invoke(null,tag,registries);
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void cachedNativeWorkshopHandlersObeySavedStockReservation(GameTestHelper helper)throws Exception{
        if(!net.neoforged.fml.ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        try(Fixture f=new Fixture(helper);var seller=TestHunters.awakened(helper)){
            var level=helper.getLevel();var player=seller.player;
            var buyer=f.hunter("Reserved workshop specialist",1000);
            var original=NativeForgePowerGameTests.stack(helper,"huntersgates:argentite_ingot").copyWithCount(2);
            var lot=f.sellToNpc(seller,buyer,original);lot.stockCountry=0;
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)helper.setBlock(new BlockPos(x,1,z),net.minecraft.world.level.block.Blocks.STONE);
            var station=helper.absolutePos(new BlockPos(3,2,3));var pylon=station.north();
            player.setYRot(0F);player.setPos(station.getX()+.5,station.getY(),station.getZ()-1.5);
            NativeForgePowerGameTests.place(helper,player,station,"slrforge:mana_anvil");
            NativeForgePowerGameTests.place(helper,player,pylon,"slrforge:mana_pylon");
            var anvil=level.getBlockEntity(station);var power=level.getBlockEntity(pylon);
            var direct=NativeForgePowerGameTests.stationInventory(anvil);
            var pylonDirect=NativeForgePowerGameTests.stationInventory(power);
            helper.assertTrue(direct instanceof com.huntersandgates.society.commerce.WorkshopGuardedInventory
                    &&pylonDirect instanceof com.huntersandgates.society.commerce.WorkshopGuardedInventory,
                "Both audited native inventory accessors must be transformed");
            var menu=NativeForgePowerGameTests.menu(helper,player,station,1);
            if(!"ASSEMBLY".equals(((Enum<?>)anvil.getClass().getMethod("mode").invoke(anvil)).name()))
                helper.assertTrue(menu.clickMenuButton(player,0),"Actual anvil mode change for the control input");
            var blade=NativeForgePowerGameTests.stack(helper,"huntersgates:argentite_sword_blade");
            var handle=NativeForgePowerGameTests.stack(helper,"slrforge:handle_d");
            NativeForgePowerGameTests.insert(helper,direct,0,blade);
            helper.assertTrue(ItemStack.matches(direct.extractItem(0,1,true),blade)
                    &&direct.insertItem(1,handle.copy(),true).isEmpty(),"Unreserved native inventory accepts normal IO");
            var cached=new ArrayList<net.neoforged.neoforge.items.IItemHandler>();
            var faces=new ArrayList<net.minecraft.core.Direction>();faces.add(null);faces.addAll(List.of(net.minecraft.core.Direction.values()));
            for(var pos:List.of(station,pylon))for(var face:faces){
                var capability=level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,pos,face);
                if(capability!=null){
                    helper.assertTrue(capability instanceof com.huntersandgates.society.commerce.WorkshopGuardedInventory,
                        "Exposed actual native item capability must use the guarded accessor: "+pos+" "+face);
                    cached.add(capability);
                }
            }

            // Controlled persistence fixture: install the same valid shape
            // of reciprocal saved reservation, not a live city/worksite
            // admission or autonomous production claim.
            var job=UUID.randomUUID();var root=f.state.toTag();
            var lots=root.getList("lots",Tag.TAG_COMPOUND);
            for(var entry:lots){
                var row=(CompoundTag)entry;
                if(row.getUUID("id").equals(lot.id)){
                    row.putString("status","WORKSHOP_RESERVED");row.putUUID("workshop_for",job);
                }
            }
            var row=new CompoundTag();row.putUUID("id",job);row.putUUID("hunter",buyer.hunterId);
            row.putUUID("presence",UUID.randomUUID());row.putUUID("deed_owner",UUID.randomUUID());
            row.putString("facility","controlled-workshop");row.putString("infrastructure","controlled-infrastructure");
            row.putLong("version",0);row.putInt("country",0);row.putLong("station",station.asLong());
            row.putLong("pylon",pylon.asLong());row.putLong("seed",1);row.putLong("observed",level.getGameTime());
            row.putString("recipe","huntersgates:forgeworks/shaping/argentite_sword_blade");
            row.putString("item","huntersgates:argentite_sword_blade");
            var debit=new CompoundTag();debit.putUUID("lot",lot.id);debit.putInt("count",2);
            debit.putBoolean("pattern",false);debit.put("snapshot",lot.stack.copy());
            var debits=new net.minecraft.nbt.ListTag();debits.add(debit);row.put("debits",debits);
            var jobs=new net.minecraft.nbt.ListTag();jobs.add(row);root.put("workshop_jobs",jobs);
            var reserved=CommerceState.fromTag(root);
            var current=f.carrier.hg$getServices();
            f.carrier.hg$setServices(new SocietyServicesState(current.life(),reserved,current.civic(),current.policyRevision()));
            helper.assertTrue(com.huntersandgates.society.commerce.WorkshopAccess.denies(level,pylon.above(),false),
                "Upper native Pylon block is protected by the reciprocal saved claim");
            helper.assertTrue(direct.insertItem(1,handle.copy(),false).getCount()==1&&direct.extractItem(0,1,false).isEmpty()
                    &&direct.getStackInSlot(1).isEmpty()&&ItemStack.matches(direct.getStackInSlot(0),blade),
                "A cached native anvil handle cannot insert or extract after reservation");
            var view=direct.getStackInSlot(0);view.shrink(1);
            helper.assertTrue(ItemStack.matches(direct.getStackInSlot(0),blade),"Cached read view cannot mutate the actual original");
            if(direct instanceof net.neoforged.neoforge.items.IItemHandlerModifiable mutable){
                mutable.setStackInSlot(0,ItemStack.EMPTY);
                helper.assertTrue(ItemStack.matches(direct.getStackInSlot(0),blade),"Reserved native modifiable slot rejects overwrite");
            }
            var crystal=NativeForgePowerGameTests.stack(helper,"sololeveling:mana_crystal_s");
            helper.assertTrue(pylonDirect.insertItem(0,crystal.copy(),false).getCount()==1&&pylonDirect.getStackInSlot(0).isEmpty(),
                "Cached Pylon input rejects actual crystal insertion during reservation");
            for(var capability:cached)for(int slot=0;slot<capability.getSlots();slot++){
                var before=capability.getStackInSlot(slot).copy();
                helper.assertTrue(capability.extractItem(slot,1,false).isEmpty()
                        &&capability.insertItem(slot,handle.copy(),false).getCount()==1
                        &&ItemStack.matches(capability.getStackInSlot(slot),before),
                    "Every cached exposed native item capability is dynamically protected");
            }
            helper.assertTrue(reserved.lot(lot.id).stack.equals(lot.stack)&&reserved.productionEvidence(
                new com.huntersandgates.society.commerce.IndustrialKnowledge.Key(1,0,
                    "huntersgates:forgeworks/shaping/argentite_sword_blade","huntersgates:argentite_sword_blade")).isEmpty(),
                "Protection performs no stock mutation or manufacturing");
            f.carrier.hg$setServices(current);
            // Simulate a mismatched society snapshot after an ordinary
            // controller save: the independent marker must still deny IO.
            // The fixture does not claim disk-crash atomicity.
            String marker="huntersgates_workshop_transfer";
            try{
                anvil.getPersistentData().putUUID(marker,job);anvil.setChanged();
                power.getPersistentData().putUUID(marker,job);power.setChanged();
                helper.assertTrue(com.huntersandgates.society.commerce.WorkshopAccess.denies(level,station,false)
                    &&com.huntersandgates.society.commerce.WorkshopAccess.denies(level,pylon.above(),false),
                    "An orphaned native machine marker is independently protected");
                helper.assertTrue(direct.extractItem(0,1,false).isEmpty()
                    &&direct.insertItem(1,handle.copy(),false).getCount()==1
                    &&pylonDirect.insertItem(0,crystal.copy(),false).getCount()==1,
                    "Cached handles cannot reclaim or overwrite marked machine stock after society rollback");
                anvil.getPersistentData().putString(marker,"malformed");
                helper.assertTrue(direct.extractItem(0,1,false).isEmpty(),"Malformed marker remains protected");
            }finally{
                anvil.getPersistentData().remove(marker);anvil.setChanged();
                power.getPersistentData().remove(marker);power.setChanged();
            }
            helper.assertTrue(ItemStack.matches(direct.extractItem(0,1,false),blade)
                    &&direct.getStackInSlot(0).isEmpty()&&direct.insertItem(1,handle.copy(),false).isEmpty(),
                "Removing the controlled pre-transfer claim restores normal cached handler behavior");
        }
        helper.succeed();
    }

    /** Controlled original-stock fixture exercises real native insertion,
     * timed manufacturing, disk checkpoints and reopening. It does not
     * substitute for the separate city deed / assigned NPC acceptance. */
    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch="equipment_workshop_checkpoint",timeoutTicks=500)
    public static void nativeWorkshopCheckpointCollectsAndReopensRealStation(GameTestHelper helper)throws Exception{
        if(!net.neoforged.fml.ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        var level=helper.getLevel();var f=new Fixture(helper);var actor=TestHunters.awakened(helper);
        try{
            var buyer=f.hunter("Controlled workshop owner",1000);
            var player=actor.player;
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)helper.setBlock(new BlockPos(x,1,z),net.minecraft.world.level.block.Blocks.STONE);
            var station=helper.absolutePos(new BlockPos(3,2,3));var pylon=station.east();
            player.setYRot(0F);player.setPos(station.getX()+.5,station.getY(),station.getZ()-1.5);
            var furnishing=Class.forName("com.huntersandgates.society.commerce.WorkshopCityFurnishing");
            var place=furnishing.getDeclaredMethod("place",net.minecraft.server.level.ServerLevel.class,BlockPos.class,ResourceLocation.class);
            place.setAccessible(true);
            helper.assertTrue((Boolean)place.invoke(null,level,station,ResourceLocation.parse("slrforge:mana_anvil"))
                    &&(Boolean)place.invoke(null,level,pylon,ResourceLocation.parse("slrforge:mana_pylon")),
                "Public furnishing's actual native no-player placement creates both controllers");
            var anvil=level.getBlockEntity(station);var power=level.getBlockEntity(pylon);
            helper.assertTrue(anvil!=null&&power!=null,"Actual native controller pair");
            var menu=NativeForgePowerGameTests.menu(helper,player,station,1);
            if(!"SHAPING".equals(((Enum<?>)anvil.getClass().getMethod("mode").invoke(anvil)).name()))
                helper.assertTrue(menu.clickMenuButton(player,0),"Actual shaping mode");
            var recipe=ResourceLocation.parse("huntersgates:forgeworks/shaping/argentite_sword_blade");
            var stage=com.huntersandgates.equipment.NativeStationWorkPlan.requirements(recipe).orElseThrow();
            var stock=NativeForgePowerGameTests.stack(helper,"huntersgates:argentite_ingot").copyWithCount(3);
            var pattern=NativeForgePowerGameTests.stack(helper,stage.pattern());
            // Exactly one controlled original material stack and one real
            // donor pattern are moved into the existing ownership ledger.
            var originals=new ArrayList<CommerceState.Lot>();
            var lotsField=CommerceState.class.getDeclaredField("lots");lotsField.setAccessible(true);
            var lots=(java.util.Map<UUID,CommerceState.Lot>)lotsField.get(f.state);
            for(var stack:List.of(stock,pattern)){
                player.setItemSlot(EquipmentSlot.MAINHAND,stack.copy());
                var actual=player.getMainHandItem();
                var lot=new CommerceState.Lot(UUID.randomUUID(),CommerceState.Owner.hunter(buyer.hunterId),
                    (CompoundTag)actual.save(level.registryAccess()),actual.getHoverName().getString(),f.cycle);
                lot.stockCountry=0;lots.put(lot.id,lot);originals.add(lot);
                player.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            }
            var jobId=UUID.randomUUID();
            var root=f.state.toTag();var rows=root.getList("lots",Tag.TAG_COMPOUND);
            for(var entry:rows){
                var row=(CompoundTag)entry;row.putString("status","WORKSHOP_RESERVED");row.putUUID("workshop_for",jobId);
            }
            var row=new CompoundTag();row.putUUID("id",jobId);row.putUUID("hunter",buyer.hunterId);
            row.putUUID("presence",UUID.randomUUID());row.putUUID("deed_owner",UUID.randomUUID());
            row.putString("facility","controlled-workshop");row.putString("infrastructure","controlled-infrastructure");
            row.putLong("version",0);row.putInt("country",0);row.putLong("station",station.asLong());
            row.putLong("pylon",pylon.asLong());row.putLong("seed",1);row.putLong("observed",level.getGameTime());
            row.putString("recipe",stage.recipe());row.putString("item",stage.output());
            var debits=new net.minecraft.nbt.ListTag();
            for(int i=0;i<originals.size();i++){
                var original=originals.get(i);var debit=new CompoundTag();debit.putUUID("lot",original.id);
                debit.putInt("count",i==0?2:1);debit.putBoolean("pattern",i==1);debit.put("snapshot",original.stack.copy());debits.add(debit);
            }
            row.put("debits",debits);var jobs=new net.minecraft.nbt.ListTag();jobs.add(row);root.put("workshop_jobs",jobs);

            // Fuel before installing the controlled claim. No direct mana write.
            var fueled=NativeForgePowerGameTests.feedPylon(helper,player,pylon);
            var reservation=CommerceState.fromTag(root);
            var jobType=Class.forName("com.huntersandgates.society.commerce.WorkshopReservations$Job");
            var lifecycle=Class.forName("com.huntersandgates.society.commerce.WorkshopNativeTransfer");
            var jobField=CommerceState.class.getDeclaredField("workshopJobs");jobField.setAccessible(true);
            var job=((java.util.Map<UUID,?>)jobField.get(reservation)).get(jobId);
            var begin=lifecycle.getDeclaredMethod("stageRevalidated",net.minecraft.server.level.ServerLevel.class,jobType,
                com.huntersandgates.equipment.NativeStationWorkPlan.Plan.class);
            var collect=lifecycle.getDeclaredMethod("collect",net.minecraft.server.level.ServerLevel.class,jobType);
            var settle=lifecycle.getDeclaredMethod("settleCaptured",net.minecraft.server.level.ServerLevel.class,jobType,long.class);
            var reopen=lifecycle.getDeclaredMethod("reopen",net.minecraft.server.level.ServerLevel.class,UUID.class);
            var observe=lifecycle.getDeclaredMethod("observe",net.minecraft.server.level.ServerLevel.class,jobType);
            var cue=lifecycle.getDeclaredMethod("presentation",net.minecraft.server.level.ServerLevel.class,jobType);
            for(var method:List.of(begin,collect,settle,reopen,observe,cue))method.setAccessible(true);
            var services=f.carrier.hg$getServices();
            var active=new SocietyServicesState(services.life(),reservation,services.civic(),services.policyRevision());
            var plan=com.huntersandgates.equipment.NativeStationWorkPlan.plan(level,recipe,List.of(stock),pattern).orElseThrow();
            final boolean[] closed={false};
            Runnable cleanup=()->{
                if(!closed[0]){closed[0]=true;actor.close();f.close();f.data.setDirty();level.getDataStorage().save();}
            };
            helper.startSequence().thenWaitUntil(()->helper.assertTrue(fueled.getAsBoolean()
                    &&NativeForgePowerGameTests.integer(power,"storedMana")>=stage.mana(),"Physical Pylon absorbed actual fuel"))
                .thenExecute(()->{
                    try{
                        f.carrier.hg$setServices(active);f.data.setDirty();level.getDataStorage().save();
                        helper.assertTrue(!f.data.isDirty(),"Initial native Society file saved");
                        helper.assertTrue((Boolean)begin.invoke(null,level,job,plan),"Exact native staging and both persisted checkpoint readbacks");
                        helper.assertTrue(!(Boolean)begin.invoke(null,level,job,plan),"Staging cannot repeat");
                        assertWorkshopCue(helper,cue,job,reservation,anvil,power,"SHAPE");
                    }catch(Exception failure){cleanup.run();helper.assertTrue(false,"Native staging checkpoint: "+failure);}
                })
                .thenWaitUntil(()->{
                    try{helper.assertTrue("READY".equals(observe.invoke(null,level,job).toString()),
                        "Actual timed native processing, pattern retention and exact mana debit");}
                    catch(ReflectiveOperationException failure){helper.assertTrue(false,"Native observation: "+failure);}
                })
                .thenExecute(()->{
                    try{
                        assertWorkshopCue(helper,cue,job,reservation,anvil,power,"INSPECT");
                        helper.assertTrue((Boolean)collect.invoke(null,level,job),"Capture actual native output and reusable pattern to persisted receipt");
                        assertWorkshopCue(helper,cue,job,reservation,anvil,power,"COLLECT");
                        helper.assertTrue(!(Boolean)collect.invoke(null,level,job),"Cannot collect actual output twice");
                        var key=new com.huntersandgates.society.commerce.IndustrialKnowledge.Key(1,0,stage.recipe(),stage.output());
                        helper.assertTrue(reservation.productionEvidence(key).isEmpty(),"No credit before settlement");
                        long cycle=Math.max(f.cycle, f.data.getSimulationCycle());
                        helper.assertTrue((Boolean)settle.invoke(null,level,job,cycle),"Settle exact native capture and hold original stock");
                        helper.assertTrue(reservation.lot(jobId).status==CommerceState.LotStatus.WORKSHOP_SETTLED
                            &&reservation.lot(originals.get(0).id).stack.getInt("count")==1
                            &&reservation.lot(originals.get(1).id).stack.equals(originals.get(1).stack),
                            "Actual output, surplus and original pattern retained under settlement hold");
                        // Reload the real serialized society extension before reopening.
                        var reloaded=CommerceState.fromTag(reservation.toTag());
                        f.carrier.hg$setServices(new SocietyServicesState(services.life(),reloaded,services.civic(),services.policyRevision()));
                        // Exercise the actual production coordinator on the
                        // restored receipt, not just its lower reopening method.
                        String enableKey="huntersgates.experimentalNativeWorkshops";
                        String oldProperty=System.getProperty(enableKey);
                        var queueField=com.huntersandgates.society.commerce.WorkshopScheduler.class.getDeclaredField("QUEUES");
                        queueField.setAccessible(true);
                        var queues=(java.util.Map<MinecraftServer,Object>)queueField.get(null);
                        var oldQueue=queues.remove(f.server);
                        try{
                            System.setProperty(enableKey,"true");
                            com.huntersandgates.society.commerce.WorkshopScheduler.tick(f.server,f.data,reloaded,cycle);
                            helper.assertTrue(reloaded.lot(jobId).status==CommerceState.LotStatus.STORED,
                                "Production coordinator reopens an actual native machine from the reloaded held receipt");
                            com.huntersandgates.society.commerce.WorkshopScheduler.tick(f.server,f.data,reloaded,cycle);
                            helper.assertTrue(!(Boolean)reopen.invoke(null,level,jobId),"Reopen cannot replay");
                        }finally{
                            queues.remove(f.server);
                            if(oldQueue!=null)queues.put(f.server,oldQueue);
                            if(oldProperty==null)System.clearProperty(enableKey);else System.setProperty(enableKey,oldProperty);
                        }
                        helper.assertTrue(reloaded.lot(jobId).status==CommerceState.LotStatus.STORED
                            &&reloaded.lot(originals.get(1).id).status==CommerceState.LotStatus.STORED
                            &&ItemStack.matches(ItemStack.parseOptional(level.registryAccess(),reloaded.lot(jobId).stack),
                                NativeForgePowerGameTests.stack(helper,stage.output()))
                            &&reloaded.productionEvidence(key).orElseThrow().completedOrders()==1,
                            "One actual finished product and one production event after reopening");
                        assertWorkshopCue(helper,cue,job,reloaded,anvil,power,null);
                        helper.assertTrue(!com.huntersandgates.society.commerce.WorkshopAccess.denies(level,station,false),
                            "Settled native workstation is reusable");
                    }catch(Exception failure){helper.assertTrue(false,"Native collection/reopen checkpoint: "+failure);}
                    finally{cleanup.run();}
                }).thenSucceed();
        }catch(Exception|AssertionError failure){actor.close();f.close();throw failure;}
    }

    /** Controlled stock fixture, real native Pylon ticking and actual save
     * readback. Independent of the separate assigned-city admission test. */
    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch="equipment_workshop_fuel",timeoutTicks=160)
    public static void nativeWorkshopConsumesOneOwnedCrystalAndRecoversFuelWitness(GameTestHelper helper)throws Exception{
        if(!net.neoforged.fml.ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        var level=helper.getLevel();var f=new Fixture(helper);var seller=TestHunters.unawakened(helper);
        String enableKey="huntersgates.experimentalNativeWorkshops";
        String previousProperty=System.getProperty(enableKey);
        final boolean[] closed={false};
        Runnable cleanup=()->{
            if(!closed[0]){
                closed[0]=true;
                try{seller.close();f.close();f.data.setDirty();level.getDataStorage().save();}
                finally{if(previousProperty==null)System.clearProperty(enableKey);else System.setProperty(enableKey,previousProperty);}
            }
        };
        helper.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo info){}
            @Override public void testPassed(GameTestInfo info,GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(GameTestInfo info,GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){cleanup.run();}
        });
        try{
            // This one-test batch owns each manual journal transition while
            // the real Pylon absorbs its fuel through ordinary native ticks.
            System.setProperty(enableKey,"false");
            var buyer=f.hunter("Native fuel custodian",1000);
            var player=seller.player;
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)helper.setBlock(new BlockPos(x,1,z),net.minecraft.world.level.block.Blocks.STONE);
            var station=helper.absolutePos(new BlockPos(3,2,3));var pylon=station.east();
            player.setYRot(0F);player.setPos(station.getX()+.5,station.getY(),station.getZ()-1.5);
            NativeForgePowerGameTests.place(helper,player,station,"slrforge:mana_anvil");
            NativeForgePowerGameTests.place(helper,player,pylon,"slrforge:mana_pylon");
            var source=level.getBlockEntity(pylon);
            helper.assertTrue(source!=null&&NativeForgePowerGameTests.integer(source,"storedMana")==0,"Actual empty native Pylon");
            // Move the original test stack from physical hands into the
            // controlled owner ledger. No synthetic mana or output fixture.
            var stock=NativeForgePowerGameTests.stack(helper,"sololeveling:mana_crystal_s").copyWithCount(2);
            helper.assertTrue(stock.getMaxStackSize()>=2,"Native fuel has a real multi-unit stack");
            player.setItemSlot(EquipmentSlot.MAINHAND,stock.copy());
            var lot=new CommerceState.Lot(UUID.randomUUID(),CommerceState.Owner.hunter(buyer.hunterId),
                (CompoundTag)player.getMainHandItem().save(level.registryAccess()),"Actual purchased fuel fixture",f.cycle);
            player.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);lot.stockCountry=0;
            var lotsField=CommerceState.class.getDeclaredField("lots");lotsField.setAccessible(true);
            ((java.util.Map<UUID,CommerceState.Lot>)lotsField.get(f.state)).put(lot.id,lot);
            var fuel=Class.forName("com.huntersandgates.society.commerce.WorkshopFuel");
            var chargeType=Class.forName(fuel.getName()+"$Charge");var phaseType=Class.forName(fuel.getName()+"$Phase");
            var constructor=chargeType.getDeclaredConstructor(UUID.class,UUID.class,UUID.class,String.class,String.class,
                int.class,BlockPos.class,BlockPos.class,CompoundTag.class,int.class,int.class,long.class,long.class,phaseType,int.class);
            constructor.setAccessible(true);
            var phaseReader=chargeType.getDeclaredMethod("phase");phaseReader.setAccessible(true);
            Object intent=java.lang.Enum.valueOf((Class)phaseType,"INTENT");UUID id=UUID.randomUUID();
            Object charge=constructor.newInstance(id,buyer.hunterId,lot.id,"controlled-workshop","a".repeat(64),0,
                station,pylon,lot.stack,0,50,level.getGameTime(),f.cycle,intent,-1);
            var lifecycle=Class.forName("com.huntersandgates.society.commerce.WorkshopFuelTransfer");
            var begin=lifecycle.getDeclaredMethod("beginPhysical",net.minecraft.server.level.ServerLevel.class,CommerceState.class,chargeType);
            var advance=lifecycle.getDeclaredMethod("advance",net.minecraft.server.level.ServerLevel.class,chargeType);
            var cue=lifecycle.getDeclaredMethod("presentation",net.minecraft.server.level.ServerLevel.class,chargeType);
            begin.setAccessible(true);advance.setAccessible(true);cue.setAccessible(true);
            var field=CommerceState.class.getDeclaredField("workshopFuel");field.setAccessible(true);
            var cached=NativeForgePowerGameTests.stationInventory(source);
            f.data.setDirty();level.getDataStorage().save();
            helper.assertTrue((Boolean)begin.invoke(null,level,f.state,charge),"Persist exact crystal intent and insert actual native Pylon fuel");
            helper.assertTrue(!(Boolean)begin.invoke(null,level,f.state,charge)
                &&lot.status==CommerceState.LotStatus.WORKSHOP_FUEL&&lot.stack.getInt("count")==2
                &&ItemStack.matches(cached.getStackInSlot(0),stock.copyWithCount(1))
                &&cached.extractItem(0,1,false).isEmpty(),
                "One actual crystal inserted; originals held and cached extraction denied");
            // Controlled split-save fixture: an older Society INTENT with the
            // actual machine insertion witness retained. This is not process-kill proof.
            var older=f.state.toTag();
            older.getList("workshop_fuel",Tag.TAG_COMPOUND).getCompound(0).putString("phase","INTENT");
            var restored=CommerceState.fromTag(older);
            var services=f.carrier.hg$getServices();
            f.carrier.hg$setServices(new SocietyServicesState(services.life(),restored,services.civic(),services.policyRevision()));
            var map=(java.util.Map<UUID,Object>)field.get(restored);
            helper.assertTrue((Boolean)advance.invoke(null,level,map.get(id)),
                "Recover the positive insertion witness without inserting a second crystal");
            assertWorkshopCue(helper,cue,map.get(id),restored,level.getBlockEntity(station),source,"LOAD_CRYSTAL");
            helper.startSequence().thenIdle(25).thenExecute(()->{
                try{
                    int charged=NativeForgePowerGameTests.integer(source,"storedMana");
                    helper.assertTrue(charged>0&&cached.getStackInSlot(0).isEmpty(),"Ordinary native ticks absorb the original crystal");
                    assertWorkshopCue(helper,cue,map.get(id),restored,level.getBlockEntity(station),source,"CHARGED");
                    Object beforeCharge=map.get(id);
                    helper.assertTrue((Boolean)advance.invoke(null,level,beforeCharge),"Advance the original checkpoint after real native charging");
                    var remaining=restored.lot(lot.id);Object afterCharge=map.get(id);
                    // CHARGED presentation is valid in both INSERTED and SETTLED.
                    // A normal scheduler may already have settled before this
                    // explicit advance; then that advance releases the remainder.
                    boolean held=afterCharge!=null&&phaseReader.invoke(afterCharge).toString().equals("SETTLED")
                        &&remaining.status==CommerceState.LotStatus.WORKSHOP_FUEL;
                    boolean released=afterCharge==null&&remaining.status==CommerceState.LotStatus.STORED;
                    helper.assertTrue(remaining.stack.getInt("count")==1&&(held||released),
                        "Exactly one original crystal is consumed; coherent surplus phase="
                            +(afterCharge==null?"missing":phaseReader.invoke(afterCharge))+" status="+remaining.status+" count="+remaining.stack.getInt("count"));
                    var reloaded=CommerceState.fromTag(restored.toTag());
                    f.carrier.hg$setServices(new SocietyServicesState(services.life(),reloaded,services.civic(),services.policyRevision()));
                    var receipt=((java.util.Map<UUID,Object>)field.get(reloaded)).get(id);
                    Object finishedReceipt=receipt==null?beforeCharge:receipt;
                    if(held)helper.assertTrue(receipt!=null&&(Boolean)advance.invoke(null,level,receipt),
                        "Reopen the actual empty charged Pylon after verified settled save");
                    else helper.assertTrue(receipt==null&&!(Boolean)advance.invoke(null,level,finishedReceipt),
                        "A released native checkpoint reloads without restoring its stale journal");
                    assertWorkshopCue(helper,cue,finishedReceipt,reloaded,level.getBlockEntity(station),source,null);
                    helper.assertTrue(!(Boolean)advance.invoke(null,level,finishedReceipt)
                        &&reloaded.lot(lot.id).status==CommerceState.LotStatus.STORED
                        &&reloaded.lot(lot.id).stack.getInt("count")==1
                        &&NativeForgePowerGameTests.integer(source,"storedMana")==charged
                        &&!com.huntersandgates.society.commerce.WorkshopAccess.denies(level,pylon,false),
                        "No repeated burn or lost surplus, unchanged native charge, workshop released");
                }catch(Exception failure){helper.assertTrue(false,"Native fuel checkpoint: "+failure);}
                finally{cleanup.run();}
            }).thenSucceed();
        }catch(Exception|Error failure){cleanup.run();throw failure;}
    }

    /** Observe the real machine's cue without changing either serialized
     * owner. This is server-side evidence, not a rendered animation capture. */
    private static void assertWorkshopCue(GameTestHelper helper,java.lang.reflect.Method cue,Object subject,
                                          CommerceState state,net.minecraft.world.level.block.entity.BlockEntity anvil,
                                          net.minecraft.world.level.block.entity.BlockEntity pylon,String expected)throws Exception{
        var level=helper.getLevel();var before=state.toTag();long changes=state.changes();
        var a=anvil.saveWithFullMetadata(level.registryAccess());var p=pylon.saveWithFullMetadata(level.registryAccess());
        Object result=cue.invoke(null,level,subject);
        helper.assertTrue(java.util.Objects.equals(expected,result==null?null:result.toString()),
            "Actual native evidence chooses workshop motion "+expected+"; observed "+result);
        helper.assertTrue(before.equals(state.toTag())&&changes==state.changes()
                &&a.equals(anvil.saveWithFullMetadata(level.registryAccess()))&&p.equals(pylon.saveWithFullMetadata(level.registryAccess())),
            "Presentation observation never changes original stock, native mana, controller NBT or transaction state");
    }

    static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;final MinecraftServer server;final HunterSocietySavedData data;final SocietyServicesCarrier carrier;
        final SocietyServicesState previous;final Tag quarantine;final CommerceState state;final long cycle;
        final List<SocietyHunterProfile> profiles=new ArrayList<>();final List<HunterEntity> entities=new ArrayList<>();
        Fixture(GameTestHelper helper) {
            this.helper=helper;server=helper.getLevel().getServer();data=HunterSocietySavedData.get(server.overworld());
            carrier=(SocietyServicesCarrier)(Object)data;previous=carrier.hg$getServices();quarantine=carrier.hg$getQuarantinedServices();
            carrier.hg$setServices(new SocietyServicesState());carrier.hg$setQuarantinedServices(null);state=SocietyServices.state(server).commerce();
            SocietyServices.state(server).life().settings(false,true);cycle=Math.max(0,data.getSimulationCycle());
        }
        SocietyHunterProfile hunter(String name,long gold) {return hunter(name,gold,"Fighter");}
        SocietyHunterProfile hunter(String name,long gold,String role) {
            return hunter(UUID.randomUUID(),name,gold,role,cycle);
        }
        SocietyHunterProfile hunter(UUID id,String name,long gold) {return hunter(id,name,gold,"Fighter",cycle);}
        SocietyHunterProfile hunter(UUID id,String name,long gold,String role,long enrolled) {
            var hunter=new SocietyHunterProfile(id,null,name,"E",role);hunter.level=1;hunter.potential=50;
            hunter.awakeningPower=100;hunter.powerCeiling=500;hunter.marketGold=gold;hunter.markIndependent();HunterProgressionRules.recalculatePower(hunter);
            data.putHunterProfile(hunter);profiles.add(hunter);
            var life=SocietyServices.state(server).life();life.enroll(hunter.hunterId,LifeState.Career.HUNTER,LifeState.Specialty.FRONTLINE,"Learn",false,25,false,enrolled,0,0);
            life.observe(hunter.hunterId,enrolled,0,0,true,false,0,LifeState.Routine.AVAILABLE);return hunter;
        }
        CommerceState.Lot sellToNpc(TestHunters seller,SocietyHunterProfile buyer,ItemStack item) {
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,item.copy());var opened=CommerceService.openAuction(seller.player,data,state,20,1);
            helper.assertTrue(opened.ok()&&CommerceService.bidHunter(server,data,state,buyer.hunterId,opened.id(),20).ok(),"Fixture uses funded auction through production API");
            var lot=state.lot(opened.id());
            // Production maintenance has a one-millisecond work budget.
            // Do not assume exactly two passes will settle and evaluate this
            // fixture's own paid lot when other native profiles exist.
            for(int attempt=0;attempt<64&&(lot.status==CommerceState.LotStatus.AUCTION||lot.lastActionCycle<cycle+1);attempt++)
                CommerceService.advance(server,data,state,cycle+1,8);
            helper.assertTrue(lot.status==CommerceState.LotStatus.STORED
                &&lot.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                &&lot.lastActionCycle==cycle+1,"Paid fixture settlement and owned-lot evaluation completed");
            return lot;
        }
        HunterEntity materialize(SocietyHunterProfile profile) {
            var hunter=(HunterEntity)SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            BlockPos position=helper.absolutePos(new BlockPos(1,2,1));hunter.setPos(position.getX()+0.5,position.getY(),position.getZ()+0.5);
            hunter.setNoGravity(true);hunter.setNoAi(true);HunterPresenceManager.syncIdentity(profile,hunter,helper.getLevel().getGameTime());
            helper.assertTrue(helper.getLevel().addFreshEntity(hunter),"Real native hunter materializes in the test level");
            profile.presenceEntityId=hunter.getUUID();entities.add(hunter);return hunter;
        }
        @Override public void close() {
            for(var entity:entities)entity.discard();for(var profile:profiles)data.allHunterProfiles().remove(profile);
            carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();
        }
    }
}

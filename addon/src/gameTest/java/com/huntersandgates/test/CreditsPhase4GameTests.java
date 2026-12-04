package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.currency.CreditsLedger;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.currency.WorldCreditsSavedData;
import com.huntersandgates.currency.WorldCurrencyConfig;
import com.huntersandgates.currency.compat.LightmanCredits;
import com.huntersandgates.phone.PhoneBankService;
import com.huntersandgates.phone.PhoneFinance;
import com.huntersandgates.phone.PhoneFinanceService;
import com.huntersandgates.phone.PhoneItems;
import com.huntersandgates.phone.PhoneMarket;
import com.huntersandgates.phone.PhoneMarketService;
import com.huntersandgates.phone.PhoneNetwork;
import com.huntersandgates.phone.PhoneProfiles;
import com.huntersandgates.phone.SmartphoneItem;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.VehicleOwnershipService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real Phase 4 payment owners in each separately configured world.
 * Original native-Gold fixtures remain unchanged; these cases also run with the actual optional bank. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CreditsPhase4GameTests {
    private static final String BATCH = "huntersgates_phase4_currency";
    private static final double PRIVATE_GOLD = 7319.25;
    private CreditsPhase4GameTests() {}

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 160)
    public static void phase4GroceriesDeedsAndRentUseTheSelectedAccountWithoutChangingPrivateGold(GameTestHelper helper) throws Exception {
        try (var city = new Fixture(helper); var customer = TestHunters.unawakened(helper)) {
            fund(helper, customer, 100_000); city.online(customer.player, true);
            customer.player.setPos(Vec3.atCenterOf(city.shop.entrance()));
            int stock = city.state.business(city.shop.id()).stock().get(CityLifeState.Good.BREAD);
            long publicBefore = city.state.totalGold();
            helper.assertTrue(CityLifeService.buyGoods(customer.player, city.shop.id(), "bread", 3).ok(),
                    "The existing Phase 4 grocery service accepts the configured public account");
            wallet(helper, customer, 99_988);
            helper.assertTrue(customer.player.getInventory().countItem(Items.BREAD) == 3
                            && city.state.business(city.shop.id()).stock().get(CityLifeState.Good.BREAD) == stock - 3
                            && city.state.totalGold() == publicBefore + 12,
                    "One real purchase transfers finite stock, native items and exactly the funded price");
            var property = city.state.property(city.home.id()); long price = property.price();
            helper.assertTrue(CityLifeService.purchase(customer.player, property.id(), property.version()).ok(),
                    "The original property service transfers its actual furnished deed");
            wallet(helper, customer, 99_988 - price);
            helper.assertTrue(property.owner().id().equals(customer.player.getUUID()), "The native property record remains authoritative");
            long buyback = price * 4 / 5;
            helper.assertTrue(CityLifeService.sell(customer.player, property.id(), property.version()).ok(),
                    "The original public estate account funds the same deed's sale");
            wallet(helper, customer, 99_988 - price + buyback);
            helper.assertTrue(city.state.totalGold() == publicBefore + 12 + price - buyback,
                    "Public property revenue and player money conserve the purchase and funded buyback");
            var rental = city.state.property(city.hotel.id()); long fee = rental.nightlyRent() * 2;
            helper.assertTrue(CityLifeService.rent(customer.player, rental.id(), 2, rental.version()).ok(), "The original hotel lease accepts the same wallet");
            long expected = 99_988 - price + buyback - fee; wallet(helper, customer, expected);
            checkpoint(helper, city, customer.player);
            var restored = CityLifeService.state(city.level.getServer());
            helper.assertTrue(restored.property(rental.id()).renter().equals(customer.player.getUUID())
                            && restored.business(city.shop.id()).stock().get(CityLifeState.Good.BREAD) == stock - 3,
                    "The actual Society save round trip preserves rental ownership and finite shop stock");
            wallet(helper, customer, expected);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 160)
    public static void phase4PaidTicketOfflineRefundSurvivesNativeReloadAndSettlesOnlyOnce(GameTestHelper helper) throws Exception {
        try (var city = new Fixture(helper); var customer = TestHunters.unawakened(helper)) {
            fund(helper, customer, 1_000); city.online(customer.player, true);
            var server = city.level.getServer(); var transport = TransportService.state(server);
            var route = new TransportState.Route("credits/native_bus", city.shop.id(), city.hotel.id(), TransportState.Mode.BUS,
                    0, 96, 17, 20, 1, TransportState.ServiceStatus.READY, "explicit_paid_service", List.of());
            transport.register(route); customer.player.setPos(Vec3.atCenterOf(city.shop.entrance()));
            var booked = TransportService.requestPassengerTrip(customer.player, city.shop.id(), city.hotel.id(), Set.of(TransportState.Mode.BUS), 17);
            helper.assertTrue(booked.ok(), "The original ticket service charges its actual public-wallet bridge");
            wallet(helper, customer, 983);
            var actor = new TransportState.Actor(TransportState.ActorKind.PLAYER, customer.player.getUUID());
            helper.assertTrue(transport.trip(booked.tripId()).paid() == 17 && transport.trip(booked.tripId()).refundable() == 17,
                    "The paid amount is owned by the existing transport escrow");
            city.online(customer.player, false);
            var cancelled = TransportService.cancelTrip(server, customer.player.getUUID(), booked.tripId());
            helper.assertTrue(cancelled.ok() && transport.refund(actor) == 17 && cancelled.message().contains("retained"),
                    "An offline account keeps a funded native refund instead of claiming it was already paid");
            wallet(helper, customer, 983);
            checkpoint(helper, city, customer.player);
            transport = TransportService.state(server);
            helper.assertTrue(transport.refund(actor) == 17 && transport.trip(booked.tripId()).status() == TransportState.Status.CANCELLED,
                    "Native reload keeps the same cancelled ticket and its original payer's unpaid refund");
            city.online(customer.player, true);
            helper.assertTrue(TransportService.claimRefund(server, actor) && !TransportService.claimRefund(server, actor),
                    "Reconnection pays the original account exactly once");
            wallet(helper, customer, 1_000);
            helper.assertTrue(transport.refund(actor) == 0 && !TransportService.cancelTrip(server, customer.player.getUUID(), booked.tripId()).ok(),
                    "Repeated cancellation and refund collection cannot create a second payment");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 160)
    public static void phase4VehiclePurchaseAndRentalPreserveNativeOwnershipAndRejectRecipientOverflow(GameTestHelper helper) throws Exception {
        helper.assertTrue(ModList.get().isLoaded("automobility"), "This combined profile must load Phase 4's actual vehicle engine");
        try (var city = new Fixture(helper); var customer = TestHunters.unawakened(helper); var recipient = TestHunters.unawakened(helper)) {
            fund(helper, customer, 100_000); city.online(customer.player, true); city.online(recipient.player, true);
            customer.player.setPos(Vec3.atCenterOf(city.dealer.entrance()));
            var purchase = TransportService.purchaseVehicle(customer.player, city.dealer.id(), city.parking.id(), "huntersgates:city_car");
            helper.assertTrue(purchase.ok(), "The actual dealership uses its existing payment and registry path");
            wallet(helper, customer, 98_800);
            var transport = TransportService.state(city.level.getServer());
            var vehicle = transport.vehicle(purchase.tripId());
            helper.assertTrue(vehicle.owner().equals(new TransportState.Actor(TransportState.ActorKind.PLAYER, customer.player.getUUID()))
                            && vehicle.purchasePrice() == 1_200 && transport.revenue(0) == 1_200,
                    "Exactly one real registration and its finite purchase revenue remain with the existing owners");
            customer.player.setPos(Vec3.atCenterOf(city.parking.entrance()));
            var rental = VehicleOwnershipService.rent(customer.player, city.parking.id(), "huntersgates:city_car", 2);
            helper.assertTrue(rental.ok() && !VehicleOwnershipService.rent(customer.player, city.parking.id(), "huntersgates:city_car", 2).ok(),
                    "A native rental charges once and retains the existing one-rental rule");
            wallet(helper, customer, 98_680);
            helper.assertTrue(transport.vehicle(rental.tripId()).renter().equals(customer.player.getUUID()), "The actual rental registration retains its named renter");
            long maximum = WorldCredits.data(city.level.getServer()).ledger().backend() == CreditsLedger.Backend.LIGHTMANS_CURRENCY
                    ? LightmanCredits.NATIVE_EXACT_MAXIMUM : TransportState.MAX_MONEY;
            fund(helper, recipient, maximum - 10);
            var transfer = VehicleOwnershipService.class.getDeclaredMethod("transferMoney", net.minecraft.server.MinecraftServer.class,
                    TransportState.Actor.class, TransportState.Actor.class, long.class); transfer.setAccessible(true);
            var from = new TransportState.Actor(TransportState.ActorKind.PLAYER, customer.player.getUUID());
            var to = new TransportState.Actor(TransportState.ActorKind.PLAYER, recipient.player.getUUID());
            helper.assertTrue(!(boolean) transfer.invoke(null, city.level.getServer(), from, to, 100L),
                    "An over-capacity native recipient is rejected before debiting the original payer");
            wallet(helper, customer, 98_680); wallet(helper, recipient, maximum - 10);
            helper.assertTrue(transport.refund(from) == 0 && transport.vehicle(purchase.tripId()).equals(vehicle),
                    "Rejected settlement changes neither ownership nor either wallet and creates no unfunded refund");
            checkpoint(helper, city, customer.player);
            helper.assertTrue(TransportService.state(city.level.getServer()).vehicle(purchase.tripId()).equals(vehicle),
                    "The same registration survives the authoritative native save boundary");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 160)
    public static void phase4RefundRevisionExhaustionCannotPayBeforeRemovingItsNativeClaim(GameTestHelper helper) throws Exception {
        try (var city = new Fixture(helper); var customer = TestHunters.unawakened(helper)) {
            fund(helper, customer, 100); city.online(customer.player, true);
            var server = city.level.getServer(); var actor = new TransportState.Actor(TransportState.ActorKind.PLAYER, customer.player.getUUID());
            var transport = TransportService.state(server);
            helper.assertTrue(TransportService.spend(server, actor, 7) && transport.retainRefund(actor, 7),
                    "The fixture places already debited money in the existing transport refund owner");
            var tag = TransportCodec.encode(transport); tag.putLong("changes", Long.MAX_VALUE);
            var revision = TransportState.class.getDeclaredField("changes"); revision.setAccessible(true); revision.setLong(transport, Long.MAX_VALUE);
            helper.assertTrue(!TransportService.claimRefund(server, actor) && transport.refund(actor) == 7,
                    "An exhausted persisted revision cannot credit money before recording that its claim was paid");
            wallet(helper, customer, 93);
            var recovered = TransportCodec.decode(tag);
            helper.assertTrue(recovered.refund(actor) == 7 && !recovered.canClaimRefund(actor, 7),
                    "The exact bounded receipt remains intact after a native codec round trip");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 160)
    public static void phase4CharterRejectsExhaustedPersistenceBeforeAnyWalletDebit(GameTestHelper helper) throws Exception {
        try (var city = new Fixture(helper); var customer = TestHunters.unawakened(helper)) {
            fund(helper, customer, 1_000); city.online(customer.player, true);
            customer.player.setPos(Vec3.atCenterOf(city.shop.entrance()));
            var transport = TransportService.state(city.level.getServer());
            int routes = transport.routes().size(), vehicles = transport.vehicles().size(), trips = transport.trips().size();
            var revision = TransportState.class.getDeclaredField("changes"); revision.setAccessible(true);
            revision.setLong(transport, Long.MAX_VALUE - 2);
            var result = com.huntersandgates.transport.service.PrivateAirService.reserve(customer.player,
                    city.shop.id(), city.hotel.id(), 1, 1_000);
            helper.assertTrue(!result.ok() && result.message().equals("The bounded departure registry is full.")
                            && transport.routes().size() == routes && transport.vehicles().size() == vehicles && transport.trips().size() == trips
                            && transport.changes() == Long.MAX_VALUE - 2,
                    "The actual charter entry point refuses insufficient revision headroom before temporary route, native reservation or fare mutation");
            wallet(helper, customer, 1_000);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 160)
    public static void phase6SavingsUseTheSelectedBankAndPreservePrincipalWhenAuthorityOrSchemaIsUnavailable(GameTestHelper helper) throws Exception {
        try (var city = new Fixture(helper); var customer = TestHunters.unawakened(helper); var stranger = TestHunters.unawakened(helper)) {
            fund(helper, customer, 1_000); fund(helper, stranger, 100);
            city.online(customer.player, true); bindPhone(helper, customer);
            var view = PhoneFinanceService.open(customer.player);
            int deposit = financeAction(view, PhoneFinance.Action.DEPOSIT);
            helper.assertTrue(view.available() && view.savingsAvailable() && view.token() != null && deposit >= 0,
                    "The production finance app quotes savings against the configured public account");
            var request = new PhoneNetwork.FinanceRequest(view.token(), deposit, PhoneFinance.Action.DEPOSIT, 400);
            helper.assertTrue(!PhoneFinanceService.act(stranger.player, request).finance().available(),
                    "Another real player cannot spend a savings quote belonging to the account owner");
            var deposited = PhoneFinanceService.act(customer.player, request).finance();
            helper.assertTrue(deposited.available() && deposited.wallet() == 600 && deposited.savings() == 400
                            && customer.player.getData(PhoneProfiles.SAVINGS).equals("1:" + customer.player.getUUID() + ":400"),
                    "Deposit reserves precisely the debited principal in its unchanged owner-bound native attachment");
            wallet(helper, customer, 600); wallet(helper, stranger, 100); backingAccount(helper, customer, 600);
            helper.assertTrue(!PhoneFinanceService.act(customer.player, request).finance().available(), "A deposit quote cannot be replayed");
            wallet(helper, customer, 600);
            view = PhoneFinanceService.open(customer.player);
            int withdraw = financeAction(view, PhoneFinance.Action.WITHDRAW);
            helper.assertTrue(withdraw >= 0 && view.token() != null, "Funded principal is available for withdrawal");
            var withdrawn = PhoneFinanceService.act(customer.player,
                    new PhoneNetwork.FinanceRequest(view.token(), withdraw, PhoneFinance.Action.WITHDRAW, 150)).finance();
            helper.assertTrue(withdrawn.wallet() == 750 && withdrawn.savings() == 250
                            && withdrawn.wallet() + withdrawn.savings() == 1_000,
                    "Withdrawal returns existing principal to the same bank without interest or a second spendable balance");
            wallet(helper, customer, 750); backingAccount(helper, customer, 750);
            var quoted = PhoneFinanceService.open(customer.player);
            var pausedRequest = new PhoneNetwork.FinanceRequest(quoted.token(), financeAction(quoted, PhoneFinance.Action.WITHDRAW),
                    PhoneFinance.Action.WITHDRAW, 50);
            String principal = customer.player.getData(PhoneProfiles.SAVINGS);
            String configured = WorldCurrencyConfig.BACKEND.get(); double nativeGold = customer.state().golds;
            try {
                WorldCurrencyConfig.BACKEND.set(WorldCredits.data(city.level.getServer()).ledger().backend() == CreditsLedger.Backend.LEGACY ? "builtin" : "legacy");
                var refused = PhoneFinanceService.act(customer.player, pausedRequest);
                helper.assertTrue(!refused.finance().available() && !refused.bank().available()
                                && !PhoneFinanceService.open(customer.player).available()
                                && customer.player.getData(PhoneProfiles.SAVINGS).equals(principal) && customer.state().golds == nativeGold,
                        "An authority mismatch pauses an already quoted withdrawal without discarding principal or falling back to native Gold");
                backingAccount(helper, customer, 750);
            } finally { WorldCurrencyConfig.BACKEND.set(configured); }
            wallet(helper, customer, 750);
            quoted = PhoneFinanceService.open(customer.player);
            var stale = new PhoneNetwork.FinanceRequest(quoted.token(), financeAction(quoted, PhoneFinance.Action.DEPOSIT), PhoneFinance.Action.DEPOSIT, 1);
            String corrupt = "2:" + customer.player.getUUID() + ":250";
            customer.player.setData(PhoneProfiles.SAVINGS, corrupt);
            PhoneFinanceService.act(customer.player, stale);
            var blocked = PhoneFinanceService.open(customer.player);
            helper.assertTrue(!blocked.savingsAvailable() && financeAction(blocked, PhoneFinance.Action.DEPOSIT) < 0
                            && financeAction(blocked, PhoneFinance.Action.WITHDRAW) < 0
                            && customer.player.getData(PhoneProfiles.SAVINGS).equals(corrupt),
                    "A changed unknown principal schema is retained verbatim and cannot debit or withdraw through a stale quote");
            wallet(helper, customer, 750); backingAccount(helper, customer, 750);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 160)
    public static void phase6SelectedBankTransferRetainsRecipientEscrowAcrossReloadAndPausedCollection(GameTestHelper helper) throws Exception {
        try (var city = new Fixture(helper); var sender = TestHunters.unawakened(helper); var recipient = TestHunters.unawakened(helper)) {
            fund(helper, sender, 1_000); fund(helper, recipient, 100);
            city.online(sender.player, true); city.online(recipient.player, true);
            bindPhone(helper, sender); bindPhone(helper, recipient);
            var server = city.level.getServer(); var services = SocietyServices.state(server);
            var transfer = CommerceService.queuePlayerTransfer(sender.player, recipient.player, city.data, services.commerce(), 200);
            helper.assertTrue(transfer.ok() && services.commerce().payments().size() == 1,
                    "The new transfer service debits the selected authority into the original commerce escrow");
            var pending = services.commerce().payments().getFirst();
            helper.assertTrue(pending.owner.equals(CommerceState.Owner.player(recipient.player.getUUID())) && pending.amount == 200
                            && !CommerceService.claimProceeds(sender.player, city.data, services.commerce()).ok(),
                    "Only the named recipient owns the funded amount; the sender cannot recover another account's payment");
            wallet(helper, sender, 800); wallet(helper, recipient, 100);
            helper.assertTrue(!CommerceService.queuePlayerTransfer(sender.player, recipient.player, city.data, services.commerce(), 801).ok()
                            && services.commerce().payments().size() == 1,
                    "Insufficient selected-bank funds cannot use private Gold or create another unfunded transfer");
            wallet(helper, sender, 800);
            city.online(recipient.player, false); checkpoint(helper, city, recipient.player);
            services = SocietyServices.state(server);
            helper.assertTrue(services.commerce().payments().size() == 1 && services.commerce().payments().getFirst().id.equals(pending.id)
                            && services.commerce().payments().getFirst().owner.equals(pending.owner)
                            && services.commerce().payments().getFirst().amount == 200,
                    "The actual native Society save retains the original recipient, payment identity and funded value while offline");
            city.online(recipient.player, true);
            var quote = PhoneBankService.open(recipient.player, services);
            helper.assertTrue(quote.pending() == 200 && quote.wallet() == 100 && quote.token() != null,
                    "The bank separates funded pending transfers from spendable money");
            helper.assertTrue(!PhoneBankService.collect(sender.player, quote.token()).available(), "A recipient's collection quote cannot be used by the sender");
            String configured = WorldCurrencyConfig.BACKEND.get(); double nativeGold = recipient.state().golds;
            try {
                WorldCurrencyConfig.BACKEND.set(WorldCredits.data(server).ledger().backend() == CreditsLedger.Backend.LEGACY ? "builtin" : "legacy");
                helper.assertTrue(!PhoneBankService.collect(recipient.player, quote.token()).available()
                                && services.commerce().payments().size() == 1
                                && services.commerce().payments().getFirst().id.equals(pending.id) && recipient.state().golds == nativeGold,
                        "A paused account retains its exact funded transfer and never collects through private Gold");
                backingAccount(helper, recipient, 100);
            } finally { WorldCurrencyConfig.BACKEND.set(configured); }
            quote = PhoneBankService.open(recipient.player, services);
            var paid = PhoneBankService.collect(recipient.player, quote.token());
            helper.assertTrue(paid.wallet() == 300 && paid.pending() == 0 && services.commerce().payments().isEmpty()
                            && !PhoneBankService.collect(recipient.player, quote.token()).available(),
                    "Reopening after recovery settles the original recipient exactly once");
            wallet(helper, sender, 800); wallet(helper, recipient, 300);
            backingAccount(helper, sender, 800); backingAccount(helper, recipient, 300);
            helper.assertTrue(WorldCredits.balance(sender.player) + WorldCredits.balance(recipient.player) == 1_100,
                    "The two real selected accounts conserve the original transfer total");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 160)
    public static void phase6FixedPricePhoneTradeUsesTheSelectedBankAndPreservesOriginalItemAndSellerProceeds(GameTestHelper helper) throws Exception {
        try (var city = new Fixture(helper); var seller = TestHunters.unawakened(helper); var buyer = TestHunters.unawakened(helper)) {
            fund(helper, seller, 100); fund(helper, buyer, 500);
            city.online(seller.player, true); city.online(buyer.player, true);
            bindPhone(helper, seller); bindPhone(helper, buyer);
            seller.player.setItemSlot(EquipmentSlot.OFFHAND, seller.player.getMainHandItem().copy());
            var original = new ItemStack(Items.DIAMOND_SWORD); original.setDamageValue(47);
            original.set(DataComponents.CUSTOM_NAME, Component.literal("Credits Blade"));
            seller.player.setItemSlot(EquipmentSlot.MAINHAND, original.copy());
            var server = city.level.getServer(); var services = SocietyServices.state(server);
            var publicListing = SocietyPortal.handle(seller.player,
                    new SocietyNetwork.Request(1, 0, SocietyView.Page.MARKET, 0, "browse", "auctions", ""));
            helper.assertTrue(publicListing.rows().stream().anyMatch(row -> row.id().equals("fixed-listing")
                            && row.lines().contains("Credits Blade ×1")),
                    "The actual public market preserves an arbitrary held-item name containing Credits in every world currency");
            var listing = PhoneMarketService.open(seller.player, services);
            int index = marketAction(listing, PhoneMarket.Action.OPEN_FIXED_PRICE);
            helper.assertTrue(index >= 0 && listing.token() != null, "The real offhand phone quotes the exact held original at fixed price");
            PhoneMarketService.act(seller.player, new PhoneNetwork.MarketRequest(listing.token(), index, PhoneMarket.Action.OPEN_FIXED_PRICE, 175, 3));
            helper.assertTrue(services.commerce().lots().size() == 1 && seller.player.getMainHandItem().isEmpty(),
                    "Listing transfers one exact item into the existing native warehouse without moving money");
            var lot = services.commerce().lots().getFirst(); UUID lotId = lot.id;
            helper.assertTrue(lot.status == CommerceState.LotStatus.FIXED_PRICE && lot.reserve == 175
                            && ItemStack.matches(original, ItemStack.parseOptional(server.registryAccess(), lot.stack)),
                    "Fixed-price escrow preserves original components and the quoted total");
            var publicPrice = SocietyPortal.handle(buyer.player,
                    new SocietyNetwork.Request(2, 0, SocietyView.Page.MARKET, 0, "browse", "auctions", ""));
            helper.assertTrue(publicPrice.rows().stream().anyMatch(row -> row.id().equals(lotId.toString())
                            && row.title().equals("Credits Blade ×1")
                            && row.lines().contains("Fixed price · 175 " + WorldCredits.unitLabel(buyer.player) + " total")),
                    "The market formats only its price unit while preserving the original named item and appended metadata");
            wallet(helper, seller, 100); wallet(helper, buyer, 500);
            helper.assertTrue(!CommerceService.buyFixedPrice(buyer.player, city.data, services.commerce(), lotId, 174).ok()
                            && !CommerceService.buyFixedPrice(seller.player, city.data, services.commerce(), lotId, 175).ok(),
                    "A changed price or seller self-purchase is rejected before any selected-bank debit");
            var offer = PhoneMarketService.open(buyer.player, services);
            var buy = new PhoneNetwork.MarketRequest(offer.token(), marketAction(offer, PhoneMarket.Action.BUY_FIXED_PRICE), PhoneMarket.Action.BUY_FIXED_PRICE);
            String configured = WorldCurrencyConfig.BACKEND.get(); double nativeGold = buyer.state().golds;
            try {
                WorldCurrencyConfig.BACKEND.set(WorldCredits.data(server).ledger().backend() == CreditsLedger.Backend.LEGACY ? "builtin" : "legacy");
                var refused = PhoneMarketService.act(buyer.player, buy);
                helper.assertTrue(!refused.bank().available() && lot.status == CommerceState.LotStatus.FIXED_PRICE
                                && lot.owner.equals(CommerceState.Owner.player(seller.player.getUUID()))
                                && services.commerce().payments().isEmpty() && buyer.state().golds == nativeGold,
                        "A paused bank cannot buy the original, create seller proceeds or fall back to native Gold");
                backingAccount(helper, buyer, 500);
            } finally { WorldCurrencyConfig.BACKEND.set(configured); }
            offer = PhoneMarketService.open(buyer.player, services);
            buy = new PhoneNetwork.MarketRequest(offer.token(), marketAction(offer, PhoneMarket.Action.BUY_FIXED_PRICE), PhoneMarket.Action.BUY_FIXED_PRICE);
            PhoneMarketService.act(buyer.player, buy);
            helper.assertTrue(lot.status == CommerceState.LotStatus.STORED && lot.owner.equals(CommerceState.Owner.player(buyer.player.getUUID()))
                            && services.commerce().payments().size() == 1 && services.commerce().payments().getFirst().amount == 175
                            && services.commerce().payments().getFirst().owner.equals(CommerceState.Owner.player(seller.player.getUUID())),
                    "One selected-bank debit transfers the original ownership and funds one seller-owned payable");
            helper.assertTrue(!PhoneMarketService.act(buyer.player, buy).market().available(), "The phone purchase cannot replay");
            wallet(helper, buyer, 325); wallet(helper, seller, 100);
            checkpoint(helper, city, buyer.player); services = SocietyServices.state(server);
            helper.assertTrue(services.commerce().lot(lotId).owner.equals(CommerceState.Owner.player(buyer.player.getUUID()))
                            && ItemStack.matches(original, ItemStack.parseOptional(server.registryAccess(), services.commerce().lot(lotId).stack))
                            && services.commerce().payments().size() == 1,
                    "Native reload retains the bought original and the separately funded seller claim");
            helper.assertTrue(CommerceService.claimLot(buyer.player, city.data, services.commerce(), lotId).ok()
                            && !CommerceService.claimLot(buyer.player, city.data, services.commerce(), lotId).ok(),
                    "Only one original item can leave the warehouse");
            int originals = 0;
            for (int slot = 0; slot < buyer.player.getInventory().getContainerSize(); slot++)
                if (ItemStack.matches(original, buyer.player.getInventory().getItem(slot))) originals++;
            helper.assertTrue(originals == 1, "The buyer receives exactly one original with its custom name and wear");
            var proceeds = PhoneBankService.open(seller.player, services);
            helper.assertTrue(proceeds.pending() == 175 && proceeds.token() != null, "The seller collects the funded original claim through Banking");
            var paid = PhoneBankService.collect(seller.player, proceeds.token());
            helper.assertTrue(paid.wallet() == 275 && paid.pending() == 0
                            && !PhoneBankService.collect(seller.player, proceeds.token()).available(),
                    "The selected seller bank is credited once, after its original payable is collected");
            wallet(helper, buyer, 325); wallet(helper, seller, 275);
            backingAccount(helper, buyer, 325); backingAccount(helper, seller, 275);
            helper.assertTrue(services.commerce().payments().isEmpty()
                            && WorldCredits.balance(buyer.player) + WorldCredits.balance(seller.player) == 600,
                    "Completed fixed-price trade conserves both selected accounts and leaves no spendable escrow duplicate");
        }
        helper.succeed();
    }

    private static void bindPhone(GameTestHelper helper, TestHunters owner) {
        var phone = new ItemStack(PhoneItems.SMARTPHONE.get());
        owner.player.setItemSlot(EquipmentSlot.MAINHAND, phone);
        phone.getItem().use(owner.player.level(), owner.player, InteractionHand.MAIN_HAND);
        helper.assertTrue(SmartphoneItem.ownedBy(owner.player.getMainHandItem(), owner.player),
                "Actual held-item use binds the smartphone to the authenticated native player");
    }
    private static int financeAction(PhoneFinance.View view, PhoneFinance.Action action) {
        for (int i = 0; i < view.rows().size(); i++) if (view.rows().get(i).action() == action) return i;
        return -1;
    }
    private static int marketAction(PhoneMarket.View view, PhoneMarket.Action action) {
        for (int i = 0; i < view.rows().size(); i++) if (view.rows().get(i).action() == action) return i;
        return -1;
    }
    /** Inspect the actual selected authority even while the public entry point is paused. */
    private static void backingAccount(GameTestHelper helper, TestHunters fixture, long expected) {
        var saved = WorldCredits.data(helper.getLevel().getServer());
        switch (saved.ledger().backend()) {
            case LEGACY -> helper.assertTrue(fixture.state().golds == expected + 0.25, "The preserved native wallet retains its exact fractional amount");
            case BUILTIN -> helper.assertTrue(saved.ledger().balance(fixture.player.getUUID()) == expected, "The persisted built-in authority retains its exact amount");
            case LIGHTMANS_CURRENCY -> {
                NativeBank.checkpoint(helper, fixture.player, expected);
                helper.assertTrue(saved.ledger().accounts().isEmpty(), "Native bank payments cannot create a spendable built-in mirror");
            }
        }
    }

    private static void fund(GameTestHelper helper, TestHunters fixture, long amount) {
        fixture.state().golds = WorldCredits.usesCredits(fixture.player) ? PRIVATE_GOLD : amount + 0.25;
        if (WorldCredits.usesCredits(fixture.player)) helper.assertTrue(WorldCredits.add(fixture.player, amount), "Explicit disposable fixture funds the selected Credits authority");
        wallet(helper, fixture, amount);
    }
    private static void wallet(GameTestHelper helper, TestHunters fixture, long expected) {
        helper.assertTrue(PlayerGuildFunds.balance(fixture.player) == expected && WorldCredits.balance(fixture.player) == expected,
                "The unchanged native payment entry point and selected public-wallet service agree exactly");
        helper.assertTrue(fixture.state().golds == (WorldCredits.usesCredits(fixture.player) ? PRIVATE_GOLD : expected + 0.25),
                "Credits preserve private fractional Gold; legacy worlds preserve their original fractional wallet semantics");
    }
    private static void checkpoint(GameTestHelper helper, Fixture city, ServerPlayer player) throws Exception {
        var before = WorldCredits.balance(player);
        var wallet = WorldCredits.data(city.level.getServer());
        var restoredWallet = WorldCreditsSavedData.load(wallet.save(new CompoundTag(), city.level.registryAccess()), city.level.registryAccess());
        helper.assertTrue(restoredWallet.healthy() && restoredWallet.ledger().backend() == wallet.ledger().backend(), "The persisted currency authority remains the same across native NBT");
        if (wallet.ledger().backend() == CreditsLedger.Backend.BUILTIN)
            helper.assertTrue(restoredWallet.ledger().balance(player.getUUID()) == before, "The actual built-in wallet checkpoint retains the paid balance");
        if (wallet.ledger().backend() == CreditsLedger.Backend.LIGHTMANS_CURRENCY) NativeBank.checkpoint(helper, player, before);
        var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class); load.setAccessible(true);
        var restored = (HunterSocietySavedData) load.invoke(null, city.data.save(new CompoundTag(), city.level.registryAccess()), city.level.registryAccess());
        city.carrier.hg$setServices(((SocietyServicesCarrier)(Object)restored).hg$getServices());
    }
    private static final class NativeBank {
        static void checkpoint(GameTestHelper helper, ServerPlayer player, long expected) {
            var bank = io.github.lightman314.lightmanscurrency.api.money.bank.reference.builtin.PlayerBankReference.of(player.getUUID()).get();
            helper.assertTrue(bank instanceof io.github.lightman314.lightmanscurrency.common.bank.BankAccount,
                    "The pinned personal bank must expose its published native account save format");
            var saved = ((io.github.lightman314.lightmanscurrency.common.bank.BankAccount)bank).save(helper.getLevel().registryAccess());
            var restored = new io.github.lightman314.lightmanscurrency.common.bank.BankAccount(saved, helper.getLevel().registryAccess());
            var unit = io.github.lightman314.lightmanscurrency.api.money.value.builtin.CoinValue.fromNumber(LightmanCredits.CHAIN, 1);
            helper.assertTrue(restored.getMoneyStorage().valueOf(unit.getUniqueName()).getCoreValue() == expected
                            && restored.save(helper.getLevel().registryAccess()).equals(saved),
                    "The actual Lightman account format retains the balance produced by the Phase 4 service");
        }
    }

    /** Same bounded native infrastructure fixture contract as the existing city tests, without registering their old payment holders in the focused bank run. */
    private static final class Fixture implements AutoCloseable {
        final ServerLevel level; final HunterSocietySavedData data; final SocietyServicesCarrier carrier;
        final SocietyServicesState previous; final Tag quarantine; final CityLifeState state;
        final Map<ServerLevel, InfrastructureSavedData> active; final InfrastructureSavedData oldInfrastructure;
        final List<ServerPlayer> registered = new ArrayList<>();
        final InfrastructurePlan.Facility home, hotel, shop, dealer, parking;
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper) throws Exception {
            level = helper.getLevel(); data = HunterSocietySavedData.get(level); carrier = (SocietyServicesCarrier)(Object)data;
            previous = carrier.hg$getServices(); quarantine = carrier.hg$getQuarantinedServices(); carrier.hg$setServices(new SocietyServicesState()); carrier.hg$setQuarantinedServices(null);
            state = SocietyServices.state(level.getServer()).cityLife();
            var field = InfrastructureServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            active = (Map<ServerLevel, InfrastructureSavedData>)field.get(null); oldInfrastructure = active.remove(level);
            int x = 100_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(), 1_000) * 512;
            int z = 100_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(), 1_000) * 512;
            home = facility(FacilityKind.PENTHOUSE, x, z); hotel = facility(FacilityKind.HOTEL, x + 64, z);
            shop = facility(FacilityKind.SHOP, x + 128, z); dealer = facility(FacilityKind.DEALERSHIP, x + 256, z); parking = facility(FacilityKind.PARKING, x + 384, z);
            var constructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class, List.class, List.class, List.class); constructor.setAccessible(true);
            var plan = (InfrastructurePlan)constructor.newInstance(7L, "a".repeat(64), "b".repeat(64), List.of(home, hotel, shop, dealer, parking), List.of(), List.of());
            var checkpoint = InfrastructureSavedData.create(plan); state.bind(plan.fingerprint());
            for (var facility : plan.facilities()) {
                for (int cx = Math.floorDiv(facility.footprint().minX(),16); cx <= Math.floorDiv(facility.footprint().maxX(),16); cx++)
                    for (int cz = Math.floorDiv(facility.footprint().minZ(),16); cz <= Math.floorDiv(facility.footprint().maxZ(),16); cz++) { level.getChunk(cx,cz); checkpoint.markComplete(cx,cz); }
                state.registerFacility(facility.id(),facility.kind().name(),0,0,facility.address());
                var at = facility.entrance(); level.setBlock(at.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                level.setBlock(at,Blocks.AIR.defaultBlockState(),3); level.setBlock(at.above(),Blocks.AIR.defaultBlockState(),3);
            }
            active.put(level,checkpoint);
        }
        private InfrastructurePlan.Facility facility(FacilityKind kind, int x, int z) {
            var footprint = new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
            return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,footprint,80,Direction.NORTH,
                    InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,80));
        }
        @SuppressWarnings("unchecked") void online(ServerPlayer player, boolean present) throws Exception {
            var field = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID"); field.setAccessible(true);
            var players = (Map<UUID,ServerPlayer>)field.get(level.getServer().getPlayerList());
            if (present) { players.put(player.getUUID(),player); if (!registered.contains(player)) registered.add(player); }
            else players.remove(player.getUUID(),player);
        }
        @Override public void close() {
            for (var citizen : state.civilians()) { var view = level.getEntity(citizen.id()); if (view != null) view.discard(); }
            CityLifeService.stopped(level.getServer()); active.remove(level); if (oldInfrastructure != null) active.put(level,oldInfrastructure);
            try { for (var player : registered) online(player,false); } catch (Exception failure) { throw new AssertionError(failure); }
            carrier.hg$setServices(previous); carrier.hg$setQuarantinedServices(quarantine); data.setDirty();
        }
    }
}

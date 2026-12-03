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
import com.huntersandgates.currency.compat.LightmanCredits;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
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
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

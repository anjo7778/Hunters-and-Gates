package com.huntersandgates.transport.service;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.nio.file.Path;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class FoodFreightBookingTest {
    private static final String STORE = "f/0/0/shop/0", SOURCE = "warehouse", ORIGIN = "parking/source", TERMINAL = "parking/store";
    private static final UUID DRIVER = new UUID(0, 41);
    private static final FoodEconomy.Position DOCK = new FoodEconomy.Position("minecraft:overworld", 0, 64, 0);
    private static final FoodEconomy.Position DOOR = new FoodEconomy.Position("minecraft:overworld", 300, 64, 0);
    private record Fixture(FoodEconomy food, FoodEconomy savedFood, CityLifeState city, CityLifeState savedCity,
                           TransportState transport, FoodEconomy.CitySupplyManifest source) {
        BusinessFreightManifest manifest() { return BusinessFreightManifest.from(source, ORIGIN, TERMINAL); }
        FoodFreightBooking.Result book() { return FoodFreightBooking.book(food, savedFood, city, savedCity, transport,
                source, ORIGIN, TERMINAL, List.of(transport.route("native-service/freight/one")), 10, 25); }
    }
    private static Fixture fixture() { return fixture(Mode.FREIGHT_ROAD); }
    private static Fixture fixture(Mode mode) {
        var food = new FoodEconomy(); food.addBusiness(SOURCE, FoodEconomy.BusinessKind.WAREHOUSE, "Warehouse", DOCK, 100, 128, 0);
        food.addCitizen(DRIVER, "Driver", FoodEconomy.CitizenKind.CIVILIAN, DOCK, 30);
        food.assignWorker(DRIVER, SOURCE, FoodEconomy.WorkerRole.DRIVER, 0, 0);
        food.importStock(SOURCE, "minecraft:bread", 8); food.tick(0, 128, FoodEconomy.UNLOADED);
        var city = new CityLifeState(); assertTrue(city.bind("a".repeat(64)));
        assertTrue(city.registerFacility(STORE, "SHOP", 0, 0, "Market"));
        assertTrue(city.bindFiniteFoodSupplier(STORE, SOURCE));
        var source = food.requestCitySupply(SOURCE, STORE, DOOR, "minecraft:bread", 8, 100);
        assertNotNull(source);
        var transport = new TransportState(); transport.register(route(mode, ServiceStatus.READY));
        return new Fixture(food, FoodEconomy.fromJson(food.toJson()), city, copy(city), transport, source);
    }
    private static Route route(Mode mode, ServiceStatus status) {
        return new Route("native-service/freight/one", ORIGIN, TERMINAL, mode, 0, 300, 25, 30, 1, status, "original-road", List.of("cell/0/0"));
    }
    private static CityLifeState copy(CityLifeState city) { return CityLifeCodec.decode(CityLifeCodec.encode(city)); }
    private static void rejectedUnchanged(Fixture f, java.util.function.Supplier<FoodFreightBooking.Result> action) {
        var food = f.food.toJson(); String city = CityLifeCodec.encode(f.city);
        var trips = f.transport.trips(); long revision = f.transport.changes();
        assertEquals(FoodFreightBooking.Decision.REJECTED, action.get().decision());
        assertEquals(food, f.food.toJson()); assertEquals(city, CityLifeCodec.encode(f.city));
        assertEquals(trips, f.transport.trips()); assertEquals(revision, f.transport.changes());
    }
    @Test void canonicalManifestBindsEverySourceFieldAndBothOriginalTerminals() {
        var f = fixture(); var source = f.source; var manifest = f.manifest();
        assertEquals(manifest, BusinessFreightManifest.parse(manifest.cargo()));
        assertEquals(CityLifeState.businessAccount(STORE), manifest.payer());
        assertEquals(manifest, BusinessFreightManifest.from(source, ORIGIN, TERMINAL));
        var variants = List.of(
                new FoodEconomy.CitySupplyManifest(source.sequence() + 1, SOURCE, STORE, source.commodity(), 8, source.payment(), DOOR),
                new FoodEconomy.CitySupplyManifest(source.sequence(), "warehouse-other", STORE, source.commodity(), 8, source.payment(), DOOR),
                new FoodEconomy.CitySupplyManifest(source.sequence(), SOURCE, "f/0/0/shop/1", source.commodity(), 8, source.payment(), DOOR),
                new FoodEconomy.CitySupplyManifest(source.sequence(), SOURCE, STORE, "minecraft:apple", 8, source.payment(), DOOR),
                new FoodEconomy.CitySupplyManifest(source.sequence(), SOURCE, STORE, source.commodity(), 7, source.payment(), DOOR),
                new FoodEconomy.CitySupplyManifest(source.sequence(), SOURCE, STORE, source.commodity(), 8, source.payment() + 1, DOOR),
                new FoodEconomy.CitySupplyManifest(source.sequence(), SOURCE, STORE, source.commodity(), 8, source.payment(), new FoodEconomy.Position("minecraft:the_nether", 300, 64, 0)),
                new FoodEconomy.CitySupplyManifest(source.sequence(), SOURCE, STORE, source.commodity(), 8, source.payment(), new FoodEconomy.Position("minecraft:overworld", 301, 64, 0)),
                new FoodEconomy.CitySupplyManifest(source.sequence(), SOURCE, STORE, source.commodity(), 8, source.payment(), new FoodEconomy.Position("minecraft:overworld", 300, 65, 0)),
                new FoodEconomy.CitySupplyManifest(source.sequence(), SOURCE, STORE, source.commodity(), 8, source.payment(), new FoodEconomy.Position("minecraft:overworld", 300, 64, 1)));
        var identities = new HashSet<UUID>(); identities.add(manifest.tripId());
        for (var variant : variants) assertTrue(identities.add(BusinessFreightManifest.from(variant, ORIGIN, TERMINAL).tripId()));
        assertTrue(identities.add(BusinessFreightManifest.from(source, "parking/other", TERMINAL).tripId()));
        assertTrue(identities.add(BusinessFreightManifest.from(source, ORIGIN, "parking/other").tripId()));
        assertThrows(IllegalArgumentException.class, () -> BusinessFreightManifest.from(source, ORIGIN, ORIGIN));
        assertNull(BusinessFreightManifest.parse(manifest.cargo().replace("/" + source.sequence() + "/", "/0" + source.sequence() + "/")));
        assertNull(BusinessFreightManifest.parse(manifest.cargo().toUpperCase()));
        assertNull(BusinessFreightManifest.parse(manifest.cargo() + "/")); assertNull(BusinessFreightManifest.parse("food_freight_v1/invalid"));
    }
    @Test void originalBusinessFundsOneTicketWithoutCopyingOrRetiringCargo() {
        var f = fixture(); long money = f.food.totalMoney() + f.city.totalGold(), cash = f.city.business(STORE).cash();
        var source = f.food.toJson(); var stock = f.city.business(STORE).stock();
        var result = f.book(); assertEquals(FoodFreightBooking.Decision.CREATED, result.decision());
        assertTrue(f.manifest().matches(result.trip())); assertEquals(25, result.trip().paid());
        assertEquals(cash - 25, f.city.business(STORE).cash());
        assertEquals(money, f.food.totalMoney() + f.city.totalGold() + result.trip().refundable());
        assertEquals(source, f.food.toJson()); assertEquals(stock, f.city.business(STORE).stock());
        assertEquals(8, f.food.totalCommodity("minecraft:bread")); assertEquals(1, f.food.shipments().size());
        assertEquals(CitySupplyRecovery.Source.RESERVED, f.food.citySupplyEvidence(f.source));
    }
    @Test void exactRetryReusesOriginalTicketWithoutAnotherCashMutation() {
        var f = fixture(); var original = f.book().trip();
        String city = CityLifeCodec.encode(f.city); long transportRevision = f.transport.changes();
        for (int i = 0; i < 4; i++) {
            var result = f.book(); assertEquals(FoodFreightBooking.Decision.EXISTING, result.decision()); assertSame(original, result.trip());
        }
        var reopened = new Fixture(FoodEconomy.fromJson(f.food.toJson()), FoodEconomy.fromJson(f.savedFood.toJson()),
                copy(f.city), copy(f.city), TransportCodec.decode(TransportCodec.encode(f.transport)), f.source);
        assertEquals(FoodFreightBooking.Decision.EXISTING, reopened.book().decision());
        assertEquals(city, CityLifeCodec.encode(reopened.city)); assertEquals(city, CityLifeCodec.encode(f.city));
        assertEquals(transportRevision, f.transport.changes()); assertEquals(1, f.transport.trips().size());
    }
    @Test void missingPrimaryReservationOrDurableEnrollmentCannotDebit() {
        var f = fixture(); var absent = new FoodEconomy();
        rejectedUnchanged(f, () -> FoodFreightBooking.book(f.food, absent, f.city, f.savedCity, f.transport,
                f.source, ORIGIN, TERMINAL, List.of(f.transport.route("native-service/freight/one")), 10, 25));
        var unbound = new CityLifeState(); unbound.bind("a".repeat(64)); unbound.registerFacility(STORE, "SHOP", 0, 0, "Market");
        rejectedUnchanged(f, () -> FoodFreightBooking.book(f.food, f.savedFood, f.city, unbound, f.transport,
                f.source, ORIGIN, TERMINAL, List.of(f.transport.route("native-service/freight/one")), 10, 25));
        var altered = new FoodEconomy.CitySupplyManifest(f.source.sequence(), SOURCE, STORE, "minecraft:bread", 7, f.source.payment(), DOOR);
        rejectedUnchanged(f, () -> FoodFreightBooking.book(f.food, f.savedFood, f.city, f.savedCity, f.transport,
                altered, ORIGIN, TERMINAL, List.of(f.transport.route("native-service/freight/one")), 10, 25));
    }
    @Test void invoiceAndFareMustBothFitOriginalCashBeforeBooking() {
        var f = fixture(); var payer = f.manifest().payer();
        assertTrue(f.city.spendBusiness(payer, f.city.balanceBusiness(payer) - f.source.payment() - 24));
        rejectedUnchanged(f, f::book);
        assertTrue(f.city.creditBusiness(payer, 1));
        assertEquals(FoodFreightBooking.Decision.CREATED, f.book().decision());
        assertEquals(f.source.payment(), f.city.balanceBusiness(payer));
    }
    @Test void invoiceAndFareMustBothFitOriginalExternalOutflowCapacity() {
        var f = fixture(); var json = JsonParser.parseString(CityLifeCodec.encode(f.city)).getAsJsonObject();
        long flow = CityLifeState.MAX_MONEY - f.source.payment();
        json.addProperty("externalInflow", flow); json.addProperty("externalOutflow", flow);
        var city = CityLifeCodec.decode(json.toString());
        var exhausted = new Fixture(f.food, f.savedFood, city, copy(city), f.transport, f.source);
        rejectedUnchanged(exhausted, exhausted::book);
        long roomForBoth = flow - 25;
        json.addProperty("externalInflow", roomForBoth); json.addProperty("externalOutflow", roomForBoth);
        var funded = CityLifeCodec.decode(json.toString());
        var exact = new Fixture(f.food, f.savedFood, funded, copy(funded), f.transport, f.source);
        assertEquals(FoodFreightBooking.Decision.CREATED, exact.book().decision());
        assertEquals(CityLifeState.MAX_MONEY - f.source.payment(), funded.externalOutflow());
        assertEquals(CityLifeState.FoodIntakeResult.ACCEPTED, funded.quoteFoodIntake(
                com.huntersandgates.food.economy.CitySupplyCoordinator.receipt(f.source), CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
    }
    @Test void routeClosureProvisioningWrongModeBudgetAndRevisionRejectBeforeDebit() {
        for (ServiceStatus status : List.of(ServiceStatus.CLOSED, ServiceStatus.PLANNED, ServiceStatus.PROVISIONED, ServiceStatus.FAILED)) {
            var f = fixture(); f.transport.register(route(Mode.FREIGHT_ROAD, status)); rejectedUnchanged(f, f::book);
        }
        var rail = fixture(Mode.FREIGHT_RAIL); rejectedUnchanged(rail, rail::book);
        var blocked = fixture(); blocked.transport.closeRoad("cell/0/0", true); rejectedUnchanged(blocked, blocked::book);
        var exhausted = fixture(); exhausted.transport.changes = Long.MAX_VALUE; rejectedUnchanged(exhausted, exhausted::book);
        var budget = fixture(); rejectedUnchanged(budget, () -> FoodFreightBooking.book(budget.food, budget.savedFood, budget.city,
                budget.savedCity, budget.transport, budget.source, ORIGIN, TERMINAL,
                List.of(budget.transport.route("native-service/freight/one")), 10, 24));
    }
    @Test void malformedBusinessTicketsCannotBypassManifestAndOriginalRoadShape() {
        var f = fixture(); var m = f.manifest(); var route = f.transport.route("native-service/freight/one");
        assertFalse(f.transport.canBook(UUID.randomUUID(), m.actor(), Purpose.FREIGHT, List.of(route), 10, m.cargo()));
        assertFalse(f.transport.canBook(m.tripId(), new Actor(ActorKind.BUSINESS, UUID.randomUUID()), Purpose.FREIGHT, List.of(route), 10, m.cargo()));
        assertFalse(f.transport.canBook(m.tripId(), new Actor(ActorKind.PLAYER, m.payer()), Purpose.FREIGHT, List.of(route), 10, m.cargo()));
        assertFalse(f.transport.canBook(m.tripId(), m.actor(), Purpose.PERSONAL, List.of(route), 10, m.cargo()));
        assertFalse(f.transport.canBook(m.tripId(), m.actor(), Purpose.FREIGHT, List.of(route), 10, ""));
        assertFalse(f.transport.canBook(m.tripId(), m.actor(), Purpose.FREIGHT, List.of(route), 10, m.cargo() + "x"));
        var rail = fixture(Mode.FREIGHT_RAIL);
        assertFalse(rail.transport.canBook(m.tripId(), m.actor(), Purpose.FREIGHT, List.of(rail.transport.route(route.id())), 10, m.cargo()));
        assertTrue(f.transport.trips().isEmpty());
    }
    @Test void cancellationRefundReturnsOnceToOriginalBusinessAndKeepsCargoReserved() {
        var f = fixture(); long cash = f.city.business(STORE).cash(); var food = f.food.toJson();
        var trip = f.book().trip(); assertTrue(f.transport.cancel(trip.actor(), trip.id(), 10));
        assertEquals(25, f.transport.refund(trip.actor()));
        assertEquals(FoodFreightBooking.Decision.EXISTING, f.book().decision());
        assertEquals(Status.CANCELLED, f.transport.trip(trip.id()).status());
        assertFalse(FoodFreightBooking.claimRefund(f.city, f.transport, new Actor(ActorKind.CIVILIAN, trip.actor().id())));
        assertTrue(FoodFreightBooking.claimRefund(f.city, f.transport, trip.actor()));
        assertFalse(FoodFreightBooking.claimRefund(f.city, f.transport, trip.actor()));
        assertEquals(cash, f.city.business(STORE).cash()); assertEquals(0, f.transport.refund(trip.actor()));
        assertEquals(food, f.food.toJson()); assertEquals(1, f.transport.trips().size());
        assertEquals(CitySupplyRecovery.Source.RESERVED, f.food.citySupplyEvidence(f.source));
    }
    @Test void cancelledManifestCannotBookASecondTicketByChangingTerminals() {
        var f = fixture(); var original = f.book().trip(); assertTrue(f.transport.cancel(original.actor(), original.id(), 10));
        var route = new Route("native-service/freight/other", "parking/other", TERMINAL, Mode.FREIGHT_ROAD, 0, 400, 25, 40, 1,
                ServiceStatus.READY, "original-road-other", List.of("cell/1/0")); f.transport.register(route);
        rejectedUnchanged(f, () -> FoodFreightBooking.book(f.food, f.savedFood, f.city, f.savedCity, f.transport, f.source,
                route.origin(), route.destination(), List.of(route), 11, 25));
        var altered = BusinessFreightManifest.from(f.source, route.origin(), route.destination());
        assertFalse(f.transport.canBook(altered.tripId(), altered.actor(), Purpose.FREIGHT, List.of(route), 11, altered.cargo()));
        assertEquals(1, f.transport.trips().size()); assertEquals(25, f.transport.refund(original.actor()));
    }
    @Test void unloadedBusinessFreightNeverMovesOrEarnsFareFromElapsedTime() {
        var f = fixture(); var original = f.book().trip(); long revision = f.transport.changes();
        for (long cycle : new long[]{11, 100, 10_000, Long.MAX_VALUE}) f.transport.advanceOffscreen(original.id(), cycle);
        assertSame(original, f.transport.trip(original.id())); assertEquals(0, f.transport.revenue(0));
        assertEquals(25, f.transport.trip(original.id()).refundable()); assertEquals(revision, f.transport.changes());
        assertEquals(CitySupplyRecovery.Source.RESERVED, f.food.citySupplyEvidence(f.source));
    }
    @Test void exhaustedTransportRefundRevisionKeepsOriginalCreditUnchanged() {
        var f = fixture(); var trip = f.book().trip(); assertTrue(f.transport.cancel(trip.actor(), trip.id(), 10));
        f.transport.changes = Long.MAX_VALUE; String city = CityLifeCodec.encode(f.city);
        assertFalse(FoodFreightBooking.claimRefund(f.city, f.transport, trip.actor()));
        assertEquals(city, CityLifeCodec.encode(f.city)); assertEquals(25, f.transport.refund(trip.actor()));
    }
    @Test void identicalInvoiceWithDifferentPrimaryCourierCannotDebit() {
        var f = fixture(); UUID other = new UUID(0, 42);
        f.food.addCitizen(other, "Other original driver", FoodEconomy.CitizenKind.CIVILIAN, DOCK, 30);
        f.food.assignWorker(other, SOURCE, FoodEconomy.WorkerRole.DRIVER, 0, 0);
        var changed = f.food.toJson(); changed.getAsJsonObject("shipments").getAsJsonObject(f.source.shipmentId()).addProperty("courier", other.toString());
        var saved = FoodEconomy.fromJson(changed);
        assertEquals(CitySupplyRecovery.Source.RESERVED, saved.citySupplyEvidence(f.source));
        rejectedUnchanged(f, () -> FoodFreightBooking.book(f.food, saved, f.city, f.savedCity, f.transport, f.source,
                ORIGIN, TERMINAL, List.of(f.transport.route("native-service/freight/one")), 10, 25));
    }
    @Test void cancellationWithFullRefundAccountPreservesOriginalTicketAndFare() {
        var f = fixture(); var trip = f.book().trip();
        f.transport.refunds.put(trip.actor(), TransportState.MAX_MONEY - 10);
        String city = CityLifeCodec.encode(f.city); long revision = f.transport.changes();
        assertFalse(f.transport.cancel(trip.actor(), trip.id(), 10));
        assertSame(trip, f.transport.trip(trip.id())); assertEquals(25, trip.refundable());
        assertEquals(TransportState.MAX_MONEY - 10, f.transport.refund(trip.actor()));
        assertFalse(FoodFreightBooking.claimRefund(f.city, f.transport, trip.actor()));
        assertEquals(city, CityLifeCodec.encode(f.city)); assertEquals(revision, f.transport.changes());
    }
    @Test void cancelledFreightIdentitySurvivesPruningAndCodecReopen() {
        var f = fixture(); var trip = f.book().trip(); assertTrue(f.transport.cancel(trip.actor(), trip.id(), 10));
        f.transport.prune(100_000); assertEquals(Status.CANCELLED, f.transport.trip(trip.id()).status());
        var restored = TransportCodec.decode(TransportCodec.encode(f.transport));
        var retry = FoodFreightBooking.book(f.food, f.savedFood, f.city, f.savedCity, restored, f.source,
                ORIGIN, TERMINAL, List.of(restored.route("native-service/freight/one")), 100_001, 25);
        assertEquals(FoodFreightBooking.Decision.EXISTING, retry.decision()); assertEquals(trip.id(), retry.trip().id());
        assertEquals(Status.CANCELLED, retry.trip().status()); assertEquals(1, restored.trips().size());
    }
    @Test void originalTicketAndRefundSurviveNbtDiskReopen(@TempDir Path directory) throws Exception {
        var f = fixture(); long cash = f.city.business(STORE).cash(); var trip = f.book().trip();
        Path path = directory.resolve("original-business-freight.dat");
        NbtIo.writeCompressed(TransportCodec.encode(f.transport), path);
        var restored = TransportCodec.decode(NbtIo.readCompressed(path, NbtAccounter.create(1_048_576)));
        var city = copy(f.city);
        assertEquals(trip, restored.trip(trip.id())); assertEquals(cash - 25, city.balanceBusiness(trip.actor().id()));
        assertTrue(restored.cancel(trip.actor(), trip.id(), 10));
        NbtIo.writeCompressed(TransportCodec.encode(restored), path);
        var cancelled = TransportCodec.decode(NbtIo.readCompressed(path, NbtAccounter.create(1_048_576)));
        assertEquals(25, cancelled.refund(trip.actor())); assertTrue(FoodFreightBooking.claimRefund(city, cancelled, trip.actor()));
        assertEquals(cash, city.balanceBusiness(trip.actor().id())); assertEquals(0, cancelled.refund(trip.actor()));
        NbtIo.writeCompressed(TransportCodec.encode(cancelled), path);
        var claimed = TransportCodec.decode(NbtIo.readCompressed(path, NbtAccounter.create(1_048_576)));
        assertFalse(FoodFreightBooking.claimRefund(copy(city), claimed, trip.actor()));
        assertEquals(trip.id(), claimed.trips().iterator().next().id());
        assertEquals(CitySupplyRecovery.Source.RESERVED, f.food.citySupplyEvidence(f.source));
    }
    @Test void originalCodecRejectsTamperedBusinessIdentityManifestAndPhysicalMode() {
        var f = fixture(); f.book(); var original = TransportCodec.encode(f.transport);
        var changed = original.copy(); changed.getList("trips", Tag.TAG_COMPOUND).getCompound(0).putUUID("id", UUID.randomUUID());
        assertThrows(IllegalArgumentException.class, () -> TransportCodec.decode(changed));
        var payer = original.copy(); payer.getList("trips", Tag.TAG_COMPOUND).getCompound(0).getCompound("actor").putUUID("id", UUID.randomUUID());
        assertThrows(IllegalArgumentException.class, () -> TransportCodec.decode(payer));
        var kind = original.copy(); kind.getList("trips", Tag.TAG_COMPOUND).getCompound(0).getCompound("actor").putString("kind", "PLAYER");
        assertThrows(IllegalArgumentException.class, () -> TransportCodec.decode(kind));
        var purpose = original.copy(); purpose.getList("trips", Tag.TAG_COMPOUND).getCompound(0).putString("purpose", "PERSONAL");
        assertThrows(IllegalArgumentException.class, () -> TransportCodec.decode(purpose));
        var cargo = original.copy(); cargo.getList("trips", Tag.TAG_COMPOUND).getCompound(0).putString("cargo", f.manifest().cargo() + "x");
        assertThrows(IllegalArgumentException.class, () -> TransportCodec.decode(cargo));
        var mode = original.copy(); mode.getList("routes", Tag.TAG_COMPOUND).getCompound(0).putString("mode", "FREIGHT_RAIL");
        assertThrows(IllegalArgumentException.class, () -> TransportCodec.decode(mode));
    }
    @Test void originalCodecRejectsSecondTicketForSameFoodSequenceEvenWithAnotherPayer() {
        var f = fixture(); f.book(); var encoded = TransportCodec.encode(f.transport);
        var copy = encoded.getList("trips", Tag.TAG_COMPOUND).getCompound(0).copy();
        var other = new BusinessFreightManifest(f.source.sequence(), CityLifeState.businessAccount("f/0/0/shop/1"), "0".repeat(64));
        copy.putUUID("id", other.tripId()); copy.putString("cargo", other.cargo()); copy.getCompound("actor").putUUID("id", other.payer());
        encoded.getList("trips", Tag.TAG_COMPOUND).add(copy);
        var failure = assertThrows(IllegalArgumentException.class, () -> TransportCodec.decode(encoded));
        assertEquals("Duplicated original Food freight identity", failure.getMessage());
    }
}

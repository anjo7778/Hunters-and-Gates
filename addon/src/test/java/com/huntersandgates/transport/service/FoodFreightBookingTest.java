package com.huntersandgates.transport.service;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.economy.FoodFiniteGoodsSource;
import com.huntersandgates.food.economy.RegionalShipment;
import com.huntersandgates.food.economy.RegionalSupplyRoute;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.nio.file.Path;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class FoodFreightBookingTest {
    private static final String STORE = "f/0/0/shop/0", SOURCE = "warehouse";
    private static final String ORIGIN="native-parking/"+"a".repeat(64),TERMINAL="native-parking/"+"b".repeat(64);
    private static final String RECOVERY="native-parking/"+"c".repeat(64);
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
    private static Fixture fixture(Mode mode) {return fixture(mode,"minecraft:bread");}
    private static Fixture fixture(Mode mode,String item) {
        var food = new FoodEconomy(); food.addBusiness(SOURCE, FoodEconomy.BusinessKind.WAREHOUSE, "Warehouse", DOCK, 100, 128, 0);
        if(item.equals("minecraft:paper"))food.registerFood(new FoodCatalog.Food(item,"Printing paper",0,2,false,false));
        food.addCitizen(DRIVER, "Driver", FoodEconomy.CitizenKind.CIVILIAN, DOCK, 30);
        food.assignWorker(DRIVER, SOURCE, FoodEconomy.WorkerRole.DRIVER, 0, 0);
        food.importStock(SOURCE, item, 8); food.tick(0, 128, FoodEconomy.UNLOADED);
        var city = new CityLifeState(); assertTrue(city.bind("a".repeat(64)));
        assertTrue(city.registerFacility(STORE, "SHOP", 0, 0, "Market"));
        if(FoodEconomy.cityFood(item))assertTrue(city.bindFiniteFoodSupplier(STORE, SOURCE));
        var source = food.requestCitySupply(SOURCE, STORE, DOOR, item, 8, 100);
        assertNotNull(source);
        var transport = new TransportState(); transport.register(route(mode, ServiceStatus.READY));
        return new Fixture(food, FoodEconomy.fromJson(food.toJson()), city, copy(city), transport, source);
    }
    private static Route route(Mode mode, ServiceStatus status) {
        return new Route("native-service/freight/one", ORIGIN, TERMINAL, mode, 0, 300, 25, 30, 1, status, "original-road", List.of("cell/0/0"));
    }
    private static CityLifeState copy(CityLifeState city) { return CityLifeCodec.decode(CityLifeCodec.encode(city)); }
    private static FoodEconomy copy(FoodEconomy food){return FoodEconomy.fromJson(food.toJson());}
    private static TransportState copy(TransportState transport){return TransportCodec.decode(TransportCodec.encode(transport));}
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
    @Test void originalBusinessCarrierInterruptionPreservesCargoBodyAndExactRefund(){
        var f=fixture();var booked=f.book().trip();UUID vehicle=UUID.randomUUID(),body=UUID.randomUUID();
        f.transport.registerVehicle(new Vehicle(vehicle,new Actor(ActorKind.PUBLIC,UUID.randomUUID()),"huntersgates:delivery_van",
                ORIGIN,VehicleStatus.STORED,body,null,null,-1,0,true,Set.of(),19,80,""));
        assertTrue(f.transport.materialize(booked.id(),vehicle,10));var food=f.food.toJson();var city=CityLifeCodec.encode(f.city);
        assertFalse(f.transport.interruptPhysicalPublicService(vehicle,11,"{original:1}"));
        assertTrue(f.transport.interruptPhysicalPublicFreight(vehicle,11,"{original:1}"));
        var stopped=f.transport.trip(booked.id());assertEquals(Status.CANCELLED,stopped.status());
        assertEquals(booked.cargo(),stopped.cargo());assertEquals(25,f.transport.refund(stopped.actor()));
        assertEquals(0,f.transport.revenue(0));assertEquals(body,f.transport.vehicle(vehicle).entityId());
        assertEquals(VehicleStatus.PARKED,f.transport.vehicle(vehicle).status());assertEquals("{original:1}",f.transport.vehicle(vehicle).nativeData());
        assertFalse(f.transport.interruptPhysicalPublicFreight(vehicle,12,"{duplicate:1}"));f.transport.advanceOffscreen(stopped.id(),10_000);
        assertEquals(stopped,f.transport.trip(stopped.id()));assertEquals(food,f.food.toJson());assertEquals(city,CityLifeCodec.encode(f.city));
        assertEquals(stopped,TransportCodec.decode(TransportCodec.encode(f.transport)).trip(stopped.id()));
        assertEquals(CitySupplyRecovery.Source.RESERVED,f.food.citySupplyEvidence(f.source));
    }
    @Test void recoveryIdentityBindsExactCancelledPredecessorIncidentAndActualTowTerminal(){
        var f=fixture();var original=f.book().trip();UUID vehicle=UUID.randomUUID(),incident=UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,()->BusinessFreightManifest.fromRecovery(f.source,original,vehicle,incident,1,"parking/recovery",TERMINAL));
        assertTrue(f.transport.cancel(original.actor(),original.id(),11));var cancelled=f.transport.trip(original.id());
        var recovered=BusinessFreightManifest.fromRecovery(f.source,cancelled,vehicle,incident,1,"parking/recovery",TERMINAL);
        assertNotEquals(original.id(),recovered.tripId());assertEquals(f.source.sequence(),recovered.sequence());assertEquals(original.actor(),recovered.actor());
        var ids=new HashSet<UUID>();assertTrue(ids.add(recovered.tripId()));
        assertTrue(ids.add(BusinessFreightManifest.fromRecovery(f.source,cancelled,UUID.randomUUID(),incident,1,"parking/recovery",TERMINAL).tripId()));
        assertTrue(ids.add(BusinessFreightManifest.fromRecovery(f.source,cancelled,vehicle,UUID.randomUUID(),1,"parking/recovery",TERMINAL).tripId()));
        assertTrue(ids.add(BusinessFreightManifest.fromRecovery(f.source,cancelled,vehicle,incident,2,"parking/recovery",TERMINAL).tripId()));
        assertTrue(ids.add(BusinessFreightManifest.fromRecovery(f.source,cancelled,vehicle,incident,1,"parking/other",TERMINAL).tripId()));
        assertThrows(IllegalArgumentException.class,()->BusinessFreightManifest.fromRecovery(f.source,cancelled,vehicle,incident,0,"parking/recovery",TERMINAL));
        assertThrows(IllegalArgumentException.class,()->BusinessFreightManifest.fromRecovery(f.source,cancelled,vehicle,incident,1,"parking/recovery","parking/changed"));
        assertEquals(recovered,BusinessFreightManifest.parse(recovered.cargo()));
    }
    @Test void paperBooksFromOriginalCargoWithoutCreatingFoodEnrollmentOrASecondAccount(){
        var f=fixture(Mode.FREIGHT_ROAD,"minecraft:paper");var source=f.food.toJson();long cash=f.city.business(STORE).cash();
        assertNull(f.city.business(STORE).finiteFoodSupplier());assertFalse(f.city.hasFiniteGoodsSupplier(STORE,CityLifeState.Good.PRESS_PAPER,FoodFiniteGoodsSource.supplier(SOURCE)));
        var booked=f.book();assertEquals(FoodFreightBooking.Decision.CREATED,booked.decision());
        assertEquals(cash-25,f.city.business(STORE).cash());assertEquals(source,f.food.toJson());
        assertEquals(8,f.food.totalCommodity("minecraft:paper"));assertNull(f.city.business(STORE).finiteFoodSupplier());
        assertFalse(f.city.hasFiniteGoodsSupplier(STORE,CityLifeState.Good.PRESS_PAPER,FoodFiniteGoodsSource.supplier(SOURCE)));
        assertEquals(FoodFreightBooking.Decision.EXISTING,f.book().decision());assertEquals(1,f.transport.trips().size());
    }
    /** Explicit domain observations only. Native berth/body/tow motion is
     * covered separately; these fixtures exercise the actual saved owners and
     * typed compare-and-set transitions, not an elapsed arrival substitute. */
    private static RegionalShipment regional(Fixture f){return f.food.regionalShipment(f.source.sequence()).orElseThrow();}
    private static void observe(Fixture f,RegionalShipment.CargoPhase phase,RegionalShipment.DriverLeg leg,
            RegionalShipment.Recovery recovery,RegionalShipment.Carrier carrier){
        var original=regional(f);assertTrue(f.food.advanceRegionalShipment(original,original.with(phase,leg,recovery,carrier)));
    }
    private static UUID loadRegional(Fixture f){
        var route=new RegionalSupplyRoute("a".repeat(64),"declared-test-district","d".repeat(64),SOURCE,STORE,
                FoodEconomy.cityFood(f.source.commodity())?"food":f.source.commodity(),ORIGIN,TERMINAL,DOCK,DOCK,DOCK,DOOR,DOOR,25);
        assertTrue(f.food.enrollRegionalRoute(route));assertTrue(f.food.attachRegionalShipment(f.source,route,new UUID(0,611)));
        observe(f,RegionalShipment.CargoPhase.TO_ORIGIN,RegionalShipment.DriverLeg.TO_TERMINAL,null,null);
        observe(f,RegionalShipment.CargoPhase.AT_ORIGIN,RegionalShipment.DriverLeg.AT_TERMINAL,null,null);
        var trip=FoodFreightBooking.book(f.food,copy(f.food),f.city,copy(f.city),f.transport,f.source,ORIGIN,TERMINAL,
                List.of(f.transport.route("native-service/freight/one")),10,25).trip();assertNotNull(trip);
        var carrier=new RegionalShipment.Carrier(trip.id(),trip.cargo(),trip.origin(),trip.destination());
        observe(f,RegionalShipment.CargoPhase.LOADING,RegionalShipment.DriverLeg.AT_TERMINAL,null,carrier);
        UUID vehicle=UUID.randomUUID();f.transport.registerVehicle(new Vehicle(vehicle,new Actor(ActorKind.PUBLIC,UUID.randomUUID()),
                "huntersgates:delivery_van",ORIGIN,VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,0,true,Set.of(),0,100,""));
        assertTrue(f.transport.materialize(trip.id(),vehicle,10));
        observe(f,RegionalShipment.CargoPhase.CARRIER,RegionalShipment.DriverLeg.RETURN_TRANSFER,null,carrier);
        observe(f,RegionalShipment.CargoPhase.CARRIER,RegionalShipment.DriverLeg.RETURN_DOCK,null,carrier);
        observe(f,RegionalShipment.CargoPhase.CARRIER,RegionalShipment.DriverLeg.HOME,null,carrier);
        return vehicle;
    }
    private record RecoveryFixture(Fixture f,TransportState.Trip previous,UUID vehicle,UUID incident,FoodEconomy beforeTow,TransportState beforeCancel){
        FoodFreightBooking.Result rebook(){return rebook(f.savedFood,f.savedCity,copy(f.transport),vehicle,incident,1,RECOVERY);}
        FoodFreightBooking.Result rebook(FoodEconomy savedFood,CityLifeState savedCity,TransportState savedTransport,
                UUID vehicle,UUID incident,long generation,String parking){
            return FoodFreightBooking.rebookRecovered(f.food,savedFood,f.city,savedCity,f.transport,savedTransport,f.source,
                    previous,vehicle,incident,generation,parking,TERMINAL,List.of(f.transport.route("native-service/freight/recovery")),12,17);
        }
    }
    private static RecoveryFixture recoveryFixture(){return recoveryFixture(RECOVERY);}
    private static RecoveryFixture recoveryFixture(String terminal){
        var initial=fixture();UUID vehicle=loadRegional(initial),incident=UUID.randomUUID();var carrier=regional(initial).carrier();
        var attachment=new RegionalShipment.Recovery(carrier.trip(),carrier.cargo(),carrier.origin(),carrier.destination(),vehicle,incident,1,"");
        observe(initial,RegionalShipment.CargoPhase.RECOVERY,RegionalShipment.DriverLeg.HOME,attachment,carrier);
        var beforeCancel=copy(initial.transport);assertTrue(initial.transport.interruptPhysicalPublicFreight(vehicle,11,"{original:1}"));
        var previous=initial.transport.trip(carrier.trip());var beforeTow=copy(initial.food);
        observe(initial,RegionalShipment.CargoPhase.RECOVERY,RegionalShipment.DriverLeg.HOME,attachment.at(terminal),carrier);
        if(!terminal.equals(TERMINAL))initial.transport.register(new Route("native-service/freight/recovery",terminal,TERMINAL,Mode.FREIGHT_ROAD,0,100,17,10,1,
                ServiceStatus.READY,"original-recovery-road",List.of("cell/0/1")));
        var f=new Fixture(initial.food,copy(initial.food),initial.city,copy(initial.city),initial.transport,initial.source);
        return new RecoveryFixture(f,previous,vehicle,incident,beforeTow,beforeCancel);
    }
    @Test void recoveryRebookingWaitsForBothOriginalCustodyAndCancelledTicketPrimaries(){
        var r=recoveryFixture();var f=r.f;
        rejectedUnchanged(f,()->r.rebook(r.beforeTow,f.savedCity,copy(f.transport),r.vehicle,r.incident,1,RECOVERY));
        rejectedUnchanged(f,()->r.rebook(f.savedFood,f.savedCity,r.beforeCancel,r.vehicle,r.incident,1,RECOVERY));
        rejectedUnchanged(f,()->r.rebook(f.savedFood,f.savedCity,copy(f.transport),UUID.randomUUID(),r.incident,1,RECOVERY));
        rejectedUnchanged(f,()->r.rebook(f.savedFood,f.savedCity,copy(f.transport),r.vehicle,UUID.randomUUID(),1,RECOVERY));
        rejectedUnchanged(f,()->r.rebook(f.savedFood,f.savedCity,copy(f.transport),r.vehicle,r.incident,2,RECOVERY));
        assertEquals(25,f.transport.refund(r.previous.actor()));assertEquals(1,f.transport.trips().size());
    }
    @Test void recoveredRunReplacesOnlyCancelledTicketAndPaysOneNewFareAcrossTheSocietySaveCut(){
        var r=recoveryFixture();var f=r.f;var savedCancelled=copy(f.transport);var food=f.food.toJson();long cash=f.city.business(STORE).cash();
        var result=r.rebook();assertEquals(FoodFreightBooking.Decision.CREATED,result.decision());var replacement=result.trip();
        assertNull(f.transport.trip(r.previous.id()));assertEquals(1,f.transport.trips().size());assertEquals(cash-17,f.city.business(STORE).cash());
        assertEquals(25,f.transport.refund(replacement.actor()));assertEquals(food,f.food.toJson());assertEquals(8,f.food.totalCommodity("minecraft:bread"));
        var expected=BusinessFreightManifest.fromRecovery(f.source,r.previous,r.vehicle,r.incident,1,RECOVERY,TERMINAL);
        assertTrue(expected.matches(replacement));
        long revision=f.transport.changes();String city=CityLifeCodec.encode(f.city);
        assertEquals(FoodFreightBooking.Decision.EXISTING,r.rebook(f.savedFood,f.savedCity,savedCancelled,r.vehicle,r.incident,1,RECOVERY).decision());
        assertEquals(FoodFreightBooking.Decision.EXISTING,r.rebook().decision());
        assertEquals(revision,f.transport.changes());assertEquals(city,CityLifeCodec.encode(f.city));
        assertEquals(replacement,copy(f.transport).trip(replacement.id()));
        var replacementCarrier=new RegionalShipment.Carrier(replacement.id(),replacement.cargo(),replacement.origin(),replacement.destination());
        observe(f,RegionalShipment.CargoPhase.RELOADING,RegionalShipment.DriverLeg.HOME,regional(f).recovery(),replacementCarrier);
        observe(f,RegionalShipment.CargoPhase.CARRIER,RegionalShipment.DriverLeg.HOME,regional(f).recovery(),replacementCarrier);
        assertEquals(regional(f),copy(f.food).regionalShipment(f.source.sequence()).orElseThrow());
        assertEquals(FoodFreightBooking.Decision.REJECTED,f.book().decision(),"The original manifest cannot create another paid run after recovery");
    }
    @Test void recoveryNeverSpendsAnUnclaimedRefundOrDebitsWhenInvoiceAndNewFareDoNotFit(){
        var r=recoveryFixture();var f=r.f;var payer=r.previous.actor().id();
        assertTrue(f.city.spendBusiness(payer,f.city.balanceBusiness(payer)-f.source.payment()-16));
        rejectedUnchanged(f,r::rebook);assertEquals(25,f.transport.refund(r.previous.actor()));
        assertTrue(FoodFreightBooking.claimRefund(f.city,f.transport,r.previous.actor()));
        assertEquals(FoodFreightBooking.Decision.CREATED,r.rebook().decision());assertEquals(0,f.transport.refund(r.previous.actor()));
    }
    private static void deliverRegional(Fixture f,UUID vehicle){
        var carrier=regional(f).carrier();observe(f,RegionalShipment.CargoPhase.AT_DESTINATION,RegionalShipment.DriverLeg.HOME,null,carrier);
        assertTrue(f.transport.arrivePhysical(carrier.trip(),vehicle,40));
        observe(f,RegionalShipment.CargoPhase.WITH_RECEIVER,RegionalShipment.DriverLeg.HOME,null,carrier);
        observe(f,RegionalShipment.CargoPhase.DELIVERED,RegionalShipment.DriverLeg.HOME,null,carrier);
        assertEquals(CitySupplyRecovery.Source.READY,f.food.citySupplyEvidence(f.source));
    }
    @Test void deliveredTicketRetirementRequiresExactFoodCityAndTransportPrimaries(){
        var f=fixture();UUID vehicle=loadRegional(f);var travelling=copy(f.transport);deliverRegional(f,vehicle);
        var ready=copy(f.food);var beforeCity=copy(f.city);var receipt=CitySupplyCoordinator.receipt(f.source);
        assertEquals(CityLifeState.FoodIntakeResult.ACCEPTED,f.city.settleFoodIntake(receipt,CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        var applied=copy(f.city);assertTrue(f.food.acknowledgeDurableCitySupply(f.source));var paid=copy(f.food);var arrived=copy(f.transport);
        assertFalse(FoodFreightBooking.retireDelivered(f.food,ready,f.city,applied,f.transport,arrived,f.source,ORIGIN,TERMINAL));
        assertFalse(FoodFreightBooking.retireDelivered(f.food,paid,f.city,beforeCity,f.transport,arrived,f.source,ORIGIN,TERMINAL));
        assertFalse(FoodFreightBooking.retireDelivered(f.food,paid,f.city,applied,f.transport,travelling,f.source,ORIGIN,TERMINAL));
        assertEquals(1,f.transport.trips().size());var food=f.food.toJson();String city=CityLifeCodec.encode(f.city);
        long revision=f.transport.changes;f.transport.changes=Long.MAX_VALUE;
        assertFalse(FoodFreightBooking.retireDelivered(f.food,paid,f.city,applied,f.transport,arrived,f.source,ORIGIN,TERMINAL));
        assertEquals(1,f.transport.trips().size());f.transport.changes=revision;
        assertTrue(FoodFreightBooking.retireDelivered(f.food,paid,f.city,applied,f.transport,arrived,f.source,ORIGIN,TERMINAL));
        assertTrue(f.transport.trips().isEmpty());assertEquals(food,f.food.toJson());assertEquals(city,CityLifeCodec.encode(f.city));
        assertFalse(FoodFreightBooking.retireDelivered(f.food,paid,f.city,applied,f.transport,arrived,f.source,ORIGIN,TERMINAL));
        assertTrue(copy(f.transport).trips().isEmpty());assertEquals(1,f.food.completedDeliveries());
    }
    @Test void cancelledReturnRetiresWithoutForgingInvoiceAndPreservesRefundAfterTicketRemoval(){
        var r=recoveryFixture();var f=r.f;var prior=copy(f.food);var carrier=regional(f).carrier();var recovery=regional(f).recovery();
        observe(f,RegionalShipment.CargoPhase.AT_RETURN_TERMINAL,RegionalShipment.DriverLeg.HOME,recovery,carrier);
        observe(f,RegionalShipment.CargoPhase.WITH_RETURN_DRIVER,RegionalShipment.DriverLeg.HOME,recovery,carrier);
        observe(f,RegionalShipment.CargoPhase.RETURNED,RegionalShipment.DriverLeg.HOME,recovery,carrier);
        assertTrue(f.food.returnRegionalSupply(regional(f)));assertEquals(8,f.food.business(SOURCE).stock().get("minecraft:bread"));
        assertNull(f.city.business(STORE).lastFoodIntake());assertEquals(0,f.food.completedDeliveries());
        var cancelled=copy(f.transport);assertFalse(FoodFreightBooking.retireReturned(f.food,prior,f.city,f.savedCity,f.transport,cancelled,f.source,ORIGIN,TERMINAL));
        var returned=copy(f.food);assertTrue(f.food.citySupplyReturnEvidence(f.source));assertTrue(returned.citySupplyReturnEvidence(f.source));
        assertFalse(FoodFreightBooking.retireDelivered(f.food,returned,f.city,f.savedCity,f.transport,cancelled,f.source,ORIGIN,TERMINAL));
        assertTrue(FoodFreightBooking.retireReturned(f.food,returned,f.city,f.savedCity,f.transport,cancelled,f.source,ORIGIN,TERMINAL));
        assertTrue(f.transport.trips().isEmpty());assertEquals(25,f.transport.refund(r.previous.actor()));
        assertTrue(FoodFreightBooking.claimRefund(f.city,f.transport,r.previous.actor()));assertFalse(FoodFreightBooking.claimRefund(f.city,f.transport,r.previous.actor()));
        assertEquals(8,f.food.totalCommodity("minecraft:bread"));assertNull(f.city.business(STORE).lastFoodIntake());
    }
    @Test void paperTicketRetiresAgainstItsTypedGoodsReceiptWithoutFoodEnrollment(){
        var f=fixture(Mode.FREIGHT_ROAD,"minecraft:paper");UUID vehicle=loadRegional(f);deliverRegional(f,vehicle);
        var goods=FoodFiniteGoodsSource.receipt(f.source);assertNotNull(goods);
        var admission=new CityLifeState.FiniteGoodsAdmission(f.city.infrastructureFingerprint(),STORE,goods.good(),goods.supplier());
        assertEquals(CityLifeState.FiniteGoodsIntakeResult.ACCEPTED,f.city.settleFiniteGoodsIntake(goods,admission));
        assertTrue(f.food.acknowledgeDurableCitySupply(f.source));assertNull(f.city.business(STORE).finiteFoodSupplier());
        assertTrue(FoodFreightBooking.retireDelivered(f.food,copy(f.food),f.city,copy(f.city),f.transport,copy(f.transport),f.source,ORIGIN,TERMINAL));
        assertEquals(8,f.city.business(STORE).stock().get(CityLifeState.Good.PRESS_PAPER));assertTrue(f.transport.trips().isEmpty());
    }
    @Test void completedDestinationTowCanDeliverAndRetireCancelledTicketWithoutEarningItsFare(){
        var wrong=recoveryFixture();var invalid=regional(wrong.f);
        assertThrows(IllegalArgumentException.class,()->invalid.with(RegionalShipment.CargoPhase.AT_DESTINATION,
                invalid.driverLeg(),invalid.recovery(),invalid.carrier()),"A different recovered parking cannot authorize destination intake");
        var r=recoveryFixture(TERMINAL);var f=r.f;var carrier=regional(f).carrier();var recovery=regional(f).recovery();
        observe(f,RegionalShipment.CargoPhase.AT_DESTINATION,RegionalShipment.DriverLeg.HOME,recovery,carrier);
        observe(f,RegionalShipment.CargoPhase.WITH_RECEIVER,RegionalShipment.DriverLeg.HOME,recovery,carrier);
        observe(f,RegionalShipment.CargoPhase.DELIVERED,RegionalShipment.DriverLeg.HOME,recovery,carrier);
        assertEquals(Status.CANCELLED,f.transport.trip(carrier.trip()).status());assertEquals(0,f.transport.revenue(0));
        assertEquals(CityLifeState.FoodIntakeResult.ACCEPTED,f.city.settleFoodIntake(CitySupplyCoordinator.receipt(f.source),
                CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY));assertTrue(f.food.acknowledgeDurableCitySupply(f.source));
        assertTrue(FoodFreightBooking.retireDelivered(f.food,copy(f.food),f.city,copy(f.city),f.transport,copy(f.transport),f.source,ORIGIN,TERMINAL));
        assertTrue(f.transport.trips().isEmpty());assertEquals(25,f.transport.refund(r.previous.actor()));
        assertEquals(0,f.transport.revenue(0));assertEquals(1,f.food.completedDeliveries());
        assertTrue(FoodFreightBooking.claimRefund(f.city,f.transport,r.previous.actor()));assertFalse(FoodFreightBooking.claimRefund(f.city,f.transport,r.previous.actor()));
    }
}

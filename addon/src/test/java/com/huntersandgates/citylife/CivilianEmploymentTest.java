package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CivilianEmploymentTest {
    private static final String HOME = "f/0/0/apartment/1";
    private static final String OLD = "f/0/0/bank/1";
    private static final String NEXT = "f/0/1/bank/1";
    private CityLifeState state = new CityLifeState();
    private TransportState transit = new TransportState();
    private Civilian worker;
    private final Actor actor;
    private final UUID ticket = UUID.randomUUID();
    private CivilianShifts watch;

    private void depart() {
        transit.register(route("back", NEXT, HOME, 7));
        long date = 2;
        while (!CivilianShifts.workday(worker, date)) date++;
        watch = new CivilianShifts(date, 720);
        var offer = CivilianEmployment.alternative(state, worker, transit, date);
        assertNotNull(offer);
        watch.beginCommute(worker);
        worker.lastRoutineSlot = 3;
        worker.destination = NEXT;
        var outbound = transit.book(ticket, actor, Purpose.COMMUTE, List.of(transit.route("out")), 2, "");
        assertTrue(state.spendCivilian(worker.id, outbound.paid()));
        worker.trip = ticket;
        assertTrue(CivilianEmployment.accept(state, worker, offer, transit));
    }

    private void reload() throws java.io.IOException {
        String city = CityLifeCodec.encode(state);
        var bytes = new java.io.ByteArrayOutputStream();
        net.minecraft.nbt.NbtIo.write(TransportCodec.encode(transit), new java.io.DataOutputStream(bytes));
        var savedTicket = transit.trip(ticket);
        transit = TransportCodec.decode(net.minecraft.nbt.NbtIo.read(
                new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray()))));
        assertEquals(savedTicket, transit.trip(ticket));
        state = CityLifeCodec.decode(city);
        worker = state.civilian(actor.id());
        assertEquals(city, CityLifeCodec.encode(state));
        assertEquals(java.util.Set.of(worker.id), state.business(NEXT).employees);
        assertTrue(state.business(OLD).employees.isEmpty());
        assertEquals(state.initialCapital(), state.totalGold() + transit.refund(actor)
                + transit.revenue(0) + transit.trip(ticket).refundable());
    }

    @Test void disruptionResumesFromCheckpointAndOnlyAnArrivalPaysOnce() throws Exception {
        depart();
        transit.advanceOffscreen(ticket, 3);
        assertEquals(1, transit.trip(ticket).elapsed());
        transit.closeRoad("edge/0", true);
        transit.advanceOffscreen(ticket, 5);
        reload();
        CivilianEmployment.reconcile(state, worker, transit.trip(ticket));
        assertEquals(Status.DISRUPTED, transit.trip(ticket).status());
        assertEquals(ticket, worker.trip);
        assertEquals(HOME, worker.location);
        assertFalse(watch.settle(state, worker, 3, false));
        transit.advanceOffscreen(ticket, 100);
        transit.closeRoad("edge/0", false);
        transit.advanceOffscreen(ticket, 101);
        assertEquals(2, transit.trip(ticket).elapsed());
        reload();
        assertFalse(watch.settle(state, worker, 4, false));
        transit.advanceOffscreen(ticket, 102);
        reload();
        assertFalse(watch.settle(state, worker, 5, false));
        CivilianEmployment.reconcile(state, worker, transit.trip(ticket));
        assertEquals(NEXT, worker.location);
        assertTrue(watch.settle(state, worker, 5, false));
        reload();
        CivilianEmployment.reconcile(state, worker, transit.trip(ticket));
        assertFalse(watch.settle(state, worker, 6, false));
        assertEquals(30, state.business(NEXT).totalWages);
        assertEquals(224, worker.gold);
        assertEquals(6, transit.revenue(0));
    }

    @Test void interruptedBusKeepsExitAndRefundWithoutCompletingTheCommute() throws Exception {
        depart();
        var bus = UUID.randomUUID();
        var body = UUID.randomUUID();
        var owner = new Actor(ActorKind.PUBLIC, UUID.randomUUID());
        transit.registerVehicle(new Vehicle(bus, owner, "huntersgates:city_bus", "depot",
                VehicleStatus.STORED, body, null, null, -1, 0, true, java.util.Set.of(), 0, 100, ""));
        assertTrue(transit.materialize(ticket, bus, 2));
        transit.physicalProgress(ticket, 3);
        reload();
        assertTrue(transit.trip(ticket).materialized());
        assertFalse(watch.settle(state, worker, 3, false));
        assertTrue(transit.interruptPhysicalPublicService(bus, 4, "{position:exit}"));
        reload();
        var exit = new Position(21, 72, 101);
        worker.position = exit;
        CivilianEmployment.interrupt(worker);
        reload();
        assertEquals(exit, worker.position);
        assertEquals(HOME, worker.location);
        assertNull(worker.trip);
        assertTrue(worker.destination.isEmpty());
        assertEquals(watch.day(), worker.missedShiftDay);
        assertEquals(Status.CANCELLED, transit.trip(ticket).status());
        assertFalse(transit.interruptPhysicalPublicService(bus, 5, "{position:exit}"));
        assertEquals(body, transit.vehicle(bus).entityId());
        assertEquals(6, transit.refund(actor));
        assertFalse(watch.settle(state, worker, 5, false));
        assertEquals(0, state.business(NEXT).totalWages);
    }

    @Test void cancellationKeepsAcceptedJobAndOriginalRefundButMissesThatWatch() throws Exception {
        depart();
        transit.advanceOffscreen(ticket, 3);
        reload();
        assertTrue(transit.cancel(actor, ticket, 4));
        reload();
        CivilianEmployment.reconcile(state, worker, transit.trip(ticket));
        reload();
        assertNull(worker.trip);
        assertEquals(-1, worker.lastRoutineSlot);
        assertEquals(HOME, worker.location);
        assertEquals(watch.day(), worker.missedShiftDay);
        assertFalse(watch.working(worker, 1));
        assertEquals(6, transit.refund(actor));
        assertFalse(transit.cancel(actor, ticket, 5));
        assertTrue(transit.claimRefund(actor, 6));
        assertTrue(state.creditCivilian(worker.id, 6));
        reload();
        assertFalse(transit.claimRefund(actor, 6));
        assertEquals(200, worker.gold);
        worker.location = NEXT; // Even a nearby safe exit is not a valid arrival.
        assertFalse(watch.settle(state, worker, 5, false));
        assertEquals(0, state.business(NEXT).totalWages);
    }

    @Test void missedWatchDoesNotDiscardTravelOrPayRetroactively() throws Exception {
        depart();
        var late = new CivilianShifts(watch.day(), CivilianShifts.start(worker, watch.day()) + 480);
        late.reviewCommute(worker);
        reload();
        assertEquals(ticket, worker.trip);
        assertEquals(watch.day(), worker.missedShiftDay);
        transit.advanceOffscreen(ticket, 9);
        CivilianEmployment.reconcile(state, worker, transit.trip(ticket));
        reload();
        assertEquals(NEXT, worker.location);
        assertFalse(late.settle(state, worker, 9, false));
        assertFalse(watch.settle(state, worker, 10, false));
        assertEquals(0, state.business(NEXT).totalWages);
        assertEquals(6, transit.revenue(0));
        var next = new CivilianShifts(watch.day() + 7, 720);
        next.beginCommute(worker);
        assertTrue(next.settle(state, worker, 11, false));
        assertEquals(30, state.business(NEXT).totalWages);
    }

    @Test void mismatchedCheckpointCannotTurnAnUnrelatedArrivalIntoWork() throws Exception {
        depart();
        transit.advanceOffscreen(ticket, 8);
        worker.destination = OLD;
        reload();
        CivilianEmployment.reconcile(state, worker, transit.trip(ticket));
        assertEquals(HOME, worker.location);
        assertNull(worker.trip);
        assertFalse(watch.settle(state, worker, 4, false));
        assertEquals(0, state.business(NEXT).totalWages);
    }

    CivilianEmploymentTest() {
        assertTrue(state.bind("b".repeat(64)));
        state.registerFacility(HOME, "APARTMENT", 0, 0, "Home");
        state.registerFacility(OLD, "BANK", 0, 0, "Old");
        state.registerFacility(NEXT, "BANK", 0, 1, "Next");
        worker = state.civilians().stream().filter(c -> c.job == Job.CLERK).findFirst().orElseThrow();
        actor = new Actor(ActorKind.CIVILIAN, worker.id);
        assertTrue(state.employ(worker.id, OLD));
        var old = state.business(OLD);
        state.publicFunds.merge(0, old.cash, Long::sum);
        old.cash = 0;
        worker.routine = Routine.WORKING;
        worker.location = OLD;
        assertFalse(state.payWork(worker.id, 1, 1, false));
        worker.routine = Routine.HOME;
        worker.location = HOME;
        transit.register(route("out", HOME, NEXT, 6));
    }

    private static Route route(String id, String from, String to, long fare) {
        return new Route(id, from, to, Mode.BUS, 0, 125, fare, 3, 1,
                ServiceStatus.READY, "verified", List.of("edge/0"));
    }

    @Test void noJobChangeWithoutAffordableReturnAndFundedVacancy() {
        assertNull(CivilianEmployment.alternative(state, worker, transit, 2));
        transit.register(route("rescue/special", NEXT, HOME, 0));
        transit.register(route("expensive", NEXT, HOME, 24));
        assertNull(CivilianEmployment.alternative(state, worker, transit, 2));
        transit.register(route("back", NEXT, HOME, 7));
        assertNull(CivilianEmployment.alternative(state, worker, transit, 1));
        assertNotNull(CivilianEmployment.alternative(state, worker, transit, 2));
        transit.destructionProjectionReady(false);
        assertNull(CivilianEmployment.alternative(state, worker, transit, 2));
        transit.destructionProjectionReady(true);
        state.business(NEXT).cash = 29;
        assertNull(CivilianEmployment.alternative(state, worker, transit, 2));
        assertEquals(OLD, worker.workplace);
    }

    @Test void onlyOwnLiveBookingTransfersOneJobAndReloadKeepsIdentityAndEscrowReference() {
        transit.register(route("back", NEXT, HOME, 7));
        var offer = CivilianEmployment.alternative(state, worker, transit, 2);
        assertNotNull(offer);
        assertEquals(13, offer.roundTrip());
        worker.routine = Routine.COMMUTING;
        worker.destination = NEXT;
        assertFalse(CivilianEmployment.accept(state, worker, offer, transit));
        var foreign = new Actor(ActorKind.CIVILIAN, UUID.randomUUID());
        worker.trip = transit.book(UUID.randomUUID(), foreign, Purpose.COMMUTE,
                List.of(transit.route("out")), 2, "").id();
        assertFalse(CivilianEmployment.accept(state, worker, offer, transit));
        assertEquals(OLD, worker.workplace);
        assertTrue(state.business(OLD).employees.contains(worker.id));
        var actor = new Actor(ActorKind.CIVILIAN, worker.id);
        var ticket = transit.book(UUID.randomUUID(), actor, Purpose.COMMUTE,
                List.of(transit.route("out")), 2, "");
        worker.trip = ticket.id();
        assertTrue(state.spendCivilian(worker.id, ticket.paid()));
        assertTrue(CivilianEmployment.accept(state, worker, offer, transit));
        assertFalse(CivilianEmployment.accept(state, worker, offer, transit));
        var loaded = CityLifeCodec.decode(CityLifeCodec.encode(state));
        var same = loaded.civilian(worker.id);
        assertEquals(NEXT, same.workplace);
        assertEquals(worker.household, same.household);
        assertEquals(HOME, same.home);
        assertEquals(HOME, same.location);
        assertEquals(ticket.id(), same.trip);
        assertEquals(1L, same.lastPaidShiftDay);
        assertFalse(loaded.business(OLD).employees.contains(worker.id));
        assertEquals(java.util.Set.of(worker.id), loaded.business(NEXT).employees);
        assertFalse(new CivilianShifts(2, 720).settle(loaded, same, 2, false));
        assertEquals(0, loaded.business(NEXT).totalWages);
        assertEquals(loaded.initialCapital(), loaded.totalGold() + ticket.refundable());
    }

    private Trip arrival(Purpose purpose) {
        var id = transit.book(ticket, actor, purpose, List.of(transit.route("out")), 2, "").id();
        worker.trip = id;
        worker.routine = Routine.EVACUATING;
        worker.destination = NEXT;
        transit.advanceOffscreen(id, 10);
        assertEquals(Status.ARRIVED, transit.trip(id).status());
        return transit.trip(id);
    }

    @Test void changedEvacuationRequestCannotRedirectArrivalOrClaimShelter() {
        Trip trip = arrival(Purpose.EMERGENCY);
        worker.destination = OLD;
        CivilianEmployment.reconcile(state, worker, trip, OLD::equals);
        assertEquals(NEXT, worker.location);
        assertNull(worker.trip);
        assertEquals(Routine.EVACUATING, worker.routine);
        CivilianEmployment.reconcile(state, worker, trip, NEXT::equals);
        assertEquals(Routine.EVACUATING, worker.routine);
    }

    @Test void ordinaryTicketCannotSupplyEmergencyArrivalEvenAtAnOpenSite() {
        Trip trip = arrival(Purpose.COMMUTE);
        CivilianEmployment.reconcile(state, worker, trip, site -> fail("not an emergency trip"));
        assertNull(worker.trip);
        assertEquals(HOME, worker.location);
        assertEquals(Routine.EVACUATING, worker.routine);
    }

    @Test void verifiedEmergencyTicketRequiresSafeArrivalAfterReload() {
        Trip trip = arrival(Purpose.EMERGENCY);
        state = CityLifeCodec.decode(CityLifeCodec.encode(state));
        worker = state.civilian(actor.id());
        CivilianEmployment.reconcile(state, worker, trip, NEXT::equals);
        assertNull(worker.trip);
        assertEquals(NEXT, worker.location);
        assertEquals(Routine.SHELTERED, worker.routine);
    }
}

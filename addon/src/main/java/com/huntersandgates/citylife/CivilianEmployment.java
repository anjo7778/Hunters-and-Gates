package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.HashMap;

/** Same-occupation job changes. Housing, actual travel, fares and pay retain their existing owners. */
final class CivilianEmployment {
    private CivilianEmployment() {}

    record Opportunity(Business employer, long outboundLimit, long roundTrip) {}

    /** Review once when leaving home for a new watch, never in transit or on emergency duty. */
    static Opportunity alternative(CityLifeState state, Civilian person, TransportState transport, long day) {
        if (transport == null || day < 0 || person.routine != Routine.HOME || !person.home.equals(person.location)
                || person.trip != null || !person.destination.isEmpty() || person.recoveryUntil >= 0 || person.health <= 0
                || person.lastPaidShiftDay == null || person.lastPaidShiftDay >= day
                || person.job != Job.CLERK && person.job != Job.COOK) return null;
        var old = state.business(person.workplace);
        long wage = CityLifeState.wage(person.job);
        if (old == null || old.cash >= wage || !old.employees.contains(person.id)
                || state.property(old.facility).owner.id().equals(person.id)) return null;

        // Inspect only registered direct passenger services. Do not construct roads or quote hypothetical routes.
        var routes = transport.routes();
        var returns = new HashMap<String, Long>();
        for (Route route : routes) {
            if (person.home.equals(route.destination()) && usable(transport, route, person))
                returns.merge(route.origin(), route.fare(), Math::min);
        }
        Opportunity best = null;
        for (Route route : routes) {
            if (!person.home.equals(route.origin()) || !usable(transport, route, person)) continue;
            var target = state.business(route.destination());
            if (target == null || target == old || target.country != person.country || target.job != person.job
                    || target.employees.size() >= 8 || target.employees.contains(person.id)
                    || target.cash < wage * (target.employees.size() + 1)) continue;
            Long back = returns.get(target.facility);
            if (back == null) continue;
            long cost = route.fare() + back;
            if (cost >= wage || cost > person.gold) continue;
            if (best == null || cost < best.roundTrip || cost == best.roundTrip
                    && target.facility.compareTo(best.employer.facility) < 0)
                best = new Opportunity(target, route.fare(), cost);
        }
        return best;
    }

    private static boolean usable(TransportState transport, Route route, Civilian person) {
        return route.country() == person.country && TransportState.publicPassengerRoute(route)
                && transport.available(route);
    }

    /** Consume only the original travel owner's result. A disruption keeps the exact ticket and progress. */
    static void reconcile(CityLifeState state, Civilian person, Trip ticket) {
        reconcile(state, person, ticket, site -> false);
    }

    static void reconcile(CityLifeState state, Civilian person, Trip ticket,
                          java.util.function.Predicate<String> safeArrival) {
        if (person.trip == null) return;
        boolean evacuation = person.routine == Routine.EVACUATING;
        if (ticket == null || !person.trip.equals(ticket.id())
                || ticket.actor().kind() != ActorKind.CIVILIAN || !person.id.equals(ticket.actor().id())
                || !ticket.origin().equals(person.location)
                // A reassigned emergency request must never move the passenger to the new address.
                || evacuation && (ticket.purpose() != Purpose.EMERGENCY || state.property(ticket.destination()) == null)
                || !evacuation && !ticket.destination().equals(person.destination)
                || person.routine == Routine.COMMUTING && ticket.purpose() != Purpose.COMMUTE
                || ticket.status() == Status.CANCELLED) {
            interrupt(person);
        } else if (ticket.status() == Status.ARRIVED) {
            person.location = ticket.destination();
            person.destination = "";
            person.trip = null;
            person.position = null;
            if (evacuation && safeArrival.test(person.location)) person.routine = Routine.SHELTERED;
        } else return;
        state.changed();
    }

    static void interrupt(Civilian person) {
        CivilianShifts.missCommute(person);
        person.trip = null;
        person.destination = "";
        person.lastRoutineSlot = -1;
    }

    /** Same server-thread decision as booking. A rejected ticket never releases the original job. */
    static boolean accept(CityLifeState state, Civilian person, Opportunity offer, TransportState transport) {
        if (person.trip == null || person.routine != Routine.COMMUTING) return false;
        Trip ticket = transport.trip(person.trip);
        Business old = state.business(person.workplace), target = offer.employer;
        if (ticket == null || ticket.terminal() || ticket.purpose() != Purpose.COMMUTE
                || !ticket.actor().equals(new Actor(ActorKind.CIVILIAN, person.id))
                || !ticket.origin().equals(person.location) || !ticket.destination().equals(target.facility)
                || !ticket.destination().equals(person.destination) || ticket.paid() > offer.outboundLimit
                || old == null || !old.employees.contains(person.id) || state.business(target.facility) != target
                || target.job != person.job || target.country != person.country || target.employees.size() >= 8
                || target.cash < CityLifeState.wage(person.job) * (target.employees.size() + 1)
                || target.employees.contains(person.id)) return false;
        target.employees.add(person.id);
        old.employees.remove(person.id);
        person.workplace = target.facility;
        state.changed();
        return true;
    }
}

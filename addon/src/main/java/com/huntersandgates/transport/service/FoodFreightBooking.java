package com.huntersandgates.transport.service;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.List;

/** Same-thread booking in the existing Society save. Cargo stays in Food.
 * The trusted native caller must authenticate the immutable parking mapping,
 * actual source handoff and independently read healthy primary checkpoints.
 * The primary source reservation must precede this debit and original ticket;
 * the Society save must complete before physical dispatch is authorized. */
public final class FoodFreightBooking {
    private FoodFreightBooking() {}
    public enum Decision { CREATED, EXISTING, REJECTED }
    public record Result(Decision decision, TransportState.Trip trip) {
        public boolean admitted() { return decision != Decision.REJECTED; }
    }

    public static Result book(FoodEconomy liveFood, FoodEconomy savedFood, CityLifeState city, CityLifeState savedCity,
                              TransportState transport, FoodEconomy.CitySupplyManifest source,
                              String originParking, String destinationParking, List<TransportState.Route> itinerary,
                              long cycle, long maximumFare) {
        if (liveFood == null || savedFood == null || city == null || savedCity == null || transport == null || source == null
                || originParking == null || destinationParking == null || itinerary == null || itinerary.size() != 1
                || maximumFare < 0 || maximumFare > TransportState.MAX_MONEY || cycle < 0
                || city.infrastructureFingerprint().isEmpty()
                || !city.infrastructureFingerprint().equals(savedCity.infrastructureFingerprint())
                || !city.hasFiniteFoodSupplier(source.destination(), source.source())
                || !savedCity.hasFiniteFoodSupplier(source.destination(), source.source())) return rejected();
        var liveEvidence = liveFood.citySupplyEvidence(source);
        var savedEvidence = savedFood.citySupplyEvidence(source);
        if (!reserved(liveEvidence) || !reserved(savedEvidence) || !sameReservation(liveFood, savedFood, source)) return rejected();
        final BusinessFreightManifest manifest;
        try { manifest = BusinessFreightManifest.from(source, originParking, destinationParking); }
        catch (IllegalArgumentException invalid) { return rejected(); }
        var business = city.businessAccount(manifest.payer());
        var savedBusiness = savedCity.businessAccount(manifest.payer());
        if (business == null || savedBusiness == null || !business.facility().equals(source.destination())
                || !savedBusiness.facility().equals(source.destination())) return rejected();
        var route = itinerary.getFirst();
        if (route == null || !route.equals(transport.route(route.id())) || route.mode() != TransportState.Mode.FREIGHT_ROAD
                || !originParking.equals(route.origin()) || !destinationParking.equals(route.destination())) return rejected();
        var existing = transport.trip(manifest.tripId());
        if (transport.trips().stream().anyMatch(trip -> {
            var other = BusinessFreightManifest.parse(trip.cargo());
            return other != null && other.sequence() == source.sequence() && !trip.id().equals(manifest.tripId());
        })) return rejected();
        if (existing != null) {
            // Cancelled and arrived tickets also keep this identity. A retry
            // must observe the original outcome instead of spending again.
            return manifest.matches(existing) && existing.origin().equals(originParking)
                    && existing.destination().equals(destinationParking) && existing.routes().equals(List.of(route.id()))
                    ? new Result(Decision.EXISTING, existing) : rejected();
        }
        // A delayed local receipt or a source already ready for settlement
        // cannot be turned into a newly paid regional delivery.
        var receipt = CitySupplyCoordinator.receipt(source);
        if (liveEvidence != CitySupplyRecovery.Source.RESERVED || savedEvidence != CitySupplyRecovery.Source.RESERVED
                || route.status() != TransportState.ServiceStatus.READY || route.fare() > maximumFare
                || source.payment() > TransportState.MAX_MONEY - route.fare()
                || CitySupplyCoordinator.receiverEvidence(city, receipt) != CitySupplyRecovery.Receiver.NOT_APPLIED
                || CitySupplyCoordinator.receiverEvidence(savedCity, receipt) != CitySupplyRecovery.Receiver.NOT_APPLIED
                || city.quoteFoodIntake(receipt, CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY)
                    != CityLifeState.FoodIntakeResult.ACCEPTED
                || !city.canSpendBusiness(manifest.payer(), source.payment() + route.fare())
                || !transport.canBook(manifest.tripId(), manifest.actor(), TransportState.Purpose.FREIGHT,
                    itinerary, cycle, manifest.cargo())) return rejected();
        // Both owners are in the same authoritative native save and this
        // primitive performs no callbacks between preflight, debit and book.
        if (!city.spendBusiness(manifest.payer(), route.fare())) return rejected();
        var trip = transport.book(manifest.tripId(), manifest.actor(), TransportState.Purpose.FREIGHT,
                itinerary, cycle, manifest.cargo());
        return new Result(Decision.CREATED, trip);
    }

    public static boolean claimRefund(CityLifeState city, TransportState transport, TransportState.Actor actor) {
        if (city == null || transport == null || actor == null || actor.kind() != TransportState.ActorKind.BUSINESS) return false;
        long amount = transport.refund(actor);
        if (!transport.canClaimRefund(actor, amount) || !city.canCreditBusiness(actor.id(), amount)) return false;
        if (!city.creditBusiness(actor.id(), amount)) return false;
        if (!transport.claimRefund(actor, amount))
            throw new IllegalStateException("Original business refund changed during same-thread settlement");
        return true;
    }

    private static boolean reserved(CitySupplyRecovery.Source evidence) {
        return evidence == CitySupplyRecovery.Source.RESERVED || evidence == CitySupplyRecovery.Source.READY;
    }
    private static boolean sameReservation(FoodEconomy live, FoodEconomy saved, FoodEconomy.CitySupplyManifest source) {
        var current = live.shipments().stream().filter(s -> s.id().equals(source.shipmentId())).findFirst().orElse(null);
        var primary = saved.shipments().stream().filter(s -> s.id().equals(source.shipmentId())).findFirst().orElse(null);
        // The invoice manifest intentionally has no courier or source anchor.
        // Both must still name the same original reserved cargo and driver.
        return current != null && primary != null && current.courier().equals(primary.courier())
                && current.fromBusiness().equals(primary.fromBusiness()) && current.toBusiness().equals(primary.toBusiness())
                && current.commodity().equals(primary.commodity()) && current.quantity() == primary.quantity()
                && current.source().equals(primary.source()) && current.destination().equals(primary.destination())
                && current.escrow() == 0 && primary.escrow() == 0;
    }
    private static Result rejected() { return new Result(Decision.REJECTED, null); }
}

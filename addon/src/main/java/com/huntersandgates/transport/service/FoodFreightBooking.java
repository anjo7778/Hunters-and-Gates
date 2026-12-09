package com.huntersandgates.transport.service;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.FiniteGoodsSupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.economy.FoodFiniteGoodsSource;
import com.huntersandgates.food.economy.RegionalShipment;
import java.util.List;
import java.util.UUID;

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
                || !mapped(city,savedCity,source)) return rejected();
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
        if (liveEvidence != CitySupplyRecovery.Source.RESERVED || savedEvidence != CitySupplyRecovery.Source.RESERVED
                || route.status() != TransportState.ServiceStatus.READY || route.fare() > maximumFare
                || source.payment() > TransportState.MAX_MONEY - route.fare()
                || receiverEvidence(city,source) != CitySupplyRecovery.Receiver.NOT_APPLIED
                || receiverEvidence(savedCity,source) != CitySupplyRecovery.Receiver.NOT_APPLIED
                || !receiverCanAccept(city,source)||!receiverCanAccept(savedCity,source)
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

    /** Resume the same original cargo after its exact native tow. The bridge
     * must establish completedIncidentDestination and actual parking before
     * saving Recovery.terminal; this domain transaction verifies that durable
     * attachment, both cancelled-ticket views and all original funding. A
     * retry returns the exact replacement without charging another fare. */
    public static Result rebookRecovered(FoodEconomy liveFood,FoodEconomy savedFood,CityLifeState city,CityLifeState savedCity,
            TransportState transport,TransportState savedTransport,FoodEconomy.CitySupplyManifest source,
            TransportState.Trip previousTrip,UUID vehicle,UUID incident,long generation,
            String recoveryParking,String destinationParking,List<TransportState.Route> itinerary,long cycle,long maximumFare){
        if(liveFood==null||savedFood==null||transport==null||savedTransport==null||!mapped(city,savedCity,source)
                ||vehicle==null||incident==null||recoveryParking==null||destinationParking==null
                ||itinerary==null||itinerary.size()!=1||cycle<0||maximumFare<0||maximumFare>TransportState.MAX_MONEY
                ||!sameReservation(liveFood,savedFood,source)
                ||!reserved(liveFood.citySupplyEvidence(source))||!reserved(savedFood.citySupplyEvidence(source))
                ||receiverEvidence(city,source)!=CitySupplyRecovery.Receiver.NOT_APPLIED
                ||receiverEvidence(savedCity,source)!=CitySupplyRecovery.Receiver.NOT_APPLIED)return rejected();
        var attachment=liveFood.regionalShipment(source.sequence()).orElse(null);
        var primary=savedFood.regionalShipment(source.sequence()).orElse(null);
        if(attachment==null||!attachment.equals(primary)||!source.equals(attachment.manifest())
                ||attachment.phase()!=RegionalShipment.CargoPhase.RECOVERY||attachment.recovery()==null||attachment.carrier()==null)return rejected();
        var recovery=attachment.recovery();
        if(!vehicle.equals(recovery.vehicle())||!incident.equals(recovery.incident())||generation!=recovery.generation()
                ||!recoveryParking.equals(recovery.terminal())||recoveryParking.isEmpty()
                ||!destinationParking.equals(recovery.previousDestination()))return rejected();
        final BusinessFreightManifest manifest;
        try{manifest=BusinessFreightManifest.fromRecovery(source,recovery.previousTrip(),recovery.previousCargo(),
                recovery.previousOrigin(),recovery.previousDestination(),vehicle,incident,generation,recoveryParking,destinationParking);}
        catch(IllegalArgumentException invalid){return rejected();}
        var carrier=attachment.carrier();
        boolean predecessorCarrier=carrier.trip().equals(recovery.previousTrip())&&carrier.cargo().equals(recovery.previousCargo())
                &&carrier.origin().equals(recovery.previousOrigin())&&carrier.destination().equals(recovery.previousDestination());
        boolean replacementCarrier=carrier.trip().equals(manifest.tripId())&&carrier.cargo().equals(manifest.cargo())
                &&carrier.origin().equals(recoveryParking)&&carrier.destination().equals(destinationParking);
        if(!predecessorCarrier&&!replacementCarrier)return rejected();
        var route=itinerary.getFirst();
        if(route==null||!route.equals(transport.route(route.id()))||route.mode()!=TransportState.Mode.FREIGHT_ROAD
                ||!recoveryParking.equals(route.origin())||!destinationParking.equals(route.destination()))return rejected();
        var existing=transport.trip(manifest.tripId());var previous=transport.trip(recovery.previousTrip());
        if(transport.trips().stream().anyMatch(t->{var other=BusinessFreightManifest.parse(t.cargo());
            return other!=null&&other.sequence()==source.sequence()&&t!=existing&&t!=previous;}))return rejected();
        if(existing!=null){
            var savedExisting=savedTransport.trip(existing.id());var savedPrevious=savedTransport.trip(recovery.previousTrip());
            return previous==null&&manifest.matches(existing)&&existing.origin().equals(recoveryParking)
                    &&existing.destination().equals(destinationParking)&&existing.routes().equals(List.of(route.id()))
                    &&(existing.equals(savedExisting)&&savedPrevious==null
                        ||savedExisting==null&&cancelledPredecessor(savedPrevious,recovery))
                    ?new Result(Decision.EXISTING,existing):rejected();
        }
        if(!predecessorCarrier||!cancelledPredecessor(previous,recovery)
                ||!previous.equals(savedTransport.trip(previous.id()))||savedTransport.trip(manifest.tripId())!=null
                ||previousTrip!=null&&!previousTrip.equals(previous)
                ||liveFood.citySupplyEvidence(source)!=CitySupplyRecovery.Source.RESERVED
                ||savedFood.citySupplyEvidence(source)!=CitySupplyRecovery.Source.RESERVED
                ||route.status()!=TransportState.ServiceStatus.READY||route.fare()>maximumFare
                ||source.payment()>TransportState.MAX_MONEY-route.fare()
                ||!receiverCanAccept(city,source)||!receiverCanAccept(savedCity,source)
                ||!city.canSpendBusiness(manifest.payer(),source.payment()+route.fare()))return rejected();
        var replacement=transport.prepareBusinessFreightRecovery(previous,manifest,itinerary,cycle);
        if(replacement==null||!city.spendBusiness(manifest.payer(),route.fare()))return rejected();
        transport.replaceBusinessFreightRecovery(previous,replacement);
        return new Result(Decision.CREATED,replacement);
    }
    private static boolean cancelledPredecessor(TransportState.Trip trip,RegionalShipment.Recovery recovery){
        return trip!=null&&trip.status()==TransportState.Status.CANCELLED&&!trip.materialized()&&trip.vehicle()==null&&trip.refundable()==0
                &&trip.id().equals(recovery.previousTrip())&&trip.cargo().equals(recovery.previousCargo())
                &&trip.origin().equals(recovery.previousOrigin())&&trip.destination().equals(recovery.previousDestination());
    }

    /** The completed ticket is the cross-save replay guard until the exact
     * source retirement and receiver receipt have both been read from healthy
     * independent primaries. Money remaining in Transport's refund ledger is
     * independent of this ticket and is deliberately preserved. */
    public static boolean retireDelivered(FoodEconomy liveFood,FoodEconomy savedFood,CityLifeState city,CityLifeState savedCity,
            TransportState transport,TransportState savedTransport,FoodEconomy.CitySupplyManifest source,
            String originParking,String destinationParking){
        var manifest=normalManifest(source,originParking,destinationParking);
        return retireDelivered(liveFood,savedFood,city,savedCity,transport,savedTransport,source,manifest,originParking,destinationParking);
    }
    /** Recovery callers supply the canonical identity reconstructed from the
     * original saved recovery attachment, not an arbitrary new cargo digest. */
    public static boolean retireDelivered(FoodEconomy liveFood,FoodEconomy savedFood,CityLifeState city,CityLifeState savedCity,
            TransportState transport,TransportState savedTransport,FoodEconomy.CitySupplyManifest source,
            BusinessFreightManifest manifest,String originParking,String destinationParking){
        if(liveFood==null||savedFood==null||!mapped(city,savedCity,source)
                ||liveFood.citySupplyEvidence(source)!=CitySupplyRecovery.Source.RETIRED
                ||savedFood.citySupplyEvidence(source)!=CitySupplyRecovery.Source.RETIRED
                ||receiverEvidence(city,source)!=CitySupplyRecovery.Receiver.APPLIED
                ||receiverEvidence(savedCity,source)!=CitySupplyRecovery.Receiver.APPLIED)return false;
        var trip=transport==null||manifest==null?null:transport.trip(manifest.tripId());
        if(trip!=null&&trip.status()==TransportState.Status.CANCELLED){
            var terminal=liveFood.regionalShipment(source.sequence()).orElse(null);
            var primary=savedFood.regionalShipment(source.sequence()).orElse(null);
            if(terminal==null||!terminal.equals(primary)||!terminal.ready()||terminal.recovery()==null||terminal.carrier()==null
                    ||!terminal.carrier().equals(terminal.recovery().predecessor())
                    ||!destinationParking.equals(terminal.recovery().terminal())
                    ||!trip.id().equals(terminal.carrier().trip())||!trip.cargo().equals(terminal.carrier().cargo())
                    ||!trip.origin().equals(terminal.carrier().origin())||!trip.destination().equals(terminal.carrier().destination()))return false;
        }
        return retireExact(transport,savedTransport,source,manifest,originParking,destinationParking,false);
    }
    /** A cancelled service with physically returned cargo has a source return
     * receipt, never a forged receiver invoice. Both original saves must agree
     * that no intake was applied before the cancelled replay guard is removed. */
    public static boolean retireReturned(FoodEconomy liveFood,FoodEconomy savedFood,CityLifeState city,CityLifeState savedCity,
            TransportState transport,TransportState savedTransport,FoodEconomy.CitySupplyManifest source,
            String originParking,String destinationParking){
        return retireReturned(liveFood,savedFood,city,savedCity,transport,savedTransport,source,
                normalManifest(source,originParking,destinationParking),originParking,destinationParking);
    }
    public static boolean retireReturned(FoodEconomy liveFood,FoodEconomy savedFood,CityLifeState city,CityLifeState savedCity,
            TransportState transport,TransportState savedTransport,FoodEconomy.CitySupplyManifest source,
            BusinessFreightManifest manifest,String originParking,String destinationParking){
        if(liveFood==null||savedFood==null||!mapped(city,savedCity,source)
                ||!liveFood.citySupplyReturnEvidence(source)||!savedFood.citySupplyReturnEvidence(source)
                ||receiverEvidence(city,source)!=CitySupplyRecovery.Receiver.NOT_APPLIED
                ||receiverEvidence(savedCity,source)!=CitySupplyRecovery.Receiver.NOT_APPLIED)return false;
        return retireExact(transport,savedTransport,source,manifest,originParking,destinationParking,true);
    }
    private static boolean retireExact(TransportState transport,TransportState savedTransport,FoodEconomy.CitySupplyManifest source,
            BusinessFreightManifest manifest,String originParking,String destinationParking,boolean returned){
        if(transport==null||savedTransport==null||manifest==null||source==null||!transport.hasRevisionRoom(1)
                ||manifest.sequence()!=source.sequence()||!manifest.payer().equals(CityLifeState.businessAccount(source.destination())))return false;
        var trip=transport.trip(manifest.tripId());
        if(!manifest.matches(trip)||!trip.equals(savedTransport.trip(trip.id()))||!trip.terminal()||trip.materialized()||trip.vehicle()!=null
                ||!trip.origin().equals(originParking)||!trip.destination().equals(destinationParking)
                ||returned&&trip.status()!=TransportState.Status.CANCELLED)return false;
        transport.trips.remove(trip.id());transport.cursor=0;transport.changed();return true;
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
    private static BusinessFreightManifest normalManifest(FoodEconomy.CitySupplyManifest source,String origin,String destination){
        if(source==null||origin==null||destination==null)return null;
        try{return BusinessFreightManifest.from(source,origin,destination);}
        catch(IllegalArgumentException invalid){return null;}
    }
    private static boolean mapped(CityLifeState city,CityLifeState savedCity,FoodEconomy.CitySupplyManifest source){
        if(city==null||savedCity==null||source==null||city.infrastructureFingerprint().isEmpty()
                ||!city.infrastructureFingerprint().equals(savedCity.infrastructureFingerprint()))return false;
        var payer=CityLifeState.businessAccount(source.destination());
        var business=city.businessAccount(payer);var savedBusiness=savedCity.businessAccount(payer);
        if(business==null||savedBusiness==null||!business.facility().equals(source.destination())
                ||!savedBusiness.facility().equals(source.destination()))return false;
        if(CitySupplyCoordinator.receipt(source)!=null)return city.hasFiniteFoodSupplier(source.destination(),source.source())
                &&savedCity.hasFiniteFoodSupplier(source.destination(),source.source());
        return FoodFiniteGoodsSource.receipt(source)!=null;
    }
    private static CitySupplyRecovery.Receiver receiverEvidence(CityLifeState city,FoodEconomy.CitySupplyManifest source){
        var food=CitySupplyCoordinator.receipt(source);
        return food!=null?CitySupplyCoordinator.receiverEvidence(city,food)
                :FiniteGoodsSupplyCoordinator.receiverEvidence(city,FoodFiniteGoodsSource.receipt(source));
    }
    private static boolean receiverCanAccept(CityLifeState city,FoodEconomy.CitySupplyManifest source){
        var food=CitySupplyCoordinator.receipt(source);
        if(food!=null)return city.quoteFoodIntake(food,CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY)==CityLifeState.FoodIntakeResult.ACCEPTED;
        var goods=FoodFiniteGoodsSource.receipt(source);
        return goods!=null&&city.quoteFiniteGoodsIntake(goods,new CityLifeState.FiniteGoodsAdmission(
                city.infrastructureFingerprint(),source.destination(),goods.good(),goods.supplier()))==CityLifeState.FiniteGoodsIntakeResult.ACCEPTED;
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
                && current.escrow() == 0 && primary.escrow() == 0
                &&live.regionalShipment(source.sequence()).equals(saved.regionalShipment(source.sequence()));
    }
    private static Result rejected() { return new Result(Decision.REJECTED, null); }
}

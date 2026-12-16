package com.huntersandgates.citylife;

import static com.huntersandgates.transport.service.TransportState.*;
import java.util.UUID;
import static com.huntersandgates.citylife.CityLifeState.*;

/** Only a matching, completed last mile can satisfy a trip that used city transport. */
public final class IndependentArrival {
    private IndependentArrival() {}

    public static boolean confirmed(boolean city, UUID hunter, UUID group, HunterJourney journey) {
        if (hunter == null || group == null) return false;
        if (journey == null) return !city;
        if (!hunter.equals(journey.hunter())) return false;
        if (!group.equals(journey.operation())) return !city && journey.terminal();
        return journey.kind() == JourneyKind.INDEPENDENT_GATE && journey.stage() == JourneyStage.ARRIVED;
    }

    /** A missing trip or a last-mile timeout is insufficient to retire another group's Gate pin. */
    public static boolean cancelled(UUID hunter, UUID group, HunterJourney journey,
                                    com.huntersandgates.transport.service.TransportState transit) {
        if (journey==null || transit==null || !journey.hunter().equals(hunter)
                || !journey.operation().equals(group) || journey.kind()!=JourneyKind.INDEPENDENT_GATE
                || journey.stage()!=JourneyStage.CANCELLED) return false;
        if (journey.trip()==null) return true;
        var trip=transit.trip(journey.trip());
        return trip!=null && trip.id().equals(journey.trip()) && !trip.materialized()
                && trip.status()==Status.CANCELLED && trip.actor().kind()==ActorKind.HUNTER
                && trip.actor().id().equals(hunter) && trip.purpose()==Purpose.GATE
                && trip.origin().equals(journey.origin()) && trip.destination().equals(journey.destination());
    }
}

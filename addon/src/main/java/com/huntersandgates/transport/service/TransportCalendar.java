package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.time.CalendarOpening;
import com.huntersandgates.evolution.time.CalendarPreferences;
import com.huntersandgates.evolution.time.CalendarPreferencesServer;
import com.huntersandgates.transport.service.TransportState.Mode;
import com.huntersandgates.transport.service.TransportState.Purpose;
import com.huntersandgates.transport.service.TransportState.Route;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.server.MinecraftServer;

/** Read-only admission for a new funded public ticket. Existing tickets never consult this policy. */
public final class TransportCalendar {
    private static final Set<Mode> PUBLIC_MODES = Set.of(Mode.TAXI, Mode.BUS, Mode.METRO,
            Mode.REGIONAL_RAIL, Mode.INTERCITY_RAIL, Mode.INTERNATIONAL_RAIL, Mode.FERRY, Mode.FLIGHT);

    private TransportCalendar() {}

    /** Used only by the original shared booking path, after the private-car owner has had its turn.
     * Private aircraft, medical dispatch and cargo have separate original admission authorities.
     * A route-name prefix cannot exempt a shared passenger booking from its selected window. */
    static boolean applies(Purpose purpose, List<Route> itinerary) {
        Objects.requireNonNull(purpose); Objects.requireNonNull(itinerary);
        return purpose != Purpose.EMERGENCY && purpose != Purpose.FREIGHT
                && itinerary.stream().anyMatch(route -> PUBLIC_MODES.contains(Objects.requireNonNull(route).mode()));
    }

    public static CalendarOpening booking(MinecraftServer server, String origin, Purpose purpose, List<Route> itinerary) {
        CountryServer.requireThread(server);
        return applies(purpose, itinerary) ? atDeparture(server, origin) : CalendarOpening.unrestricted();
    }

    /** The saved departure facility owns the country. Traveler nationality and later transfers do not. */
    public static CalendarOpening atDeparture(MinecraftServer server, String origin) {
        CountryServer.requireThread(server);
        var facility = InfrastructureServer.facility(server.overworld(), origin).orElse(null);
        if (facility == null) return CalendarOpening.unavailable("The original departure facility is unavailable.");
        return CalendarPreferencesServer.opening(server, facility.countryId(), CalendarPreferences.Service.PUBLIC_TRANSPORT);
    }
}

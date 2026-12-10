package com.huntersandgates.transport.service;

import com.huntersandgates.transport.service.TransportState.Mode;
import com.huntersandgates.transport.service.TransportState.Route;
import java.util.List;
import java.util.Objects;

/** Exact first-party public service identity, independent of optional MTR classes. */
public record NativePassengerLink(String id, String first, String second, Mode mode,
                                  int firstCountry, int secondCountry, long distance) {
    public NativePassengerLink {
        Objects.requireNonNull(id);
        Objects.requireNonNull(first);
        Objects.requireNonNull(second);
        Objects.requireNonNull(mode);
        if (!id.startsWith("mtr/") || id.length() <= 4 || first.equals(second)
                || firstCountry < 0 || firstCountry > 31 || secondCountry < 0 || secondCountry > 31
                || distance < 1 || !switch (mode) {
                    case METRO, REGIONAL_RAIL, INTERCITY_RAIL, INTERNATIONAL_RAIL, FERRY, FLIGHT -> true;
                    default -> false;
                }) throw new IllegalArgumentException("Invalid native public passenger link");
    }

    /** A native link is not itself a vehicle, seat, boarding or arrival receipt. */
    public boolean matches(Route route, String networkFingerprint) {
        if (route == null || networkFingerprint == null || networkFingerprint.isBlank()
                || !route.verification().equals(networkFingerprint) || route.mode() != mode
                || route.distance() != distance || !route.roadEdges().equals(List.of(id))) return false;
        if (route.id().equals(id + "/0"))
            return route.origin().equals(first) && route.destination().equals(second)
                    && route.country() == firstCountry;
        if (route.id().equals(id + "/1"))
            return route.origin().equals(second) && route.destination().equals(first)
                    && route.country() == secondCountry;
        return false;
    }
}

package com.huntersandgates.transport.vehicle;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Pure candidate selection for NEW road vehicles. The existing TransportState
 * remains the owner of registrations, trips, money and persistence.
 * The caller must supply a reviewed native registry, not the static JAR inventory.
 * No entity creation, provider loading, saved model replacement or funds movement.
 */
public final class RegionalVehicleSelector {
    public enum Role { PRIVATE_CAR, TAXI, DELIVERY_VAN, FREIGHT_TRUCK, BUS, AMBULANCE }
    public enum TrafficSide { LEFT, RIGHT }

    /** Values are measured on the qualified runtime, including mounted
     * passengers and the installed loadout, not inferred from a model's name. */
    public record Model(String logicalId, String packId, String nativeKey,
                        Set<Role> roles, Set<TrafficSide> testedSides,
                        int passengerSeats, int cargoSlots, int widthMilliblocks,
                        int maximumGradeBasisPoints, String qualifiedStack,
                        boolean manualReady, boolean autonomousReady) {
        public Model {
            logicalId = id(logicalId); packId = id(packId); nativeKey = id(nativeKey);
            roles = Set.copyOf(roles); testedSides = Set.copyOf(testedSides);
            qualifiedStack = fingerprint(qualifiedStack);
            if (roles.isEmpty() || testedSides.isEmpty()
                    || passengerSeats < 0 || passengerSeats > 256
                    || cargoSlots < 0 || cargoSlots > 4096
                    || widthMilliblocks < 1 || widthMilliblocks > 64000
                    || maximumGradeBasisPoints < 0 || maximumGradeBasisPoints > 10000)
                throw new IllegalArgumentException("Invalid qualified vehicle capability");
        }
    }

    /** Country/road policies are supplied by their owners. No name heuristics
     * or automatic right-hand traffic assumption. Dimensions are milliblocks;
     * 1000 grade basis points = 10% slope. Seat count excludes the driver. */
    public record Request(long worldSeed, int countryId, UUID selectionId,
                          Role role, TrafficSide side, int requiredSeats,
                          int requiredCargoSlots, int clearWidthMilliblocks,
                          int routeGradeBasisPoints, boolean autonomous,
                          String activeStack, Set<String> preferredPacks,
                          Set<String> allowedPacks, Set<String> availableModelIds) {
        public Request {
            Objects.requireNonNull(selectionId); Objects.requireNonNull(role);
            Objects.requireNonNull(side); activeStack = fingerprint(activeStack);
            preferredPacks = Set.copyOf(preferredPacks);
            allowedPacks = Set.copyOf(allowedPacks);
            availableModelIds = Set.copyOf(availableModelIds);
            preferredPacks.forEach(RegionalVehicleSelector::id);
            allowedPacks.forEach(RegionalVehicleSelector::id);
            availableModelIds.forEach(RegionalVehicleSelector::id);
            if (countryId < 0 || requiredSeats < 0 || requiredSeats > 256
                    || requiredCargoSlots < 0 || requiredCargoSlots > 4096
                    || clearWidthMilliblocks < 1 || clearWidthMilliblocks > 64000
                    || routeGradeBasisPoints < 0 || routeGradeBasisPoints > 10000)
                throw new IllegalArgumentException("Invalid road selection request");
        }
    }

    private RegionalVehicleSelector() {}

    /**
     * Empty means use the EXISTING qualified backend for this new request,
     * or report unavailable through its service. No fallback to an unsafe
     * vehicle. Never use this to reselect an existing saved registration.
     */
    public static Optional<Model> select(Request request, List<Model> registry) {
        Objects.requireNonNull(request);
        if (registry.size() > 16384) throw new IllegalArgumentException("Oversized vehicle registry");
        Set<String> ids = new HashSet<>(), keys = new HashSet<>();
        List<Model> eligible = new ArrayList<>();
        for (Model model : registry) {
            Objects.requireNonNull(model);
            // Even ineligible duplicate IDs invalidate the snapshot: another
            // consumer must not resolve the same registration differently.
            if (!ids.add(model.logicalId()) || !keys.add(model.nativeKey()))
                throw new IllegalArgumentException("Ambiguous vehicle registry");
            if (model.qualifiedStack().equals(request.activeStack())
                    && model.manualReady()
                    && (!request.autonomous() || model.autonomousReady())
                    && model.roles().contains(request.role())
                    && model.testedSides().contains(request.side())
                    && model.passengerSeats() >= request.requiredSeats()
                    && model.cargoSlots() >= request.requiredCargoSlots()
                    && model.widthMilliblocks() <= request.clearWidthMilliblocks()
                    && model.maximumGradeBasisPoints() >= request.routeGradeBasisPoints()
                    && request.allowedPacks().contains(model.packId())
                    && request.availableModelIds().contains(model.logicalId()))
                eligible.add(model);
        }
        if (eligible.isEmpty()) return Optional.empty();
        // Prefer regional suppliers without banning qualified imports.
        // Canonical order makes selection independent of registry iteration.
        // No stock is reserved here; caller must revalidate and commit using
        // the authoritative ownership/freight transaction.
        eligible.sort(Comparator.comparing(Model::logicalId));
        int total = eligible.stream().mapToInt(m -> weight(request, m)).sum();
        int target = (int) Long.remainderUnsigned(draw(request), total);
        for (Model model : eligible) {
            target -= weight(request, model);
            if (target < 0) return Optional.of(model);
        }
        throw new IllegalStateException("Invalid vehicle selection weight");
    }

    private static int weight(Request request, Model model) {
        return request.preferredPacks().contains(model.packId()) ? 3 : 1;
    }

    private static long draw(Request request) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(ByteBuffer.allocate(28).putLong(request.worldSeed())
                    .putInt(request.countryId())
                    .putLong(request.selectionId().getMostSignificantBits())
                    .putLong(request.selectionId().getLeastSignificantBits()).array());
            digest.update(request.role().name().getBytes(StandardCharsets.US_ASCII));
            return ByteBuffer.wrap(digest.digest()).getLong();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static String id(String value) {
        if (value == null || value.isBlank() || value.length() > 192
                || !value.equals(value.strip()) || value.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Invalid vehicle identity");
        return value;
    }

    private static String fingerprint(String value) {
        if (value == null || !value.matches("[a-f0-9]{64}"))
            throw new IllegalArgumentException("Exact runtime fingerprint required");
        return value;
    }
}

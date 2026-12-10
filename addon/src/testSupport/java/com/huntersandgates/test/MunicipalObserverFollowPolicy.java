package com.huntersandgates.test;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Bounded disposable-observer recovery; never grants native vehicle progress. */
public final class MunicipalObserverFollowPolicy {
    public static final int MAX_ATTEMPTS = 8;
    private record Key(UUID vehicle, int chunkX, int chunkZ) {}
    private final Set<Key> attempts = new LinkedHashSet<>();

    public boolean admit(UUID originalVehicle, boolean near, boolean originalPassenger,
                         boolean entitiesLoaded, boolean entityTicking, boolean distanceTicking,
                         int observerX, int observerZ, int vehicleX, int vehicleZ) {
        if (originalVehicle == null || !near || !originalPassenger || !entitiesLoaded
                || entityTicking || !distanceTicking || attempts.size() >= MAX_ATTEMPTS) return false;
        int x = Math.floorDiv(vehicleX, 16), z = Math.floorDiv(vehicleZ, 16);
        if (Math.floorDiv(observerX, 16) == x && Math.floorDiv(observerZ, 16) == z) return false;
        return attempts.add(new Key(originalVehicle, x, z));
    }

    /** Recognize only this disposable observer in the original native stop record. */
    public static boolean obstructs(UUID observer, java.util.Map<?,?> nativeObservation) {
        if (observer == null || nativeObservation == null) return false;
        if (("pedestrian:" + observer).equals(nativeObservation.get("driverStop"))) return true;
        return "pedestrian_in_crossing".equals(nativeObservation.get("signalReason"))
                && nativeObservation.get("signalPedestrians") instanceof String pedestrians
                && pedestrians.contains("ServerPlayer/" + observer + "@");
    }

    public int attempts() { return attempts.size(); }
}

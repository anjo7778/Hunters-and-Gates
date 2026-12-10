package com.huntersandgates.test.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.transport.service.TransportState;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Bounded observations of the original rejected store call in the disposable client fixture. */
public final class NativeGarageStorageObservation {
    private static final int MAX_REJECTIONS = 4, MAX_PASSENGERS = 8;
    private static final AtomicInteger REJECTIONS = new AtomicInteger();
    private static final Gson JSON = new GsonBuilder().serializeNulls().setPrettyPrinting().create();
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    private NativeGarageStorageObservation() {}

    /** Receives the original method locals; never repeats a service or entity lookup. */
    public static void rejected(ServerPlayer player, UUID requestedId, TransportState.Vehicle vehicle,
                                Entity raw, InfrastructurePlan.Facility garage, Boolean originalGarageAccess) {
        int sample = REJECTIONS.getAndUpdate(seen -> Math.min(MAX_REJECTIONS, seen + 1));
        if (sample >= MAX_REJECTIONS) return;
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("schema", 1);
            snapshot.put("sample", sample + 1);
            snapshot.put("timing", "same_server_store_rejection_before_original_failure_return");
            snapshot.put("pure_predicate_observations", "rechecked_from_original_locals_in_the_same_call");
            snapshot.put("server_tick", player.server.getTickCount());
            snapshot.put("dimension", player.level().dimension().location().toString());
            snapshot.put("player", player.getUUID().toString());
            snapshot.put("player_position", position(player.position()));
            snapshot.put("requested_registration", requestedId.toString());
            snapshot.put("registration", vehicle.id().toString());
            snapshot.put("registration_matches_request", vehicle.id().equals(requestedId));
            snapshot.put("model", vehicle.model());
            snapshot.put("owner_kind", vehicle.owner().kind().name());
            snapshot.put("owner", vehicle.owner().id().toString());
            snapshot.put("owner_is_requesting_player", vehicle.owner().kind() == TransportState.ActorKind.PLAYER
                    && vehicle.owner().id().equals(player.getUUID()));
            snapshot.put("registered_entity", vehicle.entityId().toString());
            snapshot.put("registered_status", vehicle.status().name());
            snapshot.put("registered_garage", vehicle.garage());
            snapshot.put("original_entity_lookup_found", raw != null);
            snapshot.put("original_entity_is_automobile", raw instanceof AutomobileEntity);
            snapshot.put("original_facility_lookup_found", garage != null);
            snapshot.put("original_can_use_garage_evaluated", originalGarageAccess != null);
            snapshot.put("original_can_use_garage_return", originalGarageAccess);
            if (garage != null) {
                var entrance = garage.entrance();
                snapshot.put("garage", garage.id());
                snapshot.put("garage_entrance", List.of(entrance.getX(), entrance.getY(), entrance.getZ()));
            }
            if (raw != null) {
                snapshot.put("native_entity", raw.getUUID().toString());
                snapshot.put("native_entity_matches_registration", raw.getUUID().equals(vehicle.entityId()));
                snapshot.put("native_entity_type", BuiltInRegistries.ENTITY_TYPE.getKey(raw.getType()).toString());
                snapshot.put("native_entity_removed", raw.isRemoved());
                snapshot.put("native_entity_position", position(raw.position()));
            }
            if (raw instanceof AutomobileEntity auto) {
                double playerDistanceSquared = player.distanceToSqr(auto);
                snapshot.put("player_distance_squared", playerDistanceSquared);
                snapshot.put("player_distance_exceeds_12", playerDistanceSquared > 12 * 12);
                if (garage != null) {
                    double garageDistanceSquared = auto.position().distanceToSqr(Vec3.atCenterOf(garage.entrance()));
                    snapshot.put("garage_distance_squared", garageDistanceSquared);
                    snapshot.put("garage_distance_exceeds_32", garageDistanceSquared > 32 * 32);
                }
                var passengers = auto.getPassengers();
                snapshot.put("passenger_count", passengers.size());
                snapshot.put("passengers_truncated", passengers.size() > MAX_PASSENGERS);
                List<Map<String, Object>> observedPassengers = new ArrayList<>();
                for (int i = 0; i < Math.min(MAX_PASSENGERS, passengers.size()); i++) {
                    Entity passenger = passengers.get(i);
                    observedPassengers.add(Map.of("entity", passenger.getUUID().toString(),
                            "type", BuiltInRegistries.ENTITY_TYPE.getKey(passenger.getType()).toString(),
                            "is_requesting_player", passenger == player));
                }
                snapshot.put("passengers", observedPassengers);
            }
            LOG.info("HG_NATIVE_GARAGE_STORE_REJECTION {}", JSON.toJson(snapshot));
        } catch (RuntimeException unavailable) {
            // Observability must not replace the original rejection or the journey's assertion.
            LOG.warn("HG_NATIVE_GARAGE_STORE_REJECTION_UNAVAILABLE sample={} exception={}",
                    sample + 1, unavailable.getClass().getSimpleName());
        }
    }

    private static List<Double> position(Vec3 position) {
        return List.of(position.x, position.y, position.z);
    }
}

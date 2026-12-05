package com.huntersandgates.transport.vehicle;

import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Native physical operations for one road-vehicle provider.
 *
 * The existing transport service owns registrations, tickets, passengers,
 * fare transactions, route reservations, and all persistent ledger mutations.
 * Implementations must use native physics, never create a second trip ledger,
 * force-load chunks, or publish an entity during create/restore. Callers
 * remain responsible for server-thread checks, world/route authorization,
 * occupancy, identity custody, and atomic publication/retirement.
 *
 * Native payloads are provider-specific. Never pass one provider's payload
 * to another or reselect a model for an existing saved registration.
 */
public interface RoadVehicleBackend<E extends Entity> extends VehicleSeats<E> {
    String providerId();
    Class<E> entityType();

    default boolean supports(Entity entity) {
        return entityType().isInstance(entity);
    }

    E create(ServerLevel level, UUID entityId, String nativeModel, Vec3 position,
             float yaw, boolean autonomous);
    E restore(ServerLevel level, UUID entityId, CompoundTag saved, Vec3 position);
    E restoreAutonomous(ServerLevel level, UUID entityId, CompoundTag saved, Vec3 position);

    /** Board the explicitly authorized private driver. Ordinary autonomous
     * boarding remains passenger-only; the trip owner selects this operation. */
    default boolean boardDriver(E entity, Entity actor) { return board(entity, actor); }

    /** Publish only after the authoritative registration has accepted custody. */
    default boolean publish(E entity) { return entity.level().addFreshEntity(entity); }

    /** Remove the captured native body and auxiliary views without dropping or
     * duplicating its escrowed inventory. Also cleans up unpublished construction. */
    void discard(E entity);

    /** A loaded wrapper may need native initialization before it can be operated. */
    default boolean ready(E entity) { return true; }
    /** Native wheel/ground contact; a proxy MC body's flag may not mirror it. */
    boolean grounded(E entity);
    /** Current native forward direction; proxy MC rotation can remain stale. */
    Vec3 forward(E entity);
    double speed(E entity);
    List<AABB> collisionBoxes(E entity);

    /** Resolve a native body or one of its interaction/hitbox proxies to that body. */
    Entity rootVehicle(Entity target);

    /** Snapshot the native body without passenger ownership. */
    CompoundTag capture(E entity);

    /** Preserve permanent installed parts, cargo and upgrades; exclude
     * temporary driver state from parked escrow. */
    CompoundTag captureParked(E entity);

    /** Operate the native controls, not the entity position or travel ledger. */
    void steer(E entity, Vec3 destination, boolean stop);
    void halt(E entity);
    double parkingApproach(E entity);

    /** These checks must not force-load unready chunks. */
    boolean clear(ServerLevel level, Vec3 position, double width, double height);
    boolean clearRoad(ServerLevel level, RoadConstructionPlan plan,
                      Vec3 position, double width, double height);
}

package com.huntersandgates.transport.vehicle;

import java.util.List;
import net.minecraft.world.entity.Entity;

/** Physical seating operations shared by road providers and native passenger bridges.
 * The trip and society owners retain eligibility, proximity, fare and identity checks. */
public interface VehicleSeats<E extends Entity> {
    /** Actual riding actors, excluding intermediate native seat entities.
     * The immutable snapshot remains safe to iterate while actors dismount. */
    List<Entity> occupants(E vehicle);
    boolean hasOccupant(E vehicle, Entity actor);
    Entity controllingOccupant(E vehicle);

    /** Use the provider's real seat lifecycle, without moving the vehicle. */
    boolean board(E vehicle, Entity actor);

    /** Synchronously release this actor from this vehicle only. */
    void dismount(E vehicle, Entity actor);

    /** Vanilla entity seating for callers whose native vehicle directly owns riders.
     * This keeps the existing non-road bridge contract independent of optional mods. */
    VehicleSeats<Entity> DIRECT = new VehicleSeats<>() {
        @Override public List<Entity> occupants(Entity vehicle) {
            return List.copyOf(vehicle.getPassengers());
        }
        @Override public boolean hasOccupant(Entity vehicle, Entity actor) {
            return vehicle != null && actor != null && actor.getVehicle() == vehicle;
        }
        @Override public Entity controllingOccupant(Entity vehicle) {
            return vehicle.getControllingPassenger();
        }
        @Override public boolean board(Entity vehicle, Entity actor) {
            return actor.startRiding(vehicle, true);
        }
        @Override public void dismount(Entity vehicle, Entity actor) {
            if (hasOccupant(vehicle, actor)) actor.stopRiding();
        }
    };
}

package com.huntersandgates.transport.vehicle;

import com.huntersandgates.transport.roads.RoadConstructionPlan;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import io.github.foundationgames.automobility.entity.HitboxEntity;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Existing native runtime implementation of the shared physical seam.
 * Loading remains confined to Automobility-enabled call sites. Every
 * operation delegates to the existing reviewed adapter without changing
 * native model IDs, saved NBT, driver controls or ownership. */
final class AutomobilityRoadBackend implements RoadVehicleBackend<AutomobileEntity> {
    static final AutomobilityRoadBackend INSTANCE = new AutomobilityRoadBackend();
    private AutomobilityRoadBackend() {}

    @Override public String providerId() { return AutomobilityAdapter.MOD_ID; }
    @Override public Class<AutomobileEntity> entityType() { return AutomobileEntity.class; }

    @Override public void discard(AutomobileEntity entity) {
        // destroyAutomobile removes chest attachments and drops their cargo even
        // with drops=false. The caller already escrowed that cargo before removal.
        entity.hitboxes.forEach(Entity::discard);
        entity.discard();
    }
    @Override public double speed(AutomobileEntity entity) { return entity.getHSpeed(); }
    @Override public boolean grounded(AutomobileEntity entity) { return entity.onGround(); }
    @Override public Vec3 forward(AutomobileEntity entity) { return entity.getLookAngle(); }
    @Override public List<AABB> collisionBoxes(AutomobileEntity entity) {
        return entity.hitboxes.stream().filter(hitbox -> !hitbox.isRemoved())
                .map(Entity::getBoundingBox).toList();
    }
    @Override public Entity rootVehicle(Entity target) {
        return target instanceof AutomobileEntity automobile ? automobile
                : target instanceof HitboxEntity hitbox ? hitbox.automobile() : null;
    }

    @Override
    public AutomobileEntity create(ServerLevel level, UUID entityId, String nativeModel,
                                   Vec3 position, float yaw, boolean autonomous) {
        return AutomobilityAdapter.create(level, entityId, nativeModel, position, yaw, autonomous);
    }

    @Override
    public AutomobileEntity restore(ServerLevel level, UUID entityId,
                                    CompoundTag saved, Vec3 position) {
        return AutomobilityAdapter.restore(level, entityId, saved, position);
    }

    @Override
    public AutomobileEntity restoreAutonomous(ServerLevel level, UUID entityId,
                                              CompoundTag saved, Vec3 position) {
        return AutomobilityAdapter.restoreAutonomous(level, entityId, saved, position);
    }

    @Override public CompoundTag capture(AutomobileEntity entity) {
        return AutomobilityAdapter.capture(entity);
    }
    @Override public CompoundTag captureParked(AutomobileEntity entity) {
        return AutomobilityAdapter.captureParked(entity);
    }
    @Override public List<Entity> occupants(AutomobileEntity vehicle) {
        return List.copyOf(vehicle.getPassengers());
    }
    @Override public boolean hasOccupant(AutomobileEntity vehicle, Entity actor) {
        return vehicle != null && actor != null && actor.getVehicle() == vehicle;
    }
    @Override public Entity controllingOccupant(AutomobileEntity vehicle) {
        return vehicle.getControllingPassenger();
    }
    @Override public boolean board(AutomobileEntity vehicle, Entity actor) {
        return actor.startRiding(vehicle, true);
    }
    @Override public void dismount(AutomobileEntity vehicle, Entity actor) {
        if (hasOccupant(vehicle, actor)) actor.stopRiding();
    }
    @Override public void steer(AutomobileEntity entity, Vec3 destination, boolean stop) {
        AutomobilityAdapter.steer(entity, destination, stop);
    }
    @Override public void halt(AutomobileEntity entity) {
        AutomobilityAdapter.halt(entity);
    }
    @Override public double parkingApproach(AutomobileEntity entity) {
        return AutomobilityAdapter.parkingApproach(entity);
    }
    @Override public boolean clear(ServerLevel level, Vec3 position, double width, double height) {
        return AutomobilityAdapter.clear(level, position, width, height);
    }
    @Override
    public boolean clearRoad(ServerLevel level, RoadConstructionPlan plan,
                             Vec3 position, double width, double height) {
        return AutomobilityAdapter.clearRoad(level, plan, position, width, height);
    }
}

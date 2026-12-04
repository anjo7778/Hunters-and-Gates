package com.huntersandgates.transport.vehicle;

import com.huntersandgates.transport.roads.RoadConstructionPlan;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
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

package com.huntersandgates.transport.vehicle;

import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Provider dispatch only. TransportState remains the sole owner of vehicles and trips. */
public final class RoadVehicleBackends implements RoadVehicleBackend<Entity> {
    public static final RoadVehicleBackends INSTANCE = new RoadVehicleBackends();
    public static final String PROVIDER_TAG = "huntersgates_road_provider";
    public static final String MODEL_TAG = "huntersgates_road_model";
    private RoadVehicleBackends() {}

    /** The native integration and packet boundary are qualified for these exact engine bytes only. */
    public static boolean mtsAvailable() {
        return ModList.get().getModContainerById("mts")
                .map(container -> container.getModInfo().getVersion().toString().equals("24.0.0")).orElse(false);
    }
    public static boolean available() {
        return ModList.get().isLoaded("automobility") || mtsAvailable();
    }

    @SuppressWarnings("unchecked")
    private static RoadVehicleBackend<Entity> erased(RoadVehicleBackend<?> backend) {
        return (RoadVehicleBackend<Entity>) backend;
    }

    /** No optional provider is initialized until its mod has been loaded. */
    public static RoadVehicleBackend<Entity> forEntity(Entity entity) {
        if (entity == null) return null;
        if (ModList.get().isLoaded("automobility") && AutomobilityRoadBackend.INSTANCE.supports(entity))
            return erased(AutomobilityRoadBackend.INSTANCE);
        if (mtsAvailable() && MtsRoadBackend.INSTANCE.supports(entity))
            return erased(MtsRoadBackend.INSTANCE);
        return null;
    }

    public static RoadVehicleBackend<Entity> forModel(String model) {
        if (RoadModelBinding.automobility(model) && ModList.get().isLoaded("automobility"))
            return erased(AutomobilityRoadBackend.INSTANCE);
        if (RoadModelBinding.provider(model) == RoadModelBinding.Provider.MTS && mtsAvailable()) return erased(MtsRoadBackend.INSTANCE);
        return null;
    }

    public static boolean matchesModel(Entity entity, String model) {
        var backend = forEntity(entity);
        if (backend == null) return false;
        if ("automobility".equals(backend.providerId())) return RoadModelBinding.automobility(model);
        return model != null && model.equals(MtsRoadBackend.modelId(entity));
    }

    private RoadVehicleBackend<Entity> require(Entity entity) {
        var backend = forEntity(entity);
        if (backend == null) throw new IllegalArgumentException("Native road provider is unavailable");
        return backend;
    }

    private static RoadVehicleBackend<Entity> savedProvider(CompoundTag saved) {
        String provider = saved.getCompound("NeoForgeData").getString(PROVIDER_TAG);
        if (provider.isEmpty() || provider.equals("automobility")) {
            var meta=saved.getCompound("NeoForgeData");
            if (saved.contains("entityid") || saved.contains("huntersgates_mts_factory_stage")
                    || saved.contains("huntersgates_mts_original_stage") || saved.contains("huntersgates_mts_original_item")
                    || meta.contains("huntersgates_mts_key") || meta.contains("huntersgates_mts_entity"))
                throw new IllegalArgumentException("Foreign native payload cannot be decoded as a legacy automobile");
            if (ModList.get().isLoaded("automobility")) return erased(AutomobilityRoadBackend.INSTANCE);
        } else if (provider.equals("mts") && mtsAvailable()) return erased(MtsRoadBackend.INSTANCE);
        throw new IllegalArgumentException("Stored vehicle requires its original native provider");
    }

    /** Validate saved custody before any native object is constructed. */
    public Entity restoreForModel(ServerLevel level, UUID id, String model, CompoundTag saved, Vec3 position, boolean autonomous) {
        var provider = savedProvider(saved);
        String expected = RoadModelBinding.automobility(model) ? "automobility"
                : RoadModelBinding.provider(model) == RoadModelBinding.Provider.MTS ? "mts" : "";
        if (!provider.providerId().equals(expected)
                || expected.equals("mts") && !model.equals(saved.getCompound("NeoForgeData").getString(MODEL_TAG)))
            throw new IllegalArgumentException("Stored payload does not match the registered model");
        return autonomous ? provider.restoreAutonomous(level, id, saved, position) : provider.restore(level, id, saved, position);
    }

    @Override public String providerId() { return "road"; }
    @Override public Class<Entity> entityType() { return Entity.class; }
    @Override public boolean supports(Entity entity) { return forEntity(entity) != null; }
    @Override public Entity create(ServerLevel level, UUID id, String model, Vec3 position, float yaw, boolean autonomous) {
        var backend = forModel(model);
        if (backend == null) throw new IllegalArgumentException("Registered vehicle model is unavailable");
        String key = backend.providerId().equals("mts") ? MtsRoadBackend.modelKeys().get(model) : model;
        return backend.create(level, id, key, position, yaw, autonomous);
    }
    @Override public Entity restore(ServerLevel level, UUID id, CompoundTag saved, Vec3 position) {
        return savedProvider(saved).restore(level, id, saved, position);
    }
    @Override public Entity restoreAutonomous(ServerLevel level, UUID id, CompoundTag saved, Vec3 position) {
        return savedProvider(saved).restoreAutonomous(level, id, saved, position);
    }
    @Override public boolean publish(Entity entity) { return require(entity).publish(entity); }
    @Override public void discard(Entity entity) { require(entity).discard(entity); }
    @Override public boolean ready(Entity entity) { var backend = forEntity(entity); return backend != null && backend.ready(entity); }
    @Override public double speed(Entity entity) { return require(entity).speed(entity); }
    @Override public boolean grounded(Entity entity) { return require(entity).grounded(entity); }
    @Override public Vec3 forward(Entity entity) { return require(entity).forward(entity); }
    @Override public List<AABB> collisionBoxes(Entity entity) { return require(entity).collisionBoxes(entity); }
    @Override public Entity rootVehicle(Entity target) {
        if (target == null) return null;
        if (ModList.get().isLoaded("automobility")) {
            var root = AutomobilityRoadBackend.INSTANCE.rootVehicle(target);
            if (root != null) return root;
        }
        return mtsAvailable() ? MtsRoadBackend.INSTANCE.rootVehicle(target) : null;
    }
    @Override public CompoundTag capture(Entity entity) { return require(entity).capture(entity); }
    @Override public CompoundTag captureParked(Entity entity) { return require(entity).captureParked(entity); }
    @Override public void steer(Entity entity, Vec3 destination, boolean stop) { require(entity).steer(entity, destination, stop); }
    @Override public void halt(Entity entity) { require(entity).halt(entity); }
    @Override public double parkingApproach(Entity entity) { return require(entity).parkingApproach(entity); }
    @Override public List<Entity> occupants(Entity entity) { return require(entity).occupants(entity); }
    @Override public boolean hasOccupant(Entity entity, Entity actor) { return require(entity).hasOccupant(entity, actor); }
    @Override public Entity controllingOccupant(Entity entity) { return require(entity).controllingOccupant(entity); }
    @Override public boolean board(Entity entity, Entity actor) { return ready(entity) && require(entity).board(entity, actor); }
    @Override public boolean boardDriver(Entity entity, Entity actor) { return ready(entity) && require(entity).boardDriver(entity, actor); }
    @Override public void dismount(Entity entity, Entity actor) { require(entity).dismount(entity, actor); }
    @Override public boolean clear(ServerLevel level, Vec3 position, double width, double height) {
        return RoadVehicleClearance.clear(level, position, width, height);
    }
    @Override public boolean clearRoad(ServerLevel level, RoadConstructionPlan plan, Vec3 position, double width, double height) {
        return RoadVehicleClearance.clearRoad(level, plan, position, width, height);
    }
}

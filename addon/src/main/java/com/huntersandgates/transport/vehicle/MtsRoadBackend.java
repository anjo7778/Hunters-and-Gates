package com.huntersandgates.transport.vehicle;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.vehicle.mixin.MtsItemStackAccess;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import mcinterface1211.BuilderEntityExisting;
import mcinterface1211.BuilderEntityLinkedSeat;
import mcinterface1211.WrapperEntity;
import mcinterface1211.WrapperWorld;
import minecrafttransportsimulator.baseclasses.Point3D;
import minecrafttransportsimulator.entities.components.AEntityA_Base;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartEngine;
import minecrafttransportsimulator.entities.instances.PartGroundDevice;
import minecrafttransportsimulator.entities.instances.PartInteractable;
import minecrafttransportsimulator.entities.instances.PartSeat;
import minecrafttransportsimulator.items.components.AItemPack;
import minecrafttransportsimulator.items.instances.ItemVehicle;
import minecrafttransportsimulator.packloading.PackParser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Exact MTS 24.0.0 / NeoForge 1.21.1 adapter. The native body, installed parts,
 * physics, seats, engine, fuel and inventory remain MTS objects. A staged MC
 * wrapper has no native world side effects until {@link #publish} is called.
 */
public final class MtsRoadBackend implements RoadVehicleBackend<BuilderEntityExisting> {
    public static final MtsRoadBackend INSTANCE = new MtsRoadBackend();
    public static final String PROVIDER_TAG = "huntersgates_road_provider";
    public static final String MODEL_TAG = "huntersgates_road_model";
    public static final String KEY_TAG = "huntersgates_mts_key";
    public static final String NATIVE_ID_TAG = "huntersgates_mts_entity";
    private static final String AUTO_TAG = "huntersgates_mts_autonomous";
    private static final String FACTORY_STAGE = "huntersgates_mts_factory_stage";
    private static final int MAX_PAYLOAD = 131_072;

    private MtsRoadBackend() {}

    @Override public String providerId() { return "mts"; }
    @Override public Class<BuilderEntityExisting> entityType() { return BuilderEntityExisting.class; }

    /** Native registry identities, including each actual registered variant. */
    public static Map<String, String> modelKeys() {
        Map<String, String> result = new LinkedHashMap<>();
        for (var item : PackParser.getAllPackItems()) if (item instanceof ItemVehicle vehicle) {
            String key = nativeKey(vehicle);
            String model = RoadModelBinding.mtsModelId(key);
            if (result.putIfAbsent(model, key) != null)
                throw new IllegalStateException("Duplicate native MTS vehicle identity: " + key);
        }
        return Map.copyOf(result);
    }

    public static String nativeKey(ItemVehicle item) {
        JsonArray key = new JsonArray();
        key.add(item.definition.packID); key.add(item.definition.systemName); key.add(item.subDefinition.subName);
        String value = key.toString();
        RoadModelBinding.mtsModelId(value); // Shared persistence bound and UTF-8 validation.
        return value;
    }

    public static ItemVehicle resolveModel(String key) {
        RoadModelBinding.mtsModelId(key);
        var json = JsonParser.parseString(key);
        if (!json.isJsonArray() || json.getAsJsonArray().size() != 3)
            throw new IllegalArgumentException("MTS model requires exact pack, model and variant");
        var parts = json.getAsJsonArray();
        for (var value : parts) if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IllegalArgumentException("MTS model identity is not a string");
        AItemPack<?> item = PackParser.getItem(parts.get(0).getAsString(), parts.get(1).getAsString(), parts.get(2).getAsString());
        if (!(item instanceof ItemVehicle vehicle) || !nativeKey(vehicle).equals(key))
            throw new IllegalArgumentException("Exact MTS vehicle variant is unavailable");
        return vehicle;
    }

    /** Empty for a body without a valid immutable managed model binding. */
    public static String modelId(Entity body) {
        if (!(body instanceof BuilderEntityExisting)) return "";
        var data = body.getPersistentData();
        if (!"mts".equals(data.getString(PROVIDER_TAG))) return "";
        try {
            String model = data.getString(MODEL_TAG), key = data.getString(KEY_TAG);
            return RoadModelBinding.matchesMts(model, key) ? model : "";
        } catch (IllegalArgumentException malformed) { return ""; }
    }

    @Override public boolean supports(Entity body) { return !modelId(body).isEmpty(); }

    /** Does not create, relink, tick or force-load any native object. */
    public static EntityVehicleF_Physics nativeVehicle(BuilderEntityExisting body) {
        if (modelId(body).isEmpty() || !(body.level() instanceof ServerLevel level)) return null;
        EntityVehicleF_Physics vehicle;
        if (body instanceof StagedBody staged && staged.nativeBody() != null) {
            vehicle = staged.nativeBody();
        } else {
            var tag = body.getPersistentData();
            if (!tag.hasUUID(NATIVE_ID_TAG)) return null;
            var found = WrapperWorld.getWrapperFor(level).getEntity(tag.getUUID(NATIVE_ID_TAG));
            if (!(found instanceof EntityVehicleF_Physics nativeBody)) return null;
            vehicle = nativeBody;
        }
        var metadata = body.getPersistentData();
        return vehicle.isValid && metadata.hasUUID(NATIVE_ID_TAG) && metadata.getUUID(NATIVE_ID_TAG).equals(vehicle.uniqueUUID)
                && keyOf(vehicle).equals(metadata.getString(KEY_TAG)) ? vehicle : null;
    }

    private static String keyOf(EntityVehicleF_Physics vehicle) {
        JsonArray key = new JsonArray();
        key.add(vehicle.definition.packID); key.add(vehicle.definition.systemName); key.add(vehicle.subDefinition.subName);
        return key.toString();
    }

    @Override public boolean ready(BuilderEntityExisting body) {
        var vehicle = nativeVehicle(body);
        if (vehicle == null || !body.loadedFromSavedNBT
                || vehicle.world.getEntity(vehicle.uniqueUUID) != vehicle) return false;
        // Native 24.0.0 merges the original load tag over current MC data on
        // every save. Once restored, discard that stale input; native save()
        // now owns the full payload and current ledger tags must survive.
        if (body.lastLoadedNBT != null) {
            CompoundTag loaded = body.lastLoadedNBT;
            body.lastLoadedNBT = null;
            try {
                CompoundTag actual = new CompoundTag(); body.saveWithoutId(actual);
                requirePartIdentities(loaded, actual);
            } catch (RuntimeException invalidLoad) {
                // The native loader logs and skips an unavailable part. Keep
                // the original save recoverable and refuse operation/capture.
                body.lastLoadedNBT = loaded;
                halt(body);
                return false;
            }
        }
        return true;
    }

    @Override public BuilderEntityExisting create(ServerLevel level, UUID entityId, String nativeModel,
                                                   Vec3 position, float yaw, boolean autonomous) {
        requireStage(level, entityId, position);
        if (!Float.isFinite(yaw)) throw new IllegalArgumentException("Invalid vehicle orientation");
        var item = resolveModel(nativeModel);
        if (item.definition.motorized == null || item.definition.motorized.isAircraft
                || item.definition.motorized.isBlimp || item.definition.motorized.isTrailer)
            throw new IllegalArgumentException("The native model is not a road vehicle");
        StagedBody body = new StagedBody(level, item, null);
        body.setUUID(entityId); body.setPos(position); body.setYRot(yaw);
        bind(body, nativeModel, autonomous);
        return body;
    }

    /** Stages one real original without consuming it or constructing native parts/tanks. */
    public BuilderEntityExisting stageOriginal(ServerLevel level, UUID entityId, ItemStack oneOriginal,
                                               Vec3 position, float yaw, boolean autonomous) {
        requireStage(level, entityId, position);
        if (!Float.isFinite(yaw)) throw new IllegalArgumentException("Invalid vehicle orientation");
        var original = MtsVehicleItems.inspectOriginal(oneOriginal);
        MtsVehicleItems.requireNoLiveIds(level, original.data());
        StagedBody body = new StagedBody(level, original.item(), null, original);
        body.setUUID(entityId); body.setPos(position); body.setYRot(yaw);
        bind(body, nativeKey(original.item()), autonomous);
        CompoundTag stage = capture(body); // The persisted item and its native data must fit before consumption.
        if (autonomous && !MtsVehicleItems.autonomousReady(modelId(body), stage))
            throw new IllegalArgumentException("This original loadout or fuel is not qualified for autonomous road use");
        return body;
    }

    @Override public BuilderEntityExisting restore(ServerLevel level, UUID entityId, CompoundTag saved, Vec3 position) {
        requireStage(level, entityId, position);
        if (saved == null || saved.toString().length() > MAX_PAYLOAD)
            throw new IllegalArgumentException("Invalid MTS vehicle payload size");
        CompoundTag copy = saved.copy(), meta = copy.getCompound("NeoForgeData");
        if (MtsVehicleItems.hasOriginalMarkers(copy)) {
            var original = MtsVehicleItems.originalFromStage(level, copy);
            String key = nativeKey(original.item());
            if (!"mts".equals(meta.getString(PROVIDER_TAG)) || !key.equals(meta.getString(KEY_TAG))
                    || !RoadModelBinding.matchesMts(meta.getString(MODEL_TAG), key))
                throw new IllegalArgumentException("Original-item stage identity is invalid");
            var body = stageOriginal(level, entityId, original.stack(), position,
                    copy.getFloat(MtsVehicleItems.ORIGINAL_YAW), meta.getBoolean(AUTO_TAG));
            body.getPersistentData().merge(meta.copy());
            return body;
        }
        if (copy.contains(FACTORY_STAGE)) {
            if (!copy.contains(FACTORY_STAGE, Tag.TAG_INT) || copy.getInt(FACTORY_STAGE) != 1
                    || copy.contains("entityid")
                    || !copy.contains("huntersgates_mts_factory_yaw", Tag.TAG_FLOAT)
                    || !Float.isFinite(copy.getFloat("huntersgates_mts_factory_yaw"))
                    || !"mts".equals(meta.getString(PROVIDER_TAG))
                    || !RoadModelBinding.matchesMts(meta.getString(MODEL_TAG), meta.getString(KEY_TAG)))
                throw new IllegalArgumentException("MTS factory-stage identity is invalid");
            var body = create(level, entityId, meta.getString(KEY_TAG), position,
                    copy.getFloat("huntersgates_mts_factory_yaw"), meta.getBoolean(AUTO_TAG));
            body.getPersistentData().merge(meta.copy());
            return body;
        }
        if (!"mts".equals(meta.getString(PROVIDER_TAG))
                || !"EntityVehicleF_Physics".equals(copy.getString("entityid"))
                || !RoadModelBinding.matchesMts(meta.getString(MODEL_TAG), meta.getString(KEY_TAG))
                || !meta.hasUUID(NATIVE_ID_TAG)
                || !meta.getUUID(NATIVE_ID_TAG).toString().equals(copy.getString("uniqueUUID")))
            throw new IllegalArgumentException("MTS payload identity does not match its envelope");
        ItemVehicle item = resolveModel(meta.getString(KEY_TAG));
        if (!item.definition.packID.equals(copy.getString("packID"))
                || !item.definition.systemName.equals(copy.getString("systemName"))
                || !item.subDefinition.subName.equals(copy.getString("subName")))
            throw new IllegalArgumentException("MTS payload variant does not match its binding");
        if (WrapperWorld.getWrapperFor(level).getEntity(meta.getUUID(NATIVE_ID_TAG)) != null)
            throw new IllegalStateException("Duplicate native MTS restoration");
        copy.remove("Passengers");
        // These are the exact 24.0.0 WrapperNBT point fields. Only relocation
        // of an unpublished escrow body is permitted; no driving uses these.
        copy.putDouble("positionx", position.x); copy.putDouble("positiony", position.y); copy.putDouble("positionz", position.z);
        copy.remove("motionx"); copy.remove("motiony"); copy.remove("motionz");
        StagedBody body = new StagedBody(level, item, copy);
        body.load(copy.copy()); body.setUUID(entityId); body.setPos(position);
        body.loadFromSavedNBT = true;
        return body;
    }

    @Override public BuilderEntityExisting restoreAutonomous(ServerLevel level, UUID entityId, CompoundTag saved, Vec3 position) {
        var body = restore(level, entityId, saved, position);
        body.getPersistentData().putBoolean(AUTO_TAG, true);
        return body;
    }

    private static void requireStage(ServerLevel level, UUID id, Vec3 position) {
        if (level == null || id == null || position == null || !Double.isFinite(position.x + position.y + position.z)
                || !level.getServer().isSameThread() || !level.hasChunkAt(BlockPos.containing(position)))
            throw new IllegalArgumentException("MTS staging requires a loaded server-thread position");
        if (level.getEntity(id) != null) throw new IllegalStateException("Duplicate vehicle restoration");
    }

    private static void bind(BuilderEntityExisting body, String key, boolean autonomous) {
        var tag = body.getPersistentData();
        tag.putString(PROVIDER_TAG, "mts"); tag.putString(KEY_TAG, key);
        tag.putString(MODEL_TAG, RoadModelBinding.mtsModelId(key)); tag.putBoolean(AUTO_TAG, autonomous);
    }

    @Override public boolean publish(BuilderEntityExisting body) {
        if (!(body instanceof StagedBody staged) || !(body.level() instanceof ServerLevel level)) return false;
        if (staged.published || body.isRemoved()) return false;
        requireStage(level, body.getUUID(), body.position());
        var world = WrapperWorld.getWrapperFor(level);
        Set<AEntityA_Base> created = new HashSet<>();
        try {
            if (staged.original != null) {
                // Read the actual native item wrapper. A non-null item payload
                // must never fall back to factory defaults, even if incomplete.
                MtsVehicleItems.requireNoLiveIds(level, staged.original.data());
                var nativeData = MtsItemStackAccess.hg$wrap(staged.original.stack().copy()).getData();
                var vehicle = trackNativeCreation(world, created,
                        () -> new EntityVehicleF_Physics(world, null, staged.item, nativeData));
                staged.attach(vehicle);
                vehicle.position.set(body.getX(), body.getY(), body.getZ());
                vehicle.prevPosition.set(vehicle.position);
                vehicle.orientation.setToAngles(new Point3D(0, -body.getYRot(), 0));
                vehicle.prevOrientation.set(vehicle.orientation);
                vehicle.motion.set(0, 0, 0); vehicle.prevMotion.set(vehicle.motion);
                body.getPersistentData().putUUID(NATIVE_ID_TAG, vehicle.uniqueUUID);
                world.addEntity(vehicle); created.add(vehicle);
                trackNativeCreation(world, created, () -> { vehicle.addPartsPostAddition(null, nativeData); return null; });
                CompoundTag actual = capture(body);
                if (staged.original.data() != null) {
                    requireImportedParts(staged.original.data(), actual);
                    if (!sameCustody(staged.original.data().getCompound("fuelTank"), actual.getCompound("fuelTank")))
                        throw new IllegalStateException("Native original import changed stored fuel");
                } else if (!MtsVehicleItems.factoryLoadoutIntact(modelId(body), actual)) {
                    throw new IllegalStateException("Native original factory loadout did not assemble completely");
                }
                if (body.getPersistentData().getBoolean(AUTO_TAG) && !MtsVehicleItems.autonomousReady(modelId(body), actual))
                    throw new IllegalStateException("Native original did not preserve its qualified road loadout");
                if (!level.addFreshEntity(body)) throw new IllegalStateException("MTS original publication was rejected");
            } else if (staged.saved == null) {
                var vehicle = trackNativeCreation(world, created, () -> new EntityVehicleF_Physics(world, null, staged.item, null));
                staged.attach(vehicle);
                vehicle.position.set(body.getX(), body.getY(), body.getZ());
                vehicle.prevPosition.set(vehicle.position);
                vehicle.orientation.setToAngles(new Point3D(0, -body.getYRot(), 0));
                vehicle.prevOrientation.set(vehicle.orientation);
                body.getPersistentData().putUUID(NATIVE_ID_TAG, vehicle.uniqueUUID);
                if (!level.addFreshEntity(body)) throw new IllegalStateException("MTS body publication was rejected");
                world.addEntity(vehicle); created.add(vehicle);
                trackNativeCreation(world, created, () -> { vehicle.addPartsPostAddition(null, null); return null; });
            } else {
                UUID nativeId = UUID.fromString(staged.saved.getString("uniqueUUID"));
                if (world.getEntity(nativeId) != null) throw new IllegalStateException("Duplicate native MTS publication");
                float stagedYaw = body.getYRot();
                trackNativeCreation(world, created, () -> { staged.restoreNative(); return null; });
                if (!ready(body)) throw new IllegalStateException("Native MTS restoration failed");
                if (body.getPersistentData().getBoolean(AUTO_TAG)) {
                    // A new dispatch may face a different surveyed route than
                    // the parked save. This is still unpublished staging;
                    // subsequent driving changes native controls only.
                    var vehicle = staged.nativeBody();
                    vehicle.orientation.setToAngles(new Point3D(0, -stagedYaw, 0));
                    vehicle.prevOrientation.set(vehicle.orientation);
                }
                CompoundTag actual = capture(body);
                requireRestoredParts(staged.saved, actual);
                if (staged.saved.contains("fuelTank") && !staged.saved.get("fuelTank").equals(actual.get("fuelTank")))
                    throw new IllegalStateException("Native MTS restore changed stored vehicle fuel");
                if (!level.addFreshEntity(body)) throw new IllegalStateException("MTS body publication was rejected");
            }
            staged.published = true;
            if (!ready(body)) throw new IllegalStateException("Native MTS body did not become ready");
            return true;
        } catch (RuntimeException | LinkageError failure) {
            // Native constructors register tanks before the MC add operation.
            // Only constructor/part-creation deltas belong to this attempt.
            // The MC add event is deliberately outside those snapshots: an
            // unrelated listener may legitimately create its own native body.
            discard(body);
            for (var added : created) added.remove();
            throw failure;
        }
    }

    private static <T> T trackNativeCreation(WrapperWorld world, Set<AEntityA_Base> created, Supplier<T> operation) {
        Set<AEntityA_Base> before = new HashSet<>(world.allEntities);
        try { return operation.get(); }
        finally { for (var entity : world.allEntities) if (!before.contains(entity)) created.add(entity); }
    }

    private static void requireRestoredParts(CompoundTag expected, CompoundTag actual) {
        requirePartIdentities(expected, actual);
        for (String key : expected.getAllKeys()) {
            if (!key.matches("part_[0-9]+")) continue;
            var oldPart = expected.getCompound(key); var newPart = actual.getCompound(key);
            for (String custody : List.of("inventory", "tank", "crafter"))
                if (oldPart.contains(custody) && !oldPart.get(custody).equals(newPart.get(custody)))
                    throw new IllegalStateException("Native MTS restore changed stored cargo or fluid");
            requireRestoredParts(oldPart, newPart);
        }
    }

    private static void requireImportedParts(CompoundTag expected, CompoundTag actual) {
        var expectedParts = expected.getAllKeys().stream().filter(k -> k.matches("part_[0-9]+")).collect(java.util.stream.Collectors.toSet());
        var actualParts = actual.getAllKeys().stream().filter(k -> k.matches("part_[0-9]+")).collect(java.util.stream.Collectors.toSet());
        if (!expectedParts.equals(actualParts)) throw new IllegalStateException("Native original import changed installed part slots");
        for (String key : expectedParts) {
            var before = expected.getCompound(key); var after = actual.getCompound(key);
            for (String identity : List.of("packID", "systemName", "subName"))
                if (!before.getString(identity).equals(after.getString(identity)))
                    throw new IllegalStateException("Native original import changed an installed part");
            if (before.contains("uniqueUUID") && !before.getString("uniqueUUID").equals(after.getString("uniqueUUID")))
                throw new IllegalStateException("Native original import changed an existing part identity");
            for (String custody : List.of("inventory", "tank", "crafter"))
                if (before.contains(custody) && !sameCustody(before.getCompound(custody), after.getCompound(custody)))
                    throw new IllegalStateException("Native original import changed cargo or part fluid");
            requireImportedParts(before, after);
        }
    }

    private static boolean sameCustody(CompoundTag expected, CompoundTag actual) {
        CompoundTag copy = actual.copy();
        removeNewIdentities(expected, copy);
        return expected.equals(copy);
    }

    private static void removeNewIdentities(CompoundTag expected, CompoundTag actual) {
        if (!expected.contains("uniqueUUID")) actual.remove("uniqueUUID");
        for (String key : List.copyOf(actual.getAllKeys()))
            if (actual.get(key) instanceof CompoundTag child) removeNewIdentities(expected.getCompound(key), child);
    }

    private static void requirePartIdentities(CompoundTag expected, CompoundTag actual) {
        for (String key : expected.getAllKeys()) {
            if (!key.matches("part_[0-9]+")) continue;
            if (!actual.contains(key, Tag.TAG_COMPOUND)) throw new IllegalStateException("Native MTS restore omitted an installed part");
            var oldPart = expected.getCompound(key); var newPart = actual.getCompound(key);
            for (String identity : List.of("packID", "systemName", "subName", "uniqueUUID"))
                if (!oldPart.getString(identity).equals(newPart.getString(identity)))
                    throw new IllegalStateException("Native MTS restore changed an installed part identity");
            requirePartIdentities(oldPart, newPart);
        }
    }

    @Override public void discard(BuilderEntityExisting body) {
        var vehicle = nativeVehicle(body);
        if (vehicle != null) {
            for (APart part : List.copyOf(vehicle.allParts)) {
                if (part instanceof PartSeat seat && seat.rider != null) seat.removeRider();
                if (part instanceof PartInteractable storage) {
                    if (storage.inventory != null) storage.inventory.remove();
                    if (storage.tank != null) storage.tank.remove();
                    if (storage.crafter != null) storage.crafter.remove();
                }
            }
            vehicle.fuelTank.remove();
            vehicle.remove(); // remove, never destroy: installed cargo must not drop.
        }
        body.discard();
    }

    @Override public CompoundTag capture(BuilderEntityExisting body) {
        if (body instanceof StagedBody staged && !staged.published && staged.nativeBody() == null) {
            if (staged.original != null) {
                var pending = MtsVehicleItems.stageTag((ServerLevel) body.level(), staged.original, body.getYRot());
                pending.put("NeoForgeData", body.getPersistentData().copy());
                MtsVehicleItems.requireBounded(pending);
                return pending;
            }
            CompoundTag pending = staged.saved == null ? new CompoundTag() : staged.saved.copy();
            if (staged.saved == null) {
                pending.putInt(FACTORY_STAGE, 1);
                pending.putFloat("huntersgates_mts_factory_yaw", body.getYRot());
            }
            pending.put("NeoForgeData", body.getPersistentData().copy());
            return pending;
        }
        if (!ready(body)) throw new IllegalStateException("Native MTS vehicle is not ready for custody transfer");
        CompoundTag data = new CompoundTag(); body.saveWithoutId(data);
        data.put("NeoForgeData", body.getPersistentData().copy()); data.remove("Passengers");
        if (data.toString().length() > MAX_PAYLOAD) throw new IllegalStateException("Vehicle data exceeds bounded storage");
        return data;
    }

    @Override public CompoundTag captureParked(BuilderEntityExisting body) {
        CompoundTag data = capture(body);
        data.getCompound("NeoForgeData").putBoolean(AUTO_TAG, false);
        return data;
    }

    @Override public List<Entity> occupants(BuilderEntityExisting body) {
        var vehicle = nativeVehicle(body);
        if (vehicle == null || !(body.level() instanceof ServerLevel level)) return List.of();
        List<Entity> actors = new ArrayList<>();
        for (var part : vehicle.allParts) if (part instanceof PartSeat seat && seat.rider != null) {
            Entity actor = level.getEntity(seat.rider.getID());
            if (actor != null && !actor.isRemoved() && WrapperEntity.getWrapperFor(actor).getEntityRiding() == seat) actors.add(actor);
        }
        return List.copyOf(actors);
    }

    @Override public boolean hasOccupant(BuilderEntityExisting body, Entity actor) {
        var vehicle = nativeVehicle(body);
        if (actor == null || vehicle == null || actor.level() != body.level()) return false;
        var riding = WrapperEntity.getWrapperFor(actor).getEntityRiding();
        return riding instanceof PartSeat seat && seat.masterEntity == vehicle && seat.rider != null
                && seat.rider.getID().equals(actor.getUUID());
    }

    @Override public Entity controllingOccupant(BuilderEntityExisting body) {
        var vehicle = nativeVehicle(body);
        if (vehicle == null || !(body.level() instanceof ServerLevel level)) return null;
        var actor = vehicle.getController();
        return actor == null ? null : level.getEntity(actor.getID());
    }

    @Override public boolean board(BuilderEntityExisting body, Entity actor) {
        if (hasOccupant(body, actor)) return true;
        if (actor == null || actor.isRemoved() || actor.isPassenger() || actor.level() != body.level() || !ready(body)) return false;
        var vehicle = nativeVehicle(body);
        boolean passengerOnly = body.getPersistentData().getBoolean(AUTO_TAG);
        var seats = vehicle.allParts.stream().filter(PartSeat.class::isInstance).map(PartSeat.class::cast)
                .sorted(java.util.Comparator.comparingInt(seat -> actor instanceof ServerPlayer && !passengerOnly
                        && seat.placementDefinition.isController ? 0 : 1)).toList();
        for (var seat : seats) if (seat.rider == null
                && seat.isValid && !seat.isSpare && (!passengerOnly || !seat.placementDefinition.isController)) {
            if (seat.setRider(WrapperEntity.getWrapperFor(actor), true) && hasOccupant(body, actor)) return true;
        }
        return false;
    }

    @Override public boolean boardDriver(BuilderEntityExisting body, Entity actor) {
        if (actor == null || actor.isRemoved() || actor.level() != body.level() || !ready(body)) return false;
        if (hasOccupant(body, actor)) {
            var riding = WrapperEntity.getWrapperFor(actor).getEntityRiding();
            return riding instanceof PartSeat seat && seat.placementDefinition.isController;
        }
        if (actor.isPassenger()) return false;
        for (var part : nativeVehicle(body).allParts) if (part instanceof PartSeat seat
                && seat.placementDefinition.isController && seat.rider == null && seat.isValid && !seat.isSpare)
            return seat.setRider(WrapperEntity.getWrapperFor(actor), true) && hasOccupant(body, actor);
        return false;
    }

    @Override public void dismount(BuilderEntityExisting body, Entity actor) {
        if (hasOccupant(body, actor)) ((PartSeat) WrapperEntity.getWrapperFor(actor).getEntityRiding()).removeRider();
    }

    @Override public Entity rootVehicle(Entity target) {
        if (supports(target)) return target;
        if (!(target instanceof BuilderEntityLinkedSeat linked) || !(target.level() instanceof ServerLevel level)
                || !(linked.entity instanceof PartSeat seat) || !(seat.masterEntity instanceof EntityVehicleF_Physics vehicle)) return null;
        // Native seat wrappers do not contain the MC vehicle UUID. This lookup
        // visits only already-loaded entities and never acquires a chunk.
        var body = bodyForNative(level, vehicle);
        return body;
    }

    public static BuilderEntityExisting bodyForNative(ServerLevel level, EntityVehicleF_Physics vehicle) {
        for (Entity candidate : level.getAllEntities()) if (candidate instanceof BuilderEntityExisting body
                && !modelId(body).isEmpty() && nativeVehicle(body) == vehicle) return body;
        return null;
    }

    @Override public double speed(BuilderEntityExisting body) {
        var vehicle = nativeVehicle(body);
        return vehicle == null ? 0 : Math.hypot(vehicle.motion.x, vehicle.motion.z) * vehicle.speedFactor;
    }

    @Override public boolean grounded(BuilderEntityExisting body) {
        var vehicle = nativeVehicle(body);
        // In the pinned 24.0.0 bytecode isAnythingOnGround() returns true when
        // none of the four boxes is grounded. Read actual member contact;
        // the method's name cannot establish the physics contract.
        return vehicle != null && vehicle.groundDeviceCollective != null
                && vehicle.allParts.stream().filter(PartGroundDevice.class::isInstance)
                    .map(PartGroundDevice.class::cast).filter(part -> !part.isFake() && !part.isSpare)
                    .anyMatch(vehicle.groundDeviceCollective::isActuallyOnGround);
    }

    @Override public Vec3 forward(BuilderEntityExisting body) {
        var vehicle = nativeVehicle(body);
        if (vehicle == null) return body.getLookAngle();
        var heading = new Point3D(0, 0, 1).rotate(vehicle.orientation);
        return new Vec3(heading.x, heading.y, heading.z);
    }

    @Override public List<AABB> collisionBoxes(BuilderEntityExisting body) {
        var vehicle = nativeVehicle(body);
        if (vehicle == null) return List.of(body.getBoundingBox());
        List<AABB> boxes = new ArrayList<>();
        for (var box : vehicle.allBlockCollisionBoxes) boxes.add(WrapperWorld.convert(box));
        return boxes.isEmpty() ? List.of(body.getBoundingBox()) : List.copyOf(boxes);
    }

    @Override public void steer(BuilderEntityExisting body, Vec3 destination, boolean stop) {
        var vehicle = nativeVehicle(body);
        if (vehicle == null) return;
        if (!body.getPersistentData().getBoolean(AUTO_TAG)) return;
        if (destination == null || !Double.isFinite(destination.x + destination.y + destination.z)
                || stop || !body.level().hasChunkAt(BlockPos.containing(destination))) { halt(body); return; }
        double dx = destination.x - vehicle.position.x, dz = destination.z - vehicle.position.z;
        double distance = Math.hypot(dx, dz);
        if (distance < 1 || vehicle.engines.isEmpty()) { halt(body); return; }
        Point3D heading = new Point3D(0, 0, 1).rotate(vehicle.orientation);
        // MTS's positive yaw rotates +Z toward +X, whereas its positive
        // rudder input is a right turn. The planar heading error is negated.
        double angle = Math.toDegrees(Math.atan2(dz * heading.x - dx * heading.z, dx * heading.x + dz * heading.z));
        vehicle.rudderInputVar.setTo(Math.clamp(angle * 1.3, -35, 35), true);
        double targetSpeed = Math.abs(angle) > 35 ? .10 : Math.min(.28, .08 + distance * .012);
        double currentSpeed = speed(body);
        vehicle.parkingBrakeVar.setTo(0, true);
        vehicle.brakeVar.setTo(currentSpeed > targetSpeed + .025 ? .7 : 0, true);
        vehicle.throttleVar.setTo(currentSpeed < targetSpeed ? .45 : 0, true);
        for (PartEngine engine : vehicle.engines) {
            if (!engine.running) engine.autoStartEngine();
            if (engine.running && engine.currentGearVar.currentValue == 0 && engine.forwardsGears > 0) engine.shiftUp();
        }
    }

    @Override public void halt(BuilderEntityExisting body) {
        var vehicle = nativeVehicle(body);
        if (vehicle == null) return;
        vehicle.throttleVar.setTo(0, true); vehicle.rudderInputVar.setTo(0, true);
        vehicle.brakeVar.setTo(1, true); vehicle.parkingBrakeVar.setTo(speed(body) < .015 ? 1 : 0, true);
    }

    @Override public double parkingApproach(BuilderEntityExisting body) {
        var vehicle = nativeVehicle(body);
        if (vehicle == null) return 6;
        Point3D heading = new Point3D(0, 0, 1).rotate(vehicle.orientation);
        double front = 0;
        for (var box : collisionBoxes(body)) for (double x : new double[] {box.minX, box.maxX})
            for (double z : new double[] {box.minZ, box.maxZ})
                front = Math.max(front, (x - vehicle.position.x) * heading.x + (z - vehicle.position.z) * heading.z);
        return Math.max(6, front + 3 + speed(body) * 4);
    }

    @Override public boolean clear(ServerLevel level, Vec3 point, double width, double height) {
        return RoadVehicleClearance.clear(level, point, width, height);
    }

    @Override public boolean clearRoad(ServerLevel level, RoadConstructionPlan plan, Vec3 point, double width, double height) {
        return RoadVehicleClearance.clearRoad(level, plan, point, width, height);
    }

    /** No new registered EntityType: native tracking, renderer and saved ID are unchanged. */
    private static final class StagedBody extends BuilderEntityExisting {
        final ItemVehicle item;
        final CompoundTag saved;
        final MtsVehicleItems.Original original;
        boolean published;
        StagedBody(ServerLevel level, ItemVehicle item, CompoundTag saved) {
            this(level, item, saved, null);
        }
        StagedBody(ServerLevel level, ItemVehicle item, CompoundTag saved, MtsVehicleItems.Original original) {
            super(BuilderEntityExisting.E_TYPE2.get(), level); this.item = item; this.saved = saved; this.original = original;
        }
        void attach(EntityVehicleF_Physics nativeBody) { entity = nativeBody; loadedFromSavedNBT = true; }
        EntityVehicleF_Physics nativeBody() { return entity instanceof EntityVehicleF_Physics vehicle ? vehicle : null; }
        void restoreNative() { super.baseTick(); }
    }
}

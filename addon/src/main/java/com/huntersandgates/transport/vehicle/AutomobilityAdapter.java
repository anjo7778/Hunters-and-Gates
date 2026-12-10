package com.huntersandgates.transport.vehicle;

import com.huntersandgates.transport.roads.NativeStreetStrip;
import com.huntersandgates.transport.service.NativeRoadNavigation;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import io.github.foundationgames.automobility.automobile.AutomobileEngine;
import io.github.foundationgames.automobility.automobile.AutomobileFrame;
import io.github.foundationgames.automobility.automobile.AutomobileWheel;
import io.github.foundationgames.automobility.automobile.attachment.FrontAttachmentType;
import io.github.foundationgames.automobility.automobile.attachment.front.AutopilotFrontAttachment;
import io.github.foundationgames.automobility.block.AutopilotSignBlock;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.UUID;
import java.util.ArrayList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Exact Automobility 0.5.0.b adapter. Native components, movement, collision and rendering remain native. */
public final class AutomobilityAdapter {
    public static final String MOD_ID = "automobility";
    public static final String VERSION = "0.5.0.b+1.21.1";
    public static final String VEHICLE_TAG = "huntersgates_vehicle";
    public static final String TRIP_TAG = "huntersgates_trip";
    private AutomobilityAdapter() {}
    private static FrontAttachmentType<CityAutopilotAttachment> DRIVER;
    private static final String ORIGINAL_FRONT="huntersgates_original_front";
    public static synchronized void initialize() {
        if (DRIVER != null) return;
        DRIVER = new FrontAttachmentType<>(ResourceLocation.fromNamespaceAndPath("huntersgates", "city_driver"), CityAutopilotAttachment::new, FrontAttachmentType.AUTOPILOT.model());
        FrontAttachmentType.REGISTRY.register(DRIVER);
    }

    public static AutomobileEntity create(ServerLevel level, UUID entityId, String frame,
                                         Vec3 position, float yaw, boolean autonomous) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Vehicle creation requires server thread");
        if (!level.hasChunkAt(net.minecraft.core.BlockPos.containing(position)))
            throw new IllegalArgumentException("Vehicle creation cannot load a chunk");
        if (level.getEntity(entityId) != null) throw new IllegalStateException("Vehicle identity already materialized");
        var registries = level.registryAccess();
        var frameKey = ResourceKey.create(AutomobileFrame.REGISTRY, ResourceLocation.parse(frame));
        var frameHolder = registries.lookupOrThrow(AutomobileFrame.REGISTRY).getOrThrow(frameKey);
        var wheels = registries.lookupOrThrow(AutomobileWheel.REGISTRY).getOrThrow(AutomobileWheel.STANDARD);
        var engine = registries.lookupOrThrow(AutomobileEngine.REGISTRY).getOrThrow(AutomobileEngine.IRON);
        AutomobileEntity auto = new AutomobileEntity(level);
        auto.setUUID(entityId);
        auto.setPos(position);
        auto.setYRot(yaw);
        auto.setComponents(frameHolder, wheels, engine);
        if (autonomous) { initialize(); auto.getPersistentData().put(ORIGINAL_FRONT,auto.getFrontAttachment().toNbt()); auto.setFrontAttachment(DRIVER); }
        // Caller commits its persistent identity before addFreshEntity. Construction itself never publishes.
        return auto;
    }

    /** Feed a surveyed, loaded road heading to the native autopilot; no teleport or replacement physics. */
    public static void steer(AutomobileEntity automobile, Vec3 destination, boolean stop) {
        if (automobile.getFrontAttachment() instanceof CityAutopilotAttachment driver) driver.command(destination, stop);
        automobile.markDirty();
    }
    /** Apply a slow final docking command without changing native velocity,
     * position, suspension, collision or pedestrian braking authority. */
    public static void approach(AutomobileEntity automobile,Vec3 destination){
        if(automobile.getFrontAttachment() instanceof CityAutopilotAttachment driver)driver.approach(destination);
        automobile.markDirty();
    }

    static void approachTerminal(AutomobileEntity automobile, Vec3 destination) {
        if (automobile.getFrontAttachment() instanceof CityAutopilotAttachment driver) driver.approachTerminal(destination);
        automobile.markDirty();
    }

    public static void halt(AutomobileEntity automobile) {
        if (automobile.getFrontAttachment() instanceof CityAutopilotAttachment driver) driver.command(automobile.position(), true);
        automobile.input.clearInputs(); automobile.input.braking = automobile.getHSpeed() > .02;
        automobile.markDirty();
    }

    /** Native front hitbox extent plus the measured braking margin; shared by production and handling trials. */
    public static double parkingApproach(AutomobileEntity auto) {
        Vec3 forward=auto.getLookAngle();double front=0;
        for(var hitbox:auto.hitboxes) {
            var bounds=hitbox.getBoundingBox();
            for(double x:new double[]{bounds.minX,bounds.maxX})for(double z:new double[]{bounds.minZ,bounds.maxZ})
                front=Math.max(front,(x-auto.getX())*forward.x+(z-auto.getZ())*forward.z);
        }
        return Math.max(6,front+3+Math.max(0,auto.getHSpeed())*4);
    }

    public static boolean supported(Entity entity) { return entity instanceof AutomobileEntity; }

    public static boolean clear(ServerLevel level, Vec3 point, double width, double height) {
        int minX = Math.floorDiv((int) Math.floor(point.x - width / 2), 16);
        int maxX = Math.floorDiv((int) Math.floor(point.x + width / 2), 16);
        int minZ = Math.floorDiv((int) Math.floor(point.z - width / 2), 16);
        int maxZ = Math.floorDiv((int) Math.floor(point.z + width / 2), 16);
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++)
            if (!level.hasChunk(x, z)) return false;
        return level.noCollision(new AABB(point.x - width / 2, point.y + 0.1, point.z - width / 2,
                point.x + width / 2, point.y + height, point.z + width / 2));
    }

    /** A graded road has a different support height in each footprint column.
     * Validate those actual completed columns before checking entity clearance;
     * one horizontal box would mistake the next half-step for an obstacle. */
    public static boolean clearRoad(ServerLevel level, com.huntersandgates.transport.roads.RoadConstructionPlan plan,
                                    Vec3 point, double width, double height) {
        if (plan == null || !Double.isFinite(point.x + point.y + point.z + width + height)
                || width <= 0 || width > 12 || height <= 0 || height > 7) return false;
        double half = width / 2, low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
        int minX = (int)Math.floor(point.x - half), maxX = (int)Math.floor(point.x + half - 1e-7);
        int minZ = (int)Math.floor(point.z - half), maxZ = (int)Math.floor(point.z + half - 1e-7);
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            var column = plan.surface(x, z).orElse(null);
            var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (column == null || column.shoulder() || chunk == null
                    || !chunk.hasData(com.huntersandgates.transport.roads.RoadConstructionServer.CHUNK_PROOF)
                    || !plan.fingerprint().equals(chunk.getData(com.huntersandgates.transport.roads.RoadConstructionServer.CHUNK_PROOF))
                    || !com.huntersandgates.transport.roads.RoadConstruction.traversableColumn(chunk, x, z, column)) return false;
            low = Math.min(low, column.surfaceY()); high = Math.max(high, column.surfaceY());
        }
        // A support-height discontinuity is not a traversable native half-step.
        if (high - low > 1 || Math.abs(point.y - low) > 1 || Math.abs(point.y - high) > 1) return false;
        var envelope = new AABB(point.x - half, low + .1, point.z - half,
                point.x + half, high + height, point.z + half);
        return level.getEntityCollisions(null, envelope).isEmpty();
    }

    /** Native streets use their exact provider-bound, measured surface rather
     * than a fabricated historical construction attachment. Each current
     * footprint column is rechecked before applying the same entity-collision
     * envelope and support-height limits as the legacy route. */
    public static boolean clearObservedRoad(ServerLevel level,RoadVehicleRoute.Path path,
                                             Vec3 point,double width,double height) {
        com.huntersandgates.country.CountryServer.requireThread(level.getServer());
        if(path==null||!path.nativeObserved()||point==null
                ||!Double.isFinite(point.x)||!Double.isFinite(point.y)||!Double.isFinite(point.z)
                ||!Double.isFinite(width)||!Double.isFinite(height)
                ||width<=0||width>12||height<=0||height>7)return false;
        double half=width/2;
        if(Math.abs(point.x)+half>29_999_984||Math.abs(point.z)+half>29_999_984)return false;
        int minX=(int)Math.floor(point.x-half),maxX=(int)Math.floor(point.x+half-1e-7);
        int minZ=(int)Math.floor(point.z-half),maxZ=(int)Math.floor(point.z+half-1e-7);
        var footprint=new ArrayList<NativeStreetStrip.Point>();
        double low=Double.POSITIVE_INFINITY,high=Double.NEGATIVE_INFINITY;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++) {
            var expected=path.surface16(x,z);if(expected.isEmpty())return false;
            footprint.add(new NativeStreetStrip.Point(x,z));
            double y=expected.getAsInt()/16.0;low=Math.min(low,y);high=Math.max(high,y);
        }
        if(high-low>1||Math.abs(point.y-low)>1||Math.abs(point.y-high)>1
                ||!NativeRoadNavigation.traversableLoaded(level,path,footprint))return false;
        var envelope=new AABB(point.x-half,low+.1,point.z-half,
                point.x+half,high+height,point.z+half);
        return level.getEntityCollisions(null,envelope).isEmpty();
    }
    /** A closer terminal command must fit the actual native bodies on the
     * original loaded pavement. This bounded, conservative sweep observes
     * completed columns and native headroom; it never extends the road. */
    static boolean clearTerminalApproach(ServerLevel level, com.huntersandgates.transport.roads.RoadConstructionPlan plan,
                                         AutomobileEntity auto, Vec3 target) {
        Vec3 movement = target.subtract(auto.position());
        if (plan == null || !Double.isFinite(movement.x + movement.y + movement.z)
                || movement.horizontalDistanceSqr() > 12 * 12 || Math.abs(movement.y) > 1) return false;
        var bodies = auto.hitboxes.stream().filter(h -> !h.isRemoved()).map(Entity::getBoundingBox).toList();
        if (bodies.isEmpty() || bodies.size() > 16) return false;
        for (AABB body : bodies) {
            if (!Double.isFinite(body.minX + body.minY + body.minZ + body.maxX + body.maxY + body.maxZ)
                    || body.getXsize() <= 0 || body.getXsize() > 12 || body.getZsize() <= 0 || body.getZsize() > 12
                    || body.getYsize() <= 0 || body.getYsize() > 7) return false;
            var swept = body.expandTowards(movement);
            int minX = (int)Math.floor(swept.minX), maxX = (int)Math.floor(swept.maxX - 1e-7);
            int minZ = (int)Math.floor(swept.minZ), maxZ = (int)Math.floor(swept.maxZ - 1e-7);
            double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
            for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
                var column = plan.surface(x, z).orElse(null);
                var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (column == null || column.shoulder() || chunk == null
                        || !chunk.hasData(com.huntersandgates.transport.roads.RoadConstructionServer.CHUNK_PROOF)
                        || !plan.fingerprint().equals(chunk.getData(com.huntersandgates.transport.roads.RoadConstructionServer.CHUNK_PROOF))
                        || !com.huntersandgates.transport.roads.RoadConstruction.traversableColumn(chunk, x, z, column)) return false;
                low = Math.min(low, column.surfaceY()); high = Math.max(high, column.surfaceY());
            }
            if (high - low > 1 || Math.abs(auto.getY() - low) > 1 || Math.abs(auto.getY() - high) > 1
                    || Math.abs(target.y - low) > 1 || Math.abs(target.y - high) > 1
                    || !level.getEntityCollisions(auto, swept).isEmpty()) return false;
        }
        return true;
    }

    /** Capture complete native components, upgrades and inventory before unloading a managed vehicle. */
    public static CompoundTag capture(AutomobileEntity auto) {
        CompoundTag result = new CompoundTag(); auto.saveWithoutId(result);
        result.remove("Passengers"); // Actor biographies and tickets, rather than the car escrow, own passenger identity.
        if (result.toString().length() > 131_072) throw new IllegalStateException("Vehicle data exceeds bounded storage");
        return result;
    }

    /** Installs the temporary chauffeur only in an unpublished native copy; no upgrade removal callback runs. */
    public static AutomobileEntity restoreAutonomous(ServerLevel level,UUID entityId,CompoundTag saved,Vec3 position){
        initialize();CompoundTag copy=saved.copy();CompoundTag extension=copy.getCompound("NeoForgeData");
        if(!extension.contains(ORIGINAL_FRONT,net.minecraft.nbt.Tag.TAG_COMPOUND))extension.put(ORIGINAL_FRONT,copy.getCompound("frontAttachment").copy());
        copy.put("NeoForgeData",extension);CompoundTag driver=new CompoundTag();driver.putString("type","huntersgates:city_driver");driver.putInt("city_driver_schema",1);
        copy.put("frontAttachment",driver);return restore(level,entityId,copy,position);
    }

    /** Parked escrow contains the exact original upgrade, never the temporary driving attachment. */
    public static CompoundTag captureParked(AutomobileEntity auto){
        CompoundTag copy=capture(auto);CompoundTag extension=copy.getCompound("NeoForgeData");
        if(extension.contains(ORIGINAL_FRONT,net.minecraft.nbt.Tag.TAG_COMPOUND)){
            copy.put("frontAttachment",extension.getCompound(ORIGINAL_FRONT).copy());extension.remove(ORIGINAL_FRONT);copy.put("NeoForgeData",extension);
        }
        return copy;
    }

    public static AutomobileEntity restore(ServerLevel level, UUID entityId, CompoundTag saved, Vec3 position) {
        if (saved.toString().length() > 131_072 || !level.hasChunkAt(net.minecraft.core.BlockPos.containing(position)))
            throw new IllegalArgumentException("Vehicle restoration is unavailable");
        if (level.getEntity(entityId) != null) throw new IllegalStateException("Duplicate vehicle restoration");
        AutomobileEntity auto = new AutomobileEntity(level); auto.load(saved.copy());
        auto.setUUID(entityId); auto.setPos(position); return auto;
    }
}

package com.huntersandgates.transport.roads;

import com.huntersandgates.country.CountryServer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Physical signal controller on the existing transport tick. No scheduler or
 * chunk ticket is created; broken heads stay broken and hold managed vehicles. */
public final class RoadFurnitureServer {
    public static final int CYCLE_TICKS = 600, MAX_HEAD_UPDATES_PER_TICK = 256;
    private static final class Active {
        final RoadConstructionPlan road;
        final RoadFurniturePlan plan;
        final Map<Long, List<RoadFurniturePlan.Head>> loaded = new TreeMap<>();
        List<RoadFurniturePlan.Head> heads = List.of(); int cursor;
        Active(RoadConstructionPlan road, RoadFurniturePlan plan) { this.road = road; this.plan = plan; }
        void refresh() { var all = new ArrayList<RoadFurniturePlan.Head>(); loaded.values().forEach(all::addAll); heads = List.copyOf(all); cursor = 0; }
    }
    private static final Map<ServerLevel, Active> ACTIVE = new ConcurrentHashMap<>();
    private RoadFurnitureServer() {}
    public static void initialize(ServerLevel level, RoadConstructionPlan road, RoadFurniturePlan plan) {
        CountryServer.requireThread(level.getServer());
        if (!plan.snapshot().road().equals(road.fingerprint())) throw new IllegalArgumentException("Signal controller belongs to another road registry");
        ACTIVE.put(level, new Active(road, plan));
    }
    public static Optional<RoadFurniturePlan> planFor(ServerLevel level) { return Optional.ofNullable(ACTIVE.get(level)).map(a -> a.plan); }
    public static void loadedChunk(ServerLevel level, int x, int z) {
        CountryServer.requireThread(level.getServer()); var active = ACTIVE.get(level); if (active == null) return;
        var heads = active.plan.heads(x, z); if (!heads.isEmpty()) { active.loaded.put(ChunkPos.asLong(x, z), heads); active.refresh(); }
    }
    public static void unloadedChunk(ServerLevel level, int x, int z) {
        CountryServer.requireThread(level.getServer()); var active = ACTIVE.get(level);
        if (active != null && active.loaded.remove(ChunkPos.asLong(x, z)) != null) active.refresh();
    }
    public static void tick(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        var active = ACTIVE.get(level); if (active == null || active.heads.isEmpty()) return;
        int count = Math.min(MAX_HEAD_UPDATES_PER_TICK, active.heads.size());
        for (int i = 0; i < count; i++) {
            var head = active.heads.get(active.cursor++ % active.heads.size());
            if (active.cursor >= active.heads.size()) active.cursor = 0;
            var chunk = level.getChunkSource().getChunkNow(head.point().x() >> 4, head.point().z() >> 4); if (chunk == null) continue;
            var vehicle = new BlockPos(head.point().x(), head.groundY() + 4, head.point().z());
            // FULL generation/read access does not activate physical traffic.
            // Keep its constructed red/black heads untouched until the same
            // native entity-ticking eligibility as actual road users is ready.
            if (!headReady(level, chunk.getPos().toLong(), vehicle)) continue;
            var current = chunk.getBlockState(vehicle);
            if (current.is(Blocks.RED_STAINED_GLASS) || current.is(Blocks.LIME_STAINED_GLASS)) {
                var expected = (signalAllows(level.getGameTime(), head.eastWest()) ? Blocks.LIME_STAINED_GLASS : Blocks.RED_STAINED_GLASS).defaultBlockState();
                if (!current.equals(expected)) level.setBlock(vehicle, expected, 2);
            }
            var pedestrian = vehicle.below(); current = chunk.getBlockState(pedestrian);
            if (current.is(Blocks.WHITE_STAINED_GLASS) || current.is(Blocks.BLACK_STAINED_GLASS)) {
                var expected = (walkAllows(level.getGameTime()) ? Blocks.WHITE_STAINED_GLASS : Blocks.BLACK_STAINED_GLASS).defaultBlockState();
                if (!current.equals(expected)) level.setBlock(pedestrian, expected, 2);
            }
        }
    }
    /** The same native readiness contract governs lamp updates and authorization.
     * A persisted green/WALK lamp in a FULL-only chunk is not a live signal. */
    private static boolean headReady(ServerLevel level, long chunkKey, BlockPos vehicleHead) {
        return level.areEntitiesLoaded(chunkKey) && level.isPositionEntityTicking(vehicleHead);
    }
    public static boolean signalAllows(long tick, boolean eastWest) {
        long phase = Math.floorMod(tick, CYCLE_TICKS);
        return eastWest ? phase >= 40 && phase < 180 : phase >= 240 && phase < 380;
    }
    public static boolean walkAllows(long tick) { long phase = Math.floorMod(tick, CYCLE_TICKS); return phase >= 440 && phase < 500; }

    /** Stop before the marked crossing; a vehicle already committed to the
     * center clears it. Both the actual head and phase must authorize motion. */
    public static boolean shouldStop(ServerLevel level, Vec3 from, Vec3 target, Vec3 direction) {
        CountryServer.requireThread(level.getServer());
        return decision(level, from, target, direction, null, null);
    }

    /** Actual native collision boxes distinguish this vehicle's path from
     * unrelated people on another arm of the junction. Missing boxes retain
     * the conservative legacy decision; no actor or signal is moved. */
    public static boolean shouldStop(ServerLevel level, Vec3 from, Vec3 target, Vec3 direction, List<AABB> nativeBodies) {
        CountryServer.requireThread(level.getServer());
        return decision(level, from, target, direction, validBodies(nativeBodies, from), null);
    }

    /** Bounded, read-only explanation of the same signal decision. This neither
     * changes a head nor loads a chunk, moves an actor or grants a green phase. */
    public static Map<String, String> diagnostics(ServerLevel level, Vec3 from, Vec3 target, Vec3 direction) {
        CountryServer.requireThread(level.getServer());
        return diagnostics(level, from, target, direction, null);
    }

    public static Map<String, String> diagnostics(ServerLevel level, Vec3 from, Vec3 target, Vec3 direction, List<AABB> nativeBodies) {
        CountryServer.requireThread(level.getServer());
        Map<String, String> result = new java.util.LinkedHashMap<>();
        result.put("signalGameTick", Long.toString(level.getGameTime()));
        result.put("signalPhase", Long.toString(Math.floorMod(level.getGameTime(), CYCLE_TICKS)));
        result.put("signalDirection", direction.toString());
        result.put("signalStop", Boolean.toString(decision(level, from, target, direction, validBodies(nativeBodies, from), result)));
        return Map.copyOf(result);
    }

    private static boolean decision(ServerLevel level, Vec3 from, Vec3 target, Vec3 direction, List<AABB> nativeBodies, Map<String, String> details) {
        var active = ACTIVE.get(level); if (active == null) return decided(details, "unmanaged", false);
        if (details != null) details.put("signalBodyGeometry", nativeBodies == null ? "conservative_unknown" : "original_native_hitboxes");
        boolean eastWest = Math.abs(direction.x) > Math.abs(direction.z);
        double forward = Math.signum(eastWest ? direction.x : direction.z); if (forward == 0) return decided(details, "no_heading", false);
        Direction approach = eastWest ? (forward > 0 ? Direction.WEST : Direction.EAST) : (forward > 0 ? Direction.NORTH : Direction.SOUTH);
        if (details != null) details.put("signalApproach", approach.getName());
        if ((eastWest ? target.x - from.x : target.z - from.z) * forward <= 0) return decided(details, "target_not_ahead", false);
        for (var signal : active.plan.near(((int) Math.floor(from.x)) >> 4, ((int) Math.floor(from.z)) >> 4)) {
            double along = ((eastWest ? signal.junction().x() + .5 - from.x : signal.junction().z() + .5 - from.z)) * forward;
            double across = Math.abs(eastWest ? signal.junction().z() + .5 - from.z : signal.junction().x() + .5 - from.x);
            if (along <= 4 || along > 24 || across > 6) continue;
            var head = signal.heads().stream().filter(h -> h.approach() == approach).findFirst().orElse(null); if (head == null) continue;
            if (details != null) {
                details.put("signalJunction", signal.junction().toString());
                details.put("signalHead", head.point().toString());
                details.put("signalAlong", Double.toString(along));
                details.put("signalAcross", Double.toString(across));
            }
            if (!signalAllows(level.getGameTime(), eastWest)) return decided(details, "red_phase", true);
            var chunk = level.getChunkSource().getChunkNow(head.point().x() >> 4, head.point().z() >> 4);
            if (chunk == null) return decided(details, "head_chunk_unloaded", true);
            var headPosition = new BlockPos(head.point().x(), head.groundY() + 4, head.point().z());
            var physicalHead = chunk.getBlockState(headPosition);
            if (details != null) {
                details.put("signalHeadBlock", physicalHead.toString());
                details.put("signalHeadRegistered", Boolean.toString(active.loaded.containsKey(chunk.getPos().toLong())));
                details.put("signalHeadEntitiesLoaded", Boolean.toString(level.areEntitiesLoaded(chunk.getPos().toLong())));
                details.put("signalHeadEntityTicking", Boolean.toString(level.isPositionEntityTicking(headPosition)));
            }
            if (!headReady(level, chunk.getPos().toLong(), headPosition)) return decided(details, "head_chunk_not_entity_ready", true);
            if (!physicalHead.is(Blocks.LIME_STAINED_GLASS)) return decided(details, "physical_head_not_green", true);
            var crossing = new AABB(signal.junction().x() - 12, signal.groundY() + .5, signal.junction().z() - 12,
                    signal.junction().x() + 13, signal.groundY() + 5, signal.junction().z() + 13);
            var pedestrians = level.getEntitiesOfClass(LivingEntity.class, crossing, pedestrian -> !pedestrian.isPassenger() && !pedestrian.isSpectator()
                    && active.road.surface(pedestrian.getBlockX(), pedestrian.getBlockZ()).filter(c -> !c.shoulder()).isPresent()
                    && (nativeBodies == null || conflicts(signal, crossing, pedestrian.getBoundingBox(), nativeBodies, eastWest)));
            if (details != null) {
                details.put("signalPedestrianCount", Integer.toString(pedestrians.size()));
                details.put("signalPedestrians", pedestrians.stream().limit(8).map(pedestrian -> pedestrian.getClass().getSimpleName()
                        + "/" + pedestrian.getUUID() + "@" + pedestrian.position() + "/alive=" + pedestrian.isAlive()
                        + "/ticks=" + pedestrian.tickCount + "/motion=" + pedestrian.getDeltaMovement()).toList().toString());
            }
            if (!pedestrians.isEmpty()) return decided(details, "pedestrian_in_crossing", true);
        }
        return decided(details, "clear", false);
    }

    private static List<AABB> validBodies(List<AABB> supplied, Vec3 from) {
        if (supplied == null || supplied.isEmpty() || supplied.size() > 8) return null;
        for (AABB box : supplied) {
            if (box == null || !Double.isFinite(box.minX) || !Double.isFinite(box.minY) || !Double.isFinite(box.minZ)
                    || !Double.isFinite(box.maxX) || !Double.isFinite(box.maxY) || !Double.isFinite(box.maxZ)
                    || box.getXsize() <= 0 || box.getYsize() <= 0 || box.getZsize() <= 0
                    || box.getCenter().distanceToSqr(from) > 32 * 32) return null;
        }
        return supplied;
    }

    private static boolean conflicts(RoadFurniturePlan.Signal signal, AABB junction, AABB person, List<AABB> nativeBodies, boolean eastWest) {
        // Protect the entire marked crosswalk, including gaps between its
        // stripes and the other traffic lane. These are the original native
        // block rectangles painted by RoadFurnitureGeneration.
        for (var head : signal.heads()) {
            var a = RoadFurniturePlan.offset(signal.junction(), head.approach(), 9, -6);
            var b = RoadFurniturePlan.offset(signal.junction(), head.approach(), 11, 6);
            var crossing = new AABB(Math.min(a.x(), b.x()), junction.minY, Math.min(a.z(), b.z()),
                    Math.max(a.x(), b.x()) + 1, junction.maxY, Math.max(a.z(), b.z()) + 1);
            if (person.intersects(crossing)) return true;
        }
        // A person in this vehicle's projected native body path also holds
        // the light, even between marked crossings. Existing native steering,
        // swept-body clearance and collision checks remain authoritative.
        for (AABB body : nativeBodies) {
            var path = eastWest
                    ? new AABB(junction.minX, junction.minY, body.minZ - .25, junction.maxX, junction.maxY, body.maxZ + .25)
                    : new AABB(body.minX - .25, junction.minY, junction.minZ, body.maxX + .25, junction.maxY, junction.maxZ);
            if (person.intersects(path)) return true;
        }
        return false;
    }

    private static boolean decided(Map<String, String> details, String reason, boolean stop) {
        if (details != null) details.put("signalReason", reason);
        return stop;
    }

    /** A pedestrian already crossing keeps moving through the clearance phase.
     * The all-red interval after WALK gives a complete lane-width crossing time. */
    public static boolean mayCross(ServerLevel level, Vec3 from, Vec3 target) {
        CountryServer.requireThread(level.getServer());
        var active = ACTIVE.get(level); if (active == null) return true;
        for (var signal : active.plan.near(((int) Math.floor(from.x)) >> 4, ((int) Math.floor(from.z)) >> 4)) for (var head : signal.heads()) {
            double dx = from.x - signal.junction().x() - .5, dz = from.z - signal.junction().z() - .5;
            double along = dx * head.approach().getStepX() + dz * head.approach().getStepZ();
            double across = -dx * head.approach().getStepZ() + dz * head.approach().getStepX();
            double movement = -(target.x - from.x) * head.approach().getStepZ() + (target.z - from.z) * head.approach().getStepX();
            if (along < 8 || along > 13 || Math.abs(across) < 5 || Math.abs(across) > 11 || across * movement >= 0) continue;
            if (!walkAllows(level.getGameTime())) return false;
            var chunk = level.getChunkSource().getChunkNow(head.point().x() >> 4, head.point().z() >> 4);
            var vehicleHead = new BlockPos(head.point().x(), head.groundY() + 4, head.point().z());
            if (chunk == null || !headReady(level, chunk.getPos().toLong(), vehicleHead)
                    || !chunk.getBlockState(vehicleHead.below()).is(Blocks.WHITE_STAINED_GLASS)) return false;
        }
        return true;
    }
    public static void clear(ServerLevel level) { ACTIVE.remove(level); }
    public static void stopped(MinecraftServer server) { ACTIVE.keySet().removeIf(level -> level.getServer() == server); }
}

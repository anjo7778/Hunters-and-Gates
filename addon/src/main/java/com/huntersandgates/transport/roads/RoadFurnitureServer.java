package com.huntersandgates.transport.roads;

import com.huntersandgates.country.CountryServer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Physical signal controller on the existing transport tick. Cold generation
 * remains inactive; only an actual ticking road user may request a bounded
 * temporary lease for an already-loaded, registered physical approach head.
 * Broken heads stay broken and hold managed vehicles. */
public final class RoadFurnitureServer {
    public static final int CYCLE_TICKS = 600, MAX_HEAD_UPDATES_PER_TICK = 256;
    private static final int MAX_APPROACH_LEASES = 16, APPROACH_LEASE_TICKS = 40, APPROACH_REFRESH_TICKS = 10;
    private static final TicketType<ChunkPos> APPROACH = TicketType.create("huntersgates_signal_approach",
            Comparator.comparingLong(ChunkPos::toLong), APPROACH_LEASE_TICKS);
    private record CourierLease(java.util.Set<Long> chunks,long refreshed){}
    private static final class Active {
        final RoadConstructionPlan road;
        final RoadFurniturePlan plan;
        final Map<Long, List<RoadFurniturePlan.Head>> loaded = new TreeMap<>();
        // One shared original sixteen-center pool: signal heads and actual
        // municipal couriers cannot each allocate an independent budget.
        final Map<Long, Long> approachLeases = new TreeMap<>();
        final Map<Long, Long> headRequests = new TreeMap<>();
        final Map<java.util.UUID, CourierLease> courierRequests = new java.util.HashMap<>();
        List<RoadFurniturePlan.Head> heads = List.of(); int cursor;
        Active(RoadConstructionPlan road, RoadFurniturePlan plan) { this.road = road; this.plan = plan; }
        void refresh() { var all = new ArrayList<RoadFurniturePlan.Head>(); loaded.values().forEach(all::addAll); heads = List.copyOf(all); cursor = 0; }
    }
    private static final Map<ServerLevel, Active> ACTIVE = new ConcurrentHashMap<>();
    private RoadFurnitureServer() {}
    public static void initialize(ServerLevel level, RoadConstructionPlan road, RoadFurniturePlan plan) {
        CountryServer.requireThread(level.getServer());
        if (!plan.snapshot().road().equals(road.fingerprint())) throw new IllegalArgumentException("Signal controller belongs to another road registry");
        clear(level);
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
        var active = ACTIVE.get(level); if (active == null) return;
        long now = level.getGameTime();
        active.headRequests.values().removeIf(t->now<t||now-t>=APPROACH_LEASE_TICKS);
        active.courierRequests.values().removeIf(lease->now<lease.refreshed()||now-lease.refreshed()>=APPROACH_LEASE_TICKS);
        var leases = active.approachLeases.entrySet().iterator();
        while (leases.hasNext()) {
            var lease = leases.next();
            if (now < lease.getValue() || now - lease.getValue() >= APPROACH_LEASE_TICKS) {
                var chunk = new ChunkPos(lease.getKey());
                level.getChunkSource().removeRegionTicket(APPROACH, chunk, 2, chunk);
                leases.remove();
            }
        }
        if (active.heads.isEmpty()) return;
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
        return decision(level, from, target, direction, null, null, null);
    }

    /** Actual native collision boxes distinguish this vehicle's path from
     * unrelated people on another arm of the junction. Missing boxes retain
     * the conservative legacy decision; no actor or signal is moved. */
    public static boolean shouldStop(ServerLevel level, Vec3 from, Vec3 target, Vec3 direction, List<AABB> nativeBodies) {
        CountryServer.requireThread(level.getServer());
        return decision(level, from, target, direction, validBodies(nativeBodies, from), null, null);
    }

    /** Used only by the admitted materialized native road drive, after its
     * original route, road and collision gates. An entity-ticking road user
     * can wake its existing physical signal across a chunk boundary; a
     * diagnostic query, cold generation or absent actor cannot do so. */
    public static boolean shouldStopActiveVehicle(ServerLevel level, Entity vehicle, Vec3 target, List<AABB> nativeBodies) {
        CountryServer.requireThread(level.getServer());
        Vec3 from = vehicle.position();
        return decision(level, from, target, vehicle.getLookAngle(), validBodies(nativeBodies, from), null, vehicle);
    }

    private static void demandApproach(ServerLevel level, Active active, Entity vehicle, RoadFurniturePlan.Head head) {
        if (vehicle.level() != level || !vehicle.isAlive() || vehicle.isRemoved()
                || level.getEntity(vehicle.getUUID()) != vehicle || !level.areEntitiesLoaded(vehicle.chunkPosition().toLong())
                || !level.isPositionEntityTicking(vehicle.blockPosition())) return;
        var position = new BlockPos(head.point().x(), head.groundY() + 4, head.point().z());
        var chunk = level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4);
        if (chunk == null) return; // Never generate an absent approach chunk.
        var key = chunk.getPos().toLong();
        var registered = active.loaded.get(key);
        if (registered == null || !registered.contains(head)) return;
        var current = chunk.getBlockState(position);
        if (!current.is(Blocks.RED_STAINED_GLASS) && !current.is(Blocks.LIME_STAINED_GLASS)) return;
        var previous = active.approachLeases.get(key);
        long now = level.getGameTime();
        if (previous == null) {
            if (level.areEntitiesLoaded(key) && level.isPositionEntityTicking(position)) return;
            if (active.approachLeases.size() >= MAX_APPROACH_LEASES) return;
        } else if (now >= previous && now - previous < APPROACH_REFRESH_TICKS) {
            active.headRequests.put(key,now);return;
        }
        active.headRequests.put(key,now);
        // Native radius 2 grants entity ticking to the existing head chunk.
        // The normal controller still decides physical red/green and WALK;
        // this ticket does not paint a signal, move a vehicle or grant passage.
        var chunkPos = chunk.getPos();
        level.getChunkSource().addRegionTicket(APPROACH, chunkPos, 2, chunkPos);
        active.approachLeases.put(key, now);
    }

    /** A real original public-duty passenger can retain its admitted native
     * car while a customer uses its district. The existing sixteen-center
     * traffic pool is shared with signal approaches, with its original radius,
     * refresh and expiry. Only two already-loaded road centers are requested;
     * no generation, vehicle movement or signal authorization happens here. */
    public static void demandMunicipalTransit(ServerLevel level,Entity vehicle,java.util.UUID tripId,Vec3 target){
        CountryServer.requireThread(level.getServer());
        var active=ACTIVE.get(level);long now=level.getGameTime();
        if(active==null||target==null||vehicle.position().distanceToSqr(target)>32*32
                ||!com.huntersandgates.transport.vehicle.RoadTrafficServer.municipalCourier(level,vehicle,tripId))return;
        var requested=new java.util.LinkedHashSet<Long>();
        for(var position:List.of(vehicle.blockPosition(),BlockPos.containing(target))){
            if(!level.getWorldBorder().isWithinBounds(position)||active.road.surface(position.getX(),position.getZ()).isEmpty()
                    ||level.getChunkSource().getChunkNow(position.getX()>>4,position.getZ()>>4)==null)return;
            requested.add(new ChunkPos(position).toLong());
        }
        var previous=active.courierRequests.get(vehicle.getUUID());
        if(previous==null&&active.courierRequests.size()>=MAX_APPROACH_LEASES)return;
        if(previous!=null&&previous.chunks().equals(requested)&&now>=previous.refreshed()
                &&now-previous.refreshed()<APPROACH_REFRESH_TICKS)return;
        // Release superseded centers before granting new ones. Another actual
        // head or courier may still own that same center in the shared pool.
        if(previous!=null)for(long key:previous.chunks())if(!requested.contains(key)){
            var head=active.headRequests.get(key);
            boolean needed=head!=null&&now>=head&&now-head<APPROACH_LEASE_TICKS
                    ||active.courierRequests.entrySet().stream().anyMatch(e->!e.getKey().equals(vehicle.getUUID())
                        &&now>=e.getValue().refreshed()&&now-e.getValue().refreshed()<APPROACH_LEASE_TICKS
                        &&e.getValue().chunks().contains(key));
            if(!needed&&active.approachLeases.remove(key)!=null){
                var chunk=new ChunkPos(key);level.getChunkSource().removeRegionTicket(APPROACH,chunk,2,chunk);
            }
        }
        long additions=requested.stream().filter(key->!active.approachLeases.containsKey(key)).count();
        if(active.approachLeases.size()+additions>MAX_APPROACH_LEASES){active.courierRequests.remove(vehicle.getUUID());return;}
        for(long key:requested){
            var chunk=new ChunkPos(key);level.getChunkSource().addRegionTicket(APPROACH,chunk,2,chunk);
            active.approachLeases.put(key,now);
        }
        active.courierRequests.put(vehicle.getUUID(),new CourierLease(java.util.Set.copyOf(requested),now));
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
        result.put("signalStop", Boolean.toString(decision(level, from, target, direction, validBodies(nativeBodies, from), result, null)));
        return Map.copyOf(result);
    }

    private static boolean decision(ServerLevel level, Vec3 from, Vec3 target, Vec3 direction, List<AABB> nativeBodies, Map<String, String> details, Entity approachVehicle) {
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
                details.put("signalApproachLease", Boolean.toString(active.approachLeases.containsKey(ChunkPos.asLong(head.point().x() >> 4, head.point().z() >> 4))));
            }
            if (approachVehicle != null) demandApproach(level, active, approachVehicle, head);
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
    public static void clear(ServerLevel level) {
        var active = ACTIVE.remove(level);
        if (active != null) for (long key : active.approachLeases.keySet()) {
            var chunk = new ChunkPos(key);
            level.getChunkSource().removeRegionTicket(APPROACH, chunk, 2, chunk);
        }
    }
    public static void stopped(MinecraftServer server) { ACTIVE.keySet().removeIf(level -> level.getServer() == server); }
}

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
            if (!level.areEntitiesLoaded(chunk.getPos().toLong()) || !level.isPositionEntityTicking(vehicle)) continue;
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
    public static boolean signalAllows(long tick, boolean eastWest) {
        long phase = Math.floorMod(tick, CYCLE_TICKS);
        return eastWest ? phase >= 40 && phase < 180 : phase >= 240 && phase < 380;
    }
    public static boolean walkAllows(long tick) { long phase = Math.floorMod(tick, CYCLE_TICKS); return phase >= 440 && phase < 500; }

    /** Stop before the marked crossing; a vehicle already committed to the
     * center clears it. Both the actual head and phase must authorize motion. */
    public static boolean shouldStop(ServerLevel level, Vec3 from, Vec3 target, Vec3 direction) {
        CountryServer.requireThread(level.getServer());
        var active = ACTIVE.get(level); if (active == null) return false;
        boolean eastWest = Math.abs(direction.x) > Math.abs(direction.z);
        double forward = Math.signum(eastWest ? direction.x : direction.z); if (forward == 0) return false;
        Direction approach = eastWest ? (forward > 0 ? Direction.WEST : Direction.EAST) : (forward > 0 ? Direction.NORTH : Direction.SOUTH);
        if ((eastWest ? target.x - from.x : target.z - from.z) * forward <= 0) return false;
        for (var signal : active.plan.near(((int) Math.floor(from.x)) >> 4, ((int) Math.floor(from.z)) >> 4)) {
            double along = ((eastWest ? signal.junction().x() + .5 - from.x : signal.junction().z() + .5 - from.z)) * forward;
            double across = Math.abs(eastWest ? signal.junction().z() + .5 - from.z : signal.junction().x() + .5 - from.x);
            if (along <= 4 || along > 24 || across > 6) continue;
            var head = signal.heads().stream().filter(h -> h.approach() == approach).findFirst().orElse(null); if (head == null) continue;
            if (!signalAllows(level.getGameTime(), eastWest)) return true;
            var chunk = level.getChunkSource().getChunkNow(head.point().x() >> 4, head.point().z() >> 4);
            if (chunk == null || !chunk.getBlockState(new BlockPos(head.point().x(), head.groundY() + 4, head.point().z())).is(Blocks.LIME_STAINED_GLASS)) return true;
            var crossing = new AABB(signal.junction().x() - 12, signal.groundY() + .5, signal.junction().z() - 12,
                    signal.junction().x() + 13, signal.groundY() + 5, signal.junction().z() + 13);
            if (!level.getEntitiesOfClass(LivingEntity.class, crossing, pedestrian -> !pedestrian.isPassenger() && !pedestrian.isSpectator()
                    && active.road.surface(pedestrian.getBlockX(), pedestrian.getBlockZ()).filter(c -> !c.shoulder()).isPresent()).isEmpty()) return true;
        }
        return false;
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
            if (chunk == null || !chunk.getBlockState(new BlockPos(head.point().x(), head.groundY() + 3, head.point().z())).is(Blocks.WHITE_STAINED_GLASS)) return false;
        }
        return true;
    }
    public static void clear(ServerLevel level) { ACTIVE.remove(level); }
    public static void stopped(MinecraftServer server) { ACTIVE.keySet().removeIf(level -> level.getServer() == server); }
}

package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.roads.*;
import fr.saruki.slrdungeons.world.shrine.ShrineKind;
import fr.saruki.slrdungeons.world.shrine.ShrineCoreEntity;
import fr.saruki.slrdungeons.world.shrine.Shrines;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Actual native shrine admission, layout/core and native cleanup, without a replacement shrine owner. */
@GameTestHolder("huntersgates")
public final class NativeTransportShrineGameTests {
    @GameTestGenerator public static Collection<TestFunction> shrines() {
        if (!ModList.get().isLoaded("slrdungeons")) return List.of();
        return List.of(
                new TestFunction("native_shrine_road_reservation", "huntersgates:native_shrine_full_footprint_cannot_obstruct_a_road", "huntersgates:empty", 200, 0, true, h -> run(h, 0)),
                new TestFunction("native_shrine_facility_reservation", "huntersgates:native_shrine_full_footprint_cannot_overwrite_a_facility", "huntersgates:empty", 200, 0, true, h -> run(h, 1)),
                new TestFunction("native_shrine_safe_site", "huntersgates:native_shrine_still_builds_and_cleans_up_outside_reserved_sites", "huntersgates:empty", 200, 0, true, h -> run(h, 2)));
    }
    private static void run(GameTestHelper h, int scenario) {
        var level = h.getLevel();
        var f = RoadFurnitureGameTests.fixture(23, 1_501_280 + scenario * 10000, 1_500_000);
        var junction = f.graph().snapshot().anchors().getFirst().anchors().junction().point();
        var facility = f.infrastructure().facilities().getFirst();
        BlockPos at = scenario == 1
                ? new BlockPos(facility.footprint().minX() - 5, facility.groundY() + 1, (facility.footprint().minZ() + facility.footprint().maxZ()) / 2)
                : new BlockPos(junction.x() + 32, 72, junction.z() + 10);
        try (var actor = TestHunters.awakened(h)) {
            actor.state().Level = 20;
            if (scenario == 2) {
                boolean found = false;
                for (int z = 32; z <= 512 && !found; z += 16) for (int x = 32; x <= 512; x += 16) {
                    var candidate = new BlockPos(junction.x() + x, 72, junction.z() + z);
                    // This is an independently checked positive: no road column or facility in the complete bound.
                    boolean clear = true;
                    for (int dz = -10; dz <= 10 && clear; dz++) for (int dx = -10; dx <= 10; dx++)
                        if (f.road().surface(candidate.getX() + dx, candidate.getZ() + dz).isPresent()
                                || f.infrastructure().at(candidate.getX() + dx, candidate.getY(), candidate.getZ() + dz).isPresent()) { clear = false; break; }
                    if (clear) { at = candidate; found = true; break; }
                }
                h.assertTrue(found, "The positive fixture has a genuinely unreserved native site");
            }
            try (var floor = new Floor(level, at); var activation = new Activation(level, f)) {
                var data = new Shrines.ShrineData();
                var before = data.save(new CompoundTag(), level.registryAccess()).copy();
                var blocksBefore = floor.capture();
                var coresBefore = floor.cores();
                if (scenario != 2) {
                    h.assertTrue(f.road().surface(at.getX(), at.getZ()).isEmpty()
                                    && f.infrastructure().at(at.getX(), at.getY(), at.getZ()).isEmpty(),
                            "The native centre itself is outside the reservation; its outer layout overlaps");
                    for (var kind : ShrineKind.values()) {
                        var admitted = Shrines.raise(level, data, actor.player, kind, at);
                        try {
                            h.assertTrue(admitted == null, "The actual native forced-position path rejects before reserving or building: " + kind);
                        } finally {
                            if (admitted != null) crumble(level, data, admitted);
                        }
                        h.assertTrue(!fits(level, at, kind), "Native candidate selection rejects the complete reserved footprint: " + kind);
                        h.assertTrue(before.equals(data.save(new CompoundTag(), level.registryAccess())) && blocksBefore.equals(floor.capture()) && coresBefore.equals(floor.cores()),
                                "Rejected native admission changes no nextId, shrine record, core or world block: " + kind);
                    }
                } else {
                    h.assertTrue(fits(level, at, ShrineKind.WARDEN), "Original native terrain fit still admits the unreserved supported site");
                    var shrine = Shrines.raise(level, data, actor.player, ShrineKind.WARDEN, at);
                    h.assertTrue(shrine != null, "The original native owner raises an actual shrine outside reservations");
                    try {
                        h.assertTrue(shrine.blocksPlaced() > 32 && !blocksBefore.equals(floor.capture()),
                                "Native shrine construction actually writes its original layout");
                        var coreField = Shrines.Shrine.class.getDeclaredField("core"); coreField.setAccessible(true);
                        h.assertTrue(level.getEntity((UUID)coreField.get(shrine)) != null, "The original actual native shrine core exists");
                    } finally {
                        crumble(level, data, shrine);
                    }
                    h.assertTrue(blocksBefore.equals(floor.capture()), "Native source-owned cleanup restores the original cells");
                }
            }
            h.succeed();
        } catch (RuntimeException failure) { throw failure; }
        catch (Exception failure) { throw new IllegalStateException("Actual native shrine reservation regression", failure); }
    }
    private static void crumble(ServerLevel level, Shrines.ShrineData data, Shrines.Shrine shrine) throws Exception {
        var method = Shrines.class.getDeclaredMethod("crumble", ServerLevel.class, Shrines.ShrineData.class, Shrines.Shrine.class, boolean.class);
        method.setAccessible(true); method.invoke(null, level, data, shrine, false);
    }
    private static boolean fits(ServerLevel level, BlockPos at, ShrineKind kind) throws Exception {
        Method method = Shrines.class.getDeclaredMethod("fits", ServerLevel.class, BlockPos.class, ShrineKind.class);
        method.setAccessible(true); return (Boolean)method.invoke(null, level, at, kind);
    }
    private static final class Floor implements AutoCloseable {
        final ServerLevel level; final BlockPos at; final Map<BlockPos, BlockState> prior = new LinkedHashMap<>();
        final Set<Long> chunks = new HashSet<>();
        Floor(ServerLevel level, BlockPos at) {
            this.level = level; this.at = at;
            for (int x = (at.getX() - 12) >> 4; x <= (at.getX() + 12) >> 4; x++)
                for (int z = (at.getZ() - 12) >> 4; z <= (at.getZ() + 12) >> 4; z++) {
                    var c = new net.minecraft.world.level.ChunkPos(x, z); level.getChunk(x, z);
                    // All native checks and cleanup are synchronous; no extra entity-ticking ticket is needed.
                }
            for (var p : BlockPos.betweenClosed(at.offset(-11, -3, -11), at.offset(11, 13, 11))) {
                var key = p.immutable(); prior.put(key, level.getBlockState(key));
                level.setBlock(key, key.getY() < at.getY() ? Blocks.GRAY_CONCRETE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            }
        }
        Set<UUID> cores() {
            return level.getEntitiesOfClass(ShrineCoreEntity.class, new net.minecraft.world.phys.AABB(at.getX() - 12, at.getY() - 4, at.getZ() - 12, at.getX() + 13, at.getY() + 16, at.getZ() + 13))
                    .stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
        }
        Map<BlockPos, BlockState> capture() {
            var states = new LinkedHashMap<BlockPos, BlockState>(); prior.keySet().forEach(p -> states.put(p, level.getBlockState(p))); return states;
        }
        public void close() {
            prior.forEach((p, state) -> level.setBlock(p, state, 2));
            chunks.forEach(c -> level.setChunkForced(net.minecraft.world.level.ChunkPos.getX(c), net.minecraft.world.level.ChunkPos.getZ(c), false));
        }
    }
    private static final class Activation implements AutoCloseable {
        final ServerLevel level; final Map<ServerLevel, Boolean> modern; final Map<ServerLevel, Object> roads;
        final Map<ServerLevel, InfrastructureSavedData> facilities;
        final Boolean previousModern; final Object previousRoads; final InfrastructureSavedData previousFacilities;
        @SuppressWarnings("unchecked") Activation(ServerLevel level, RoadFurnitureGameTests.Fixture f) throws Exception {
            this.level = level;
            var mf = ModernWorldServer.class.getDeclaredField("ACTIVE"); mf.setAccessible(true); modern = (Map<ServerLevel, Boolean>)mf.get(null);
            var rf = RoadConstructionServer.class.getDeclaredField("ACTIVE"); rf.setAccessible(true); roads = (Map<ServerLevel, Object>)rf.get(null);
            var ff = InfrastructureServer.class.getDeclaredField("ACTIVE"); ff.setAccessible(true); facilities = (Map<ServerLevel, InfrastructureSavedData>)ff.get(null);
            var type = Class.forName(RoadConstructionServer.class.getName() + "$Active");
            var constructor = type.getDeclaredConstructor(RoadConstructionPlan.class, RoadConstructionSavedData.class, RoadConstructionServer.Diagnostics.class, RoadSurfacePalette.class);
            constructor.setAccessible(true);
            previousRoads = roads.put(level, constructor.newInstance(f.road(), RoadConstructionSavedData.create(f.road()), new RoadConstructionServer.Diagnostics(false, 0, 0), RoadSurfacePalette.legacy()));
            previousFacilities = facilities.put(level, InfrastructureSavedData.create(f.infrastructure()));
            ModernGenerationQuarantine.initialize(level);
            previousModern = modern.put(level, true);
        }
        public void close() {
            modern.remove(level); if (previousModern != null) modern.put(level, previousModern);
            roads.remove(level); if (previousRoads != null) roads.put(level, previousRoads);
            facilities.remove(level); if (previousFacilities != null) facilities.put(level, previousFacilities);
        }
    }
}

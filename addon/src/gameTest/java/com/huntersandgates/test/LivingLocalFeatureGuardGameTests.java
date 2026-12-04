package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.city.infrastructure.ModernTerrainBaseline;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.LivingNationsPlan;
import com.huntersandgates.worldgen.CityFoundations;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.LivingChunkFoundation;
import com.huntersandgates.worldgen.LivingDistrictPlan;
import com.huntersandgates.worldgen.LivingLocalFeatureGuard;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Detached native chunk checks for a proposed local writer contract, not a live generation scheduler. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LivingLocalFeatureGuardGameTests {
    private record Fixture(CitySitePlan geometry, ProtoChunk origin, Map<Long, ProtoChunk> prepared) {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsLocalWriterPreservesCompletedNeighborAcrossDistrictSeam(GameTestHelper helper) {
        var level = helper.getLevel();
        var geometry = geometry();
        var city = LivingDistrictPlan.of(geometry, 0, 0);
        var seam = city.seams().stream().filter(s -> s.axis() == LivingDistrictPlan.Axis.X
                && s.first().row() == 2 && s.first().column() == 2).findFirst().orElseThrow();
        var left = new ChunkPos(seam.boundary() - 1, seam.along());
        var right = new ChunkPos(seam.boundary(), seam.along());
        var originPos = ModernFeatureOrder.phase(left.x, left.z) > ModernFeatureOrder.phase(right.x, right.z)
                ? left : right;
        var priorPos = originPos.equals(left) ? right : left;
        int loaded = level.getChunkSource().getLoadedChunksCount();
        var f = fixture(level, geometry, originPos, priorPos);
        var prior = f.prepared().get(priorPos.toLong());
        var origin = f.origin();
        helper.assertTrue(!city.districtAt(originPos.x, originPos.z).orElseThrow().key().equals(
                city.districtAt(priorPos.x, priorPos.z).orElseThrow().key()),
                "Native origin and completed neighbor straddle the actual planned district seam");

        var missing = new HashMap<>(f.prepared());
        missing.remove(priorPos.toLong());
        refuse(helper, () -> LivingLocalFeatureGuard.open(geometry, origin, missing));
        var unfinished = new HashMap<>(f.prepared());
        var wrong = rawChunk(level, priorPos);
        LivingChunkFoundation.captureOriginal(wrong, geometry, level.registryAccess());
        unfinished.put(priorPos.toLong(), wrong);
        refuse(helper, () -> LivingLocalFeatureGuard.open(geometry, origin, unfinished));

        var protectedPosition = priorPos.getBlockAt(0, 70, 0);
        var originPosition = originPos.getBlockAt(0, 70, 0);
        var guard = LivingLocalFeatureGuard.open(geometry, origin, f.prepared());
        try (guard) {
            helper.assertTrue(!guard.allowsNaturalWrite(prior, protectedPosition)
                            && guard.allowsNaturalWrite(prior, priorPos.getBlockAt(0, 90, 0)),
                    "Natural features preserve the earlier native construction but may write outside its volume");
            helper.assertTrue(prior.getBlockState(protectedPosition).is(Blocks.STONE),
                    "The actual completed neighboring building remains intact");
            refuse(helper, () -> guard.allowsNaturalWrite(origin, protectedPosition));
            var farPos = new ChunkPos(originPos.x + 2, originPos.z);
            refuse(helper, () -> guard.allowsNaturalWrite(f.prepared().get(farPos.toLong()),
                    farPos.getBlockAt(0, 70, 0)));
            refuse(helper, guard::requireCompletedConstruction);
            helper.assertTrue(!guard.allowsOwnConstructionWrite(origin, originPosition),
                    "An unstarted native construction cannot use the own-city bypass");
            LivingChunkFoundation.start(origin, geometry);
            helper.assertTrue(guard.allowsOwnConstructionWrite(origin, originPosition)
                            && !guard.allowsOwnConstructionWrite(prior, protectedPosition),
                    "Native construction permission stays in its own WRITING origin");
            refuse(helper, () -> guard.allowsNaturalWrite(origin, originPosition));
            LivingChunkFoundation.finishEmpty(origin, geometry);
            guard.requireCompletedConstruction();
            helper.assertTrue(!guard.allowsOwnConstructionWrite(origin, originPosition),
                    "Completed construction closes the own-city write bypass");
        }
        refuse(helper, () -> guard.allowsNaturalWrite(prior, protectedPosition));
        origin.setPersistedStatus(ChunkStatus.FEATURES);
        helper.assertTrue(LivingChunkFoundation.requireReopen(origin, geometry) == LivingChunkFoundation.Stage.EMPTY,
                "Only an explicit completed local outcome can be published and reopened");
        helper.assertTrue(loaded == level.getChunkSource().getLoadedChunksCount(),
                "Guard and foundation fixture request no live world chunks");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsLocalWriterValidatesExteriorAndLaterOrigins(GameTestHelper helper) {
        var level = helper.getLevel();
        var geometry = geometry();
        var city = geometry.sites().getFirst();
        var originPos = new ChunkPos(city.minChunkX(), city.minChunkZ());
        var f = fixture(level, geometry, originPos, null);
        var outsidePos = new ChunkPos(originPos.x - 1, originPos.z);
        var exterior = f.prepared().get(outsidePos.toLong());
        helper.assertTrue(geometry.cityAtChunk(outsidePos.x, outsidePos.z).isEmpty(),
                "Fixture includes a genuine exterior chunk");
        var foreign = new HashMap<>(f.prepared());
        var noBaseline = rawChunk(level, outsidePos);
        noBaseline.setPersistedStatus(exterior.getPersistedStatus());
        foreign.put(outsidePos.toLong(), noBaseline);
        refuse(helper, () -> LivingLocalFeatureGuard.open(geometry, f.origin(), foreign));

        var premature = new HashMap<>(f.prepared());
        // Any later phase within the radius-two neighborhood must still be CARVERS.
        // If origin is phase eight there are no later phases; use the origin itself
        // as a rejected foreign identity instead.
        var later = premature.values().stream().filter(c ->
                ModernFeatureOrder.phase(c.getPos().x, c.getPos().z)
                        > ModernFeatureOrder.phase(originPos.x, originPos.z)).findFirst();
        if (later.isPresent()) {
            var advanced = rawChunk(level, later.get().getPos());
            if (geometry.cityAtChunk(advanced.getPos().x, advanced.getPos().z).isPresent()) {
                LivingChunkFoundation.captureOriginal(advanced, geometry, level.registryAccess());
                LivingChunkFoundation.start(advanced, geometry);
                LivingChunkFoundation.finishEmpty(advanced, geometry);
            } else ModernTerrainBaseline.capture(advanced, level.registryAccess());
            advanced.setPersistedStatus(ChunkStatus.FEATURES);
            premature.put(advanced.getPos().toLong(), advanced);
        } else premature.put(originPos.toLong(), rawChunk(level, originPos));
        refuse(helper, () -> LivingLocalFeatureGuard.open(geometry, f.origin(), premature));

        try (var guard = LivingLocalFeatureGuard.open(geometry, f.origin(), f.prepared())) {
            helper.assertTrue(guard.allowsNaturalWrite(exterior, outsidePos.getBlockAt(0, 70, 0))
                            && !guard.allowsOwnConstructionWrite(exterior, outsidePos.getBlockAt(0, 70, 0)),
                    "Exterior neighbors keep ordinary feature writes but never claim an urban construction bypass");
        }
        helper.succeed();
    }

    private static CitySitePlan geometry() {
        long seed = 42;
        var settings = new LivingNationsPlan.Settings(new CountryConfig(1, 16384, 0), 3, 1536, 1024, 512);
        return CitySitePlan.of(seed, LivingNationsPlan.preview(seed, settings));
    }

    private static Fixture fixture(ServerLevel level, CitySitePlan geometry, ChunkPos origin, ChunkPos protectedPrior) {
        Map<Long, ProtoChunk> prepared = new HashMap<>();
        int phase = ModernFeatureOrder.phase(origin.x, origin.z);
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
            var pos = new ChunkPos(origin.x + dx, origin.z + dz);
            var chunk = rawChunk(level, pos);
            boolean prior = ModernFeatureOrder.phase(pos.x, pos.z) < phase;
            if (geometry.cityAtChunk(pos.x, pos.z).isPresent()) {
                if (pos.equals(protectedPrior))
                    chunk.setBlockState(pos.getBlockAt(0, 60, 0), Blocks.STONE.defaultBlockState(), false);
                LivingChunkFoundation.captureOriginal(chunk, geometry, level.registryAccess());
                if (prior) {
                    LivingChunkFoundation.start(chunk, geometry);
                    if (pos.equals(protectedPrior)) {
                        chunk.setBlockState(pos.getBlockAt(0, 70, 0), Blocks.STONE.defaultBlockState(), false);
                        int[] floors = new int[256];
                        Arrays.fill(floors, CityFoundations.NO_FLOOR);
                        floors[0] = 70;
                        LivingChunkFoundation.finish(chunk, geometry, floors, "building", 70, 80);
                    } else LivingChunkFoundation.finishEmpty(chunk, geometry);
                }
            } else ModernTerrainBaseline.capture(chunk, level.registryAccess());
            if (prior) chunk.setPersistedStatus(ChunkStatus.FEATURES);
            prepared.put(pos.toLong(), chunk);
        }
        return new Fixture(geometry, prepared.get(origin.toLong()), Map.copyOf(prepared));
    }

    private static ProtoChunk rawChunk(ServerLevel level, ChunkPos pos) {
        var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level,
                level.registryAccess().registryOrThrow(Registries.BIOME), null);
        chunk.setPersistedStatus(ChunkStatus.CARVERS);
        return chunk;
    }

    private static void refuse(GameTestHelper helper, Runnable action) {
        boolean rejected = false;
        try { action.run(); } catch (IllegalArgumentException | IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected, "Invalid local generation operation must fail closed");
    }
}

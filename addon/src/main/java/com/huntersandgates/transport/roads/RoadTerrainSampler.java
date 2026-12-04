package com.huntersandgates.transport.roads;

import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** Thread-confined raw terrain samples; never asks for, creates, or retains a chunk. */
public final class RoadTerrainSampler implements RoadConstructionPlan.Sampler {
    private final NoiseBasedChunkGenerator generator;
    private final RandomState random;
    private final LevelHeightAccessor heights;
    private final Thread owner = Thread.currentThread();
    private final Map<Long, CityTerrainSurvey.Heights> samples = new HashMap<>();
    private long calls;
    private long elapsedNanos;
    public RoadTerrainSampler(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Road survey belongs to the server thread");
        var source = level.getChunkSource();
        if (source.getGenerator().getClass() != NoiseBasedChunkGenerator.class)
            throw new IllegalArgumentException("Road construction requires the reviewed vanilla noise generator");
        generator = (NoiseBasedChunkGenerator) source.getGenerator(); random = source.randomState();
        heights = LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight());
    }
    private RoadTerrainSampler(ChunkGenerator generator, RandomState random, int minY, int height) {
        if (generator.getClass() != NoiseBasedChunkGenerator.class || random == null || minY != -64 || height != 384)
            throw new IllegalArgumentException("Road survey requires reviewed Overworld generation inputs");
        this.generator = (NoiseBasedChunkGenerator) generator; this.random = random;
        heights = LevelHeightAccessor.create(minY, height);
    }
    /** Explicit detached inputs allow deterministic development calibration without a world or chunk source. */
    public static RoadTerrainSampler fromGenerationInputs(ChunkGenerator generator, RandomState random, int minY, int height) {
        return new RoadTerrainSampler(generator, random, minY, height);
    }
    @Override public CityTerrainSurvey.Heights sample(int x, int z) {
        if (Thread.currentThread() != owner) throw new IllegalStateException("Road terrain sampler changed thread");
        long key = ((long) x << 32) | (z & 0xffffffffL); var existing = samples.get(key); if (existing != null) return existing;
        if (samples.size() >= RoadConstructionPlan.MAX_TERRAIN_SAMPLES) throw new IllegalStateException("Road terrain budget exceeded");
        long started = System.nanoTime();
        try {
            calls++; int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
            calls++; int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, random);
            var sample = new CityTerrainSurvey.Heights(floor, surface); samples.put(key, sample); return sample;
        } finally { elapsedNanos += System.nanoTime() - started; }
    }
    public int sampledCoordinates() { return samples.size(); }
    public long baseHeightCalls() { return calls; }
    public long elapsedNanos() { return elapsedNanos; }
}

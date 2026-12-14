package com.huntersandgates.worldgen;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * A bounded, thread-confined view of raw generation heights. A session retains
 * no world, chunk source or world-backed height accessor. It does not request
 * chunks, inspect Lost Cities planning caches, or reconstruct a world's random
 * state. These estimates precede surface features and city terrain correction.
 */
public final class CityTerrainSampler implements CityTerrainSurvey.Sampler {
    public static final String SUPPORTED = "supported";
    public static final String UNSUPPORTED_GENERATOR = "unsupported_generator";
    public static final int MAX_SAMPLE_COORDINATES = CityTerrainSurvey.MAX_SITES
            * CityTerrainSurvey.MAX_SAMPLES_PER_SITE;
    public static final int MAX_BASE_HEIGHT_CALLS = MAX_SAMPLE_COORDINATES * 2;

    /** Timing is diagnostic only; it never determines admission or sampling limits. */
    public record Diagnostics(long sampleRequests, int sampledCoordinates, long baseHeightCalls, long elapsedNanos, long nativeColumnCalls) {
        public Diagnostics(long sampleRequests,int sampledCoordinates,long baseHeightCalls,long elapsedNanos){this(sampleRequests,sampledCoordinates,baseHeightCalls,elapsedNanos,0);}
    }

    private com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource nativeSource;
    private final Thread owner;
    private final String generatorClassName;
    private final NoiseBasedChunkGenerator generator;
    private final RandomState randomState;
    private final LevelHeightAccessor heightAccessor;
    private final Map<Long, CityTerrainSurvey.Heights> samples = new HashMap<>();
    private long sampleRequests;
    private long baseHeightCalls;
    private long elapsedNanos;
    private long nativeColumnCalls;

    private CityTerrainSampler(ChunkGenerator generator, RandomState randomState, int minBuildHeight, int height) {
        owner = Thread.currentThread();
        generatorClassName = Objects.requireNonNull(generator, "generator").getClass().getName();
        if (generator.getClass() == NoiseBasedChunkGenerator.class) {
            if (height <= 0) throw new IllegalArgumentException("Generation height must be positive");
            Math.addExact(minBuildHeight, height);
            this.generator = (NoiseBasedChunkGenerator) generator;
            this.randomState = Objects.requireNonNull(randomState, "randomState");
            heightAccessor = LevelHeightAccessor.create(minBuildHeight, height);
        } else {
            // Unsupported generators, including subclasses with an unreviewed
            // getBaseHeight implementation, are never invoked or retained.
            this.generator = null;
            this.randomState = null;
            heightAccessor = null;
        }
    }

    private CityTerrainSampler(com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource source){
        owner=Thread.currentThread();nativeSource=Objects.requireNonNull(source);
        generatorClassName=source.getClass().getName();generator=null;randomState=null;heightAccessor=null;
    }
    /** Detached inputs for the same native source contract; admits no world or chunks. */
    public static CityTerrainSampler fromGenerationInputs(com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource source){
        return new CityTerrainSampler(source);
    }

    /** Capture the actual world's generator/settings on its server thread. */
    public static CityTerrainSampler create(ServerLevel level) {
        Objects.requireNonNull(level, "level");
        if (!level.getServer().isSameThread())
            throw new IllegalStateException("City terrain sampling must start on the server thread");
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        var sampler = new CityTerrainSampler(generator,
                generator.getClass() == NoiseBasedChunkGenerator.class ? source.randomState() : null,
                level.getMinBuildHeight(), level.getHeight());
        if(!sampler.supported())com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level)
                .flatMap(provider->provider.planning(level)).ifPresent(adapter->sampler.nativeSource=adapter.captureRawTerrain(level));
        return sampler;
    }

    /**
     * Detached generation inputs for native fixtures or already captured state.
     * Production world initialization uses {@link #create(ServerLevel)} so the
     * current RandomState, including datapack settings, is always preserved.
     * The caller's height accessor is deliberately not accepted or retained.
     */
    public static CityTerrainSampler fromGenerationInputs(ChunkGenerator generator, RandomState randomState,
                                                           int minBuildHeight, int height) {
        return new CityTerrainSampler(generator, randomState, minBuildHeight, height);
    }

    public boolean supported() { return generator != null || nativeSource != null; }
    public String status() { return supported() ? SUPPORTED : UNSUPPORTED_GENERATOR; }
    public String generatorClassName() { return generatorClassName; }

    @Override
    public CityTerrainSurvey.Heights sample(int x, int z) {
        requireOwner();
        sampleRequests++;
        if (!supported()) throw new IllegalStateException("Cannot sample " + status() + ": " + generatorClassName);
        long key = ((long) x << 32) | (z & 0xffffffffL);
        CityTerrainSurvey.Heights cached = samples.get(key);
        HybridStartupProfile.lookup(false, cached != null);
        if (cached != null) return cached;
        if (samples.size() >= MAX_SAMPLE_COORDINATES || baseHeightCalls + 2 > MAX_BASE_HEIGHT_CALLS)
            throw new IllegalStateException("City terrain survey exceeded its fixed coordinate budget");

        long started = System.nanoTime();
        try {
            CityTerrainSurvey.Heights heights;
            if(nativeSource!=null){
                heights=nativeSource.pair(x,z);
                baseHeightCalls+=nativeSource.baseHeightCallsPerPair();
                nativeColumnCalls+=nativeSource.nativeColumnCallsPerPair();
            }else{
                baseHeightCalls++;
                int floor = firstFree(x,z,Heightmap.Types.OCEAN_FLOOR_WG);
                baseHeightCalls++;
                int surface = firstFree(x,z,Heightmap.Types.WORLD_SURFACE_WG);
                heights = new CityTerrainSurvey.Heights(floor, surface);
            }
            samples.put(key, heights);
            return heights;
        } finally {
            elapsedNanos += System.nanoTime() - started;
        }
    }

    @Override public void prefetch(java.util.List<CityTerrainSurvey.Point> coordinates){
        requireOwner();
        if(nativeSource==null||!nativeSource.supportsParallelPairs())return;
        var missing=coordinates.stream().distinct().filter(at->!samples.containsKey(key(at.x(),at.z()))).toList();
        if(samples.size()+missing.size()>MAX_SAMPLE_COORDINATES
                ||baseHeightCalls+(long)missing.size()*nativeSource.baseHeightCallsPerPair()>MAX_BASE_HEIGHT_CALLS)
            throw new IllegalStateException("City terrain survey exceeded its fixed coordinate budget");
        if(missing.isEmpty())return;
        long started=System.nanoTime();
        try{
            com.huntersandgates.worldgen.provider.NativeTerrainPairPreparation.prepare(nativeSource,missing,MAX_SAMPLE_COORDINATES,measured->{
                samples.put(key(measured.at().x(),measured.at().z()),measured.heights());
                baseHeightCalls+=nativeSource.baseHeightCallsPerPair();nativeColumnCalls+=nativeSource.nativeColumnCallsPerPair();
            },"hg-native-city-input");
        }finally{elapsedNanos+=System.nanoTime()-started;}
    }
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}

    private int firstFree(int x,int z,Heightmap.Types type){
        return nativeSource!=null?nativeSource.firstFreeY(x,z,type):generator.getBaseHeight(x,z,type,heightAccessor,randomState);
    }

    /** Counts actual native work; the survey separately counts distinct pairs per site. */
    public Diagnostics diagnostics() {
        requireOwner();
        return new Diagnostics(sampleRequests, samples.size(), baseHeightCalls, elapsedNanos,nativeColumnCalls);
    }

    private void requireOwner() {
        if (Thread.currentThread() != owner)
            throw new IllegalStateException("A city terrain sampler cannot move between threads");
    }
}

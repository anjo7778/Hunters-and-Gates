package com.huntersandgates.transport.roads;

import com.huntersandgates.worldgen.HybridStartupProfile;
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
    private com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource nativeSource;
    private final NoiseBasedChunkGenerator generator;
    private final RandomState random;
    private final LevelHeightAccessor heights;
    private final Thread owner = Thread.currentThread();
    private final Map<Long, CityTerrainSurvey.Heights> samples = new HashMap<>();
    private long calls;
    private long columnCalls;
    private long elapsedNanos;
    public RoadTerrainSampler(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Road survey belongs to the server thread");
        var source = level.getChunkSource();
        if(source.getGenerator().getClass()==NoiseBasedChunkGenerator.class){
            generator=(NoiseBasedChunkGenerator)source.getGenerator();random=source.randomState();
            heights=LevelHeightAccessor.create(level.getMinBuildHeight(),level.getHeight());
        }else{
            var adapter=com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).flatMap(p->p.planning(level))
                    .filter(p->p.fullInfrastructure(level)).orElseThrow(()->new IllegalArgumentException("Road construction requires reviewed explicit native generation inputs"));
            if(level.getMinBuildHeight()!=-64||level.getHeight()!=384)throw new IllegalArgumentException("Native road survey requires standard Overworld height");
            generator=null;random=null;heights=null;nativeSource=adapter.captureRawTerrain(level);
        }
    }
    /** Package-local detached input for the existing pure sampler contract; no world admission or construction ownership. */
    RoadTerrainSampler(com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource nativeSource){
        this.nativeSource=java.util.Objects.requireNonNull(nativeSource);generator=null;random=null;heights=null;
    }
    private RoadTerrainSampler(ChunkGenerator generator, RandomState random, int minY, int height) {
        if (generator.getClass() != NoiseBasedChunkGenerator.class || random == null || minY != -64 || height != 384)
            throw new IllegalArgumentException("Road survey requires reviewed Overworld generation inputs");
        this.generator = (NoiseBasedChunkGenerator) generator; this.random = random;
        heights = LevelHeightAccessor.create(minY, height);
    }
    /** Detached native adapter inputs obey the same cache/thread contract and never admit a world or load chunks. */
    public static RoadTerrainSampler fromGenerationInputs(com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource nativeSource) {
        return new RoadTerrainSampler(nativeSource);
    }
    /** Explicit detached inputs allow deterministic development calibration without a world or chunk source. */
    public static RoadTerrainSampler fromGenerationInputs(ChunkGenerator generator, RandomState random, int minY, int height) {
        return new RoadTerrainSampler(generator, random, minY, height);
    }
    @Override public CityTerrainSurvey.Heights sample(int x, int z) {
        if (Thread.currentThread() != owner) throw new IllegalStateException("Road terrain sampler changed thread");
        long key = ((long) x << 32) | (z & 0xffffffffL); var existing = samples.get(key);
        HybridStartupProfile.lookup(true, existing != null);
        if (existing != null) return existing;
        if (samples.size() >= RoadConstructionPlan.MAX_TERRAIN_SAMPLES) throw new IllegalStateException("Road terrain budget exceeded");
        long started = System.nanoTime();
        try {
            CityTerrainSurvey.Heights sample;
            if(nativeSource!=null){
                sample=nativeSource.pair(x,z);calls+=nativeSource.baseHeightCallsPerPair();columnCalls+=nativeSource.nativeColumnCallsPerPair();
            }else{
                calls++;int floor=firstFree(x,z,Heightmap.Types.OCEAN_FLOOR_WG);
                calls++;int surface=firstFree(x,z,Heightmap.Types.WORLD_SURFACE_WG);
                sample=new CityTerrainSurvey.Heights(floor,surface);
            }
            samples.put(key,sample);return sample;
        } finally { elapsedNanos += System.nanoTime() - started; }
    }
    @Override public void prefetch(java.util.List<com.huntersandgates.transport.RoadNetworkPlan.Point> coordinates){
        if(Thread.currentThread()!=owner)throw new IllegalStateException("Road terrain sampler changed thread");
        if(nativeSource==null||!nativeSource.supportsParallelPairs())return;
        var missing=coordinates.stream().distinct().filter(p->!samples.containsKey(key(p.x(),p.z()))).toList();
        if(samples.size()+missing.size()>RoadConstructionPlan.MAX_TERRAIN_SAMPLES)throw new IllegalStateException("Road terrain budget exceeded");
        if(missing.isEmpty())return;
        long started=System.nanoTime();
        try{
            var inputs=missing.stream().map(at->new CityTerrainSurvey.Point(at.x(),at.z())).toList();
            com.huntersandgates.worldgen.provider.NativeTerrainPairPreparation.prepare(nativeSource,inputs,RoadConstructionPlan.MAX_TERRAIN_SAMPLES,measured->{
                samples.put(key(measured.at().x(),measured.at().z()),measured.heights());
                calls+=nativeSource.baseHeightCallsPerPair();columnCalls+=nativeSource.nativeColumnCallsPerPair();
            },"hg-native-road-input");
        }finally{elapsedNanos+=System.nanoTime()-started;}
    }
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private int firstFree(int x,int z,Heightmap.Types type){return nativeSource==null?generator.getBaseHeight(x,z,type,heights,random):nativeSource.firstFreeY(x,z,type);}
    public int sampledCoordinates() { return samples.size(); }
    public long baseHeightCalls() { return calls; }
    public long nativeColumnCalls() { return columnCalls; }
    public long elapsedNanos() { return elapsedNanos; }
}

package com.huntersandgates.transport.roads;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RoadTerrainPairTest {
    @Test void nativeRoadSurveyUsesOneOriginalPairAndRetainsItsCoordinateCache(){
        var pairs=new AtomicInteger();var source=new HeightSource(){
            public int firstFreeY(int x,int z,Heightmap.Types type){throw new AssertionError("Duplicated native individual height read");}
            public CityTerrainSurvey.Heights pair(int x,int z){pairs.incrementAndGet();return new CityTerrainSurvey.Heights(70,75);}
            public int baseHeightCallsPerPair(){return 0;}public int nativeColumnCallsPerPair(){return 1;}
        };
        var sampler=new RoadTerrainSampler(source);var first=sampler.sample(17,-33);
        assertEquals(new CityTerrainSurvey.Heights(70,75),first);assertSame(first,sampler.sample(17,-33));
        assertEquals(1,pairs.get());assertEquals(1,sampler.sampledCoordinates());assertEquals(0,sampler.baseHeightCalls());assertEquals(1,sampler.nativeColumnCalls());
        sampler.sample(18,-33);assertEquals(2,pairs.get());assertEquals(2,sampler.nativeColumnCalls());
    }
    @Test void aRoadSamplerCannotMoveItsNativeInputOntoAnotherThread()throws InterruptedException{
        var pairs=new AtomicInteger();var sampler=new RoadTerrainSampler(new HeightSource(){
            public int firstFreeY(int x,int z,Heightmap.Types type){throw new AssertionError();}
            public CityTerrainSurvey.Heights pair(int x,int z){pairs.incrementAndGet();return new CityTerrainSurvey.Heights(70,70);}
        });
        var failure=new AtomicReference<Throwable>();var other=new Thread(()->{try{sampler.sample(0,0);}catch(Throwable error){failure.set(error);}});other.start();other.join();
        assertInstanceOf(IllegalStateException.class,failure.get());assertEquals(0,pairs.get());assertEquals(0,sampler.sampledCoordinates());
    }
    @Test void reviewedDetachedPairsArePreparedWithTwoWorkersAndPublishedThroughTheOwnerCache(){
        var owner=Thread.currentThread();var threads=java.util.concurrent.ConcurrentHashMap.<Thread>newKeySet();
        var entered=new java.util.concurrent.CountDownLatch(2);var count=new AtomicInteger();
        var sampler=RoadTerrainSampler.fromGenerationInputs(new HeightSource(){
            public int firstFreeY(int x,int z,Heightmap.Types type){throw new AssertionError("No replacement height source");}
            public boolean supportsParallelPairs(){return true;}
            public CityTerrainSurvey.Heights pair(int x,int z){
                threads.add(Thread.currentThread());count.incrementAndGet();entered.countDown();
                try{if(!entered.await(5,java.util.concurrent.TimeUnit.SECONDS))throw new AssertionError("Native preparation did not use its two bounded workers");}
                catch(InterruptedException error){Thread.currentThread().interrupt();throw new AssertionError(error);}
                return new CityTerrainSurvey.Heights(70+x,75+z);
            }
            public int baseHeightCallsPerPair(){return 0;}public int nativeColumnCallsPerPair(){return 1;}
        });
        var a=new com.huntersandgates.transport.RoadNetworkPlan.Point(1,1);var b=new com.huntersandgates.transport.RoadNetworkPlan.Point(2,1);
        sampler.prefetch(java.util.List.of(a,b,a));
        assertEquals(new CityTerrainSurvey.Heights(71,76),sampler.sample(1,1));assertEquals(new CityTerrainSurvey.Heights(72,76),sampler.sample(2,1));
        assertEquals(2,count.get());assertEquals(2,sampler.sampledCoordinates());assertEquals(2,sampler.nativeColumnCalls());
        assertEquals(2,threads.size());assertFalse(threads.contains(owner));
    }
    @Test void failedOriginalNativePreparationCannotFallBackToFabricatedRoadHeights(){
        var sampler=RoadTerrainSampler.fromGenerationInputs(new HeightSource(){
            public int firstFreeY(int x,int z,Heightmap.Types type){throw new AssertionError("Forbidden fallback");}
            public boolean supportsParallelPairs(){return true;}
            public CityTerrainSurvey.Heights pair(int x,int z){throw new IllegalArgumentException("original native failure");}
        });
        var error=assertThrows(IllegalArgumentException.class,()->sampler.prefetch(java.util.List.of(new com.huntersandgates.transport.RoadNetworkPlan.Point(1,1))));
        assertEquals("original native failure",error.getMessage());assertEquals(0,sampler.sampledCoordinates());
    }
}

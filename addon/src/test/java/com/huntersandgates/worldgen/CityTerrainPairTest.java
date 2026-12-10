package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CityTerrainPairTest {
    private static final class Original implements HeightSource {
        final boolean parallel;final int threshold;final Thread owner=Thread.currentThread();
        final ConcurrentMap<CityTerrainSurvey.Point,AtomicInteger> calls=new ConcurrentHashMap<>();
        final java.util.Set<Thread> threads=ConcurrentHashMap.newKeySet();
        final CountDownLatch entered=new CountDownLatch(2);final AtomicInteger active=new AtomicInteger(),peak=new AtomicInteger();
        Original(boolean parallel,int threshold){this.parallel=parallel;this.threshold=threshold;}
        public int firstFreeY(int x,int z,net.minecraft.world.level.levelgen.Heightmap.Types type){throw new AssertionError("Duplicate native individual height query");}
        public CityTerrainSurvey.Heights pair(int x,int z){
            threads.add(Thread.currentThread());calls.computeIfAbsent(new CityTerrainSurvey.Point(x,z),key->new AtomicInteger()).incrementAndGet();
            int current=active.incrementAndGet();peak.accumulateAndGet(current,Math::max);
            try{
                if(parallel){entered.countDown();try{if(!entered.await(5,TimeUnit.SECONDS))throw new AssertionError("Expected concurrent detached native inputs");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}}
                int y=x<threshold?10:72;return new CityTerrainSurvey.Heights(y,y);
            }finally{active.decrementAndGet();}
        }
        public boolean supportsParallelPairs(){return parallel;}
        public int baseHeightCallsPerPair(){return 0;}
        public int nativeColumnCallsPerPair(){return 1;}
    }
    @Test void parallelPreparationRetainsEveryAdaptiveDecisionCoordinateAndOwnerCache(){
        var countries=CountryModel.generate(19,new CountryConfig(1,4096,0));
        int boundary=countries.getFirst().cities().getFirst().x();
        var serial=new Original(false,boundary);var parallel=new Original(true,boundary);
        var a=CityTerrainSampler.fromGenerationInputs(serial);var b=CityTerrainSampler.fromGenerationInputs(parallel);
        var expected=CityTerrainSurvey.survey(19,countries,a);var actual=CityTerrainSurvey.survey(19,countries,b);
        assertEquals(expected.fingerprint(),actual.fingerprint());assertEquals(expected.decisions(),actual.decisions());
        assertEquals(CityTerrainSurvey.Outcome.RELOCATED,actual.decisions().getFirst().outcome());
        assertEquals(serial.calls.keySet(),parallel.calls.keySet());assertTrue(parallel.calls.values().stream().allMatch(c->c.get()==1));
        assertEquals(a.diagnostics().sampleRequests(),b.diagnostics().sampleRequests());
        assertEquals(a.diagnostics().sampledCoordinates(),b.diagnostics().sampledCoordinates());
        assertEquals(parallel.calls.size(),b.diagnostics().nativeColumnCalls());assertEquals(0,b.diagnostics().baseHeightCalls());
        assertFalse(parallel.threads.contains(parallel.owner));assertTrue(parallel.threads.size()>=2);assertEquals(2,parallel.peak.get());
        assertEquals(java.util.Set.of(serial.owner),serial.threads);
    }
    @Test void defaultSourceRemainsOnItsOwnerAndPrefetchDoesNotGrantParallelAccess(){
        var calls=new AtomicInteger();var owner=Thread.currentThread();
        var sampler=CityTerrainSampler.fromGenerationInputs(new HeightSource(){
            public int firstFreeY(int x,int z,net.minecraft.world.level.levelgen.Heightmap.Types type){assertSame(owner,Thread.currentThread());calls.incrementAndGet();return 72;}
        });
        sampler.prefetch(List.of(new CityTerrainSurvey.Point(0,0)));assertEquals(0,calls.get());
        assertEquals(new CityTerrainSurvey.Heights(72,72),sampler.sample(0,0));assertEquals(2,calls.get());
        assertEquals(2,sampler.diagnostics().baseHeightCalls());assertEquals(0,sampler.diagnostics().nativeColumnCalls());
    }
    @Test void nativePreparationFailureCannotInventHeightsOrPublishFromWorkers(){
        var failure=new IllegalArgumentException("original data failure");
        var sampler=CityTerrainSampler.fromGenerationInputs(new HeightSource(){
            public int firstFreeY(int x,int z,net.minecraft.world.level.levelgen.Heightmap.Types type){throw new AssertionError("Forbidden fallback");}
            public boolean supportsParallelPairs(){return true;}
            public CityTerrainSurvey.Heights pair(int x,int z){throw failure;}
        });
        assertSame(failure,assertThrows(IllegalArgumentException.class,()->sampler.prefetch(List.of(new CityTerrainSurvey.Point(1,1),new CityTerrainSurvey.Point(2,2)))));
        assertEquals(0,sampler.diagnostics().sampledCoordinates());
    }
    @Test void aNativeSamplerStillCannotBeMovedToAnotherThread()throws InterruptedException{
        var source=new Original(true,0);var sampler=CityTerrainSampler.fromGenerationInputs(source);var failure=new AtomicReference<Throwable>();
        var thread=new Thread(()->{try{sampler.prefetch(List.of(new CityTerrainSurvey.Point(0,0)));}catch(Throwable error){failure.set(error);}});
        thread.start();thread.join();assertInstanceOf(IllegalStateException.class,failure.get());assertTrue(source.calls.isEmpty());
    }
}

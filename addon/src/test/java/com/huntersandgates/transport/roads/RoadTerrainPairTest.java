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
}

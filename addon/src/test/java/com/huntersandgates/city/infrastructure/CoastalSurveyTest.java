package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CoastalSurveyTest {
    @Test void permittedLargeCapitalCanSampleWaterBeyondItsProtectedFootprint() {
        Country country=new Country(0,"Coastal capital","Republic","Hunters",new Bounds(-8192,-8192,8192,8192),
                List.of(new City(0,"Capital",0,0,1024,true)),Policy.defaults());
        var countries=List.of(country);
        var terrain=CityTerrainSurvey.survey(17,countries,(x,z)->new CityTerrainSurvey.Heights(80,80));
        var cities=CitySitePlan.of(17,terrain.countries());
        var roads=RoadNetworkPlan.create(17,terrain.countries(),cities,terrain);
        AtomicInteger samples=new AtomicInteger();
        var coasts=CoastalSurvey.survey(terrain.countries(),cities,terrain,roads,(x,z)->{
            samples.incrementAndGet();
            return z<=-1100?new CityTerrainSurvey.Heights(58,64):new CityTerrainSurvey.Heights(80,80);
        });
        assertEquals(1,coasts.size(),"A permitted 1024-block capital must be able to survey its actual neighboring coast");
        assertTrue(samples.get()>=9&&samples.get()<=CoastalSurvey.MAX_SAMPLES_PER_CITY);
        var coast=coasts.getFirst();
        assertTrue(coast.footprint().maxZ()<-1024-16,"Keep the protected city and its clearance ring intact");
        assertEquals(64,coast.waterY());
        assertTrue(coast.samples().stream().allMatch(s->s.surfaceHeight()-s.oceanFloorHeight()>=4));
    }
    private record Fixture(List<Country> countries,CitySitePlan cities,CityTerrainSurvey.Result terrain,RoadNetworkPlan roads){}
    private record Observation(List<CoastalSurvey.Site> coasts,int calls){}
    private Fixture fixture(int x,int z,int radius,Bounds bounds){
        var countries=List.of(new Country(0,"Coastal capital","Republic","Hunters",bounds,
                List.of(new City(0,"Capital",x,z,radius,true)),Policy.defaults()));
        var terrain=CityTerrainSurvey.survey(17,countries,(a,b)->new CityTerrainSurvey.Heights(80,80));
        var cities=CitySitePlan.of(17,terrain.countries());
        return new Fixture(terrain.countries(),cities,terrain,RoadNetworkPlan.create(17,terrain.countries(),cities,terrain));
    }
    private Observation observe(Fixture f,CityTerrainSurvey.Sampler sampler){
        AtomicInteger calls=new AtomicInteger();
        var coasts=CoastalSurvey.survey(f.countries(),f.cities(),f.terrain(),f.roads(),(x,z)->{calls.incrementAndGet();return sampler.sample(x,z);});
        assertTrue(calls.get()<=CoastalSurvey.MAX_SAMPLES_PER_CITY,"Retain the original native sampling budget");
        return new Observation(coasts,calls.get());
    }
    @Test void previouslyReachableSmallCityRetainsItsOriginalCandidateAndNineSamples(){
        var f=fixture(0,0,96,new Bounds(-8192,-8192,8192,8192));
        var observed=observe(f,(x,z)->new CityTerrainSurvey.Heights(58,64));
        assertEquals(1,observed.coasts().size());assertEquals(9,observed.calls());
        assertEquals(new InfrastructurePlan.Footprint(-32,-208,31,-177),observed.coasts().getFirst().footprint());
    }
    @Test void everyTrappedSupportedCapitalSizeCanReachAnExternalCoastWithoutSpendingMoreSamples(){
        for(int radius:new int[]{448,512,1024,2048}){
            var f=fixture(0,0,radius,new Bounds(-8192,-8192,8192,8192));
            var observed=observe(f,(x,z)->z<=-radius-75?new CityTerrainSurvey.Heights(58,64):new CityTerrainSurvey.Heights(80,80));
            assertEquals(1,observed.coasts().size(),"Allowed radius "+radius);
            var coast=observed.coasts().getFirst();assertTrue(coast.footprint().maxZ()<-radius-16);
            assertEquals(64,coast.footprint().width());assertEquals(32,coast.footprint().depth());
            assertEquals(9,coast.samples().size());
        }
    }
    @Test void neighboringNationIsNeverSampledOrAdmittedToMakeRoomForAHarbor(){
        var f=fixture(0,0,1024,new Bounds(-1100,-1100,1100,1100));
        var observed=observe(f,(x,z)->{fail("Outside national bounds must be denied before sampling");return null;});
        assertTrue(observed.coasts().isEmpty());assertEquals(0,observed.calls());
    }
    @Test void shallowAndUnevenWaterRemainDeniedWithinTheOriginalBudget(){
        var f=fixture(0,0,1024,new Bounds(-8192,-8192,8192,8192));
        var shallow=observe(f,(x,z)->new CityTerrainSurvey.Heights(61,64));
        assertTrue(shallow.coasts().isEmpty());assertTrue(shallow.calls()>0);
        var uneven=observe(f,(x,z)->new CityTerrainSurvey.Heights(58,((x&15)==15&&(z&15)==15)?64:65));
        assertTrue(uneven.coasts().isEmpty());assertTrue(uneven.calls()>0);
    }
    @Test void negativeWorldCoordinatesKeepExactFootprintAndCountryOwnership(){
        int center=-1890000;var f=fixture(center,center,1024,new Bounds(-1900000,-1900000,-1880000,-1880000));
        var observed=observe(f,(x,z)->z<=center-1100?new CityTerrainSurvey.Heights(58,64):new CityTerrainSurvey.Heights(80,80));
        assertEquals(1,observed.coasts().size());var coast=observed.coasts().getFirst();
        assertEquals(0,coast.city().countryId());assertEquals(0,coast.city().cityId());
        assertTrue(coast.footprint().maxZ()<center-1024-16);
        assertTrue(f.countries().getFirst().bounds().contains(coast.footprint().minX()-16,coast.footprint().minZ()-16));
        assertTrue(f.countries().getFirst().bounds().contains(coast.footprint().maxX()+16,coast.footprint().maxZ()+16));
    }
    @Test void nativeSamplerFailurePropagatesInsteadOfInventingAnAdmittedPort(){
        var f=fixture(0,0,1024,new Bounds(-8192,-8192,8192,8192));
        assertThrows(IllegalStateException.class,()->observe(f,(x,z)->{throw new IllegalStateException("Original native terrain unavailable");}));
    }

    @Test void worldCoordinateCutoffsAreRefusedBeforeConstructingOrSamplingTheFootprint(){
        for(int sign:new int[]{1,-1}){
            int center=sign*1998900;
            Bounds bounds=sign>0?new Bounds(1990000,-8192,2000000,8192):new Bounds(-2000000,-8192,-1990000,8192);
            var f=fixture(center,0,1024,bounds);
            var observed=assertDoesNotThrow(()->observe(f,(x,z)->{
                assertTrue(bounds.contains(x,z),"Native sampler may never be queried outside the existing country/world boundary");
                return new CityTerrainSurvey.Heights(80,80);
            }));
            assertTrue(observed.coasts().isEmpty());assertTrue(observed.calls()>0);
        }
    }

}

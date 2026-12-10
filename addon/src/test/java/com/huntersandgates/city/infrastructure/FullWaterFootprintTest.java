package com.huntersandgates.city.infrastructure;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.city.infrastructure.FullWaterFootprint.*;

class FullWaterFootprintTest {
    private static final InfrastructurePlan.Footprint HARBOR=new InfrastructurePlan.Footprint(0,0,63,31);
    private static final Columns WATER=(x,z)->y->y>=64?Cell.AIR:y>=56?Cell.WATER:Cell.BLOCKED;
    @Test void completeHarborChecksEveryColumnExactlyOnce(){
        var calls=new AtomicInteger();var proof=FullWaterFootprint.inspect(HARBOR,64,4,-64,320,(x,z)->{calls.incrementAndGet();return WATER.at(x,z);}).orElseThrow();
        assertEquals(2048,calls.get());assertEquals(2048,proof.columns());assertTrue(proof.matches(HARBOR,64,4));
    }
    @Test void isolatedShallowPatchBetweenTheOldNineSamplesIsRejected(){
        assertTrue(FullWaterFootprint.inspect(HARBOR,64,4,-64,320,WATER).isPresent());
        assertTrue(FullWaterFootprint.inspect(HARBOR,64,4,-64,320,(x,z)->y->x==7&&z==9&&y==60?Cell.BLOCKED:WATER.at(x,z).at(y)).isEmpty());
    }
    @Test void iceSnowAndWaterloggedObstructionsCannotPassFluidOnlyAdmission(){
        for(Cell obstruction:new Cell[]{Cell.FROZEN,Cell.BLOCKED}){
            assertTrue(FullWaterFootprint.inspect(HARBOR,64,4,-64,320,(x,z)->y->x==7&&z==9&&y==63?obstruction:WATER.at(x,z).at(y)).isEmpty());
            assertTrue(FullWaterFootprint.inspect(HARBOR,64,4,-64,320,(x,z)->y->x==7&&z==9&&y==64?obstruction:WATER.at(x,z).at(y)).isEmpty());
        }
    }
    @Test void fullLandingReservationIncludesItsPreviouslyUnsampledInterior(){
        var island=new InfrastructurePlan.Footprint(0,0,63,63);
        assertEquals(4096,FullWaterFootprint.inspect(island,64,5,-64,320,WATER).orElseThrow().columns());
        assertTrue(FullWaterFootprint.inspect(island,64,5,-64,320,(x,z)->y->x==41&&z==17&&y==59?Cell.BLOCKED:WATER.at(x,z).at(y)).isEmpty());
    }
    @Test void originalColumnFailurePropagatesAndBoundsAreNotFabricatedAsAir(){
        assertThrows(IllegalStateException.class,()->FullWaterFootprint.inspect(HARBOR,64,4,-64,320,(x,z)->{throw new IllegalStateException("native unavailable");}));
        assertTrue(FullWaterFootprint.inspect(HARBOR,64,4,61,320,WATER).isEmpty());
        assertTrue(FullWaterFootprint.inspect(HARBOR,64,4,-64,70,WATER).isEmpty());
    }
    @Test void replayHashBindsExactFootprintAndVesselEnvelope(){
        var proof=FullWaterFootprint.inspect(HARBOR,64,4,-64,320,WATER).orElseThrow();
        assertEquals(proof,FullWaterFootprint.inspect(HARBOR,64,4,-64,320,WATER).orElseThrow());
        var shifted=new InfrastructurePlan.Footprint(1,0,64,31);
        assertNotEquals(proof.sha256(),FullWaterFootprint.inspect(shifted,64,4,-64,320,WATER).orElseThrow().sha256());
        assertFalse(proof.matches(HARBOR,64,5));
    }
    @Test void savedReplayRejectsAnAlteredInteriorAndNeverInventsMissingEvidence(){
        var original=new Source(WATER,-64,320);var proof=original.inspect(HARBOR,64,4).orElseThrow();
        assertDoesNotThrow(()->original.requireReplay(HARBOR,64,4,proof));
        var changed=new Source((x,z)->y->x==7&&z==9&&y==60?Cell.BLOCKED:WATER.at(x,z).at(y),-64,320);
        assertThrows(IllegalStateException.class,()->changed.requireReplay(HARBOR,64,4,proof));
        assertThrows(IllegalStateException.class,()->original.requireReplay(HARBOR,64,4,null));
    }
    @Test void originalCoastalSearchCannotAdmitAnObstructionHiddenBetweenItsNinePoints(){
        var country=new com.huntersandgates.country.CountryModel.Country(0,"Coast","Council","Hunters",
                new com.huntersandgates.country.CountryModel.Bounds(-8192,-8192,8192,8192),
                java.util.List.of(new com.huntersandgates.country.CountryModel.City(0,"Capital",0,0,96,true)),com.huntersandgates.country.CountryModel.Policy.defaults());
        var terrain=com.huntersandgates.worldgen.CityTerrainSurvey.survey(17,java.util.List.of(country),(x,z)->new com.huntersandgates.worldgen.CityTerrainSurvey.Heights(80,80));
        var cities=com.huntersandgates.worldgen.CitySitePlan.of(17,terrain.countries());
        var roads=com.huntersandgates.transport.RoadNetworkPlan.create(17,terrain.countries(),cities,terrain);
        com.huntersandgates.worldgen.CityTerrainSurvey.Sampler wet=(x,z)->new com.huntersandgates.worldgen.CityTerrainSurvey.Heights(56,64);
        var old=CoastalSurvey.survey(terrain.countries(),cities,terrain,roads,wet);
        assertEquals(1,old.size());var calls=new AtomicInteger();
        var full=new Source((x,z)->{calls.incrementAndGet();return y->Math.floorMod(x,16)==7&&Math.floorMod(z,16)==9&&y==60?Cell.BLOCKED:WATER.at(x,z).at(y);},-64,320);
        assertTrue(CoastalSurvey.survey(terrain.countries(),cities,terrain,roads,wet,full).isEmpty());
        assertTrue(calls.get()>0&&calls.get()<=3*2048,"Keep the new complete-attempt budget explicit");
        var legacy=old.getFirst();
        assertEquals("Site[city="+legacy.city()+", footprint="+legacy.footprint()+", waterY="+legacy.waterY()+", samples="+legacy.samples()+"]",legacy.toString(),"Do not change legacy plan fingerprint input");
        var admitted=CoastalSurvey.survey(terrain.countries(),cities,terrain,roads,wet,new Source(WATER,-64,320)).getFirst();
        assertNotNull(admitted.fullWater());assertEquals(2048,admitted.fullWater().columns());
        assertEquals(legacy.footprint(),admitted.footprint());assertNotEquals(legacy.toString(),admitted.toString());
    }

}

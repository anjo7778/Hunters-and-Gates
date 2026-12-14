package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryGeography;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Controlled terrain only. The native run must separately prove real water and safe access. */
class NationalHarborTest {
    @Test void shallowOriginalFootprintsCannotAdmitButDeeperSameCoastCan() {
        var projection=new CountryGeography.Projection("mercator",30);
        var config=new CountryConfig(1,4096,4,(int)projection.x(127),(int)projection.z(37.5)).forNativeConstruction(true);
        var owners=CountryGeography.generate(9,config,projection);
        var terrain=CityTerrainSurvey.survey(9,owners,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(9,terrain.countries());
        var roads=RoadNetworkPlan.create(9,terrain.countries(),cities,terrain);
        var regional=cities.sites().getLast();
        var near=CoastalSurvey.candidates(regional,true);
        assertEquals(24,near.size());
        int shore=regional.maxChunkX()*16+15;
        for (var mode:List.of("shallow","frozen","obstructed","deep")) {
            var calls=new AtomicInteger();
            var full=new AtomicInteger();
            var checked=new HashSet<Long>();
            var water=new FullWaterFootprint.Source((x,z)->{
                int index=full.incrementAndGet();
                checked.add(((long)x<<32)|(z&0xffffffffL));
                return y -> {
                    if (index%2048==0 && mode.equals("frozen") && y==61) return FullWaterFootprint.Cell.FROZEN;
                    if (index%2048==0 && mode.equals("obstructed") && y==71) return FullWaterFootprint.Cell.BLOCKED;
                    return y<65 ? FullWaterFootprint.Cell.WATER : FullWaterFootprint.Cell.AIR;
                };
            },-64,320);
            var result=CoastalSurvey.survey(terrain.countries(),cities,terrain,roads,(x,z)->{
                calls.incrementAndGet();
                return new CityTerrainSurvey.Heights(!mode.equals("shallow") && x>shore+500 ? 61:62,65);
            },water);
            assertTrue(calls.get()>0 && calls.get()<=CoastalSurvey.MAX_SAMPLES_PER_CITY);
            if(mode.equals("shallow")) assertEquals(0,full.get());
            else assertTrue(full.get()>=2048 && full.get()<=3*2048);
            if(!mode.equals("deep")) { assertTrue(result.isEmpty()); continue; }
            assertEquals(1,result.size());
            var harbor=result.getFirst();
            assertFalse(near.contains(harbor.footprint()));
            assertTrue(GeographicCoastAdmission.allows(owners.getFirst(),regional,harbor.footprint()));
            assertEquals(2048,checked.size());
            assertTrue(harbor.fullWater().matches(harbor.footprint(),65,4));
        }
    }
}

package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.worldgen.*;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

/** Actual pure planner budgets; this does not certify native frame rate or
 * claim that reservations have been constructed or populated. */
final class MunicipalDistributionScaleTest {
    @ParameterizedTest
    @CsvSource({"8,4096,3", "32,65536,8"})
    void completeSupportedSelectionsRetainBoundedOriginalConduitAuthority(int count,int size,int regional){
        long began=System.nanoTime(),seed=223;
        var countries=new CountryState(seed,new CountryConfig(count,size,regional,0,0,CountryConfig.SettlementLayout.LARGE_CITIES));
        var terrain=CityTerrainSurvey.survey(seed,countries.countries(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var graph=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var infrastructure=InfrastructurePlan.createPerimeter(seed,terrain.countries(),cities,terrain,graph,List.of(),true,true,true).withCountryMunicipalDistribution();
        assertFalse(infrastructure.powerFacilities().isEmpty(),"A scale check must actually enroll municipal sources and consumers");
        var access=RoadAccessPlanner.create(graph,List.of(),infrastructure,terrain.countries(),terrain);
        var roads=RoadConstructionPlan.create(graph,cities,terrain,access,List.of(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        var network=new MunicipalConduitCountryNetwork(infrastructure,roads,graph,cities);assertEquals(0,network.cachedCountries());
        long fragments=0,cells=0;var identities=new java.util.HashSet<Integer>();
        for(int country:network.countries()){
            var entry=network.country(country);var layout=entry.layout();assertFalse(layout.fragments().isEmpty());
            assertEquals(infrastructure.fingerprint(),layout.infrastructure());assertTrue(layout.fragments().size()<=MunicipalConduitNetworkLayout.MAX_FRAGMENTS);
            for(var fragment:layout.fragments()){assertTrue(identities.add(entry.globalId(fragment)));assertTrue(fragment.cells().size()<=2048);cells+=fragment.cells().size();}
            fragments+=layout.fragments().size();assertTrue(network.cachedCountries()<=MunicipalConduitCountryNetwork.MAX_CACHED_COUNTRIES);
        }
        assertEquals(fragments,identities.size());assertTrue(identities.stream().anyMatch(id->id>=65536));
        System.out.println("MUNICIPAL_SCALE countries="+count+" regional="+regional+" facilities="+infrastructure.facilities().size()+" fragments="+fragments+" cells="+cells+" cached_countries="+network.cachedCountries()+" elapsed_ms="+((System.nanoTime()-began)/1_000_000));
    }
}

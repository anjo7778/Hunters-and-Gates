package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.worldgen.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Measures independent country partitions of the exact original maximum
 * reservations. This does not qualify a global or native partitioned runtime. */
final class MunicipalDistributionPartitionProbeTest {
    @Test void measureOriginalMaximumSelectionByDisjointCountryAuthority() throws Exception {
        long seed=223;var countries=new CountryState(seed,new CountryConfig(32,65536,8,0,0,CountryConfig.SettlementLayout.LARGE_CITIES));
        var terrain=CityTerrainSurvey.survey(seed,countries.countries(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var graph=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var infrastructure=InfrastructurePlan.createPerimeter(seed,terrain.countries(),cities,terrain,graph,List.of(),true,true,true).withMunicipalDistribution();
        var access=RoadAccessPlanner.create(graph,List.of(),infrastructure,terrain.countries(),terrain);
        var roads=RoadConstructionPlan.create(graph,cities,terrain,access,List.of(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        var network=new MunicipalConduitCountryNetwork(infrastructure,roads,graph,cities);
        assertEquals(0,network.cachedCountries(),"World selection alone materializes no country layout");
        assertEquals(32,network.countries().size());var ids=new java.util.HashSet<Integer>();String first="";
        long fragments=0,cells=0;int largest=0;
        for(int country=0;country<32;country++){
            final int id=country;long began=System.nanoTime();
            var original=infrastructure.facilities().stream().filter(f->f.countryId()==id).toList();
            assertFalse(original.isEmpty());
            var entry=network.country(id);var layout=entry.layout();
            if(id==0)first=layout.fingerprint();
            assertTrue(network.cachedCountries()<=MunicipalConduitCountryNetwork.MAX_CACHED_COUNTRIES);
            for(var fragment:layout.fragments())assertTrue(ids.add(entry.globalId(fragment)),"Sparse country observation IDs never collide");
            assertEquals(infrastructure.fingerprint(),layout.infrastructure(),"A country partition retains the actual global native construction authority");
            int count=layout.fragments().size();long physical=layout.fragments().stream().mapToLong(f->f.cells().size()).sum();
            assertTrue(count>0&&count<=MunicipalConduitNetworkLayout.MAX_FRAGMENTS);
            fragments+=count;cells+=physical;largest=Math.max(largest,count);
            System.out.println("MUNICIPAL_COUNTRY_PROBE country="+id+" fragments="+count+" cells="+physical+" elapsed_ms="+((System.nanoTime()-began)/1_000_000));
        }
        assertEquals(first,network.country(0).layout().fingerprint(),"Eviction and exact-plan rederivation preserve the same local identity");
        assertEquals(fragments,ids.size());assertTrue(ids.stream().allMatch(i->i>=0&&i<MunicipalConduitCountryNetwork.ID_SLOTS));
        System.out.println("MUNICIPAL_COUNTRY_PROBE_TOTAL countries=32 fragments="+fragments+" cells="+cells+" largest_country="+largest+" scope=DISJOINT_PURE_PARTITIONS_ONLY");
    }
}

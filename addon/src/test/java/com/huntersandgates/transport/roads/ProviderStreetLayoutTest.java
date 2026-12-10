package com.huntersandgates.transport.roads;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProviderStreetLayoutTest {
    private static final long SEED=817;
    private static final String POLICY="huntersgates:country-aligned-cityworld/v2/native-7.3.1+hg.civilization.2/infrastructure";
    private static CityTerrainSurvey.Result survey(){return CityTerrainSurvey.survey(SEED,CountryModel.generate(SEED,new CountryConfig(4,4096,2)),(x,z)->new CityTerrainSurvey.Heights(72,72));}
    @Test void negativeCityCoordinatesKeepConnectedRequestedAnchorsInsideTheirApprovedFootprints(){
        var terrain=survey();var plan=CitySitePlan.of(SEED,terrain.countries());var anchors=ProviderStreetLayout.anchors(plan,terrain);
        assertEquals(plan.siteCount(),anchors.size());assertTrue(plan.sites().stream().anyMatch(s->s.centerX()<0&&s.centerZ()<0));
        for(var site:plan.sites()){
            var a=anchors.get(new RoadNetworkPlan.SiteKey(site.countryId(),site.cityId()));
            assertEquals(2,Math.floorMod(Math.floorDiv(a.junction().point().x(),16),5));assertEquals(2,Math.floorMod(Math.floorDiv(a.junction().point().z(),16),5));
            assertFalse(a.junction().nativeStreetCandidate());assertFalse(a.north().nativeStreetCandidate());
            assertEquals(a.junction().point().x(),a.north().point().x());assertEquals(a.junction().point().x(),a.south().point().x());
            assertEquals(a.junction().point().z(),a.east().point().z());assertEquals(a.junction().point().z(),a.west().point().z());
            assertEquals(site.minChunkZ()*16,a.north().point().z());assertEquals(site.maxChunkX()*16+15,a.east().point().x());
            assertEquals(site.maxChunkZ()*16+15,a.south().point().z());assertEquals(site.minChunkX()*16,a.west().point().x());
        }
    }
    @Test void existingConstructionOwnerBuildsAndConnectsEveryRequestedLocalStreet(){
        var terrain=survey();var cities=CitySitePlan.of(SEED,terrain.countries());
        var graph=RoadNetworkPlan.create(SEED,terrain.countries(),cities,terrain,ProviderStreetLayout.anchors(cities,terrain));
        var local=ProviderStreetLayout.streets(cities,terrain);assertFalse(local.isEmpty());
        var physical=RoadConstructionPlan.create(graph,cities,terrain,java.util.List.of(),local,(x,z)->new CityTerrainSurvey.Heights(72,72));
        for(var street:local)assertTrue(physical.coversCenterline(street.first(),street.second()),"Original construction graph must conserve the entire requested street");
        for(var anchors:graph.snapshot().anchors()){
            var at=anchors.anchors().junction().point();assertTrue(physical.surface(at.x(),at.z()).isPresent());
        }
    }
    @Test void unsupportedSitesHaveNoAuthoredStreetOrNativeCompletionClaim(){
        var terrain=survey();var rejected=CityTerrainSurvey.unsupported(SEED,terrain.countries());var cities=CitySitePlan.of(SEED,rejected.countries());
        assertTrue(ProviderStreetLayout.anchors(cities,rejected).isEmpty());assertTrue(ProviderStreetLayout.streets(cities,rejected).isEmpty());
        assertNotEquals(ProviderStreetLayout.fingerprint(POLICY,cities,terrain),ProviderStreetLayout.fingerprint(POLICY,cities,rejected));
    }
    @Test void anotherSeedOrInvalidPolicyCannotReuseTheSavedStreetBinding(){
        var terrain=survey();var cities=CitySitePlan.of(SEED,terrain.countries());var wrong=CitySitePlan.of(SEED+1,terrain.countries());
        assertThrows(IllegalArgumentException.class,()->ProviderStreetLayout.anchors(wrong,terrain));
        assertThrows(IllegalArgumentException.class,()->ProviderStreetLayout.streets(wrong,terrain));
        assertThrows(IllegalArgumentException.class,()->ProviderStreetLayout.fingerprint(null,cities,terrain));
        assertNotEquals(ProviderStreetLayout.fingerprint(POLICY,cities,terrain),ProviderStreetLayout.fingerprint(POLICY+"/changed",cities,terrain));
    }
}

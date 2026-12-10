package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.ProviderStreetLayout;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlannedCityStreetProviderTest {
    private static final long SEED=817;
    private static CityTerrainSurvey.Result survey(int height){return CityTerrainSurvey.survey(SEED,CountryModel.generate(SEED,new CountryConfig(4,4096,2)),(x,z)->new CityTerrainSurvey.Heights(height,height));}
    @Test void acceptedStreetSpiRetainsTheOriginalFrozenPolicyWithoutClaimingObservedNativeStreets(){
        var terrain=survey(72);var cities=CitySitePlan.of(SEED,terrain.countries());
        var provider=new PlannedCityStreetProvider("huntersgates:original-native-policy",cities,terrain);
        var hints=provider.anchorHints(SEED,cities,terrain);hints.requirePolicy(provider.policyFingerprint());
        assertEquals(0,hints.samples());assertEquals(terrain.admittedSiteCount(),hints.anchors().size());
        assertTrue(hints.anchors().values().stream().noneMatch(value->value.junction().nativeStreetCandidate()));
        var roads=RoadNetworkPlan.create(SEED,terrain.countries(),cities,terrain,hints.anchors());
        assertEquals(ProviderStreetLayout.streets(cities,terrain),provider.localStreets(SEED,cities,terrain,roads));
        assertThrows(UnsupportedOperationException.class,()->hints.anchors().clear());
    }
    @Test void anotherSeedOrTerrainCheckpointCannotReuseAStreetPolicy(){
        var terrain=survey(72);var cities=CitySitePlan.of(SEED,terrain.countries());
        var provider=new PlannedCityStreetProvider("huntersgates:original-native-policy",cities,terrain);
        assertThrows(IllegalArgumentException.class,()->provider.anchorHints(SEED+1,cities,terrain));
        assertThrows(IllegalArgumentException.class,()->provider.anchorHints(SEED,cities,survey(80)));
        assertNotEquals(provider.policyFingerprint(),new PlannedCityStreetProvider("huntersgates:changed-native-policy",cities,terrain).policyFingerprint());
    }
}

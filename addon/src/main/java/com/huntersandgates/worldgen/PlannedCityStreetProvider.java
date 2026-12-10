package com.huntersandgates.worldgen;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.ProviderStreetLayout;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.util.List;
import java.util.Objects;

/** Immutable requested geometry through the accepted street SPI; no native
 * observation, alternate road owner, world mutation or readiness is published. */
final class PlannedCityStreetProvider implements CityStreetProvider {
    private final CitySitePlan cities;
    private final CityTerrainSurvey.Result terrain;
    private final String fingerprint;
    PlannedCityStreetProvider(String policy,CitySitePlan cities,CityTerrainSurvey.Result terrain){
        this.cities=Objects.requireNonNull(cities);this.terrain=Objects.requireNonNull(terrain);
        this.fingerprint=ProviderStreetLayout.fingerprint(policy,cities,terrain);
    }
    @Override public String id(){return "huntersgates:requested-native-city-streets";}
    @Override public String policyFingerprint(){return fingerprint;}
    private void requireOriginal(long seed,CitySitePlan supplied,CityTerrainSurvey.Result survey){
        if(seed!=terrain.seed()||supplied==null||survey==null
                ||!cities.fingerprint().equals(supplied.fingerprint())||!terrain.fingerprint().equals(survey.fingerprint()))
            throw new IllegalArgumentException("Requested streets require their original frozen city and terrain inputs");
    }
    @Override public AnchorHints anchorHints(long seed,CitySitePlan supplied,CityTerrainSurvey.Result survey){
        requireOriginal(seed,supplied,survey);
        return new AnchorHints(ProviderStreetLayout.anchors(cities,terrain),fingerprint,0);
    }
    @Override public List<RoadConstructionPlan.LocalStreet> localStreets(long seed,CitySitePlan supplied,CityTerrainSurvey.Result survey,RoadNetworkPlan roads){
        requireOriginal(seed,supplied,survey);Objects.requireNonNull(roads);
        return ProviderStreetLayout.streets(cities,terrain);
    }
}

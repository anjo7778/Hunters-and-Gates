package com.huntersandgates.worldgen.lostcities;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.LostCitiesStreetReservations;
import com.huntersandgates.transport.roads.RoadConstructionPlan.LocalStreet;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityStreetProvider;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import java.util.Objects;

/** Exact existing native algorithms; do not rehash or reinterpret saved policy fingerprints. */
public final class LostCitiesStreetProvider implements CityStreetProvider {
    private final String dimension;
    private final String profile;

    public LostCitiesStreetProvider(String dimension, String profile) {
        if (!LostCitiesIntegration.available())
            throw new IllegalStateException("Reviewed Lost Cities runtime is unavailable");
        this.dimension = Objects.requireNonNull(dimension);
        this.profile = Objects.requireNonNull(profile);
    }

    @Override public String id() { return LostCitiesRoadCandidates.POLICY; }

    @Override public String policyFingerprint() {
        return LostCitiesRoadCandidates.policyFingerprint(dimension, profile);
    }

    @Override public AnchorHints anchorHints(long seed, CitySitePlan cities, CityTerrainSurvey.Result terrain) {
        var hints = LostCitiesRoadCandidates.candidates(seed, dimension, profile, cities, terrain);
        return new AnchorHints(hints.anchors(), hints.nativeStreetFingerprint(), hints.samples());
    }

    @Override public List<LocalStreet> localStreets(long seed, CitySitePlan cities,
                                                   CityTerrainSurvey.Result terrain, RoadNetworkPlan roads) {
        return List.copyOf(LostCitiesStreetReservations.create(seed, dimension, profile, cities, terrain, roads));
    }
}

package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.LocalAnchors;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.RoadConstructionPlan.LocalStreet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityStreetProviderTest {
    private static final String POLICY = "a".repeat(64);

    @Test void providerHintsAreImmutableAndBoundToExactPolicy() {
        long seed = 9;
        var countries = CountryModel.generate(seed, new CountryConfig(1, 1024, 0));
        var cities = CitySitePlan.of(seed, countries);
        var road = RoadNetworkPlan.create(seed, countries, cities, null);
        var anchors = new LinkedHashMap<SiteKey, LocalAnchors>();
        var site = road.snapshot().anchors().getFirst();
        anchors.put(site.site(), site.anchors());
        var hints = new CityStreetProvider.AnchorHints(anchors, POLICY, 5);
        anchors.clear();
        assertEquals(1, hints.anchors().size());
        assertThrows(UnsupportedOperationException.class, () -> hints.anchors().clear());
        assertDoesNotThrow(() -> hints.requirePolicy(POLICY));
        assertThrows(IllegalStateException.class, () -> hints.requirePolicy("b".repeat(64)));
        assertThrows(IllegalArgumentException.class,
                () -> new CityStreetProvider.AnchorHints(Map.of(), POLICY, -1));
        assertThrows(IllegalArgumentException.class,
                () -> new CityStreetProvider.AnchorHints(Map.of(), POLICY, CityStreetProvider.MAX_ANCHOR_SAMPLES + 1));
        assertThrows(IllegalArgumentException.class,
                () -> new CityStreetProvider.AnchorHints(Map.of(), "not-a-digest", 0));
    }

    @Test void alternatePureProviderCanFeedRoadPlannerWithoutNativeClassesOrOperationalClaims() {
        long seed = 23;
        var countries = CountryModel.generate(seed, new CountryConfig(2, 4096, 1));
        var cities = CitySitePlan.of(seed, countries);
        var baseline = RoadNetworkPlan.create(seed, countries, cities, null);
        Map<SiteKey, LocalAnchors> hints = new LinkedHashMap<>();
        baseline.snapshot().anchors().forEach(a -> hints.put(a.site(), a.anchors()));
        CityStreetProvider provider = new CityStreetProvider() {
            @Override public String id() { return "fixture_only"; }
            @Override public String policyFingerprint() { return POLICY; }
            @Override public AnchorHints anchorHints(long ignored, CitySitePlan plan, CityTerrainSurvey.Result terrain) {
                assertEquals(cities.fingerprint(), plan.fingerprint());
                return new AnchorHints(hints, POLICY, 0);
            }
            @Override public List<LocalStreet> localStreets(long ignored, CitySitePlan plan,
                     CityTerrainSurvey.Result terrain, RoadNetworkPlan roads) { return List.of(); }
        };
        var proposed = provider.anchorHints(seed, cities, null);
        proposed.requirePolicy(provider.policyFingerprint());
        var graph = RoadNetworkPlan.create(seed, countries, cities, null, proposed.anchors());
        assertEquals(baseline.fingerprint(), graph.fingerprint());
        assertEquals(baseline.sites(), graph.sites());
        assertTrue(graph.plannedRoute(new SiteKey(0, 0), new SiteKey(1, 0)).isPresent());
        assertTrue(graph.operationalRoute(new SiteKey(0, 0), new SiteKey(1, 0)).isEmpty());
    }
}

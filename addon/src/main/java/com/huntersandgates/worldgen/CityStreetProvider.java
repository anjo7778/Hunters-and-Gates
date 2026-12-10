package com.huntersandgates.worldgen;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.LocalAnchors;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.RoadConstructionPlan.LocalStreet;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Provider-neutral planning contract (v1). The selected provider supplies
 * geometry hints, never construction completion, a traversable path, or
 * permission to schedule a paid journey. Existing country and road owners
 * remain authoritative. Implementations must not load chunks or mutate saves
 * while sampling these inputs; their fingerprint must bind exact policy.
 */
public interface CityStreetProvider {
    int CONTRACT_VERSION = 1;
    int MAX_ANCHOR_SAMPLES = 288 * 6 * 256;

    record AnchorHints(Map<SiteKey, LocalAnchors> anchors, String policyFingerprint, int samples) {
        public AnchorHints {
            Objects.requireNonNull(anchors, "anchors");
            if (anchors.size() > RoadNetworkPlan.MAX_SITES || policyFingerprint == null
                    || !policyFingerprint.matches("[0-9a-f]{64}") || samples < 0 || samples > MAX_ANCHOR_SAMPLES)
                throw new IllegalArgumentException("Invalid bounded street provider hints");
            anchors.forEach((key, value) -> {
                Objects.requireNonNull(key, "site");
                Objects.requireNonNull(value, "local anchors");
            });
            anchors = Collections.unmodifiableMap(new LinkedHashMap<>(anchors));
        }

        public void requirePolicy(String expected) {
            if (!policyFingerprint.equals(expected))
                throw new IllegalStateException("Native street policy changed during road initialization");
        }
    }

    /** Provider identity for diagnostics only; never substitute it for the saved policy digest. */
    String id();

    /** Restore binding only; no coordinate sampling. */
    String policyFingerprint();

    /** Null terrain retains the existing legacy all-site admission policy. */
    AnchorHints anchorHints(long seed, CitySitePlan cities, CityTerrainSurvey.Result terrain);

    /** Immutable, bounded local street links for a physically admitted city plan. */
    List<LocalStreet> localStreets(long seed, CitySitePlan cities, CityTerrainSurvey.Result terrain,
                                   RoadNetworkPlan roads);
}

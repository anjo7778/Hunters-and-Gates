package com.huntersandgates.worldgen;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.RoadConstructionPlan.LocalStreet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Experimental bridge to the existing road construction authority.
 * All seams of the selected city must have consistent flat candidate evidence.
 * A failed seam is a rejection, never a fabricated road or a disconnected grid.
 * Output is candidate centerlines, not a transport route or native admission.
 */
public final class LivingDistrictStreetAdapter {
    public static final int POLICY = 1;
    public static final int MAX_STREETS_PER_CITY = 2 * LivingDistrictPlan.MAX_GRID_SIDE
            * (LivingDistrictPlan.MAX_GRID_SIDE - 1) + 2;

    private LivingDistrictStreetAdapter() {}

    public static List<LocalStreet> candidates(CitySitePlan geometry, CityTerrainSurvey.Result terrain,
                                               RoadNetworkPlan roads, int countryId, int cityId,
                                               List<LivingDistrictTerrain.CrossingEvidence> evidence) {
        Objects.requireNonNull(geometry);
        Objects.requireNonNull(terrain);
        Objects.requireNonNull(roads);
        Objects.requireNonNull(evidence);
        if (!geometry.fingerprint().equals(CitySitePlan.of(terrain.seed(), terrain.countries()).fingerprint())
                || !geometry.fingerprint().equals(roads.snapshot().geometryFingerprint())
                || !terrain.fingerprint().equals(roads.snapshot().terrainFingerprint())
                || !terrain.admitted(countryId, cityId))
            throw new IllegalArgumentException("District streets require the exact admitted city and road authorities");

        var plan = LivingDistrictPlan.of(geometry, countryId, cityId);
        if (evidence.size() != plan.seams().size())
            throw new IllegalArgumentException("Every planned district seam needs exactly one crossing observation");
        if (plan.seams().isEmpty()) return List.of();

        var key = new SiteKey(countryId, cityId);
        var canonicalDistricts = new HashMap<LivingDistrictPlan.Key, LivingDistrictPlan.District>();
        for (var d : plan.districts()) canonicalDistricts.put(d.key(), d);
        var crossings = new HashMap<LivingDistrictPlan.Seam, LivingDistrictTerrain.CrossingEvidence>();
        var districtEvidence = new HashMap<LivingDistrictPlan.Key, LivingDistrictTerrain.Evidence>();
        for (var e : evidence) {
            if (!plan.seams().contains(e.seam()) || crossings.putIfAbsent(e.seam(), e) != null)
                throw new IllegalArgumentException("Unknown or duplicate district seam");
            validateEvidence(geometry, canonicalDistricts, districtEvidence, e.first());
            validateEvidence(geometry, canonicalDistricts, districtEvidence, e.second());
            if (e.status() != LivingDistrictTerrain.CrossingStatus.FLAT_CANDIDATE)
                throw new IllegalArgumentException("District street requires a separately graded alternative: " + e.seam());
        }

        var junction = roads.snapshot().anchors().stream().filter(a -> a.site().equals(key))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Missing canonical road junction"))
                .anchors().junction().point();
        var junctionDistrict = plan.districtAt(Math.floorDiv(junction.x(), 16), Math.floorDiv(junction.z(), 16))
                .orElseThrow(() -> new IllegalArgumentException("Road junction escaped the city"));
        List<LocalStreet> result = new ArrayList<>();
        // Canonical seam order, independent of input observation order.
        for (var seam : plan.seams()) {
            if (!crossings.containsKey(seam)) throw new IllegalArgumentException("Missing district seam");
            var a = center(canonicalDistricts.get(seam.first()).core());
            var b = center(canonicalDistricts.get(seam.second()).core());
            int along = Math.addExact(Math.multiplyExact(seam.along(), 16), 8);
            if (seam.axis() == LivingDistrictPlan.Axis.X ? a.z() != along || b.z() != along
                    : a.x() != along || b.x() != along)
                throw new IllegalStateException("District centers do not meet the canonical seam");
            result.add(new LocalStreet(key, a, b));
        }
        // The existing road graph remains the sole connection authority.
        var target = center(junctionDistrict.core());
        var turn = new Point(target.x(), junction.z());
        add(result, key, junction, turn);
        add(result, key, turn, target);
        if (result.size() > MAX_STREETS_PER_CITY)
            throw new IllegalStateException("District street candidate budget exceeded");
        return List.copyOf(result);
    }

    private static void validateEvidence(CitySitePlan geometry,
                                         Map<LivingDistrictPlan.Key, LivingDistrictPlan.District> canonical,
                                         Map<LivingDistrictPlan.Key, LivingDistrictTerrain.Evidence> observed,
                                         LivingDistrictTerrain.Evidence e) {
        var key = e.district().key();
        if (!geometry.fingerprint().equals(e.geometryFingerprint())
                || !e.district().equals(canonical.get(key)))
            throw new IllegalArgumentException("Foreign district observation");
        var previous = observed.putIfAbsent(key, e);
        if (previous != null && !previous.equals(e))
            throw new IllegalArgumentException("Conflicting original district observations");
    }

    private static Point center(LivingDistrictPlan.Core c) {
        return new Point((c.minX() + c.width() / 2) * 16 + 8,
                (c.minZ() + c.depth() / 2) * 16 + 8);
    }

    private static void add(List<LocalStreet> result, SiteKey key, Point a, Point b) {
        if (!a.equals(b)) result.add(new LocalStreet(key, a, b));
    }
}

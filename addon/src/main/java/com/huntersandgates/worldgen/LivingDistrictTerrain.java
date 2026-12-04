package com.huntersandgates.worldgen;

import com.huntersandgates.worldgen.CityTerrainSurvey.Assessment;
import com.huntersandgates.worldgen.CityTerrainSurvey.Sample;
import com.huntersandgates.worldgen.CityTerrainSurvey.Sampler;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Bounded terrain evidence for one district or one candidate crossing.
 * Caller must provide an immutable original-terrain sampler. These are
 * sampled suitability checks, not native admission, foundation or road writes.
 */
public final class LivingDistrictTerrain {
    public static final int POLICY = 1;
    public static final int SAMPLES_PER_DISTRICT = 9;
    public static final int SAMPLES_PER_SEAM = 2;

    private LivingDistrictTerrain() {}

    public record Point(int x, int z) {}

    public record Evidence(String geometryFingerprint, LivingDistrictPlan.District district,
                           List<Sample> samples) {
        public Evidence {
            Objects.requireNonNull(district);
            if (geometryFingerprint == null || !geometryFingerprint.matches("[0-9a-f]{64}"))
                throw new IllegalArgumentException("Invalid terrain geometry fingerprint");
            samples = List.copyOf(samples);
            var expected = points(district.core());
            if (samples.size() != expected.size()) throw new IllegalArgumentException("Missing district samples");
            for (int i = 0; i < samples.size(); i++) {
                var sample = samples.get(i);
                var point = expected.get(i);
                if (sample.x() != point.x() || sample.z() != point.z())
                    throw new IllegalArgumentException("Unexpected or reordered district sample coordinate");
            }
        }
        public Assessment assessment() { return CityTerrainSurvey.assess(samples); }
    }

    public enum CrossingStatus { DISTRICT_UNSUITABLE, WET, GRADE_CHANGE, FLAT_CANDIDATE }

    public record CrossingEvidence(LivingDistrictPlan.Seam seam, Evidence first, Evidence second,
                                   List<Sample> samples) {
        public CrossingEvidence {
            Objects.requireNonNull(seam);
            Objects.requireNonNull(first);
            Objects.requireNonNull(second);
            if (!first.geometryFingerprint().equals(second.geometryFingerprint())
                    || !first.district().key().equals(seam.first())
                    || !second.district().key().equals(seam.second()))
                throw new IllegalArgumentException("Crossing evidence belongs to a different geometry or district");
            var p = seamPoints(seam, first.district().core(), second.district().core());
            samples = List.copyOf(samples);
            if (samples.size() != SAMPLES_PER_SEAM) throw new IllegalArgumentException("Missing crossing samples");
            for (int i = 0; i < p.size(); i++)
                if (p.get(i).x() != samples.get(i).x() || p.get(i).z() != samples.get(i).z())
                    throw new IllegalArgumentException("Unexpected crossing sample");
        }
        public CrossingStatus status() {
            if (!first.assessment().suitable() || !second.assessment().suitable())
                return CrossingStatus.DISTRICT_UNSUITABLE;
            var a = samples.get(0);
            var b = samples.get(1);
            if (a.surfaceHeight() > a.oceanFloorHeight() || b.surfaceHeight() > b.oceanFloorHeight())
                return CrossingStatus.WET;
            if (Math.abs(a.oceanFloorHeight() - b.oceanFloorHeight()) > 1
                    || CityTerrainSurvey.nativeLevel(a.oceanFloorHeight())
                    != CityTerrainSurvey.nativeLevel(b.oceanFloorHeight()))
                return CrossingStatus.GRADE_CHANGE;
            return CrossingStatus.FLAT_CANDIDATE;
        }
    }

    /** Three positions per axis, wholly inside the district's half-open core. */
    private static List<Point> points(LivingDistrictPlan.Core c) {
        int x0 = Math.multiplyExact(c.minX(), 16), z0 = Math.multiplyExact(c.minZ(), 16);
        int x1 = Math.subtractExact(Math.multiplyExact(c.endX(), 16), 1);
        int z1 = Math.subtractExact(Math.multiplyExact(c.endZ(), 16), 1);
        int[] xs = {x0, x0 + (x1 - x0) / 2, x1};
        int[] zs = {z0, z0 + (z1 - z0) / 2, z1};
        List<Point> result = new ArrayList<>(SAMPLES_PER_DISTRICT);
        for (int z : zs) for (int x : xs) result.add(new Point(x, z));
        return List.copyOf(result);
    }

    private static List<Point> seamPoints(LivingDistrictPlan.Seam s, LivingDistrictPlan.Core a,
                                          LivingDistrictPlan.Core b) {
        int boundary = Math.multiplyExact(s.boundary(), 16);
        int along = Math.addExact(Math.multiplyExact(s.along(), 16), 8);
        Point p = s.axis() == LivingDistrictPlan.Axis.X ? new Point(boundary - 1, along) : new Point(along, boundary - 1);
        Point q = s.axis() == LivingDistrictPlan.Axis.X ? new Point(boundary, along) : new Point(along, boundary);
        if (!a.contains(Math.floorDiv(p.x(), 16), Math.floorDiv(p.z(), 16))
                || !b.contains(Math.floorDiv(q.x(), 16), Math.floorDiv(q.z(), 16)))
            throw new IllegalArgumentException("Crossing does not join the two district cores");
        return List.of(p, q);
    }

    private static List<Sample> read(List<Point> points, Sampler sampler) {
        Objects.requireNonNull(sampler);
        List<Sample> result = new ArrayList<>(points.size());
        for (Point p : points) {
            var h = Objects.requireNonNull(sampler.sample(p.x(), p.z()), "Missing original terrain");
            result.add(new Sample(p.x(), p.z(), h.oceanFloorHeight(), h.surfaceHeight()));
        }
        return List.copyOf(result);
    }

    public static Evidence survey(LivingDistrictPlan plan, LivingDistrictPlan.Key key, Sampler sampler) {
        Objects.requireNonNull(plan);
        var district = plan.districts().stream().filter(d -> d.key().equals(key)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown district"));
        return new Evidence(plan.geometryFingerprint(), district, read(points(district.core()), sampler));
    }

    public static CrossingEvidence surveyCrossing(LivingDistrictPlan plan, LivingDistrictPlan.Seam seam,
                                                   Evidence first, Evidence second, Sampler sampler) {
        Objects.requireNonNull(plan);
        if (!plan.seams().contains(seam) || !plan.geometryFingerprint().equals(first.geometryFingerprint())
                || !plan.geometryFingerprint().equals(second.geometryFingerprint())
                || !plan.districts().contains(first.district()) || !plan.districts().contains(second.district())
                || !first.district().key().equals(seam.first()) || !second.district().key().equals(seam.second()))
            throw new IllegalArgumentException("Noncanonical crossing or terrain evidence");
        return new CrossingEvidence(seam, first, second,
                read(seamPoints(seam, first.district().core(), second.district().core()), sampler));
    }
}

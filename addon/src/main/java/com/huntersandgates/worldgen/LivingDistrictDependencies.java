package com.huntersandgates.worldgen;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.city.infrastructure.ModernFeatureOrder.Coordinate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;

/**
 * One-target dependency preview for a future expanded-city native policy.
 * Reuses the existing native feature graph, including exterior origins. It
 * neither schedules work nor proves that current atomic foundations, city
 * writers or infrastructure can run under the local mutable-radius contract.
 */
public final class LivingDistrictDependencies {
    public static final int POLICY = 1;
    public static final int MAX_PREPARED = 943;
    private LivingDistrictDependencies() {}

    /** Empty owner denotes an origin outside every canonical city core. */
    public record Writer(Coordinate origin, Optional<LivingDistrictPlan.Key> owner) {
        public Writer {
            Objects.requireNonNull(origin);
            Objects.requireNonNull(owner);
        }
    }

    public static final class Target {
        private final String geometryFingerprint;
        private final Coordinate target;
        private final LivingDistrictPlan.Key district;
        private final List<Writer> writers;
        private final List<Coordinate> prepared;
        private Target(String geometryFingerprint, Coordinate target, LivingDistrictPlan.Key district,
                       List<Writer> writers, List<Coordinate> prepared) {
            this.geometryFingerprint = geometryFingerprint;
            this.target = target;
            this.district = district;
            this.writers = List.copyOf(writers);
            this.prepared = List.copyOf(prepared);
        }
        public String geometryFingerprint() { return geometryFingerprint; }
        public Coordinate target() { return target; }
        public LivingDistrictPlan.Key district() { return district; }
        public List<Writer> writers() { return writers; }
        public List<Coordinate> prepared() { return prepared; }
    }

    /**
     * A complete incoming native FEATURES closure, not a clipped district batch.
     * The origin coordinate is the unique writer identity. District ownership
     * is a label derived from canonical geometry, never a separate scheduling
     * identity. Aprons may cross any number of districts or country boundaries.
     */
    public static Target forTarget(CitySitePlan geometry, int x, int z) {
        Objects.requireNonNull(geometry);
        Map<Integer, LivingDistrictPlan> districts = new HashMap<>();
        var district = owner(geometry, districts, x, z)
                .orElseThrow(() -> new IllegalArgumentException("Target is outside canonical city cores"));
        var closure = ModernFeatureOrder.orderedWritersForTarget(x, z);
        if (closure.size() != ModernFeatureOrder.MAX_WRITERS_PER_TARGET)
            throw new IllegalStateException("Unexpected native writer closure size");
        List<Writer> writers = new ArrayList<>(closure.size());
        var prepared = new TreeSet<Coordinate>();
        int radius = CityGenerationDomains.READ_RADIUS;
        for (var origin : closure) {
            writers.add(new Writer(origin, owner(geometry, districts, origin.x(), origin.z())));
            for (int dz = -radius; dz <= radius; dz++) for (int dx = -radius; dx <= radius; dx++) {
                prepared.add(new Coordinate(Math.addExact(origin.x(), dx), Math.addExact(origin.z(), dz)));
                if (prepared.size() > MAX_PREPARED)
                    throw new IllegalStateException("Expanded district preview exceeds native terrain envelope");
            }
        }
        return new Target(geometry.fingerprint(), new Coordinate(x, z), district, writers, List.copyOf(prepared));
    }

    private static Optional<LivingDistrictPlan.Key> owner(CitySitePlan geometry,
                                                         Map<Integer, LivingDistrictPlan> districts,
                                                         int x, int z) {
        return geometry.cityAtChunk(x, z).map(site -> {
            int key = site.countryId() * CitySitePlan.MAX_SITES_PER_COUNTRY + site.cityId();
            var city = districts.computeIfAbsent(key,
                    ignored -> LivingDistrictPlan.of(geometry, site.countryId(), site.cityId()));
            return city.districtAt(x, z).orElseThrow().key();
        });
    }
}

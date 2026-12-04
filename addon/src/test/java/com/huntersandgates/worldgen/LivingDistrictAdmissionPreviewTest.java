package com.huntersandgates.worldgen;

import static org.junit.jupiter.api.Assertions.*;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.LivingNationsPlan;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class LivingDistrictAdmissionPreviewTest {
    private static CitySitePlan geometry(long seed, int capitalWidth) {
        var settings = new LivingNationsPlan.Settings(new CountryConfig(1, 16384, 3),
                3, capitalWidth, 1024, 512);
        return CitySitePlan.of(seed, LivingNationsPlan.preview(seed, settings));
    }

    @Test
    void terrainSurveyIsLocalBoundedAndUsesOriginalNativeSuitability() {
        var city = LivingDistrictPlan.of(geometry(4, 1536), 0, 0);
        var district = city.districts().getFirst();
        var count = new AtomicInteger();
        var flat = LivingDistrictTerrain.survey(city, district.key(), (x, z) -> {
            count.incrementAndGet();
            assertTrue(district.core().contains(Math.floorDiv(x, 16), Math.floorDiv(z, 16)));
            return new CityTerrainSurvey.Heights(72, 72);
        });
        assertEquals(9, count.get());
        assertTrue(flat.assessment().suitable());
        assertEquals(9, new HashSet<>(flat.samples()).size());

        var wet = LivingDistrictTerrain.survey(city, district.key(),
                (x, z) -> new CityTerrainSurvey.Heights(60, 63));
        assertEquals(CityTerrainSurvey.Reason.WET, wet.assessment().reason());
        var steep = LivingDistrictTerrain.survey(city, district.key(), (x, z) ->
                x < flat.samples().get(1).x() ? new CityTerrainSurvey.Heights(72, 72)
                        : new CityTerrainSurvey.Heights(95, 95));
        assertEquals(CityTerrainSurvey.Reason.EXCESS_RELIEF, steep.assessment().reason());
        assertThrows(IllegalArgumentException.class, () -> new LivingDistrictTerrain.Evidence(
                flat.geometryFingerprint(), district, flat.samples().reversed()));
        assertThrows(IllegalArgumentException.class, () -> new LivingDistrictTerrain.Evidence(
                flat.geometryFingerprint(), district, flat.samples().subList(0, 8)));
        assertThrows(IllegalArgumentException.class, () -> LivingDistrictTerrain.survey(city,
                new LivingDistrictPlan.Key(31, 0, 0, 0), (x, z) -> {
                    fail("Unknown district must not query terrain");
                    return null;
                }));
    }

    @Test
    void sharedCrossingsRejectWetAndUnevenTerrainAndForeignGeometry() {
        var city = LivingDistrictPlan.of(geometry(4, 1536), 0, 0);
        var seam = city.seams().getFirst();
        CityTerrainSurvey.Sampler flat = (x, z) -> new CityTerrainSurvey.Heights(72, 72);
        var first = LivingDistrictTerrain.survey(city, seam.first(), flat);
        var second = LivingDistrictTerrain.survey(city, seam.second(), flat);
        var count = new AtomicInteger();
        var crossing = LivingDistrictTerrain.surveyCrossing(city, seam, first, second, (x, z) -> {
            count.incrementAndGet();
            return flat.sample(x, z);
        });
        assertEquals(2, count.get());
        assertEquals(LivingDistrictTerrain.CrossingStatus.FLAT_CANDIDATE, crossing.status());
        var a = crossing.samples().getFirst();
        var b = crossing.samples().getLast();
        assertEquals(1, Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()));
        assertEquals(LivingDistrictTerrain.CrossingStatus.WET,
                LivingDistrictTerrain.surveyCrossing(city, seam, first, second,
                        (x, z) -> new CityTerrainSurvey.Heights(60, 63)).status());
        assertEquals(LivingDistrictTerrain.CrossingStatus.GRADE_CHANGE,
                LivingDistrictTerrain.surveyCrossing(city, seam, first, second,
                        (x, z) -> x == a.x() && z == a.z() ? new CityTerrainSurvey.Heights(72, 72)
                                : new CityTerrainSurvey.Heights(76, 76)).status());
        var wetDistrict = LivingDistrictTerrain.survey(city, seam.first(),
                (x, z) -> new CityTerrainSurvey.Heights(60, 63));
        assertEquals(LivingDistrictTerrain.CrossingStatus.DISTRICT_UNSUITABLE,
                LivingDistrictTerrain.surveyCrossing(city, seam, wetDistrict, second, flat).status());
        var otherCity = LivingDistrictPlan.of(geometry(5, 1536), 0, 0);
        var foreign = LivingDistrictTerrain.survey(otherCity, seam.first(), flat);
        assertThrows(IllegalArgumentException.class,
                () -> LivingDistrictTerrain.surveyCrossing(city, seam, foreign, second, flat));
    }

    @Test
    void seamTargetsShareNativeWriterIdentitiesAndRetainExteriorOrigins() {
        var plan = geometry(4, 1536);
        var city = LivingDistrictPlan.of(plan, 0, 0);
        var seam = city.seams().getFirst();
        assertEquals(LivingDistrictPlan.Axis.X, seam.axis());
        var first = LivingDistrictDependencies.forTarget(plan, seam.boundary() - 1, seam.along());
        var second = LivingDistrictDependencies.forTarget(plan, seam.boundary(), seam.along());
        assertEquals(seam.first(), first.district());
        assertEquals(seam.second(), second.district());
        checkClosure(first);
        checkClosure(second);
        Map<ModernFeatureOrder.Coordinate, LivingDistrictDependencies.Writer> left = new HashMap<>();
        for (var writer : first.writers()) left.put(writer.origin(), writer);
        long shared = second.writers().stream().filter(w -> left.containsKey(w.origin())).count();
        assertTrue(shared > 0);
        for (var writer : second.writers()) {
            if (left.containsKey(writer.origin())) assertEquals(left.get(writer.origin()), writer);
        }
        assertTrue(first.writers().stream().anyMatch(w -> w.owner().isPresent() && w.owner().get().equals(seam.second()))
                || second.writers().stream().anyMatch(w -> w.owner().isPresent() && w.owner().get().equals(seam.first())));
        var edge = LivingDistrictDependencies.forTarget(plan, city.site().minChunkX(), city.site().minChunkZ());
        checkClosure(edge);
        assertTrue(edge.writers().stream().anyMatch(w -> w.owner().isEmpty()));
        assertThrows(IllegalArgumentException.class, () -> LivingDistrictDependencies.forTarget(plan,
                Integer.MIN_VALUE, Integer.MAX_VALUE));
    }

    @Test
    void closureBoundsHoldForAllResiduesAndMaximumMegacity() {
        var plan = geometry(9, 4096);
        var city = LivingDistrictPlan.of(plan, 0, 0);
        for (int z = city.site().minChunkZ(); z < city.site().minChunkZ() + 3; z++)
            for (int x = city.site().minChunkX(); x < city.site().minChunkX() + 3; x++)
                checkClosure(LivingDistrictDependencies.forTarget(plan, x, z));
    }

    private static void checkClosure(LivingDistrictDependencies.Target target) {
        var ordered = target.writers().stream().map(LivingDistrictDependencies.Writer::origin).toList();
        assertEquals(ModernFeatureOrder.orderedWritersForTarget(target.target().x(), target.target().z()), ordered);
        assertEquals(108, ordered.size());
        var completed = new HashSet<ModernFeatureOrder.Coordinate>();
        var prepared = new HashSet<>(target.prepared());
        assertEquals(943, prepared.size());
        assertEquals(prepared.size(), target.prepared().size());
        for (var origin : ordered) {
            assertTrue(completed.containsAll(ModernFeatureOrder.dependencies(origin.x(), origin.z())));
            assertTrue(completed.add(origin));
            for (int dz = -8; dz <= 8; dz++) for (int dx = -8; dx <= 8; dx++)
                assertTrue(prepared.contains(new ModernFeatureOrder.Coordinate(origin.x() + dx, origin.z() + dz)));
        }
    }
}

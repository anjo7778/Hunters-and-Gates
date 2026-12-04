package com.huntersandgates.worldgen;

import static org.junit.jupiter.api.Assertions.*;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.LivingNationsPlan;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class LivingDistrictPlanTest {
    @Test
    void expandedCapitalIsPartitionedWithoutWeakeningLegacyGuard() {
        for (long seed : new long[]{0, 1, -1, 829381}) {
            var geography = CitySitePlan.of(seed,
                    LivingNationsPlan.preview(seed, LivingNationsPlan.Settings.defaults()));
            for (var site : geography.sites()) {
                var city = LivingDistrictPlan.of(geography, site.countryId(), site.cityId());
                int expected = site.capital() ? 6 : site.cityId() == 1 ? 4 : 2;
                assertEquals(expected, city.columns());
                assertEquals(expected, city.rows());
                assertEquals(expected * expected, city.districts().size());
                assertEquals(site.cityId() >= 2, city.legacyEnvelope().fitsLegacySingleSiteLimits());
                verifyPartitionAndSeams(city);
                if (site.capital()) {
                    var downtown = city.districtAt(Math.floorDiv(site.centerX(), 16),
                            Math.floorDiv(site.centerZ(), 16)).orElseThrow();
                    assertEquals(LivingDistrictPlan.Zone.DOWNTOWN, downtown.zone());
                    assertTrue(city.districts().stream().anyMatch(d -> d.zone() == LivingDistrictPlan.Zone.CIVIC));
                    assertTrue(city.districts().stream().anyMatch(d -> d.zone() == LivingDistrictPlan.Zone.HUNTER));
                }
            }
        }
    }

    @Test
    void maximumMegacityUsesBoundedMetadataRatherThanOneHugeBatch() {
        var settings = new LivingNationsPlan.Settings(new CountryConfig(1, 16384, 3),
                3, 4096, 1024, 512);
        var geography = CitySitePlan.of(42, LivingNationsPlan.preview(42, settings));
        var city = LivingDistrictPlan.of(geography, 0, 0);
        assertEquals(256, city.districts().size());
        assertFalse(city.legacyEnvelope().fitsLegacySingleSiteLimits());
        verifyPartitionAndSeams(city);
    }

    @Test
    void legacyCityPreviewDoesNotChangeGeography() {
        var original = CountryModel.generate(17, CountryConfig.defaults());
        var geography = CitySitePlan.of(17, original);
        String before = geography.fingerprint();
        var city = LivingDistrictPlan.of(geography, 0, 0);
        assertEquals(1, city.districts().size());
        assertEquals(LivingDistrictPlan.Zone.MIXED, city.districts().getFirst().zone());
        assertTrue(city.seams().isEmpty());
        assertTrue(city.legacyEnvelope().fitsLegacySingleSiteLimits());
        assertEquals(before, CitySitePlan.of(17, original).fingerprint());
        assertThrows(IllegalArgumentException.class, () -> LivingDistrictPlan.of(geography, 32, 0));
        assertTrue(city.districtAt(Integer.MAX_VALUE, Integer.MIN_VALUE).isEmpty());
    }

    @Test
    void nameAndPolicyEditsAndQueryOrderCannotRerollDistricts() {
        long seed = 89;
        var original = LivingNationsPlan.preview(seed, LivingNationsPlan.Settings.defaults());
        var plan = CitySitePlan.of(seed, original);
        var before = LivingDistrictPlan.of(plan, 0, 0);
        var renamed = original.stream().map(c -> c.edited("New Country " + c.id(),
                "New Capital", new CountryModel.Policy(CountryModel.BorderPolicy.ALLIES, false, true))).toList();
        var afterPlan = CitySitePlan.of(seed, renamed);
        assertEquals(plan.fingerprint(), afterPlan.fingerprint());
        LivingDistrictPlan.of(afterPlan, 7, 3);
        var after = LivingDistrictPlan.of(afterPlan, 0, 0);
        assertEquals(before.districts(), after.districts());
        assertEquals(before.seams(), after.seams());
        assertEquals(before.geometryFingerprint(), after.geometryFingerprint());
        assertThrows(UnsupportedOperationException.class, () -> before.districts().clear());
        assertThrows(UnsupportedOperationException.class, () -> before.seams().clear());
    }

    private static void verifyPartitionAndSeams(LivingDistrictPlan city) {
        var site = city.site();
        assertEquals(site.coveredChunkCount(), city.districts().stream().mapToLong(d -> d.core().chunks()).sum());
        var keys = new HashSet<String>();
        var occupied = new HashSet<Long>();
        for (var district : city.districts()) {
            assertTrue(keys.add(district.key().stableId()));
            var c = district.core();
            assertTrue(c.chunks() <= 256);
            assertTrue(c.expandedChunks(CityGenerationDomains.WRITE_RADIUS) <= 324);
            assertTrue(c.expandedChunks(CityGenerationDomains.PREPARED_RADIUS) <= 1156);
            assertTrue(c.expandedChunks(CityGenerationDomains.ACTIVATION_RADIUS) <= 1296);
            for (int z = c.minZ(); z < c.endZ(); z++) for (int x = c.minX(); x < c.endX(); x++) {
                assertTrue(site.containsChunk(x, z));
                assertTrue(occupied.add(((long) z << 32) | (x & 0xffffffffL)));
            }
            assertEquals(district, city.districtAt(c.minX(), c.minZ()).orElseThrow());
            assertEquals(district, city.districtAt(c.endX() - 1, c.endZ() - 1).orElseThrow());
        }
        assertEquals(site.coveredChunkCount(), occupied.size());
        assertTrue(city.districtAt(site.maxChunkX() + 1, site.maxChunkZ()).isEmpty());
        assertTrue(city.districtAt(site.minChunkX(), site.minChunkZ() - 1).isEmpty());
        assertEquals((city.columns() - 1) * city.rows() + (city.rows() - 1) * city.columns(),
                city.seams().size());
        assertEquals(city.seams().size(), new HashSet<>(city.seams()).size());
        for (var seam : city.seams()) {
            var a = seam.axis() == LivingDistrictPlan.Axis.X
                    ? city.districtAt(seam.boundary() - 1, seam.along())
                    : city.districtAt(seam.along(), seam.boundary() - 1);
            var b = seam.axis() == LivingDistrictPlan.Axis.X
                    ? city.districtAt(seam.boundary(), seam.along())
                    : city.districtAt(seam.along(), seam.boundary());
            assertEquals(seam.first(), a.orElseThrow().key());
            assertEquals(seam.second(), b.orElseThrow().key());
        }
    }
}

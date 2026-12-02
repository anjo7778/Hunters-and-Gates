package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CitySitePlanTest {
    @Test void partialEdgeChunksAreExcludedOnBothSidesOfZero() {
        // Approved blocks: x=-33..31, z=-15..49. Only these twelve
        // complete 16x16 chunks fit; rounding outwards would overbuild.
        CitySitePlan plan = CitySitePlan.of(12, List.of(country(0, new Bounds(-512, -512, 512, 512), -1, 17, 32)));
        assertEquals(1, plan.siteCount());
        assertEquals(12, plan.coveredChunkCount());
        for (int x = -3; x <= 2; x++) for (int z = -1; z <= 3; z++) {
            boolean expected = x >= -2 && x <= 1 && z >= 0 && z <= 2;
            assertEquals(expected, plan.cityAtChunk(x, z).isPresent(), "chunk " + x + "," + z);
            assertEquals(expected ? 1.0f : 0.0f, plan.cityFactor(x, z));
        }
        var site = plan.cityAtChunk(-2, 0).orElseThrow();
        assertEquals(0, site.countryId()); assertEquals(0, site.cityId());
        assertEquals(-1, site.centerX()); assertEquals(17, site.centerZ());
        assertEquals(32, site.radius()); assertTrue(site.capital());
    }

    @Test void adjacentCountriesKeepIdentityAndRejectPartialBorderFootprints() {
        var west = country(0, new Bounds(-33, -64, 0, 64), -17, 0, 16);
        var east = country(1, new Bounds(0, -64, 34, 64), 17, 0, 16);
        var plan = CitySitePlan.of(7, List.of(east, west));
        assertEquals(0, plan.cityAtChunk(-2, 0).orElseThrow().countryId());
        assertEquals(0, plan.cityAtChunk(-1, 0).orElseThrow().countryId());
        assertTrue(plan.cityAtChunk(0, 0).isEmpty(), "Block x=0 is outside the eastern city footprint");
        assertEquals(1, plan.cityAtChunk(1, 0).orElseThrow().countryId());
        assertTrue(plan.cityAtChunk(-3, 0).isEmpty());
        assertTrue(plan.cityAtChunk(2, 0).isEmpty());
    }

    @Test void arbitraryChunkIntegersCannotOverflowBackIntoACity() {
        var plan = CitySitePlan.of(9, List.of(country(0, new Bounds(-1024, -1024, 1024, 1024), 0, 0, 96)));
        for (int coordinate : new int[]{Integer.MIN_VALUE, Integer.MAX_VALUE, -268435456, 268435456}) {
            assertTrue(plan.cityAtChunk(coordinate, 0).isEmpty());
            assertTrue(plan.cityAtChunk(0, coordinate).isEmpty());
            assertEquals(0.0f, plan.cityFactor(coordinate, coordinate));
        }
        assertTrue(plan.cityAtChunk(0, 0).isPresent());
    }

    @Test void planIsAnImmutableSnapshotAndNamesAndLawsDoNotChangeGeometry() {
        var source = new ArrayList<>(CountryModel.generate(23, new CountryConfig(7, 4096, 3)));
        var plan = CitySitePlan.of(23, source);
        var renamed = new ArrayList<Country>();
        for (var original : source) {
            var changed = original.edited("Country " + original.id(), "Capital " + original.id(),
                    new Policy(BorderPolicy.RESIDENTS, false, false));
            var regional = changed.cities().get(1);
            changed = changed.withSite(new City(regional.id(), "New regional name", regional.x(), regional.z(),
                    regional.radius(), regional.capital()));
            renamed.add(new Country(changed.id(), changed.name(), "Another government", "Another Association",
                    changed.bounds(), changed.cities(), changed.policy()));
        }
        Collections.reverse(renamed);
        var renamedPlan = CitySitePlan.of(23, renamed);
        assertEquals(plan.fingerprint(), renamedPlan.fingerprint());
        assertEquals(plan.sites(), renamedPlan.sites());
        assertEquals(plan.coveredChunkCount(), renamedPlan.coveredChunkCount());
        source.clear();
        assertEquals(28, plan.siteCount());
        assertThrows(UnsupportedOperationException.class, () -> plan.sites().clear());
        assertNotEquals(plan.fingerprint(), CitySitePlan.of(24, renamed).fingerprint());
        var original = renamed.getFirst(); var city = original.cities().getFirst();
        renamed.set(0, original.withSite(new City(0, city.name(), city.x() + 16, city.z(), city.radius(), true)));
        assertNotEquals(plan.fingerprint(), CitySitePlan.of(23, renamed).fingerprint());
    }

    @Test void generationOrderDoesNotChangeCoverageOrIdentityAcrossSeedsAndConfigExtremes() {
        for (long seed : new long[]{0, 813, Long.MIN_VALUE, Long.MAX_VALUE}) {
            for (var config : List.of(new CountryConfig(1, 1024, 0), new CountryConfig(7, 1024, 8),
                    new CountryConfig(32, 65536, 8))) {
                List<Country> countries = CountryModel.generate(seed, config);
                CitySitePlan plan = CitySitePlan.of(seed, countries);
                List<Country> reversed = new ArrayList<>(countries); Collections.reverse(reversed);
                CitySitePlan otherOrder = CitySitePlan.of(seed, reversed);
                assertEquals(plan.fingerprint(), otherOrder.fingerprint());
                List<int[]> queries = new ArrayList<>();
                long observed = 0;
                for (var country : countries) for (var city : country.cities()) {
                    // Independent corner containment oracle over the site's
                    // surrounding chunks, not the plan's calculated bounds.
                    int centerX = Math.floorDiv(city.x(), 16), centerZ = Math.floorDiv(city.z(), 16);
                    int extent = city.radius() / 16 + 2;
                    for (int x = centerX - extent; x <= centerX + extent; x++) {
                        for (int z = centerZ - extent; z <= centerZ + extent; z++) {
                            boolean fits = everyCornerFits(country.bounds(), city, x, z);
                            var actual = plan.cityAtChunk(x, z);
                            assertEquals(fits, actual.isPresent());
                            if (fits) {
                                assertEquals(country.id(), actual.orElseThrow().countryId());
                                assertEquals(city.id(), actual.orElseThrow().cityId());
                                observed++;
                            }
                            queries.add(new int[]{x, z});
                        }
                    }
                }
                assertEquals(observed, plan.coveredChunkCount());
                Collections.shuffle(queries, new Random(seed));
                for (int[] query : queries) assertEquals(plan.cityAtChunk(query[0], query[1]),
                        otherOrder.cityAtChunk(query[0], query[1]));
            }
        }
    }

    @Test void largeFootprintsKeepOnlyBoundedSiteRecords() {
        var countries = new ArrayList<>(CountryModel.generate(40, new CountryConfig(32, 65536, 8)));
        for (int i = 0; i < countries.size(); i++) {
            Country country = countries.get(i);
            for (City city : List.copyOf(country.cities())) country = country.withSite(new City(city.id(), city.name(),
                    city.x(), city.z(), 2048, city.capital()));
            countries.set(i, country);
        }
        var plan = CitySitePlan.of(40, countries);
        assertEquals(288, plan.siteCount());
        assertEquals(288, plan.sites().size());
        assertTrue(plan.coveredChunkCount() > 18_000_000, "Large areas are counted without storing every chunk");
        for (var site : plan.sites()) {
            var found = plan.cityAtChunk(Math.floorDiv(site.centerX(), 16), Math.floorDiv(site.centerZ(), 16));
            assertEquals(site, found.orElseThrow());
        }
    }

    @Test void ambiguousNationalGeometryAndUnboundedInputsFailClosed() {
        var original = country(0, new Bounds(-512, -512, 512, 512), 0, 0, 16);
        var overlapping = country(1, new Bounds(256, -512, 1024, 512), 700, 0, 16);
        assertThrows(IllegalArgumentException.class, () -> CitySitePlan.of(0, List.of(original, overlapping)));
        assertThrows(IllegalArgumentException.class, () -> CitySitePlan.of(0, List.of(original, original)));
        assertThrows(IllegalArgumentException.class, () -> CitySitePlan.of(0, Collections.nCopies(33, original)));
        assertThrows(IllegalArgumentException.class, () -> CitySitePlan.of(0, List.of()));
        assertThrows(NullPointerException.class, () -> CitySitePlan.of(0, null));
        var withNull = new ArrayList<Country>(); withNull.add(null);
        assertThrows(NullPointerException.class, () -> CitySitePlan.of(0, withNull));
    }

    private static boolean everyCornerFits(Bounds country, City city, int chunkX, int chunkZ) {
        for (long x : new long[]{(long) chunkX * 16, (long) chunkX * 16 + 15}) {
            for (long z : new long[]{(long) chunkZ * 16, (long) chunkZ * 16 + 15}) {
                if (!country.contains(x, z) || x < (long) city.x() - city.radius() || x > (long) city.x() + city.radius()
                        || z < (long) city.z() - city.radius() || z > (long) city.z() + city.radius()) return false;
            }
        }
        return true;
    }

    private static Country country(int id, Bounds bounds, int x, int z, int radius) {
        return new Country(id, "Country " + id, "Assembly", "Association", bounds,
                List.of(new City(0, "Capital " + id, x, z, radius, true)), Policy.defaults());
    }
}

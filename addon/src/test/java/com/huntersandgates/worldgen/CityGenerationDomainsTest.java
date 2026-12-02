package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.country.CountryModel.Policy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CityGenerationDomainsTest {
    @Test
    void everyWriterAndEveryReadDependencyHasItsCompleteIsolationEnvelope() {
        var domains = domains(cities(0), 31);
        assertEquals(1, domains.size());
        var domain = domains.getFirst();
        assertEquals(4, domain.protectedChunks().size());
        for (var point : domain.protectedChunks()) for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++)
            assertTrue(domain.writes(point.x() + x, point.z() + z), "Every origin able to write a city column is ordered");
        for (var point : domain.writers()) for (int z = -8; z <= 8; z++) for (int x = -8; x <= 8; x++)
            assertTrue(domain.prepares(point.x() + x, point.z() + z), "A native feature sees prepared terrain throughout its read radius");
        for (var point : domain.prepared()) for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++)
            assertTrue(domain.activates(point.x() + x, point.z() + z), "An outside approach cannot decorate a read dependency first");
        assertFalse(domain.protects(domain.prepared().getFirst().x(), domain.prepared().getFirst().z()),
                "Dependency preparation does not expand city occupancy");
        assertThrows(UnsupportedOperationException.class, () -> domain.writers().clear());
        assertThrows(UnsupportedOperationException.class, () -> domains.clear());
    }

    @Test
    void interactingCitiesMergeTransitivelyBeforeAnyGenerationCanWaitOnAnotherDomain() {
        var merged = domains(cities(0, 192, 384), 7);
        assertEquals(1, merged.size(), "The middle site joins the two otherwise disjoint dependency groups");
        assertEquals(12, merged.getFirst().protectedChunks().size());
        var separated = domains(cities(0, 208), 7);
        assertEquals(2, separated.size(), "Merely overlapping activation aprons do not force unrelated writers into one batch");
        var sharedApron = new HashSet<>(separated.get(0).activation());
        sharedApron.retainAll(separated.get(1).activation());
        assertFalse(sharedApron.isEmpty());
        for (var first : separated) for (var second : separated) if (first != second)
            for (var writer : first.writers()) assertFalse(second.activates(writer.x(), writer.z()),
                    "A canonical writer cannot be held by another unfinished domain");
    }

    @Test
    void worldIdentityAndSavedAdmissionBindThePolicyWhileNamesAndInputOrderingDoNot() {
        var countries = CountryModel.generate(613, new CountryConfig(3, 1024, 2));
        var originals = domains(countries, 613);
        var reversed = new ArrayList<>(countries); Collections.reverse(reversed);
        assertEquals(originals, domains(reversed, 613));
        var renamed = countries.stream().map(country -> country.edited("Country " + country.id(),
                "Capital " + country.id(), new Policy(CountryModel.BorderPolicy.RESIDENTS, false, false))).toList();
        assertEquals(originals, domains(renamed, 613));
        assertNotEquals(CityGenerationDomains.fingerprint(originals), CityGenerationDomains.fingerprint(domains(countries, 614)));
        var ready = CityTerrainSurvey.survey(613, countries, (x, z) -> new CityTerrainSurvey.Heights(65, 65));
        assertThrows(IllegalArgumentException.class, () -> CityGenerationDomains.create(CitySitePlan.of(614, countries), ready));
        var rejected = CityTerrainSurvey.survey(613, countries, (x, z) -> new CityTerrainSurvey.Heights(60, 65));
        assertTrue(CityGenerationDomains.create(CitySitePlan.of(613, countries), rejected).isEmpty());
        var unsupported = CityTerrainSurvey.unsupported(613, countries);
        assertTrue(CityGenerationDomains.create(CitySitePlan.of(613, countries), unsupported).isEmpty());
    }

    @Test
    void importedOversizedCitiesFailBeforeAllocatingTheirGenerationFootprint() {
        var countries = List.of(new Country(0, "Country", "Council", "Association", new Bounds(-4096, -4096, 4096, 4096),
                List.of(new City(0, "Capital", 0, 0, 2048, true)), Policy.defaults()));
        assertThrows(IllegalArgumentException.class, () -> domains(countries, 9));
        var unsupported = CityTerrainSurvey.unsupported(9, countries);
        assertTrue(CityGenerationDomains.create(CitySitePlan.of(9, countries), unsupported).isEmpty(),
                "An unadmitted imported logical site allocates no physical-generation area");
    }

    @Test
    void denseSupportedCountrySettingsRemainWithinTheProductionDependencyBudget() {
        for (long seed : new long[]{0, 3, 23, 97}) {
            var domains = domains(CountryModel.generate(seed, new CountryConfig(32, 1024, 8)), seed);
            assertFalse(domains.isEmpty());
            assertTrue(domains.size() <= CityGenerationDomains.MAX_DOMAINS);
            for (var domain : domains) {
                assertTrue(domain.writers().size() <= CityGenerationDomains.MAX_WRITERS);
                assertTrue(domain.prepared().size() <= CityGenerationDomains.MAX_PREPARED);
                assertTrue(domain.activation().size() <= CityGenerationDomains.MAX_ACTIVATION);
            }
        }
    }

    @Test
    void coordinatesRetainSignedPackingAndStrictCanonicalOrder() {
        var points = new ArrayList<>(List.of(new CityGenerationDomains.Coordinate(3, -2),
                new CityGenerationDomains.Coordinate(-7, 1), new CityGenerationDomains.Coordinate(-9, -2)));
        Collections.sort(points);
        assertEquals(List.of(new CityGenerationDomains.Coordinate(-9, -2), new CityGenerationDomains.Coordinate(3, -2),
                new CityGenerationDomains.Coordinate(-7, 1)), points);
        for (var point : points) {
            assertEquals(point.x(), (int) point.key());
            assertEquals(point.z(), (int) (point.key() >> 32));
        }
        var duplicate = List.of(points.getFirst(), points.getFirst());
        assertThrows(IllegalArgumentException.class, () -> new CityGenerationDomains.Domain("a".repeat(64),
                duplicate, duplicate, duplicate, duplicate));
    }

    private static List<CityGenerationDomains.Domain> domains(List<Country> countries, long seed) {
        var terrain = CityTerrainSurvey.survey(seed, countries, (x, z) -> new CityTerrainSurvey.Heights(65, 65));
        return CityGenerationDomains.create(CitySitePlan.of(seed, terrain.countries()), terrain);
    }
    private static List<Country> cities(int... centers) {
        var sites = new ArrayList<City>();
        for (int i = 0; i < centers.length; i++) sites.add(new City(i, "Site " + i, centers[i], 0, 16, i == 0));
        return List.of(new Country(0, "Country", "Council", "Association", new Bounds(-1024, -1024, 2048, 1024), sites, Policy.defaults()));
    }
}

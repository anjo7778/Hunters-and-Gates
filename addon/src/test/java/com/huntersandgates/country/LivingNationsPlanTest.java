package com.huntersandgates.country;

import static org.junit.jupiter.api.Assertions.*;

import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.worldgen.CitySitePlan;
import java.util.List;
import org.junit.jupiter.api.Test;

class LivingNationsPlanTest {
    @Test
    void expandedDefaultsKeepCountryAndCityIdentities() {
        var settings = LivingNationsPlan.Settings.defaults();
        for (long seed : new long[]{0, 1, -1, Long.MIN_VALUE, 123456789}) {
            var plan = LivingNationsPlan.preview(seed, settings);
            var original = CountryModel.generate(seed, settings.countries());
            assertEquals(plan, LivingNationsPlan.preview(seed, settings));
            assertEquals(8, plan.size());
            assertEquals(32, CitySitePlan.of(seed, plan).siteCount());
            for (Country country : plan) {
                var before = original.get(country.id());
                assertEquals(before.bounds(), country.bounds());
                assertEquals(before.name(), country.name());
                assertEquals(16384, country.bounds().maxX() - country.bounds().minX());
                assertEquals(List.of(768, 512, 256, 256),
                        country.cities().stream().map(City::radius).toList());
                for (City city : country.cities()) {
                    City old = before.cities().get(city.id());
                    assertEquals(old.name(), city.name());
                    assertEquals(old.x(), city.x());
                    assertEquals(old.z(), city.z());
                }
                checkPartition(country, 3);
            }
        }
    }

    @Test
    void legacyOverlayNeverChangesSavedCountryOrPhysicalPlan() {
        var countries = CountryModel.generate(29, CountryConfig.defaults());
        var fingerprint = CitySitePlan.of(29, countries).fingerprint();
        for (Country country : countries) {
            for (int count = 2; count <= 4; count++) {
                checkPartition(country, count);
                var renamed = country.edited("New Nation", "New Capital", country.policy());
                assertEquals(LivingNationsPlan.provinces(country, count),
                        LivingNationsPlan.provinces(renamed, count));
            }
            assertEquals(96, country.cities().getFirst().radius());
        }
        assertEquals(fingerprint, CitySitePlan.of(29, countries).fingerprint());
        assertEquals(new CountryConfig(8, 4096, 3), CountryConfig.defaults());
    }

    @Test
    void supportsOptionalMegacityWithoutChangingDefault() {
        var settings = new LivingNationsPlan.Settings(new CountryConfig(8, 16384, 3),
                3, 4096, 1024, 512);
        for (var country : LivingNationsPlan.preview(12, settings)) {
            assertEquals(2048, country.cities().getFirst().radius());
            checkPartition(country, 3);
        }
        assertEquals(1536, LivingNationsPlan.Settings.defaults().capitalWidth());
    }

    @Test
    void impossibleAndInvalidProfilesFailWithoutLegacyFallback() {
        assertThrows(IllegalArgumentException.class, () ->
                new LivingNationsPlan.Settings(CountryConfig.defaults(), 5, 1536, 1024, 512));
        assertThrows(IllegalArgumentException.class, () ->
                new LivingNationsPlan.Settings(CountryConfig.defaults(), 3, 513, 512, 128));
        assertThrows(IllegalArgumentException.class, () -> LivingNationsPlan.preview(0,
                new LivingNationsPlan.Settings(new CountryConfig(1, 1024, 3), 3, 1536, 1024, 512)));
        assertEquals(8, CountryModel.generate(0, CountryConfig.defaults()).size());
    }

    private static void checkPartition(Country country, int count) {
        var provinces = LivingNationsPlan.provinces(country, count);
        assertEquals(count, provinces.size());
        var b = country.bounds();
        long area = (long)(b.maxX() - b.minX()) * (b.maxZ() - b.minZ());
        assertEquals(area, provinces.stream().mapToLong(p ->
                (long)(p.bounds().maxX() - p.bounds().minX())
                        * (p.bounds().maxZ() - p.bounds().minZ())).sum());
        for (int i = 0; i < provinces.size(); i++) {
            var p = provinces.get(i);
            assertEquals(country.id() + "/" + i, p.key());
            for (int j = i + 1; j < provinces.size(); j++) {
                var other = provinces.get(j).bounds();
                var a = p.bounds();
                assertFalse(a.minX() < other.maxX() && a.maxX() > other.minX()
                        && a.minZ() < other.maxZ() && a.maxZ() > other.minZ());
            }
        }
        for (City city : country.cities()) {
            var province = LivingNationsPlan.provinceAt(provinces, city.x(), city.z()).orElseThrow();
            assertTrue(province.cityIds().contains(city.id()));
            assertTrue(province.bounds().containsFootprint(city.x(), city.z(), city.radius()));
        }
        assertEquals(country.cities().size(), provinces.stream().mapToInt(p -> p.cityIds().size()).sum());
        assertTrue(LivingNationsPlan.provinceAt(provinces, b.minX(), b.minZ()).isPresent());
        assertTrue(LivingNationsPlan.provinceAt(provinces, b.maxX(), b.maxZ()).isEmpty());
    }
}

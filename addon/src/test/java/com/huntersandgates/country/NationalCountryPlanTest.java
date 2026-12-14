package com.huntersandgates.country;

import java.util.List;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import static org.junit.jupiter.api.Assertions.*;

class NationalCountryPlanTest {
    @Test @ResourceLock(Resources.SYSTEM_PROPERTIES)
    void onlyFreshGeographicConstructionChangesAndExplicitDraftsWin() {
        String enabled="huntersgates.cityGeographicCandidate", plan="huntersgates.cityGeographicPlan";
        String previous=System.getProperty(enabled), selection=System.getProperty(plan);
        try {
            System.clearProperty(plan);
            System.clearProperty(enabled);
            var old = new CountryConfig(8,4096,3);
            assertEquals(old, CountryConfig.defaults());
            assertEquals(old.forNativeConstruction(true), CountryConfig.forCreation(null,true));
            System.setProperty(enabled,"true");
            assertEquals(old, CountryConfig.forCreation(null,false));
            assertEquals(new CountryConfig(1,4096,4).withLayout(CountryConfig.SettlementLayout.CITIES),
                    CountryConfig.forCreation(null,true));
            assertEquals(old.forNativeConstruction(true), CountryConfig.forCreation(old,true));
            var draft = new CountryConfig(3,8192,6,7,-11).withLayout(CountryConfig.SettlementLayout.TOWNS);
            assertEquals(draft, CountryConfig.forCreation(draft,true));
            System.setProperty(plan,"control");
            assertEquals(old.forNativeConstruction(true), CountryConfig.forCreation(null,true));
            assertEquals(draft, CountryConfig.forCreation(draft,true));
            assertThrows(IllegalArgumentException.class, () -> CountryConfig.geographicDefaults("typo"));
        } finally {
            if(previous==null)System.clearProperty(enabled);else System.setProperty(enabled,previous);
            if(selection==null)System.clearProperty(plan);else System.setProperty(plan,selection);
        }
    }

    @Test void aRegionalLotCannotConsumeTheOnlyDryCapitalRelocation() {
        var projection = new CountryGeography.Projection("mercator", 30);
        var config = CountryConfig.geographicDefaults("national").atOrigin(
                (int)projection.x(127.0),(int)projection.z(37.5));
        var countries = CountryGeography.generate(9L, config, projection);
        var capital = countries.getFirst().cities().getFirst();
        // The earlier 32-site native run used this exact east fallback. Only the
        // nine samples there are dry in this controlled survey.
        assertEquals(475443,capital.x());
        assertEquals(-145124,capital.z());
        var actual = CityTerrainSurvey.survey(9L, countries, (x,z) -> {
            boolean dry = x >= capital.x() && x <= capital.x()+2*capital.radius()
                    && Math.abs(z-capital.z()) <= capital.radius();
            return new CityTerrainSurvey.Heights(72, dry ? 72 : 75);
        });
        var decision = actual.decisions().getFirst();
        assertEquals(CityTerrainSurvey.Outcome.RELOCATED, decision.outcome());
        assertEquals(475955,decision.selectedX());
        assertEquals(-145124,decision.selectedZ());
        assertEquals(1,actual.admittedSiteCount());
        var denied = CityTerrainSurvey.survey(9L, countries, (x,z) -> new CityTerrainSurvey.Heights(72,75));
        assertEquals(0,denied.admittedSiteCount());
    }

    @Test void nationalSitesAreDeterministicOwnedPlansInBothProjections() {
        for (String mode : List.of("mercator","legacy")) {
            var projection = new CountryGeography.Projection(mode,30);
            var config = CountryConfig.geographicDefaults("national").atOrigin(
                    (int)projection.x(127.0),(int)projection.z(37.5));
            var countries = CountryGeography.generate(9L,config,projection);
            assertEquals(countries, CountryGeography.generate(9L,config,projection));
            assertEquals(1,countries.size());
            var country = countries.getFirst();
            assertEquals("KOR",country.geography().code());
            assertEquals(5,country.cities().size());
            for(int i=0;i<5;i++){
                var city=country.cities().get(i);
                assertEquals(i,city.id());
                assertEquals(i==0,city.capital());
                assertEquals(i==0?512:320,city.radius());
                assertTrue(country.containsFootprint(city.x(),city.z(),city.radius()));
                if (i>0) {
                    var capital=country.cities().getFirst();
                    int margin=2*capital.radius()+city.radius();
                    assertTrue(Math.abs(city.x()-capital.x())>margin || Math.abs(city.z()-capital.z())>margin);
                }
            }
        }
    }
}

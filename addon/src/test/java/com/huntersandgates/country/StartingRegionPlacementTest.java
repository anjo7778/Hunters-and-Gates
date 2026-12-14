package com.huntersandgates.country;

import java.util.List;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StartingRegionPlacementTest {
    @Test void keepsTellusOriginCapitalAndPortAndGivesTheSurveyOneLocalOption() {
        for (String mode : List.of("mercator","legacy")) {
            var projection = new CountryGeography.Projection(mode,30);
            for (int count : List.of(1,4)) {
                var config = new CountryConfig(count,4096,count==1 ? 4 : 3)
                        .forNativeConstruction(true).atOrigin(471170,
                                mode.equals("mercator") ? -150613 : (int)projection.z(37.56));
                var before = CountryGeography.generate(9,config,projection);
                var proposal = StartingRegionPlacement.propose(config,before);
                assertEquals(count,proposal.size());
                assertEquals(proposal,StartingRegionPlacement.propose(config,before));
                assertEquals(proposal,StartingRegionPlacement.propose(config,proposal));
                var previous = before.getFirst();
                var next = proposal.getFirst();
                assertSame(previous.geography(),next.geography());
                assertEquals("KOR",next.geography().code());
                assertEquals(before.subList(1,count),proposal.subList(1,count));
                assertEquals(previous,next.withSite(previous.cities().get(1)));
                var city = next.cities().get(1);
                assertNotEquals(previous.cities().get(1),city);
                assertTrue(next.containsFootprint(city.x(),city.z(),2*city.radius()));
                assertEquals(3*city.radius()+64, Math.hypot(city.x()-config.originX(),city.z()-config.originZ()));
                var survey = CityTerrainSurvey.survey(9,proposal,(x,z)->new CityTerrainSurvey.Heights(72,72));
                assertTrue(survey.admitted(0,1));
                assertEquals(survey.fingerprint(),CityTerrainSurvey.restore(9,survey.countries(),survey.decisions()).fingerprint());
                assertFalse(CityTerrainSurvey.survey(9,proposal,(x,z)->new CityTerrainSurvey.Heights(72,75)).admitted(0,1));
                // The fresh proposal must not rewrite creation-era records on reload.
                var saved = new CountryState(9,config,before);
                assertEquals(before,CountryState.restore(saved.save()).countries());
                var changed = new CountryState(9,config,proposal);
                assertEquals(proposal,CountryState.restore(changed.save()).countries());
            }
        }
    }

    @Test void noInventionAtSeaOrByDisplacingAReservedCoastalSite() {
        var projection = new CountryGeography.Projection("mercator",30);
        var config = CountryConfig.geographicDefaults("national").atOrigin(471170,-150613);
        var before = CountryGeography.generate(9,config,projection);
        assertSame(before,StartingRegionPlacement.propose(config.atOrigin(0,0),before));
        var small = new CountryConfig(1,4096,1).forNativeConstruction(true).atOrigin(471170,-150613);
        var two = CountryGeography.generate(9,small,projection);
        assertSame(two,StartingRegionPlacement.propose(small,two));
        var ordinary = CountryModel.generate(9,config);
        assertSame(ordinary,StartingRegionPlacement.propose(config,ordinary));
    }
}

package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.*;
import com.huntersandgates.worldgen.CitySitePlan;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GeographicCoastalPlacementTest {
    private static CountryModel.Country interior(String code,String mode){
        var projection=new CountryGeography.Projection(mode,30);
        var ref=new CountryGeography.Reference(code,CountryGeography.CATALOGUE_SHA256,projection);
        int x=(int)projection.x(ref.region().label().longitude()),z=(int)projection.z(ref.region().label().latitude());
        return new CountryModel.Country(0,ref.region().name(),"Assembly","Association",ref.bounds(),
                List.of(new CountryModel.City(0,"Capital",x,z,64,true),new CountryModel.City(1,"Regional",x+256,z,64,false)),
                CountryModel.Policy.defaults(),ref);
    }
    @Test void freshCoastalRegionalProposalRetainsWholeLandOwnershipAndOriginalIdentities(){
        for(var mode:List.of("legacy","mercator")){
            var original=interior("KOR",mode);var proposed=GeographicCoastalPlacement.propose(9,original);
            assertFalse(GeographicCoastalPlacement.hasCandidate(9,original,1),"The interior control must not already describe a coast");
            assertTrue(GeographicCoastalPlacement.hasCandidate(9,proposed,1),"Actual pinned coastal polygon must admit original harbor candidate geometry");
            assertNotEquals(original.cities().getLast(),proposed.cities().getLast());
            assertEquals(original.cities().getFirst(),proposed.cities().getFirst());
            assertEquals(original.geography(),proposed.geography());assertEquals(original.bounds(),proposed.bounds());
            var before=original.cities().getLast();var after=proposed.cities().getLast();
            assertEquals(before.id(),after.id());assertEquals(before.name(),after.name());assertEquals(before.radius(),after.radius());assertFalse(after.capital());
            assertTrue(proposed.containsFootprint(after.x(),after.z(),after.radius()));
            assertTrue(Math.hypot((double)before.x()-after.x(),(double)before.z()-after.z())<=16384);
            assertEquals(proposed,GeographicCoastalPlacement.propose(9,original));
            assertEquals(proposed,GeographicCoastalPlacement.propose(9,proposed));
        }
    }
    @Test void landlockedGeographyCannotAcquireASeaportFromItsPoliticalBoundary(){
        var original=interior("MNG","mercator");
        assertFalse(GeographicCoastalPlacement.hasCandidate(1,original,1));
        assertEquals(original,GeographicCoastalPlacement.propose(1,original));
    }
    @Test void singleCapitalAndLegacyRectangularLayoutsRemainUnchanged(){
        var original=interior("KOR","mercator");
        var capitalOnly=new CountryModel.Country(0,original.name(),original.government(),original.association(),original.bounds(),
                List.of(original.cities().getFirst()),original.policy(),original.geography());
        assertSame(capitalOnly,GeographicCoastalPlacement.propose(1,capitalOnly));
        var legacy=new CountryState(1,new CountryConfig(1,4096,1)).countries().getFirst();
        assertSame(legacy,GeographicCoastalPlacement.propose(1,legacy));
    }
    @Test void geometricProposalCannotTurnDryTerrainIntoAnAdmittedHarbor(){
        var country=GeographicCoastalPlacement.propose(9,interior("KOR","mercator"));
        assertTrue(GeographicCoastalPlacement.hasCandidate(9,country,1));
        var terrain=com.huntersandgates.worldgen.CityTerrainSurvey.survey(9,List.of(country),
                (x,z)->new com.huntersandgates.worldgen.CityTerrainSurvey.Heights(72,72));
        var geometry=CitySitePlan.of(9,terrain.countries());
        var roads=com.huntersandgates.transport.RoadNetworkPlan.create(9,terrain.countries(),geometry,terrain);
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        var water=new FullWaterFootprint.Source((x,z)->{throw new AssertionError("Dry samples cannot advance to complete vessel admission");},-64,320);
        var coasts=CoastalSurvey.survey(terrain.countries(),geometry,terrain,roads,(x,z)->{
            calls.incrementAndGet();return new com.huntersandgates.worldgen.CityTerrainSurvey.Heights(72,72);
        },water);
        assertTrue(calls.get()>0,"Exercise the existing real survey decision boundary");
        assertTrue(coasts.isEmpty(),"Geographic placement never grants water or harbor readiness");
    }
    @Test void sharedHarborCandidatesRetainOriginalOrderingDimensionsAndImmutability(){
        var legacy=new CountryModel.Country(0,"Test","Assembly","Association",new CountryModel.Bounds(-2048,-2048,2048,2048),
                List.of(new CountryModel.City(0,"Capital",0,0,64,true)),CountryModel.Policy.defaults());
        var site=CitySitePlan.of(1,List.of(legacy)).sites().getFirst();
        var candidates=CoastalSurvey.candidates(site);
        assertEquals(24,candidates.size());assertEquals(new InfrastructurePlan.Footprint(-32,-208,31,-177),candidates.getFirst());
        assertTrue(candidates.stream().allMatch(b->b.width()==64&&b.depth()==32));
        assertThrows(UnsupportedOperationException.class,()->candidates.clear());
    }
    @Test void geographicHarborSearchStaysOutsideEverySizedProtectedCityWithoutChangingLegacyGeometry(){
        for(int radius:List.of(64,160,320,640)){
            var country=new CountryModel.Country(0,"Test","Assembly","Association",new CountryModel.Bounds(-4096,-4096,4096,4096),
                    List.of(new CountryModel.City(0,"Capital",8,8,radius,true)),CountryModel.Policy.defaults());
            var site=CitySitePlan.of(1,List.of(country)).sites().getFirst();
            var boxes=CoastalSurvey.candidates(site,true);
            assertEquals(24,boxes.size());
            for(var box:boxes){
                assertEquals(64,box.width());assertEquals(32,box.depth());
                boolean intersects=box.minX()<=site.maxChunkX()*16+31&&box.maxX()>=site.minChunkX()*16-16
                        &&box.minZ()<=site.maxChunkZ()*16+31&&box.maxZ()>=site.minChunkZ()*16-16;
                assertFalse(intersects,"Geographic harbor proposals must clear the entire protected city, including its buffer");
            }
            assertEquals(CoastalSurvey.candidates(site,false),CoastalSurvey.candidates(site));
            assertThrows(UnsupportedOperationException.class,()->boxes.clear());
        }
    }
    @Test void freshGeneratedCountryLayoutKeepsItsCapitalsAndCompleteFootprints(){
        for(var mode:List.of("legacy","mercator")){
            var projection=new CountryGeography.Projection(mode,30);
            var config=new CountryConfig(2,4096,3,(int)projection.x(127),(int)projection.z(37),CountryConfig.SettlementLayout.CITIES);
            var countries=CountryGeography.generate(9,config,projection);
            assertEquals(2,countries.size());assertEquals(countries,CountryGeography.generate(9,config,projection));
            for(var country:countries){
                assertEquals(4,country.cities().size());assertEquals(0,country.cities().getFirst().id());
                for(var city:country.cities())assertTrue(country.containsFootprint(city.x(),city.z(),city.radius()));
            }
        }
    }
}

package com.huntersandgates.country;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.country.CountryGeography.*;

class CountryGeographyTest {
    private static List<Point> ring(double... numbers){var points=new java.util.ArrayList<Point>();for(int i=0;i<numbers.length;i+=2)points.add(new Point(numbers[i],numbers[i+1]));return points;}
    private static Region region(List<List<List<Point>>> polygons){return new Region("TST","Test",new Point(1,1),polygons);}
    @Test void fullFootprintRejectsAnInteriorHoleEvenWithFourLandCorners(){
        var r=region(List.of(List.of(ring(0,0,10,0,10,10,0,10,0,0),ring(4,4,6,4,6,6,4,6,4,4))));
        assertTrue(r.contains(2,2));assertFalse(r.contains(5,5));
        assertTrue(r.containsRectangle(1,1,3,3));assertFalse(r.containsRectangle(3,3,7,7));
    }
    @Test void concaveBoundaryCannotCutThroughAnAcceptedFootprint(){
        var r=region(List.of(List.of(ring(0,0,10,0,10,10,6,10,6,4,4,4,4,10,0,10,0,0))));
        assertTrue(r.contains(1,9));assertTrue(r.contains(9,9));assertFalse(r.containsRectangle(1,1,9,9));
    }
    @Test void separateIslandsDoNotClaimTheSeaBetweenThem(){
        var r=region(List.of(List.of(ring(0,0,2,0,2,2,0,2,0,0)),List.of(ring(8,0,10,0,10,2,8,2,8,0))));
        assertTrue(r.contains(1,1));assertTrue(r.contains(9,1));assertFalse(r.contains(5,1));assertFalse(r.containsRectangle(1,0.5,9,1.5));
    }
    @Test void antimeridianRingDoesNotClaimTheOppositeHemisphere(){
        var r=region(List.of(List.of(ring(179,-1,-179,-1,-179,1,179,1,179,-1))));
        assertTrue(r.contains(179.5,0));assertTrue(r.contains(-179.5,0));assertFalse(r.contains(0,0));
        assertTrue(r.containsRectangle(179.1,-0.5,179.8,0.5));assertFalse(r.containsRectangle(-1,-0.5,1,0.5));
    }
    @Test void pinnedCatalogueRetainsAll242RegionsAndKnownEnclave(){
        assertEquals(242,CountryGeography.catalogue().size());
        assertTrue(CountryGeography.catalogue().get("JPN").contains(139.69,35.67));
        assertFalse(CountryGeography.catalogue().get("JPN").contains(135,20));
        assertFalse(CountryGeography.catalogue().get("ZAF").contains(28.23,-29.61));
        assertTrue(CountryGeography.catalogue().get("LSO").contains(28.23,-29.61));
    }
    @Test void bothNativeProjectionModesRoundTrip(){
        for(String mode:List.of("legacy","mercator"))for(double scale:List.of(1.0,30.0,1000.0)){
            var projection=new Projection(mode,scale);
            assertEquals(139.69,projection.longitude(projection.x(139.69)),1e-9);
            assertEquals(35.67,projection.latitude(projection.z(35.67)),1e-9);
        }
    }
    @Test void referencePinsCatalogueAndRejectsNonfiniteOrForeignCoordinates(){
        assertThrows(IllegalArgumentException.class,()->new Reference("JPN","changed",new Projection("mercator",30)));
        assertThrows(IllegalArgumentException.class,()->new Reference("XXX",CountryGeography.CATALOGUE_SHA256,new Projection("mercator",30)));
        var ref=new Reference("JPN",CountryGeography.CATALOGUE_SHA256,new Projection("mercator",30));
        assertFalse(ref.contains(Double.NaN,0));assertFalse(ref.contains(2_000_001,0));
        assertTrue(ref.contains(ref.projection().x(139.69),ref.projection().z(35.67)));
    }
    @Test void ringMustBeClosedAndCatalogueCollectionsAreImmutable(){
        assertThrows(IllegalArgumentException.class,()->region(List.of(List.of(ring(0,0,1,0,1,1,0,1)))));
        assertThrows(UnsupportedOperationException.class,()->CountryGeography.catalogue().clear());
        assertThrows(UnsupportedOperationException.class,()->CountryGeography.catalogue().get("JPN").polygons().clear());
    }
    @Test void newRealCountriesHaveStableIdsAndCompleteLandFootprints(){
        var projection=new Projection("mercator",30);
        var config=new CountryConfig(4,4096,3,(int)projection.x(139.69),(int)projection.z(35.67),CountryConfig.SettlementLayout.CITIES);
        var countries=CountryGeography.generate(9,config,projection);
        assertEquals(countries,CountryGeography.generate(9,config,projection));
        assertEquals(4,countries.size());
        for(int id=0;id<countries.size();id++){
            var country=countries.get(id);assertEquals(id,country.id());assertNotNull(country.geography());
            for(var city:country.cities())assertTrue(country.geography().containsRectangle(city.x()-city.radius(),city.z()-city.radius(),city.x()+city.radius(),city.z()+city.radius()));
        }
        var plan=com.huntersandgates.worldgen.CitySitePlan.of(9,countries);
        assertEquals(16,plan.siteCount());
        for(var site:plan.sites())assertEquals(site,plan.cityAtChunk(Math.floorDiv(site.centerX(),16),Math.floorDiv(site.centerZ(),16)).orElseThrow());
    }
    @Test void geographicCheckpointRoundtripKeepsReferencesAndRejectsErasedOwnership(){
        var projection=new Projection("legacy",30);
        var config=new CountryConfig(2,4096,0,(int)projection.x(139),(int)projection.z(36),CountryConfig.SettlementLayout.TOWNS);
        var state=new CountryState(7,config,CountryGeography.generate(7,config,projection));
        String saved=CountryCodec.write(state);
        assertEquals(state.save(),CountryCodec.read(saved).save());
        var raw=com.google.gson.JsonParser.parseString(saved).getAsJsonObject();
        for(var value:raw.getAsJsonArray("countries"))value.getAsJsonObject().remove("geography");
        assertThrows(IllegalArgumentException.class,()->CountryCodec.read(raw.toString()));
    }
    @Test void storedLegacyCountriesRetainOriginalRectangularGeometry(){
        var state=new CountryState(1,new CountryConfig(2,4096,1));
        assertTrue(state.countries().stream().allMatch(c->c.geography()==null));
        assertEquals(state.save(),CountryCodec.read(CountryCodec.write(state)).save());
    }
    @Test void full32CountryLimitIsIndependentOfThe242EntryCatalogue(){
        var projection=new Projection("mercator",1000);
        var config=new CountryConfig(32,4096,0,0,0,CountryConfig.SettlementLayout.LEGACY);
        var countries=CountryGeography.generate(4,config,projection);
        assertEquals(32,countries.size());assertEquals(32,countries.stream().map(c->c.geography().code()).distinct().count());
    }

    private static CountryModel.Country actualCountry(int id,String code,double lon,double lat){
        var projection=new Projection("mercator",30);var reference=new Reference(code,CountryGeography.CATALOGUE_SHA256,projection);
        return new CountryModel.Country(id,reference.region().name(),"Assembly","Association",reference.bounds(),
                List.of(new CountryModel.City(0,"Capital site",(int)projection.x(lon),(int)projection.z(lat),64,true)),CountryModel.Policy.defaults(),reference);
    }
    @Test void disconnectedRealIslandsDoNotAcquireFictionalBorderRoads(){
        var countries=List.of(actualCountry(0,"JPN",138.18,36.65),actualCountry(1,"KOR",127.38,36.35));
        var geometry=com.huntersandgates.worldgen.CitySitePlan.of(5,countries);
        var roads=com.huntersandgates.transport.RoadNetworkPlan.create(5,countries,geometry,null);
        assertTrue(roads.edges().stream().noneMatch(e->e.kind()==com.huntersandgates.transport.RoadNetworkPlan.EdgeKind.BORDER_CROSSING));
        assertTrue(roads.plannedRoute(new com.huntersandgates.transport.RoadNetworkPlan.SiteKey(0,0),new com.huntersandgates.transport.RoadNetworkPlan.SiteKey(1,0)).isEmpty());
        assertEquals(roads.snapshot(),com.huntersandgates.transport.RoadNetworkPlan.restore(roads.snapshot(),countries,geometry,null).snapshot());
    }
    @Test void realSharedBorderIsUsedInsteadOfTouchingBoundingRectangles(){
        var countries=List.of(actualCountry(0,"FRA",2.35,48.85),actualCountry(1,"DEU",13.4,52.5));
        var borders=CountryGeography.borderCandidates(countries.get(0),countries.get(1));assertFalse(borders.isEmpty());
        for(var border:borders){assertTrue(countries.get(0).contains(border.firstX(),border.firstZ()));assertTrue(countries.get(1).contains(border.secondX(),border.secondZ()));}
        var geometry=com.huntersandgates.worldgen.CitySitePlan.of(6,countries);
        var roads=com.huntersandgates.transport.RoadNetworkPlan.create(6,countries,geometry,null);
        assertTrue(roads.edges().stream().anyMatch(e->e.kind()==com.huntersandgates.transport.RoadNetworkPlan.EdgeKind.BORDER_CROSSING));
        assertTrue(roads.edges().stream().allMatch(e->e.state()==com.huntersandgates.transport.RoadNetworkPlan.CorridorState.UNSURVEYED));
    }

    @Test void sharedBorderContinuityCannotSkipAnUnsampledForeignSliver(){
        var a=region(List.of(List.of(ring(0,0,2,0,2,2,0,2,0,0),ring(1.00001,0.5,1.00002,0.5,1.00002,1.5,1.00001,1.5,1.00001,0.5))));
        var b=region(List.of(List.of(ring(3,0,4,0,4,2,3,2,3,0))));
        assertFalse(CountryGeography.regionsCoverSegment(a,b,0.5,1,1.5,1));
        assertTrue(CountryGeography.regionsCoverSegment(a,b,0.5,0.1,1.5,0.1));
    }

}

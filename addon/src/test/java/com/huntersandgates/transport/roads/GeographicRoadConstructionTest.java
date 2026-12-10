package com.huntersandgates.transport.roads;
import com.huntersandgates.country.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GeographicRoadConstructionTest {
    private record Fixture(RoadNetworkPlan roads,CitySitePlan cities,CityTerrainSurvey.Result terrain){}
    private Fixture fixture(){return fixture(false);}
    private Fixture fixture(boolean unsuitableSecond){
        var projection=new CountryGeography.Projection("mercator",30);var countries=new ArrayList<CountryModel.Country>();
        String[] codes={"JPN","KOR"};double[] lon={139.69,126.97},lat={35.67,37.56};
        for(int i=0;i<2;i++){
            var ref=new CountryGeography.Reference(codes[i],CountryGeography.CATALOGUE_SHA256,projection);
            countries.add(new CountryModel.Country(i,codes[i],"Council","Hunters",ref.bounds(),List.of(new CountryModel.City(0,"Capital",(int)projection.x(lon[i]),(int)projection.z(lat[i]),96,true)),CountryModel.Policy.defaults(),ref));
        }
        int secondX=countries.get(1).cities().getFirst().x();
        var terrain=CityTerrainSurvey.survey(17,countries,(x,z)->unsuitableSecond&&Math.abs((long)x-secondX)<512?new CityTerrainSurvey.Heights(50,64):new CityTerrainSurvey.Heights(72,72));var cities=CitySitePlan.of(17,terrain.countries());
        return new Fixture(RoadNetworkPlan.create(17,terrain.countries(),cities,terrain,ProviderStreetLayout.anchors(cities,terrain)),cities,terrain);
    }
    @Test void twoRealDisconnectedLandNetworksConstructAndRestoreWithoutInventedBridge(){
        var f=fixture();assertTrue(f.roads.edges().stream().noneMatch(e->e.kind()==RoadNetworkPlan.EdgeKind.INTERNATIONAL));
        var streets=ProviderStreetLayout.streets(f.cities,f.terrain);
        var plan=RoadConstructionPlan.create(f.roads,f.cities,f.terrain,List.of(),streets,(x,z)->new CityTerrainSurvey.Heights(72,72));
        Map<Integer,List<Integer>> adjacent=new HashMap<>();for(var edge:plan.snapshot().spans()){
            adjacent.computeIfAbsent(edge.from(),unused->new ArrayList<>()).add(edge.to());adjacent.computeIfAbsent(edge.to(),unused->new ArrayList<>()).add(edge.from());
        }
        var reached=new HashSet<Integer>();int components=0;
        for(int i=0;i<plan.vertices().size();i++)if(reached.add(i)){components++;var queue=new ArrayDeque<Integer>();queue.add(i);while(!queue.isEmpty())for(int next:adjacent.getOrDefault(queue.remove(),List.of()))if(reached.add(next))queue.add(next);}
        assertEquals(2,components,"Independent physical networks remain independent");
        assertEquals(plan.snapshot(),RoadConstructionPlan.restore(plan.snapshot(),f.roads,f.cities,f.terrain,List.of(),streets).snapshot());
    }
    @Test void geographyDoesNotAuthorizeAnOrphanStreetInsideAnOtherwiseValidCity(){
        var f=fixture();var city=f.cities.sites().getFirst();var a=new Point(city.minChunkX()*16+2,city.minChunkZ()*16+2);
        var orphan=new RoadConstructionPlan.LocalStreet(new SiteKey(city.countryId(),city.cityId()),a,new Point(a.x()+2,a.z()));
        assertThrows(IllegalArgumentException.class,()->RoadConstructionPlan.create(f.roads,f.cities,f.terrain,List.of(),List.of(orphan),(x,z)->new CityTerrainSurvey.Heights(72,72)));
    }
    @Test void originalRoadsAroundAnUnadmittedSettlementDoNotGrantBuildingOrServiceAdmission(){
        var f=fixture(true);assertTrue(f.terrain.admitted(0,0));assertFalse(f.terrain.admitted(1,0));
        assertTrue(f.roads.nodes().stream().anyMatch(n->n.countryId()==1&&n.kind()==RoadNetworkPlan.NodeKind.CITY_JUNCTION&&n.admission()==RoadNetworkPlan.Admission.UNSUITABLE));
        var streets=ProviderStreetLayout.streets(f.cities,f.terrain);assertTrue(streets.stream().allMatch(s->s.city().countryId()==0));
        var plan=RoadConstructionPlan.create(f.roads,f.cities,f.terrain,List.of(),streets,(x,z)->new CityTerrainSurvey.Heights(72,72));
        assertTrue(plan.cityGrade(0,0).isPresent());assertTrue(plan.cityGrade(1,0).isEmpty(),"A road is not approval for a physical city");
        assertEquals(plan.snapshot(),RoadConstructionPlan.restore(plan.snapshot(),f.roads,f.cities,f.terrain,List.of(),streets).snapshot());
        var rejected=f.cities.sites().stream().filter(c->c.countryId()==1).findFirst().orElseThrow();
        var forbidden=new RoadConstructionPlan.LocalStreet(new SiteKey(1,0),new Point(rejected.centerX(),rejected.centerZ()),new Point(rejected.centerX()+16,rejected.centerZ()));
        assertThrows(IllegalArgumentException.class,()->RoadConstructionPlan.create(f.roads,f.cities,f.terrain,List.of(),List.of(forbidden),(x,z)->new CityTerrainSurvey.Heights(72,72)));
    }

}

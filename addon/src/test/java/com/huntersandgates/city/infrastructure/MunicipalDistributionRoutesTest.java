package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.worldgen.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Original saved route geometry only; no constructed or operating network claim. */
final class MunicipalDistributionRoutesTest {
    private record Fixture(InfrastructurePlan infrastructure,RoadConstructionPlan roads,RoadNetworkPlan graph,CitySitePlan cities){}
    private static Fixture fixture(long seed,boolean services,boolean access){
        var countries=new CountryState(seed,new CountryConfig(2,1024,0,1_300_000,1_300_000));
        var terrain=CityTerrainSurvey.survey(seed,countries.countries(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var graph=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var infrastructure=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,graph,List.of(),true,true,true).withMunicipalDistricts();
        if(services)infrastructure=infrastructure.withMunicipalServices();
        var spurs=access?RoadAccessPlanner.create(graph,List.of(),infrastructure,terrain.countries(),terrain):List.<RoadConstructionPlan.AccessSpur>of();
        var roads=RoadConstructionPlan.create(graph,cities,terrain,spurs,List.of(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        return new Fixture(infrastructure,roads,graph,cities);
    }
    @Test void routesUseOnlyOriginalLocalRoadSpansAndExactSavedFacilityAccess(){
        var f=fixture(223,true,true);var plan=MunicipalDistributionRoutes.create(f.infrastructure,f.roads,f.graph,f.cities);
        assertFalse(plan.routes().isEmpty(),"At least one actual full-policy connection uses its saved roads: holds="+plan.held()+", sources="
                +f.infrastructure.facilities().stream().filter(v->v.municipalServices()&&v.kind()==FacilityKind.GOVERNMENT).map(v->v.id()+":"+v.entrance()+":vertex="
                +f.roads.vertices().stream().anyMatch(n->n.point().x()==v.entrance().getX()&&n.point().z()==v.entrance().getZ())+":access="
                +f.roads.snapshot().access().stream().filter(a->a.id().equals(v.id())).toList()).toList());
        assertEquals(plan,MunicipalDistributionRoutes.create(f.infrastructure,f.roads,f.graph,f.cities));
        assertEquals(f.infrastructure.fingerprint(),plan.infrastructure());assertEquals(f.roads.fingerprint(),plan.roads());
        for(var route:plan.routes()){
            var source=f.infrastructure.facility(route.source()).orElseThrow();var target=f.infrastructure.facility(route.destination()).orElseThrow();
            assertEquals(FacilityKind.GOVERNMENT,source.kind());assertEquals(source.site(),target.site());assertEquals(source.site(),route.site());
            assertEquals(source.entrance().getX(),route.vertices().getFirst().point().x());assertEquals(source.entrance().getZ(),route.vertices().getFirst().point().z());
            assertEquals(target.entrance().getX(),route.vertices().getLast().point().x());assertEquals(target.entrance().getZ(),route.vertices().getLast().point().z());
            var admitted=admittedSteps(f,route.site());
            long distance=0;
            for(int i=0;i<route.vertices().size();i++){
                var vertex=route.vertices().get(i);assertTrue(f.roads.vertices().contains(vertex));
                if(i==0)continue;
                var a=route.vertices().get(i-1).point();var b=vertex.point();
                assertTrue(f.roads.coversCenterline(a,b));
                int from=f.roads.vertices().indexOf(route.vertices().get(i-1)),to=f.roads.vertices().indexOf(vertex);
                assertTrue(f.roads.spans().contains(new RoadConstructionPlan.Span(Math.min(from,to),Math.max(from,to))));
                int count=Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z()),dx=Integer.compare(b.x(),a.x()),dz=Integer.compare(b.z(),a.z());
                for(int step=0;step<count;step++)assertTrue(admitted.contains(stepKey(a.x()+step*dx,a.z()+step*dz,a.x()+(step+1)*dx,a.z()+(step+1)*dz)),"Every individual step belongs to original same-city local road, native street or exact facility access");
                distance+=Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z());
            }
            assertEquals(distance,route.blocks());assertFalse(plan.held().containsKey(route.destination()));
        }
        long enrolled=f.infrastructure.facilities().stream().filter(v->v.municipalServices()&&v.kind()!=FacilityKind.GOVERNMENT).count();
        assertEquals(enrolled,plan.routes().size()+plan.held().size(),"Every original enrolled consumer is routed or explicitly held");
        assertThrows(UnsupportedOperationException.class,()->plan.routes().clear());assertThrows(UnsupportedOperationException.class,()->plan.held().clear());
    }
    @Test void absentOriginalAccessNeverManufacturesAConnectionAndOldPoliciesStayUnchanged(){
        var missing=fixture(223,true,false);var plan=MunicipalDistributionRoutes.create(missing.infrastructure,missing.roads,missing.graph,missing.cities);
        assertTrue(plan.routes().isEmpty());assertFalse(plan.held().isEmpty());
        assertTrue(plan.held().values().stream().allMatch(v->v==MunicipalDistributionRoutes.Hold.SOURCE_ACCESS_MISSING));
        var old=fixture(223,false,true);var untouched=MunicipalDistributionRoutes.create(old.infrastructure,old.roads,old.graph,old.cities);
        assertTrue(untouched.routes().isEmpty()&&untouched.held().isEmpty());
    }
    @Test void foreignSavedGeometryCannotAuthorizeDistribution(){
        var first=fixture(223,true,true);var foreign=fixture(224,true,true);
        assertThrows(IllegalArgumentException.class,()->MunicipalDistributionRoutes.create(first.infrastructure,foreign.roads,first.graph,first.cities));
        assertThrows(IllegalArgumentException.class,()->MunicipalDistributionRoutes.create(first.infrastructure,first.roads,first.graph,foreign.cities));
        assertThrows(IllegalArgumentException.class,()->MunicipalDistributionRoutes.create(first.infrastructure,first.roads,foreign.graph,first.cities));
    }
    @Test void conduitCoordinatesStayFaceConnectedDisjointAndInsideTheActualFrozenRoadOwner(){
        var f=fixture(223,true,true);var plan=MunicipalDistributionRoutes.create(f.infrastructure,f.roads,f.graph,f.cities);
        var geometry=new MunicipalConduitGeometry(plan,f.roads);long measured=0;
        var expectedChunks=new HashMap<Long,Set<MunicipalConduitGeometry.Cell>>();
        for(var route:plan.routes()){
            var power=geometry.corridor(route.destination(),MunicipalConduitGeometry.Channel.ELECTRICITY).orElseThrow();
            var water=geometry.corridor(route.destination(),MunicipalConduitGeometry.Channel.WATER).orElseThrow();
            assertFalse(power.isEmpty());assertFalse(water.isEmpty());
            var overlap=new HashSet<>(power);overlap.retainAll(water);assertTrue(overlap.isEmpty(),"The physical power and water channels never occupy the same block");
            for(var channel:MunicipalConduitGeometry.Channel.values())for(var cell:channel==MunicipalConduitGeometry.Channel.ELECTRICITY?power:water)
                expectedChunks.computeIfAbsent(chunkKey(Math.floorDiv(cell.getX(),16),Math.floorDiv(cell.getZ(),16)),ignored->new HashSet<>()).add(new MunicipalConduitGeometry.Cell(cell,channel));
            for(var cells:List.of(power,water)){
                assertTrue(cells.size()<=2*route.blocks()+1&&cells.size()<=MunicipalConduitGeometry.MAX_CELLS);
                for(int i=0;i<cells.size();i++){
                    var cell=cells.get(i);assertTrue(f.roads.reserved(cell.getX(),cell.getY(),cell.getZ()));
                    assertTrue(cell.getY()<f.roads.surface(cell.getX(),cell.getZ()).orElseThrow().floorY());
                    if(i>0){var previous=cells.get(i-1);assertEquals(1,Math.abs(previous.getX()-cell.getX())+Math.abs(previous.getY()-cell.getY())+Math.abs(previous.getZ()-cell.getZ()));}
                }
                assertThrows(UnsupportedOperationException.class,()->cells.clear());measured+=cells.size();
            }
        }
        assertTrue(measured>100,"Actual saved road routes produce nontrivial finite conduit coordinates");
        for(var entry:expectedChunks.entrySet()){
            int x=(int)(entry.getKey()>>32),z=(int)(long)entry.getKey();var actual=geometry.cellsInChunk(x,z);
            assertEquals(entry.getValue(),new HashSet<>(actual),"Each native chunk gets exactly the deduplicated whole-route cells, including all cross-chunk grade seams");
            assertEquals(actual.size(),new HashSet<>(actual).size());
            for(var cell:actual){assertEquals(x,Math.floorDiv(cell.position().getX(),16));assertEquals(z,Math.floorDiv(cell.position().getZ(),16));}
            assertThrows(UnsupportedOperationException.class,()->actual.clear());
        }
        assertTrue(geometry.cellsInChunk(Integer.MAX_VALUE,Integer.MIN_VALUE).isEmpty());
        assertTrue(geometry.corridor("f/0/0/shop/99",MunicipalConduitGeometry.Channel.WATER).isEmpty());
        var foreign=fixture(224,true,true);assertThrows(IllegalArgumentException.class,()->new MunicipalConduitGeometry(plan,foreign.roads));
        var missing=fixture(223,true,false);var held=MunicipalDistributionRoutes.create(missing.infrastructure,missing.roads,missing.graph,missing.cities);
        assertTrue(new MunicipalConduitGeometry(held,missing.roads).corridor(held.held().keySet().iterator().next(),MunicipalConduitGeometry.Channel.ELECTRICITY).isEmpty());
    }
    private static Set<String> admittedSteps(Fixture f,RoadNetworkPlan.SiteKey site){
        var paths=new ArrayList<List<RoadNetworkPlan.Point>>();
        for(var spur:f.roads.snapshot().access())if(spur.city().equals(site))paths.add(spur.waypoints());
        for(var street:f.roads.snapshot().streets())if(street.city().equals(site))paths.add(List.of(street.first(),street.second()));
        for(var edge:f.graph.edges())if(edge.kind()==RoadNetworkPlan.EdgeKind.LOCAL){
            var from=f.graph.nodes().stream().filter(n->n.id().equals(edge.from())).findFirst().orElseThrow();
            var to=f.graph.nodes().stream().filter(n->n.id().equals(edge.to())).findFirst().orElseThrow();
            if(from.countryId()==site.countryId()&&from.cityId()==site.cityId()&&to.countryId()==site.countryId()&&to.cityId()==site.cityId())paths.add(edge.waypoints());
        }
        var steps=new HashSet<String>();
        for(var path:paths)for(int i=1;i<path.size();i++){
            var a=path.get(i-1);var b=path.get(i);int count=Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z()),dx=Integer.compare(b.x(),a.x()),dz=Integer.compare(b.z(),a.z());
            for(int step=0;step<count;step++)steps.add(stepKey(a.x()+step*dx,a.z()+step*dz,a.x()+(step+1)*dx,a.z()+(step+1)*dz));
        }
        return steps;
    }
    private static String stepKey(int x,int z,int nextX,int nextZ){
        return x<nextX||x==nextX&&z<nextZ?x+":"+z+":"+nextX+":"+nextZ:nextX+":"+nextZ+":"+x+":"+z;
    }
    private static long chunkKey(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
}

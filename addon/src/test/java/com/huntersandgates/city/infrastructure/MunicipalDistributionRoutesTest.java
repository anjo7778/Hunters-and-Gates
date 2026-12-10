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
    @Test void explicitPhysicalPolicyKeepsReservationsAndOlderSavedPoliciesWithoutImplicitUpgrade(){
        var f=fixture(223,true,true);var current=f.infrastructure.withMunicipalDistribution();
        assertNotEquals(f.infrastructure.fingerprint(),current.fingerprint());
        assertEquals(current.fingerprint(),current.withMunicipalDistribution().fingerprint());
        assertEquals(current.fingerprint(),current.withMunicipalServices().fingerprint());assertEquals(current.fingerprint(),current.withMunicipalDistricts().fingerprint());
        for(var before:f.infrastructure.facilities()){
            var after=current.facility(before.id()).orElseThrow();assertEquals(before.footprint(),after.footprint());assertEquals(before.rooms(),after.rooms());assertEquals(before.groundY(),after.groundY());
            assertEquals(before.municipalServices(),after.municipalDistribution());
        }
        assertEquals(f.infrastructure.fingerprint(),current.withSavedTemplatePolicies(f.infrastructure).fingerprint());
        var source=current.facility("f/0/0/government/0").orElseThrow();
        assertThrows(IllegalArgumentException.class,()->new InfrastructurePlan.Facility("f/1/0/government/0",source.site(),source.kind(),source.footprint(),source.groundY(),source.facing(),source.templateId(),source.rooms()));
    }
    @Test void newPhysicalTemplateAuthorsExactlyItsInteriorCellsAndOriginalRoadHandoffs(){
        var f=fixture(223,true,true);var current=f.infrastructure.withMunicipalDistribution();
        var routes=MunicipalDistributionRoutes.create(current,f.roads,f.graph,f.cities);var geometry=new MunicipalConduitGeometry(routes,f.roads,current);
        for(var facility:current.facilities())if(facility.municipalDistribution()){
            var expected=new HashMap<net.minecraft.core.BlockPos,MunicipalConduitGeometry.Channel>();
            for(var cell:MunicipalFacilityConduits.create(current,f.roads,facility.id()).cells())expected.put(cell.position(),cell.channel());
            for(int y=facility.groundY()-4;y<=facility.groundY();y++)for(int z=facility.footprint().minZ();z<=facility.footprint().maxZ();z++)for(int x=facility.footprint().minX();x<=facility.footprint().maxX();x++){
                var point=new net.minecraft.core.BlockPos(x,y,z);assertEquals(expected.get(point),MunicipalFacilityConduits.templateChannel(facility,x,y,z));
            }
            boolean routed=routes.routes().stream().anyMatch(r->r.source().equals(facility.id())||r.destination().equals(facility.id()));
            if(routed)for(var cell:MunicipalFacilityConduits.create(current,f.roads,facility.id()).cells())if(!facility.footprint().contains(cell.position().getX(),cell.position().getZ()))
                assertTrue(geometry.cellsInChunk(Math.floorDiv(cell.position().getX(),16),Math.floorDiv(cell.position().getZ(),16)).contains(cell),"Every admitted exterior riser is actually included in the native own-road writer geometry");
        }
        var old=f.infrastructure.facility("f/0/0/government/0").orElseThrow();
        assertNull(MunicipalFacilityConduits.templateChannel(old,old.footprint().minX()+8,old.groundY(),old.footprint().minZ()+13));
    }
    @Test void exactPhysicalObservationFragmentsCoverOnlyAuthoredCellsAndBindTheirImmutableLayout(){
        var f=fixture(223,true,true);var current=f.infrastructure.withMunicipalDistribution();
        var layout=new MunicipalConduitNetworkLayout(current,f.roads,f.graph,f.cities);
        var second=new MunicipalConduitNetworkLayout(current,f.roads,f.graph,f.cities);
        assertEquals(layout.fingerprint(),second.fingerprint());assertEquals(layout.fragments(),second.fragments());assertTrue(layout.fingerprint().matches("[a-f0-9]{64}"));
        assertEquals(current.fingerprint(),layout.infrastructure());assertEquals(f.roads.fingerprint(),layout.roads());
        assertTrue(layout.fragments().size()>100&&layout.fragments().size()<=MunicipalConduitNetworkLayout.MAX_FRAGMENTS);
        var roadCells=new HashMap<Long,Set<MunicipalConduitGeometry.Cell>>();int index=0;
        for(var fragment:layout.fragments()){
            assertEquals(index++,fragment.index());var facility=current.facility(fragment.facility()).orElseThrow();int mask=0;
            var known=roadCells.computeIfAbsent(fragment.chunk(),key->new HashSet<>(layout.geometry().cellsInChunk((int)(key>>32),(int)(long)key)));
            for(var cell:fragment.cells()){
                assertEquals(fragment.chunk(),MunicipalConduitNetworkLayout.chunkKey(Math.floorDiv(cell.position().getX(),16),Math.floorDiv(cell.position().getZ(),16)));
                if((cell.authority()&MunicipalConduitNetworkLayout.FACILITY)!=0)assertTrue(facility.footprint().contains(cell.position().getX(),cell.position().getZ()));
                if((cell.authority()&MunicipalConduitNetworkLayout.ROAD)!=0)assertTrue(known.contains(new MunicipalConduitGeometry.Cell(cell.position(),cell.channel())));
                mask|=MunicipalConduitNetworkLayout.bit(cell.channel());
            }
            assertEquals(mask,fragment.mask());assertTrue(layout.chunks().get(fragment.chunk()).contains(fragment));
            assertThrows(UnsupportedOperationException.class,()->fragment.cells().clear());
        }
        for(var facility:current.facilities())if(facility.municipalDistribution()){
            for(var channel:MunicipalConduitGeometry.Channel.values()){
                if(facility.kind()==FacilityKind.GOVERNMENT){
                    int count=channel==MunicipalConduitGeometry.Channel.ELECTRICITY?MunicipalPowerFixtures.SERVICE_FEEDS:MunicipalWaterFixtures.SERVICE_CISTERNS;
                    for(int module=0;module<count;module++)assertFalse(layout.sourceModule(facility.id(),channel,module).isEmpty());
                }else if(layout.connectedReservation(facility.id())){
                    assertFalse(layout.connection(facility.id(),channel).isEmpty());
                    for(int fragment:layout.connection(facility.id(),channel))assertTrue((layout.fragments().get(fragment).mask()&MunicipalConduitNetworkLayout.bit(channel))!=0);
                }else assertTrue(layout.connection(facility.id(),channel).isEmpty());
            }
        }
        assertThrows(UnsupportedOperationException.class,()->layout.fragments().clear());assertThrows(UnsupportedOperationException.class,()->layout.chunks().clear());
        assertThrows(IllegalArgumentException.class,()->new MunicipalConduitNetworkLayout(f.infrastructure,f.roads,f.graph,f.cities));
    }
    @Test void sharedOriginalSpansKeepExactConsumerDependenciesWithoutCopyingWholeRoadsPerDestination(){
        var f=fixture(223,true,true);var infrastructure=f.infrastructure.withMunicipalDistribution();
        var layout=new MunicipalConduitNetworkLayout(infrastructure,f.roads,f.graph,f.cities);var uses=new HashMap<Integer,Set<String>>();
        int consumers=0;
        for(var facility:infrastructure.facilities())if(layout.connectedReservation(facility.id())){
            consumers++;
            for(var channel:MunicipalConduitGeometry.Channel.values()){
                var expected=new HashSet<>(layout.geometry().corridor(facility.id(),channel).orElseThrow());
                for(var branch:MunicipalFacilityConduits.create(infrastructure,f.roads,facility.id()).branches())if(branch.channel()==channel)expected.addAll(branch.cells());
                var actual=new HashSet<net.minecraft.core.BlockPos>();
                for(int index:layout.connection(facility.id(),channel)){
                    var fragment=layout.fragments().get(index);
                    if(fragment.key().startsWith("road/"))uses.computeIfAbsent(index,ignored->new HashSet<>()).add(facility.id());
                    for(var cell:fragment.cells())if(cell.channel()==channel)actual.add(cell.position());
                }
                assertEquals(expected,actual,"A shared original span never adds an unrelated side branch or drops a required native cell");
                var sections=layout.geometry().roadSections(facility.id(),channel);
                var cells=new HashSet<net.minecraft.core.BlockPos>();for(var section:sections)cells.addAll(section.cells());
                assertEquals(new HashSet<>(layout.geometry().corridor(facility.id(),channel).orElseThrow()),cells);
                for(var section:sections){assertThrows(UnsupportedOperationException.class,()->section.cells().clear());}
            }
        }
        assertTrue(consumers>10);assertTrue(uses.values().stream().anyMatch(ids->ids.size()>1),"Actual common trunks share the same persisted observation identity");
    }
    @Test void countryPartitionsKeepExactGlobalCellsDependenciesAndNativeConstructionAuthority(){
        var f=fixture(223,true,true);var infrastructure=f.infrastructure.withMunicipalDistribution();
        var global=new MunicipalConduitNetworkLayout(infrastructure,f.roads,f.graph,f.cities);
        var all=new TreeMap<String,MunicipalConduitNetworkLayout.Fragment>();
        for(int country=0;country<2;country++){
            var part=MunicipalConduitNetworkLayout.forCountry(infrastructure,f.roads,f.graph,f.cities,country);
            assertEquals(infrastructure.fingerprint(),part.infrastructure());assertEquals(global.roads(),part.roads());
            for(var fragment:part.fragments()){
                assertNull(all.put(fragment.key(),fragment));
                var original=global.fragments().stream().filter(v->v.key().equals(fragment.key())).findFirst().orElseThrow();
                assertEquals(original.cells(),fragment.cells());assertEquals(original.mask(),fragment.mask());assertEquals(original.facility(),fragment.facility());
            }
            for(var facility:infrastructure.facilities())if(facility.countryId()==country&&global.connectedReservation(facility.id())){
                for(var channel:MunicipalConduitGeometry.Channel.values()){
                    var expected=global.connection(facility.id(),channel).stream().map(i->global.fragments().get(i).key()).sorted().toList();
                    var actual=part.connection(facility.id(),channel).stream().map(i->part.fragments().get(i).key()).sorted().toList();assertEquals(expected,actual);
                }
            }
        }
        assertEquals(global.fragments().stream().map(MunicipalConduitNetworkLayout.Fragment::key).collect(java.util.stream.Collectors.toSet()),all.keySet());
        assertThrows(IllegalArgumentException.class,()->MunicipalConduitNetworkLayout.forCountry(infrastructure,f.roads,f.graph,f.cities,32));
    }
    @Test void roadMaintenancePermitCannotEscapeOriginalCountryCellOrConstructionOwners(){
        var f=fixture(223,true,true);var infrastructure=f.infrastructure.withCountryMunicipalDistribution();
        var network=new MunicipalConduitCountryNetwork(infrastructure,f.roads,f.graph,f.cities);
        var country=network.country(1);MunicipalRoadWorkAuthority.Permit permit=null;
        MunicipalConduitNetworkLayout.Fragment selected=null;MunicipalConduitNetworkLayout.Sample sample=null;
        for(var fragment:country.layout().fragments())for(var cell:fragment.cells()){
            var admitted=MunicipalRoadWorkAuthority.admit(infrastructure,f.roads,country,fragment,cell);
            admitted.ifPresent(value->assertEquals(FacilityKind.GOVERNMENT,infrastructure.facility(value.source()).orElseThrow().kind(),"Every road branch retains its original public plant as the worksite owner"));
            if(admitted.isPresent()&&permit==null){permit=admitted.get();selected=fragment;sample=cell;}
            if((cell.authority()&MunicipalConduitNetworkLayout.FACILITY)!=0)
                assertTrue(admitted.isEmpty(),"A road permit cannot reinterpret building authority");
        }
        assertNotNull(permit);assertTrue(permit.fragment()>=65536);
        assertTrue(MunicipalRoadWorkAuthority.matches(permit,infrastructure,f.roads,country));
        var rederived=new MunicipalConduitCountryNetwork(infrastructure,f.roads,f.graph,f.cities).country(1);
        assertTrue(MunicipalRoadWorkAuthority.matches(permit,infrastructure,f.roads,rederived),"Exact reload survives different transient fragment objects");
        assertFalse(MunicipalRoadWorkAuthority.matches(permit,infrastructure,f.roads,network.country(0)));
        var other=fixture(224,true,true);
        assertFalse(MunicipalRoadWorkAuthority.matches(permit,other.infrastructure.withCountryMunicipalDistribution(),f.roads,country));
        assertFalse(MunicipalRoadWorkAuthority.matches(permit,infrastructure,other.roads,country));
        var original=permit;var fragment=selected;var cell=sample;
        var copied=new MunicipalConduitNetworkLayout.Fragment(fragment.index(),fragment.key(),fragment.facility(),fragment.chunk(),fragment.mask(),fragment.cells());
        assertThrows(IllegalArgumentException.class,()->MunicipalRoadWorkAuthority.admit(infrastructure,f.roads,country,copied,cell));
        var moved=new MunicipalRoadWorkAuthority.Permit(original.infrastructure(),original.roads(),original.geometry(),original.country(),original.fragment(),original.source(),original.position().above(),original.channel());
        assertFalse(MunicipalRoadWorkAuthority.matches(moved,infrastructure,f.roads,country));
        var wrongChannel=new MunicipalRoadWorkAuthority.Permit(original.infrastructure(),original.roads(),original.geometry(),original.country(),original.fragment(),original.source(),original.position(),
                original.channel()==MunicipalConduitGeometry.Channel.WATER?MunicipalConduitGeometry.Channel.ELECTRICITY:MunicipalConduitGeometry.Channel.WATER);
        assertFalse(MunicipalRoadWorkAuthority.matches(wrongChannel,infrastructure,f.roads,country));
        assertThrows(IllegalArgumentException.class,()->new MunicipalRoadWorkAuthority.Permit(original.infrastructure(),original.roads(),original.geometry(),0,original.fragment(),original.source(),original.position(),original.channel()));
    }
    @Test void foreignSavedGeometryCannotAuthorizeDistribution(){
        var first=fixture(223,true,true);var foreign=fixture(224,true,true);
        assertThrows(IllegalArgumentException.class,()->MunicipalDistributionRoutes.create(first.infrastructure,foreign.roads,first.graph,first.cities));
        assertThrows(IllegalArgumentException.class,()->MunicipalDistributionRoutes.create(first.infrastructure,first.roads,first.graph,foreign.cities));
        assertThrows(IllegalArgumentException.class,()->MunicipalDistributionRoutes.create(first.infrastructure,first.roads,foreign.graph,first.cities));
    }
    @Test void everyOriginalSourceAndMeterGetsASeparatedFaceConnectedBranchInsideItsOwnReservation(){
        var f=fixture(223,true,true);int facilities=0,modules=0;
        for(var facility:f.infrastructure.facilities())if(facility.municipalServices()){
            var plan=MunicipalFacilityConduits.create(f.infrastructure,f.roads,facility.id());
            assertEquals(plan,MunicipalFacilityConduits.create(f.infrastructure,f.roads,facility.id()));
            assertEquals(MunicipalPowerFixtures.connectionPorts(facility).size()+MunicipalWaterFixtures.connectionPorts(facility).size(),plan.branches().size());
            if(facility.kind()==FacilityKind.GOVERNMENT)assertEquals(MunicipalPowerFixtures.SERVICE_FEEDS+MunicipalWaterFixtures.SERVICE_CISTERNS,plan.branches().size());
            var unique=new HashMap<net.minecraft.core.BlockPos,MunicipalConduitGeometry.Channel>();
            for(var branch:plan.branches()){
                var sourcePorts=branch.channel()==MunicipalConduitGeometry.Channel.ELECTRICITY?MunicipalPowerFixtures.connectionPorts(facility):MunicipalWaterFixtures.connectionPorts(facility);
                assertEquals(sourcePorts.get(branch.module()),branch.port());
                assertEquals(branch.port().below(),branch.cells().getFirst());
                assertEquals(new net.minecraft.core.BlockPos(facility.entrance().getX(),facility.groundY()-branch.channel().depth(),facility.entrance().getZ()),branch.cells().getLast());
                var previous=branch.port();
                for(var cell:branch.cells()){
                    assertEquals(1,Math.abs(cell.getX()-previous.getX())+Math.abs(cell.getY()-previous.getY())+Math.abs(cell.getZ()-previous.getZ()));previous=cell;
                    assertTrue(facility.footprint().contains(cell.getX(),cell.getZ())&&cell.getY()>=facility.minimumY()&&cell.getY()<=facility.groundY()
                            ||((cell.getX()==facility.entrance().relative(facility.facing()).getX()&&cell.getZ()==facility.entrance().relative(facility.facing()).getZ())
                                ||cell.getX()==facility.entrance().relative(facility.facing()).relative(facility.facing().getClockWise()).getX()&&cell.getZ()==facility.entrance().relative(facility.facing()).relative(facility.facing().getClockWise()).getZ())
                                &&cell.getY()>=facility.groundY()-4&&cell.getY()<=facility.groundY()&&f.roads.reserved(cell.getX(),cell.getY(),cell.getZ()));
                    if(facility.footprint().contains(cell.getX(),cell.getZ())){
                        assertTrue(cell.getY()>=facility.groundY()-2||cell.getX()==facility.entrance().getX()&&cell.getZ()==facility.entrance().getZ(),"Interior conduits stay in solid foundation/ceiling layers; only the original perimeter doorway has a deeper road socket");
                        if(facility.kind().training())assertFalse((cell.getX()==facility.footprint().minX()+5||cell.getX()==facility.footprint().minX()+6)
                                &&cell.getZ()>=facility.footprint().minZ()+4&&cell.getZ()<=facility.footprint().minZ()+14,"Original training stair access stays clear");
                    }
                    var old=unique.putIfAbsent(cell,branch.channel());assertTrue(old==null||old==branch.channel(),"Every water riser is physically separated from the electrical branches");
                }
                assertThrows(UnsupportedOperationException.class,()->branch.cells().clear());modules++;
            }
            var observed=new HashMap<net.minecraft.core.BlockPos,MunicipalConduitGeometry.Channel>();for(var cell:plan.cells())assertNull(observed.put(cell.position(),cell.channel()));
            assertEquals(unique,observed);assertTrue(observed.size()<=MunicipalFacilityConduits.MAX_CELLS);facilities++;
        }
        assertTrue(facilities>20&&modules>100,"Original complete municipal groups include real source branches and many primary facility handoffs");
        var legacy=fixture(223,false,true);var old=legacy.infrastructure.facilities().stream().filter(v->v.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
        assertTrue(MunicipalFacilityConduits.create(legacy.infrastructure,legacy.roads,old.id()).cells().isEmpty());
        var missing=fixture(223,true,false);var source=missing.infrastructure.facilities().stream().filter(v->v.municipalServices()&&v.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
        assertThrows(IllegalArgumentException.class,()->MunicipalFacilityConduits.create(missing.infrastructure,missing.roads,source.id()));
        assertEquals(f.roads.fingerprint(),legacy.roads.fingerprint(),"Retaining original facility reservations also retains their exact original road geometry");
        assertFalse(MunicipalFacilityConduits.create(f.infrastructure,legacy.roads,source.id()).cells().isEmpty());
        var foreign=fixture(224,true,true);
        assertThrows(IllegalArgumentException.class,()->MunicipalFacilityConduits.create(f.infrastructure,foreign.roads,source.id()));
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

package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.worldgen.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Only immutable access authority; actual excavation and travel are native obligations. */
final class MunicipalRoadAccessPlanTest {
    @Test void stairsUseOnlyTheExactOriginalRoadWithNoInventedSupportOrPrivateBuildingAccess(){
        long seed=223;var countries=new CountryState(seed,new CountryConfig(2,4096,0,1_300_000,1_300_000,CountryConfig.SettlementLayout.LARGE_CITIES));
        var terrain=CityTerrainSurvey.survey(seed,countries.countries(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var graph=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var infrastructure=InfrastructurePlan.createPerimeter(seed,terrain.countries(),cities,terrain,graph,List.of(),true,true,true).withCountryMunicipalDistribution();
        var spurs=RoadAccessPlanner.create(graph,List.of(),infrastructure,terrain.countries(),terrain);
        var roads=RoadConstructionPlan.create(graph,cities,terrain,spurs,List.of(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        var country=new MunicipalConduitCountryNetwork(infrastructure,roads,graph,cities).country(1);
        var clinic=infrastructure.facilities().stream().filter(f->f.countryId()==1&&f.kind()==FacilityKind.HOSPITAL&&country.layout().connectedReservation(f.id())).findFirst().orElseThrow();
        assertTrue(new MunicipalConduitNetworkLayout(infrastructure,roads,graph,cities).connectedReservation(clinic.id()),"The actual production planner admits the same original second-country native clinic in both exact views");
        String originalRoads=roads.fingerprint(),originalInfrastructure=infrastructure.fingerprint();int checked=0;
        search:for(var fragment:country.layout().fragments())for(var cell:fragment.cells()){
            var permit=MunicipalRoadWorkAuthority.admit(infrastructure,roads,country,fragment,cell).orElse(null);if(permit==null)continue;
            var plans=MunicipalRoadAccessPlan.candidates(permit,infrastructure,roads);
            assertEquals(plans,MunicipalRoadAccessPlan.candidates(permit,infrastructure,roads));
            for(var plan:plans){
                assertEquals(permit,plan.permit());
                assertTrue(plan.fingerprint().matches("[a-f0-9]{64}"));
                assertEquals(plan.fingerprint(),new MunicipalRoadAccessPlan.Plan(permit,plan.direction(),plan.floors(),plan.excavation()).fingerprint());
                for(var other:plans)if(!other.direction().equals(plan.direction()))assertNotEquals(plan.fingerprint(),other.fingerprint());assertEquals(permit.channel().depth(),plan.floors().size());
                assertTrue(plan.excavation().size()<=MunicipalRoadAccessPlan.MAX_CELLS);assertFalse(plan.excavation().contains(permit.position()));
                assertEquals(plan.floors().getFirst().above(),plan.entry());assertEquals(plan.floors().getLast().above(),plan.workStance());
                var actual=new ArrayList<>(plan.excavation());Collections.reverse(actual);assertEquals(actual,plan.backfill());
                for(int index=0;index<plan.floors().size();index++){
                    var floor=plan.floors().get(index);
                    assertTrue(roads.reserved(floor.getX(),floor.getY(),floor.getZ()));
                    assertTrue(infrastructure.at(floor.getX(),floor.getY(),floor.getZ()).isEmpty());
                    assertFalse(plan.excavation().contains(floor),"The access plan never removes its required original native support");
                    if(index>0){var prior=plan.floors().get(index-1);assertEquals(prior.getY()-1,floor.getY());assertEquals(1,Math.abs(prior.getX()-floor.getX())+Math.abs(prior.getZ()-floor.getZ()));}
                }
                for(var position:plan.excavation()){
                    assertTrue(roads.reserved(position.getX(),position.getY(),position.getZ()));
                    assertTrue(infrastructure.at(position.getX(),position.getY(),position.getZ()).isEmpty());
                }
                assertThrows(UnsupportedOperationException.class,()->plan.excavation().clear());
                assertThrows(UnsupportedOperationException.class,()->plan.floors().clear());checked++;
            }
            for(var safe:MunicipalRoadAccessPlan.repairCandidates(permit,infrastructure,roads)){
                assertEquals(permit.channel().depth()+1,safe.floors().size());
                assertEquals(permit.position().getY()+1,safe.workStance().getY(),"The native fault bottom has an adjacent ordinary one-block climb");
                assertEquals(1,Math.abs(safe.workStance().getX()-permit.position().getX())+Math.abs(safe.workStance().getZ()-permit.position().getZ()));
                assertFalse(safe.excavation().contains(permit.position()));assertTrue(safe.excavation().size()<=MunicipalRoadAccessPlan.MAX_CELLS);
                for(var floor:safe.floors()){assertFalse(safe.excavation().contains(floor));assertTrue(roads.reserved(floor.getX(),floor.getY(),floor.getZ()));assertTrue(infrastructure.at(floor.getX(),floor.getY(),floor.getZ()).isEmpty());}
                for(int index=1;index<safe.floors().size();index++)assertEquals(safe.floors().get(index-1).getY()-1,safe.floors().get(index).getY());
                assertTrue(MunicipalRoadAccessPlan.compatibleCandidates(permit,infrastructure,roads).contains(safe));
            }
            assertThrows(UnsupportedOperationException.class,()->plans.clear());
            if(checked>=32)break search;
        }
        assertTrue(checked>=16,"Actual original road reservations must admit nontrivial bounded access");
        assertEquals(originalRoads,roads.fingerprint());assertEquals(originalInfrastructure,infrastructure.fingerprint());
    }
}

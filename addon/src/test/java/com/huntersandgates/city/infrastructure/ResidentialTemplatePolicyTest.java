package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ResidentialTemplatePolicyTest {
    private record Plans(InfrastructurePlan legacy,InfrastructurePlan fresh){}
    private Plans plans(boolean capabilities){
        var countries=List.of(new Country(0,"Capital country","Republic","Hunters",new Bounds(-8192,-8192,8192,8192),
                List.of(new City(0,"Capital",0,0,96,true)),Policy.defaults()));
        var terrain=CityTerrainSurvey.survey(17,countries,(x,z)->new CityTerrainSurvey.Heights(80,80));
        var cities=CitySitePlan.of(17,terrain.countries());
        var roads=RoadNetworkPlan.create(17,terrain.countries(),cities,terrain);
        return new Plans(InfrastructurePlan.create(17,terrain.countries(),cities,terrain,roads,List.of(),capabilities,capabilities,capabilities),
                InfrastructurePlan.createFresh(17,terrain.countries(),cities,terrain,roads,List.of(),capabilities,capabilities,capabilities));
    }

    @Test void onlyFreshOrdinaryHomesOptInAndAllReservationsKeepTheirIdentity(){
        for(boolean capabilities:List.of(false,true)){
            var plans=plans(capabilities);var before=plans.legacy();var after=plans.fresh();
            assertEquals(before.facilities().size(),after.facilities().size());
            assertEquals(before.omissions(),after.omissions());
            int apartments=0,houses=0;
            for(var old:before.facilities()){
                var fresh=after.facility(old.id()).orElseThrow();
                boolean changed=InfrastructurePlan.TEMPLATE_POLICY.equals(old.templateId())
                        &&(old.kind()==FacilityKind.APARTMENT||old.kind()==FacilityKind.HOUSE);
                assertEquals(changed?InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY:old.templateId(),fresh.templateId());
                assertEquals(old,new InfrastructurePlan.Facility(fresh.id(),fresh.site(),fresh.kind(),fresh.footprint(),
                        fresh.groundY(),fresh.facing(),old.templateId(),fresh.rooms()));
                if(changed&&fresh.kind()==FacilityKind.APARTMENT)apartments++;
                if(changed&&fresh.kind()==FacilityKind.HOUSE)houses++;
            }
            assertTrue(apartments>0&&houses>0,"The admitted city has real ordinary homes to enroll");
            if(capabilities){
                assertEquals(5,after.powerFacilities().size());
                assertEquals(before.powerFacilities(),after.powerFacilities(),"The full v5 construction cohort stays frozen");
                assertEquals(before.repairSupplier(),after.repairSupplier());
            }
        }
    }

    @Test void restorationRetainsEitherExactLineageWithoutMigratingSavedRooms(){
        var plans=plans(true);
        assertNotEquals(plans.legacy().fingerprint(),plans.fresh().fingerprint());
        assertEquals(plans.legacy().fingerprint(),plans.fresh().withSavedTemplatePolicies(plans.legacy()).fingerprint());
        assertEquals(plans.fresh().fingerprint(),plans.legacy().withSavedTemplatePolicies(plans.fresh()).fingerprint());
    }

    @Test void householdPolicyCannotAdmitAnUnrelatedKindOrDifferentSize(){
        for(var kind:FacilityKind.values()){
            var box=new InfrastructurePlan.Footprint(0,0,kind.width()-1,kind.depth()-1);
            var id="f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0";
            if(kind==FacilityKind.APARTMENT||kind==FacilityKind.HOUSE){
                assertDoesNotThrow(()->new InfrastructurePlan.Facility(id,new SiteKey(0,0),kind,box,80,Direction.NORTH,
                        InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY,List.of()));
                var changed=new InfrastructurePlan.Footprint(0,0,kind.width(),kind.depth()-1);
                assertThrows(IllegalArgumentException.class,()->new InfrastructurePlan.Facility(id,new SiteKey(0,0),kind,changed,80,Direction.NORTH,
                        InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY,List.of()));
            }else assertThrows(IllegalArgumentException.class,()->new InfrastructurePlan.Facility(id,new SiteKey(0,0),kind,box,80,Direction.NORTH,
                    InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY,List.of()));
        }
    }
}

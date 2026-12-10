package com.huntersandgates.worldgen.provider;

import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

final class CityFacilityReservationTest {
    private InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z){
        var footprint=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,footprint,71,Direction.NORTH,
                InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,71));
    }
    @Test void airportEnvelopeKeepsEntireFootprintAndApproachClearance(){
        var request=CityFacilityReservation.of(facility(FacilityKind.AIRPORT,0,0));var envelope=request.envelope(8,2);
        assertEquals(32,request.clearance());assertEquals(8,envelope.radius());
        assertTrue((envelope.centerX()-envelope.radius())*16<=request.minX()-32);
        assertTrue((envelope.centerX()+envelope.radius())*16+15>=request.maxX()+32);
        assertTrue((envelope.centerZ()-envelope.radius())*16<=request.minZ()-32);
        assertTrue((envelope.centerZ()+envelope.radius())*16+15>=request.maxZ()+32);
    }
    @Test void negativeAndUnalignedCoordinatesRetainEveryRequestedColumn(){
        var request=CityFacilityReservation.of(facility(FacilityKind.HOSPITAL,-399,-337));var envelope=request.envelope(8,2);
        assertTrue((envelope.centerX()-envelope.radius())*16<=request.minX());
        assertTrue((envelope.centerX()+envelope.radius())*16+15>=request.maxX());
        assertTrue((envelope.centerZ()-envelope.radius())*16<=request.minZ());
        assertTrue((envelope.centerZ()+envelope.radius())*16+15>=request.maxZ());
    }
    @Test void landAdmissionCannotPretendToSupplyHarborOrOffshoreWater(){
        for(var kind:java.util.List.of(FacilityKind.PORT,FacilityKind.ISLAND_ESTATE))
            assertThrows(IllegalArgumentException.class,()->CityFacilityReservation.of(facility(kind,0,0)));
    }
    @Test void nativeRadiusLimitRejectsOversizeApproachesWithoutTruncation(){
        var request=new CityFacilityReservation("f/0/0/airport/0",0,0,255,255,71,120,64);
        assertThrows(IllegalArgumentException.class,()->request.envelope(8,2));
    }
    @Test void blendRingsAndDifferentHeightsAreStillConflictingReservations(){
        var first=new CityFacilityReservation.Envelope(-4,2,2,71,2);
        assertTrue(first.overlaps(new CityFacilityReservation.Envelope(4,2,2,75,2)));
        assertFalse(first.overlaps(new CityFacilityReservation.Envelope(5,2,2,71,2)));
    }
    @Test void corruptGeometryCannotEnterNativePlanning(){
        assertThrows(IllegalArgumentException.class,()->new CityFacilityReservation("f/0/0/airport/0",5,0,4,15,71,120,0));
        assertThrows(IllegalArgumentException.class,()->new CityFacilityReservation("f/0/0/airport/0",0,0,15,15,71,71,0));
        assertThrows(IllegalArgumentException.class,()->new CityFacilityReservation("another-owner",0,0,15,15,71,120,0));
    }
}

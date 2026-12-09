package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Original owner assignment/refusal tests. Actual native vehicle/cargo,
 * station, navigation, public pickup and fee evidence remain runtime gates. */
final class NativeRoadsidePoliceTest {
    private static final String HOME="native-building/"+"a".repeat(64),STATION="native-building/"+"b".repeat(64);
    private record Fixture(CityLifeState city,Civilian officer,Incident incident){}
    private static Fixture fixture(){
        var city=new CityLifeState();assertTrue(city.bind("c".repeat(64)));assertTrue(city.registerFacility(HOME,"HOUSE",0,0,"Original house"));
        assertTrue(city.registerFacility(STATION,"POLICE",0,0,"Qualified native police use"));
        var officer=city.civilians().stream().filter(c->c.job()==Job.CLERK).findFirst().orElseThrow();assertTrue(city.employ(officer.id(),STATION));
        officer.location=STATION;officer.routine=Routine.WORKING;officer.position=new Position(8,71,8);
        var incident=city.reportIncident(UUID.randomUUID(),IncidentKind.ROAD_ACCIDENT,0,0,"native-vehicle:"+UUID.randomUUID(),new Position(16,71,8),0);
        return new Fixture(city,officer,incident);
    }
    @Test void oneOriginalOfficerAssignmentPreservesMoneyPeopleJobsAndTheOriginalCodec(){
        var f=fixture();long money=f.city.totalGold(),funds=f.city.publicBalance(0),cash=f.city.business(STATION).cash();
        assertSame(f.officer,NativeRoadsidePolice.choose(f.city,f.incident,c->true));
        assertTrue(NativeRoadsidePolice.assign(f.city,f.incident,f.officer,0));
        assertEquals(IncidentStatus.RESPONDING,f.incident.status());assertEquals(STATION,f.incident.responder());
        assertEquals(java.util.Set.of(f.officer.id()),f.incident.workers());assertTrue(f.incident.affected().isEmpty());
        assertTrue(f.incident.shelter().isEmpty());assertTrue(f.incident.hospital().isEmpty());assertFalse(f.incident.nativeResolved());
        assertEquals(2,f.city.civilians().size());assertEquals(1,f.city.households().size());assertEquals(money,f.city.totalGold());
        assertEquals(funds,f.city.publicBalance(0));assertEquals(cash,f.city.business(STATION).cash());assertEquals(0,f.city.business(STATION).totalWages());
        assertTrue(NativeRoadsidePolice.assigned(f.city,f.incident,f.officer));
        String saved=CityLifeCodec.encode(f.city);var reopened=CityLifeCodec.decode(saved);
        assertTrue(NativeRoadsidePolice.assigned(reopened,reopened.incident(f.incident.id()),reopened.civilian(f.officer.id())));
        assertEquals(saved,CityLifeCodec.encode(reopened));
    }
    @Test void aMissingPhysicalWitnessCannotSelectAnOffscreenOriginalOfficer(){
        var f=fixture();String before=CityLifeCodec.encode(f.city);long revision=f.city.changes();
        assertNull(NativeRoadsidePolice.choose(f.city,f.incident,c->false));assertNull(NativeRoadsidePolice.choose(f.city,f.incident,null));
        assertEquals(before,CityLifeCodec.encode(f.city));assertEquals(revision,f.city.changes());
    }
    @Test void busyInjuredOffDutyAndUnemployedPeopleDoNotReplaceAnAvailableOfficer(){
        for(int mode=0;mode<7;mode++){
            var f=fixture();switch(mode){
                case 0->f.officer.health=15;case 1->f.officer.trip=UUID.randomUUID();case 2->f.officer.destination=HOME;
                case 3->f.officer.routine=Routine.HOME;case 4->f.officer.location=HOME;
                case 5->f.city.business(STATION).employees.remove(f.officer.id());case 6->f.officer.job=Job.CLERK;
            }
            assertNull(NativeRoadsidePolice.choose(f.city,f.incident,c->true),"mode "+mode);
            assertFalse(NativeRoadsidePolice.assign(f.city,f.incident,f.officer,0));assertTrue(f.incident.workers().isEmpty());
        }
    }
    @Test void realCasualtiesAndMedicalEvacuationKeepTheirExistingIncidentRequirements(){
        for(int mode=0;mode<6;mode++){
            var f=fixture();switch(mode){
                case 0->f.incident.affected.add(f.city.civilians().stream().filter(c->c!=f.officer).findFirst().orElseThrow().id());
                case 1->f.incident.hospital=HOME;case 2->f.incident.shelter=HOME;
                case 3->f.incident.nativeResolved=true;case 4->f.incident.status=IncidentStatus.EVACUATING;
                case 5->f.incident.status=IncidentStatus.CLOSED;
            }
            String before=CityLifeCodec.encode(f.city);
            assertFalse(NativeRoadsidePolice.unassigned(f.city,f.incident));assertFalse(NativeRoadsidePolice.assign(f.city,f.incident,f.officer,0));
            assertEquals(before,CityLifeCodec.encode(f.city));
        }
        var f=fixture();var fire=f.city.reportIncident(UUID.randomUUID(),IncidentKind.FIRE,0,0,"native-vehicle:"+UUID.randomUUID(),new Position(8,71,8),0);
        assertFalse(NativeRoadsidePolice.assign(f.city,fire,f.officer,0));
    }
    @Test void originalPublicStationAndSameCityEmploymentAreRequired(){
        for(int mode=0;mode<4;mode++){
            var f=fixture();var station=f.city.property(STATION);
            switch(mode){case 0->station.locked=true;case 1->station.renter=UUID.randomUUID();
                case 2->station.owner=new Owner(OwnerKind.PLAYER,UUID.randomUUID());
                case 3->{var foreign=f.city.reportIncident(UUID.randomUUID(),IncidentKind.ROAD_ACCIDENT,0,1,"native-vehicle:"+UUID.randomUUID(),new Position(16,71,8),0);assertFalse(NativeRoadsidePolice.assign(f.city,foreign,f.officer,0));continue;}}
            assertNull(NativeRoadsidePolice.choose(f.city,f.incident,c->true));assertFalse(NativeRoadsidePolice.assign(f.city,f.incident,f.officer,0));
        }
    }
    @Test void repeatedAssignmentAndDetachedOwnersCannotReserveAnotherWorker(){
        var f=fixture();assertTrue(NativeRoadsidePolice.assign(f.city,f.incident,f.officer,0));String once=CityLifeCodec.encode(f.city);
        assertFalse(NativeRoadsidePolice.assign(f.city,f.incident,f.officer,0));assertNull(NativeRoadsidePolice.choose(f.city,f.incident,c->true));assertEquals(once,CityLifeCodec.encode(f.city));
        var restored=CityLifeCodec.decode(once);assertFalse(NativeRoadsidePolice.assigned(f.city,restored.incident(f.incident.id()),f.officer));
        assertFalse(NativeRoadsidePolice.assigned(f.city,f.incident,restored.civilian(f.officer.id())));
        f.incident.nativeResolved=true;assertFalse(NativeRoadsidePolice.assigned(f.city,f.incident,f.officer));
    }
    @Test void operationalHoldsRetainTheOriginalAssignedOfficerUntilNativeResolution(){
        var f=fixture();assertTrue(NativeRoadsidePolice.assign(f.city,f.incident,f.officer,0));
        f.city.property(STATION).locked=true;f.officer.health=15;
        assertTrue(NativeRoadsidePolice.assigned(f.city,f.incident,f.officer));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(f.city));
        assertTrue(NativeRoadsidePolice.assigned(restored,restored.incident(f.incident.id()),restored.civilian(f.officer.id())));
        assertEquals(java.util.Set.of(f.officer.id()),restored.incident(f.incident.id()).workers());
        f.incident.nativeResolved=true;assertFalse(NativeRoadsidePolice.assigned(f.city,f.incident,f.officer));
    }
    @Test void malformedNativeIdentityAndRevisionExhaustionFailBeforeAssignment(){
        var f=fixture();var invalid=f.city.reportIncident(UUID.randomUUID(),IncidentKind.ROAD_ACCIDENT,0,0,"native-vehicle:not-a-uuid",new Position(8,71,8),0);
        assertNull(NativeRoadsidePolice.vehicle(invalid));assertFalse(NativeRoadsidePolice.assign(f.city,invalid,f.officer,0));
        f.city.changes=Long.MAX_VALUE;String before=CityLifeCodec.encode(f.city);
        assertFalse(NativeRoadsidePolice.assign(f.city,f.incident,f.officer,0));assertEquals(before,CityLifeCodec.encode(f.city));
    }
}

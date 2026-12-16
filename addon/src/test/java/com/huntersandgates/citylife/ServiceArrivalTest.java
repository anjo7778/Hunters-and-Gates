package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Owner;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.citylife.ImportedPremisesTest.*;
import static com.huntersandgates.citylife.ServiceArrival.*;
import static org.junit.jupiter.api.Assertions.*;

class ServiceArrivalTest {
    private final Position hall = pos(1), door = pos(2), feet = pos(3);
    private final ImportedRoom room = new ImportedRoom(feet,new Position(5,72,2),door,pos(4),pos(5));
    private Position desk = pos(2), obstruction;
    private boolean closed;
    private CityLifeState city = state();
    private final Survey survey = new Survey() {
        public Step step(Position p) {
            if (p.equals(obstruction)) return Step.BLOCKED;
            return p.equals(door) ? Step.DOOR : OPEN.step(p);
        }
        public boolean usable(Site site) { return !closed; }
        public ImportedRoom room(Site site) { return site.kind().residential() ? room : null; }
        public Position counter(Site site) { return desk; }
    };

    private static Position pos(int x) { return new Position(x,70,0); }

    private ImportedPremises dwelling(FacilityKind kind) {
        city.registerFacility("public","ASSOCIATION",0,0,"Public");
        var district = district(new Site("elm","1",kind,"Unit",DOOR,List.of(WALK,DOOR,hall,door,feet)));
        assertTrue(district.commission(city,ID,survey));
        return district;
    }

    @Test void operatingHospitalOffersOnlyReviewedFloorWithoutTreatmentOrDailyLimit() {
        var index = district(site(FacilityKind.HOSPITAL));
        assertTrue(HOSPITAL.candidate(index,survey,city,ID,ACTOR,10,p -> true).isEmpty());
        assertTrue(index.commission(city,ID,survey));
        city.recoveryUsedCycle.put(ACTOR,10L);
        city = CityLifeCodec.decode(CityLifeCodec.encode(city));
        var before = CityLifeCodec.encode(city);
        assertEquals(END,HOSPITAL.candidate(index,survey,city,ID,ACTOR,10,END::equals).orElseThrow());
        assertTrue(HOME.candidate(index,survey,city,ID,ACTOR,10,p -> true).isEmpty());
        assertTrue(HOSPITAL.candidate(index,survey,city,ID,ACTOR,10,null).isEmpty());
        assertTrue(HOSPITAL.candidate(index,survey,city,ID,ACTOR,10,p -> false).isEmpty());
        for (var blocked : List.of(WALK,DOOR,END)) {
            obstruction = blocked;
            assertTrue(HOSPITAL.candidate(index,survey,city,ID,ACTOR,10,p -> fail()).isEmpty());
        }
        obstruction = null;
        closed = true;
        assertTrue(HOSPITAL.candidate(index,survey,city,ID,ACTOR,10,p -> true).isEmpty());
        closed = false;
        desk = pos(5);
        assertTrue(HOSPITAL.candidate(index,survey,city,ID,ACTOR,10,p -> true).isEmpty());
        desk = null;
        assertTrue(HOSPITAL.candidate(index,survey,city,ID,ACTOR,10,p -> true).isEmpty());
        assertEquals(before,CityLifeCodec.encode(city));
    }

    @Test void homeRightsAreRecheckedOnReloadAndAtTheExactExpiryCycle() {
        var index = dwelling(FacilityKind.APARTMENT);
        city.property(ID).renter = ACTOR;
        city.property(ID).rentalUntil = 11;
        city = CityLifeCodec.decode(CityLifeCodec.encode(city));
        var before = CityLifeCodec.encode(city);
        assertEquals(feet,HOME.candidate(index,survey,city,ID,ACTOR,10,feet::equals).orElseThrow());
        assertTrue(HOME.candidate(index,survey,city,ID,new UUID(5,6),10,p -> true).isEmpty());
        assertTrue(HOME.candidate(index,survey,city,ID,ACTOR,11,p -> fail()).isEmpty());
        assertTrue(HOME.candidate(index,survey,city,ID,ACTOR,10,p -> false).isEmpty());
        obstruction = door;
        assertTrue(HOME.candidate(index,survey,city,ID,ACTOR,10,p -> true).isEmpty());
        assertEquals(before,CityLifeCodec.encode(city));
    }

    @Test void unfinishedApartmentRepairVetoesAnOtherwiseSafeHome() {
        var index = dwelling(FacilityKind.APARTMENT);
        var deed = city.property(ID);
        deed.renter = ACTOR;
        deed.rentalUntil = 11;
        var job = new UUID(11,12);
        city.repairs.put(job,new CityLifeState.RepairJob(job,ID,List.of(
                new CityLifeState.RepairBlock(door,"minecraft:oak_door",java.util.Map.of())),9));
        city = CityLifeCodec.decode(CityLifeCodec.encode(city));
        assertTrue(HOME.candidate(index,survey,city,ID,ACTOR,10,p -> fail()).isEmpty());
        city.repairs.get(job).cursor = 1;
        obstruction = door;
        assertTrue(HOME.candidate(index,survey,city,ID,ACTOR,10,p -> fail()).isEmpty());
        obstruction = null;
        assertEquals(feet,HOME.candidate(index,survey,city,ID,ACTOR,10,feet::equals).orElseThrow());
    }

    @Test void anOwnedHouseAlsoWaitsForRepairsOutsideItsEntrance() {
        var index = dwelling(FacilityKind.HOUSE);
        var deed = city.property(ID);
        deed.owner = Owner.player(ACTOR);
        deed.listed = false;
        var job = new UUID(5,19);
        city.repairs.put(job,new CityLifeState.RepairJob(job,ID,List.of(
                new CityLifeState.RepairBlock(new Position(6,71,1),"minecraft:stone",java.util.Map.of())),9));
        city = CityLifeCodec.decode(CityLifeCodec.encode(city));
        assertTrue(HOME.candidate(index,survey,city,ID,ACTOR,10,p -> fail()).isEmpty());
        city.repairs.get(job).cursor = city.repairs.get(job).restored = 1;
        assertEquals(feet,HOME.candidate(index,survey,city,ID,ACTOR,10,feet::equals).orElseThrow());
    }

    @Test void transferredHomeAndRevokedAccessDoNotSurviveAsCachedPermission() {
        var index = dwelling(FacilityKind.HOUSE);
        city.property(ID).owner = Owner.player(ACTOR);
        assertEquals(feet,HOME.candidate(index,survey,city,ID,ACTOR,9,feet::equals).orElseThrow());
        city.property(ID).owner = Owner.player(new UUID(7,8));
        city.property(ID).guests.add(ACTOR);
        assertTrue(HOME.candidate(index,survey,city,ID,ACTOR,9,feet::equals).isPresent());
        city.property(ID).guests.remove(ACTOR);
        city = CityLifeCodec.decode(CityLifeCodec.encode(city));
        assertTrue(HOME.candidate(index,survey,city,ID,ACTOR,9,p -> true).isEmpty());
    }

    @Test void aPaidHotelDoesNotBecomeAHomeOrHospital() {
        var index = dwelling(FacilityKind.HOTEL);
        city.property(ID).renter = ACTOR;
        city.property(ID).rentalUntil = 11;
        assertTrue(index.atService(city,ID,survey,feet,ACTOR,10));
        for (var purpose : ServiceArrival.values())
            assertTrue(purpose.candidate(index,survey,city,ID,ACTOR,10,p -> true).isEmpty());
    }
}

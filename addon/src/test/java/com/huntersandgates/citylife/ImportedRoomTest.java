package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.citylife.ImportedPremises.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.citylife.ImportedPremisesTest.*;

class ImportedRoomTest {
    private static Position p(int x,int y) { return new Position(x,y,0); }
    private final ImportedRoom room = new ImportedRoom(p(4,72),new Position(6,74,2),p(3,72),p(5,72),p(6,72));
    private final Site unit = new Site("elm","1",FacilityKind.APARTMENT,"Unit 1",DOOR,
            List.of(WALK,DOOR,p(1,71),p(2,72),p(3,72),p(4,72)));
    private final ImportedPremises index = district(unit);
    private final CityLifeState state = state();
    private final Map<Position,Step> changes = new HashMap<>();
    private final Survey survey = new Survey() {
        public Step step(Position pos) {
            if (changes.containsKey(pos)) return changes.get(pos);
            if (pos.equals(room.door())) return Step.DOOR;
            if (pos.x()==1 || pos.x()==2) return Step.UP_EAST;
            return OPEN.step(pos);
        }
        public boolean usable(Site s) { return room.fits(s); }
        public ImportedRoom room(Site s) { return room; }
    };

    @Test void aSingleBreachOrMissingBedDeniesReadiness() {
        var envelope = new HashMap<Position,ImportedRoom.Part>();
        assertTrue(room.intact((pos,part) -> envelope.put(pos,part)==null));
        assertEquals(100,envelope.size());
        for (var bad : envelope.keySet()) assertFalse(room.intact((pos,part) -> !bad.equals(pos)));
        assertFalse(room.protects(p(2,72)));
        assertTrue(room.protects(p(3,73)));
        assertFalse(room.protects(p(3,74)));
        assertThrows(IllegalArgumentException.class, () -> new ImportedRoom(room.min(),room.max(),
                room.door(),room.foot(),room.foot()));
    }

    @Test void rejectWrongWayStairsSideEntryAndBlockedThreshold() {
        state.registerFacility("public","ASSOCIATION",0,0,"Public");
        for (var step : List.of(Step.UP_NORTH,Step.UP_WEST,Step.BLOCKED,Step.FLOOR)) {
            changes.put(p(1,71),step);
            assertFalse(index.commission(state,ID,survey));
        }
        changes.clear();
        assertTrue(index.commission(state,ID,survey));
        changes.put(room.door(),Step.BLOCKED);
        assertFalse(index.ready(state,ID,survey));
    }

    @Test void bothHalvesAndInteriorRespectExpiryEvenAfterReload() {
        state.registerFacility("public","ASSOCIATION",0,0,"Public");
        assertTrue(index.commission(state,ID,survey));
        var deed = state.property(ID);
        deed.renter=ACTOR;
        deed.rentalUntil=12;
        var saved = CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(Boundary.OUTSIDE,index.boundary(saved,survey,p(2,72),ACTOR,12));
        for (var pos : List.of(room.door(),p(3,73),room.head(),unit.destination())) {
            assertEquals(Boundary.ALLOW,index.boundary(saved,survey,pos,ACTOR,11));
            assertEquals(Boundary.DENY,index.boundary(saved,survey,pos,ACTOR,12));
            assertEquals(Boundary.DENY,index.boundary(saved,survey,pos,new UUID(9,9),11));
        }
        changes.put(room.door(),Step.BLOCKED);
        assertEquals(Boundary.DENY,index.boundary(saved,survey,unit.destination(),ACTOR,11));
    }

    @Test void relocationRequiresTheWholeHouseholdAndNeverMutatesItsRecords() {
        state.registerFacility("house/1","HOUSE",0,0,"Original");
        var household = state.households().iterator().next();
        var members = household.members();
        assertTrue(index.commission(state,ID,survey));
        var target = state.property(ID);
        target.renter=members.getFirst();
        target.rentalUntil=21;
        assertTrue(ResidentialTenancy.confirm(state,index,survey,household.id(),ID,10).isEmpty());
        target.renter=null;
        target.rentalUntil=-1;
        target.owner=new Owner(OwnerKind.CIVILIAN,members.getFirst());
        target.listed=false;
        assertTrue(ResidentialTenancy.confirm(state,index,survey,household.id(),ID,10).isEmpty());
        target.guests.add(members.getLast());
        var before=CityLifeCodec.encode(state);
        var quote=ResidentialTenancy.confirm(state,index,survey,household.id(),ID,10).orElseThrow();
        assertEquals(before,CityLifeCodec.encode(state));
        var reopened=CityLifeCodec.decode(before);
        assertTrue(quote.current(reopened,index,survey,10));
        reopened.property(quote.from()).version++;
        assertFalse(quote.current(reopened,index,survey,10));
        target.guests.clear();
        assertFalse(quote.current(state,index,survey,10));
        assertEquals("house/1",state.civilian(members.getFirst()).home());
    }
}

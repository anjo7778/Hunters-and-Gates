package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.citylife.HotelStay.Movement.*;
import static com.huntersandgates.citylife.ImportedPremisesTest.*;
import static org.junit.jupiter.api.Assertions.*;

class HotelStayTest {
    private static Position p(int x, int z) { return new Position(x,70,z); }
    private static final UUID SECOND = new UUID(9,9);
    private final Position hall = p(1,0), door = p(2,0), entry = p(3,0), end = p(4,0);
    private final ImportedRoom room = new ImportedRoom(entry,new Position(5,72,2),door,p(4,1),p(5,1));
    private final Site site = new Site("elm","1",FacilityKind.HOTEL,"Short stay",DOOR,
            List.of(WALK,DOOR,hall,door,entry,end));
    private final ImportedPremises district = district(site);
    private CityLifeState state = state();
    private boolean blocked, closed;
    private final Survey survey = new Survey() {
        public Step step(Position pos) {
            if (door.equals(pos)) return blocked ? Step.BLOCKED : Step.DOOR;
            return OPEN.step(pos);
        }
        public boolean usable(Site s) { return !closed; }
        public ImportedRoom room(Site s) { return room; }
    };

    private void loadStay() {
        assertTrue(district.commission(state,ID,survey));
        var deed = state.property(ID);
        deed.renter = ACTOR;
        deed.rentalUntil = 12;
        deed.version++;
        state = CityLifeCodec.decode(CityLifeCodec.encode(state));
    }

    private HotelStay.Movement step(UUID actor, long day, Position from, Position to) {
        return HotelStay.movement(district,survey,state,ID,actor,day,from,to);
    }

    private boolean empty;

    @Test void newStayRequiresLiveVacancyButEgressDoesNot() {
        loadStay();
        assertFalse(HotelStay.vacant(district,survey,state,ID,null));
        assertFalse(HotelStay.vacant(district,OPEN,state,ID,(id,s) -> true));
        java.util.function.BiPredicate<String,CityLifeState> vacancy =
                (id,s) -> ID.equals(id) && s == state && empty;
        assertFalse(HotelStay.vacant(district,survey,state,ID,vacancy));
        assertEquals(EXIT_ONLY,step(ACTOR,12,door,hall));
        empty = true;
        state = CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(HotelStay.vacant(district,survey,state,ID,vacancy));
        blocked = true;
        assertFalse(HotelStay.vacant(district,survey,state,ID,vacancy));
        blocked = false;
        empty = false;
        assertFalse(HotelStay.vacant(district,survey,state,ID,vacancy));
    }

    @Test void onlyTheHallAndLowerDoorConnectToTheRoom() {
        assertEquals(DENY,step(ACTOR,11,hall,door));
        loadStay();
        assertEquals(OUTSIDE,step(SECOND,11,DOOR,hall));
        assertEquals(ALLOW,step(ACTOR,11,hall,door));
        assertEquals(ALLOW,step(ACTOR,11,door,entry));
        assertEquals(ALLOW,step(ACTOR,11,entry,p(3,1)));
        for (var actor : List.of(ACTOR,SECOND)) {
            assertEquals(DENY,step(actor,11,p(2,1),p(3,1)));
            assertEquals(DENY,step(actor,11,p(2,1),door));
            assertEquals(DENY,step(actor,11,hall,entry));
            assertEquals(DENY,step(actor,11,new Position(1,71,0),new Position(2,71,0)));
            assertEquals(DENY,step(actor,11,p(3,1),p(2,1)));
        }
        assertEquals(DENY,step(SECOND,11,hall,door));
        assertEquals(DENY,step(SECOND,11,door,entry));
    }

    @Test void expiredOccupantCanRegainThePathAndOnlyLeave() {
        loadStay();
        var snapshot = CityLifeCodec.encode(state);
        assertEquals(EXIT_ONLY,step(ACTOR,12,p(3,2),p(3,1)));
        assertEquals(EXIT_ONLY,step(ACTOR,12,p(3,1),entry));
        assertEquals(DENY,step(ACTOR,12,entry,p(3,1)));
        for (var actor : List.of(ACTOR,SECOND)) {
            assertEquals(EXIT_ONLY,step(actor,12,end,entry));
            assertEquals(DENY,step(actor,12,entry,end));
            assertEquals(EXIT_ONLY,step(actor,12,entry,door));
            assertEquals(DENY,step(actor,12,door,entry));
            assertEquals(EXIT_ONLY,step(actor,12,door,hall));
            assertEquals(DENY,step(actor,12,hall,door));
            assertEquals(Boundary.DENY,district.boundary(state,survey,door,actor,12));
        }
        assertEquals(snapshot,CityLifeCodec.encode(state));
    }

    @Test void storageRequiresCurrentOccupantAndServerBindingInsideSameRoom() {
        loadStay();
        var target = p(3,1);
        assertTrue(HotelStay.storage(district,survey,state,ID,ACTOR,11,entry,target,ACTOR,1));
        assertFalse(HotelStay.storage(district,survey,state,ID,ACTOR,11,entry,target,null,1));
        assertFalse(HotelStay.storage(district,survey,state,ID,ACTOR,11,entry,target,SECOND,1));
        assertFalse(HotelStay.storage(district,survey,state,ID,ACTOR,11,entry,target,ACTOR,0));
        assertFalse(HotelStay.storage(district,survey,state,ID,ACTOR,12,entry,target,ACTOR,1));
        assertFalse(HotelStay.storage(district,survey,state,ID,SECOND,11,entry,target,SECOND,1));
        for (var outside : List.of(hall,door,p(2,1),new Position(2,71,0))) {
            assertFalse(HotelStay.storage(district,survey,state,ID,ACTOR,11,outside,target,ACTOR,1));
            assertFalse(HotelStay.storage(district,survey,state,ID,ACTOR,11,entry,outside,ACTOR,1));
        }
    }

    @Test void expiryMidJumpAllowsLandingInsideWithoutOpeningAnUpperEntry() {
        loadStay();
        var above = new Position(3,71,0);
        var top = new Position(2,71,0);
        assertEquals(ALLOW,step(ACTOR,11,entry,above));
        assertEquals(EXIT_ONLY,step(ACTOR,12,above,entry));
        assertEquals(DENY,step(ACTOR,12,entry,above));
        assertEquals(DENY,step(ACTOR,11,top,above));
        assertEquals(DENY,step(ACTOR,11,top,door));
        assertEquals(DENY,step(ACTOR,12,new Position(3,73,0),new Position(3,72,0)));
    }

    @Test void missingProofDamageAndClosureCannotIssueGrants() {
        loadStay();
        assertEquals(DENY,HotelStay.movement(district,OPEN,state,ID,ACTOR,11,hall,door));
        assertEquals(DENY,HotelStay.movement(district,survey,state,"missing",ACTOR,11,hall,door));
        assertEquals(DENY,step(ACTOR,-1,hall,door));
        for (boolean damage : List.of(true,false)) {
            blocked = damage;
            closed = !damage;
            assertEquals(DENY,step(ACTOR,11,hall,door));
            assertEquals(DENY,step(ACTOR,12,door,hall));
            assertFalse(HotelStay.storage(district,survey,state,ID,ACTOR,11,entry,p(3,1),ACTOR,1));
        }
        closed = false;
        assertEquals(EXIT_ONLY,step(ACTOR,12,door,hall));
    }

    @Test void restaurantEmployerAfterReloadCannotOfferRoomsOrStrandPaidGuests() {
        loadStay();
        var original = state.business(ID);
        state.businesses.put(ID, new CityLifeState.Business(ID, original.country(), CityLifeState.Job.COOK, original.cash()));
        state = CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(CityLifeState.Job.COOK, state.business(ID).job());
        String before = CityLifeCodec.encode(state);
        int[] calls = {0};
        java.util.function.BiPredicate<String,CityLifeState> roomFree = (id,s) -> { calls[0]++; return true; };
        assertFalse(HotelStay.vacant(district,survey,state,ID,roomFree), "wrong employer offered a room");
        assertEquals(0, calls[0]);
        assertEquals(ALLOW,step(ACTOR,11,hall,door));
        assertEquals(DENY,step(SECOND,11,hall,door));
        assertEquals(EXIT_ONLY,step(ACTOR,12,door,hall));
        assertEquals(before, CityLifeCodec.encode(state));
        state.businesses.put(ID,original);
        state = CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(HotelStay.vacant(district,survey,state,ID,roomFree));
        assertEquals(1, calls[0]);
    }
}

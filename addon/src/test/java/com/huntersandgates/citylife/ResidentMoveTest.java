package com.huntersandgates.citylife;

import com.huntersandgates.country.CountryCodec;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.life.LifeState;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResidentMoveTest {
    // Seed zero and this independent Hunter exercise the existing move rolls on days 7 and 14.
    private static final UUID RESIDENT = new UUID(0,2317);
    private static final UUID NEIGHBOR = new UUID(0,1);
    private static final UUID PLAYER = new UUID(1,1);

    private static CountryState residents() {
        var state = new CountryState(0,new CountryConfig(1,4096,1));
        var home = state.country(0).cities().getFirst();
        for (var id : new UUID[]{NEIGHBOR,RESIDENT}) {
            state.enroll(id,false,"independent",home.x(),home.z(),true,null,0);
            state.observe(id,null,true,true,id.equals(RESIDENT) ? 90 : 0,0);
        }
        state.advance(0,2,Long.MAX_VALUE);
        return state;
    }

    @Test void olderClockCannotFinishAPendingMoveAfterReload() {
        var state = residents();
        for (int day=1;day<7;day++) assertEquals(2,state.advance(day,2,Long.MAX_VALUE));
        assertEquals(1,state.advance(7,1,Long.MAX_VALUE));
        assertEquals(1,state.pendingCount());
        var saved = CountryCodec.write(state);
        var resumed = CountryCodec.read(saved);
        int processed = resumed.advance(6,1,Long.MAX_VALUE);
        assertEquals(0,resumed.citizen(RESIDENT).city());
        assertEquals(0,processed);
        assertEquals(saved,CountryCodec.write(resumed));
        assertEquals(1,resumed.advance(7,1,Long.MAX_VALUE));
        assertEquals(1,resumed.citizen(RESIDENT).city());
        assertEquals(7,resumed.citizen(RESIDENT).lastMigrationCycle());
        assertEquals(0,resumed.advance(7,1,Long.MAX_VALUE));
    }

    @Test void movingAndReturningRetainContactsAndOnlyExistingHousingRights() {
        var state = residents();
        var life = new LifeState();
        for (var id : new UUID[]{NEIGHBOR,RESIDENT}) {
            life.enroll(id,LifeState.Career.HUNTER,LifeState.Specialty.GENERAL,"Independent",false,27,false,0,0,0);
            life.observe(id,0,0,0,true,false,0,LifeState.Routine.AVAILABLE);
        }
        assertTrue(life.playerConversation(RESIDENT,PLAYER,0));
        assertTrue(life.relationshipEvent(RESIDENT,NEIGHBOR,LifeState.Activity.CONVERSATION,0,"visit",1));
        var contact = life.relationship(RESIDENT,NEIGHBOR);
        assertNotNull(contact);

        var city = new CityLifeState();
        assertTrue(city.bind("a".repeat(64)));
        assertTrue(city.registerFacility("home","HOUSE",0,0,"Elm 1"));
        assertTrue(city.registerFacility("away","HOUSE",0,1,"Elm 1"));
        // Pre-existing rights to one of two identically labelled homes.
        var home = city.property("home");
        home.owner = new CityLifeState.Owner(CityLifeState.OwnerKind.PLAYER,PLAYER);
        home.listed = false;
        home.guests.add(RESIDENT);
        var deeds = CityLifeCodec.encode(city);
        var newContact = new UUID(1,2);

        for (int day=1;day<=14;day++) {
            assertEquals(2,state.advance(day,2,Long.MAX_VALUE));
            if (day!=7 && day!=14) continue;
            state = CountryCodec.read(CountryCodec.write(state));
            life = LifeState.fromJson(life.toJson());
            city = CityLifeCodec.decode(CityLifeCodec.encode(city));
            var person = state.citizen(RESIDENT);
            assertEquals(day,person.lastMigrationCycle());
            assertEquals(day==7 ? 1 : 0,person.city());
            assertEquals(0,person.residence());
            assertEquals(0,state.citizen(NEIGHBOR).city());
            assertSame(person,state.enroll(RESIDENT,false,"independent",0,0,false,null,day));
            assertEquals(2,state.citizenCount());
            assertEquals(2,life.people().size());
            assertTrue(life.observe(person.id(),day,0,0,true,false,person.residence(),LifeState.Routine.AVAILABLE));
            assertEquals(0,life.person(person.id()).lastConversationWith(PLAYER));
            assertEquals(-1,life.person(NEIGHBOR).lastConversationWith(PLAYER));
            assertEquals(contact,life.relationship(person.id(),NEIGHBOR));
            if (day==7) assertTrue(life.playerConversation(person.id(),newContact,day));
            assertEquals(7,life.person(person.id()).lastConversationWith(newContact));
            assertEquals(-1,life.person(NEIGHBOR).lastConversationWith(newContact));
            assertTrue(city.property("home").mayEnter(person.id(),day));
            assertFalse(city.property("home").mayManage(person.id()));
            assertFalse(city.property("away").mayEnter(person.id(),day));
            assertEquals(deeds,CityLifeCodec.encode(city));
        }
    }

    @Test void olderClockCannotAdvanceAnyPartOfAResumedRegionalBatch() {
        var state=residents();
        var site=state.country(0).cities().getFirst();
        for(int i=2;i<=9;i++){
            var id=new UUID(0,i);
            state.enroll(id,false,"independent",site.x(),site.z(),true,null,0);
            state.observe(id,null,true,true,0,0);
        }
        assertEquals(10,state.citizenCount());
        assertEquals(2,state.advance(1,2,Long.MAX_VALUE));
        assertEquals(8,state.pendingCount());
        var control=CountryCodec.read(CountryCodec.write(state));
        assertEquals(8,control.advance(1,10,Long.MAX_VALUE));
        for(int i=8;i>0;i--){
            var before=CountryCodec.write(state);
            state=CountryCodec.read(before);
            assertEquals(0,state.advance(0,10,Long.MAX_VALUE));
            assertEquals(before,CountryCodec.write(state));
            assertEquals(i,state.pendingCount());
            assertEquals(1,state.advance(1,1,Long.MAX_VALUE));
        }
        assertEquals(0,state.pendingCount());
        assertEquals(CountryCodec.write(control),CountryCodec.write(state));
        assertEquals(0,state.advance(1,10,Long.MAX_VALUE));
    }
}

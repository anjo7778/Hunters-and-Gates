package com.huntersandgates.society.life;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.life.PlayerAcademyProgress.*;

final class PlayerAcademyProgressTest {
    @Test void threePracticalCoursesRequireFreshNativeClearsAndCorrectRegion(){
        var p=Profile.EMPTY;long clears=20;
        for(Course course:Course.values()){
            assertEquals(course,p.next());
            var start=p.enroll(2,10,clears);
            assertNotEquals(p.target(),start.target());
            assertSame(start,start.enroll(1,10,clears));
            assertEquals(0,start.progress(clears-1));
            assertSame(start,start.exam(2,9,clears+100));
            assertSame(start,start.exam(1,10,clears+100));
            assertSame(start,start.exam(2,10,clears+course.clears()-1));
            clears+=course.clears();
            p=start.exam(2,10,clears);
            assertEquals(course,p.certificates().getLast().course());
            assertEquals(clears,p.certificates().getLast().verifiedClears());
            assertSame(p,p.exam(2,10,clears+100));
        }
        assertNull(p.next());assertSame(p,p.enroll(2,10,clears+100));
    }
    @Test void withdrawalAndRollbackCannotReuseEarlierExamCredit(){
        var start=Profile.EMPTY.enroll(0,0,10);
        var cancel=start.withdraw();assertNull(cancel.enrollment());assertNotEquals(start.target(),cancel.target());
        var next=cancel.enroll(0,2,20);assertFalse(next.ready(20));assertFalse(next.ready(19));
        var passed=next.exam(0,3,21);assertSame(passed,passed.enroll(0,2,21));
        assertSame(passed,passed.enroll(0,3,20));
        assertThrows(IllegalArgumentException.class,()->new Profile(1,List.of(),null));
        assertThrows(IllegalArgumentException.class,()->new Certificate(Course.ADVANCED,0,1,2,20,21));
        assertThrows(IllegalArgumentException.class,()->new Profile(2,List.of(new Certificate(Course.ELITE,0,1,2,0,5)),null));
    }
    @Test void nativeLifeCheckpointRetainsCoursesAndMigratesLegacy(){
        UUID player=UUID.randomUUID();var state=new LifeState();
        var start=Profile.EMPTY.enroll(0,5,7);
        assertFalse(state.storePlayerAcademy(player,Profile.EMPTY,start));
        UUID instructor=UUID.randomUUID();
        state.enroll(instructor,LifeState.Career.INSTRUCTOR,LifeState.Specialty.FRONTLINE,"Teach",false,25,false,0,0,0);
        state.observe(instructor,0,0,0,true,false,0,LifeState.Routine.INSTRUCTING);
        state.registerInstructor(instructor);
        assertTrue(state.storePlayerAcademy(player,Profile.EMPTY,start));
        assertFalse(state.storePlayerAcademy(player,Profile.EMPTY,start));
        assertEquals(start,LifeState.fromJson(state.toJson()).playerAcademy(player));
        var earned=start.exam(0,6,8);
        assertTrue(state.storePlayerAcademy(player,start,earned));
        var restored=LifeState.fromJson(state.toJson());
        assertEquals(earned,restored.playerAcademy(player));
        assertEquals(Profile.EMPTY,restored.playerAcademy(UUID.randomUUID()));
        var legacy=com.google.gson.JsonParser.parseString(new LifeState().toJson()).getAsJsonObject();
        legacy.addProperty("schema",1);legacy.remove("playerAcademies");
        legacy.remove("publicRecognitionEnabled");legacy.remove("lastPublicRecognitionTick");
        assertEquals(Profile.EMPTY,LifeState.fromJson(legacy.toString()).playerAcademy(player));
        var corrupt=com.google.gson.JsonParser.parseString(state.toJson()).getAsJsonObject();
        corrupt.getAsJsonArray("playerAcademies").add(corrupt.getAsJsonArray("playerAcademies").get(0).deepCopy());
        assertThrows(IllegalArgumentException.class,()->LifeState.fromJson(corrupt.toString()));
    }
}

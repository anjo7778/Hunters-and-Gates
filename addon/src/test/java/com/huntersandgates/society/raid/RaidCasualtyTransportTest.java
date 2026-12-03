package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidCasualtyTransport.*;

class RaidCasualtyTransportTest {
    private static Member member(int id,int hp,int fatigue,double x,boolean free){
        return new Member(new UUID(316,id),hp,fatigue,x,0,0,x*x,free);
    }
    @Test void onlyCloseCriticalLivingMembersAndHealthyAvailableCarriers(){
        var patient=member(1,15,80,10,true);var carrier=member(2,90,30,9,true);
        assertEquals(List.of(new Pair(patient.id(),carrier.id())),select(List.of(patient,carrier),true));
        assertTrue(select(List.of(patient,carrier),false).isEmpty());
        assertTrue(select(List.of(patient,member(3,90,51,9,true)),true).isEmpty());
        assertTrue(select(List.of(patient,member(3,90,30,12,true)),true).isEmpty());
        assertTrue(select(List.of(patient,member(3,90,30,9,false)),true).isEmpty());
        assertTrue(select(List.of(patient,patient,carrier),true).isEmpty());
        var nearer=member(3,70,10,9.9,true);
        assertEquals(List.of(new Pair(patient.id(),nearer.id())),select(List.of(carrier,patient,nearer),true));
        assertEquals(1,select(List.of(patient,member(4,20,0,10,true),carrier),true).size());
    }
    @Test void maximumCoverageBeforeDistanceAndUrgencyBeforeTieBreak(){
        var critical=member(1,5,80,10,true);var wounded=member(2,15,80,10,true);
        var closest=member(3,90,20,9.8,true);var alternate=member(4,90,20,8,true);
        var squad=List.of(critical,wounded,closest,alternate);
        var expected=List.of(new Pair(critical.id(),alternate.id()),new Pair(wounded.id(),closest.id()));
        java.util.function.BiPredicate<UUID,UUID> visible=(p,c)->p.equals(critical.id())||c.equals(closest.id());
        assertEquals(expected,select(squad,true,visible));
        assertEquals(expected,select(squad.reversed(),true,visible));
        assertEquals(List.of(new Pair(critical.id(),closest.id())),
                select(squad,true,(p,c)->c.equals(closest.id())));
        assertTrue(select(squad,true,(p,c)->false).isEmpty());
        assertTrue(select(squad,false,(p,c)->{throw new AssertionError("No visibility sampling during danger");}).isEmpty());
    }
    @Test void releaseOnDangerRecoveryExhaustionOrArrival(){
        assertTrue(continueCarry(20,70,60,64,true));
        assertFalse(continueCarry(20,70,60,64,false));
        assertFalse(continueCarry(0,70,60,64,true));
        assertFalse(continueCarry(36,70,60,64,true));
        assertFalse(continueCarry(20,49,60,64,true));
        assertFalse(continueCarry(20,70,85,64,true));
        assertFalse(continueCarry(20,70,60,16,true));
        // The native follow controller stops moving at seven blocks, not four.
        assertFalse(continueCarry(20,70,60,36,true));
        assertFalse(continueCarry(20,70,60,49,true));
        assertTrue(continueCarry(20,70,60,Math.nextUp(49d),true));
        assertTrue(continueCarry(20,70,60,256,true));
        assertFalse(continueCarry(20,70,60,Math.nextUp(256d),true));
        var patient=member(1,15,80,8,true);
        assertTrue(select(List.of(patient,member(2,90,30,7,true)),true).isEmpty());
        var movingCarrier=member(2,90,30,7.01,true);
        assertEquals(List.of(new Pair(patient.id(),movingCarrier.id())),select(List.of(patient,movingCarrier),true));
        assertFalse(continueCarry(20,70,60,257,true));
    }
}

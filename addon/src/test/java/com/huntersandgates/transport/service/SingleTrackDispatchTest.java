package com.huntersandgates.transport.service;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SingleTrackDispatchTest {
    private static SingleTrackDispatch.Node point(long x,long z){return new SingleTrackDispatch.Node(x,84,z);}
    private static SingleTrackDispatch.Section section(String id,long ax,long az,long bx,long bz){
        return new SingleTrackDispatch.Section(id,point(ax,az),point(bx,bz));
    }
    private static SingleTrackDispatch plan(){return new SingleTrackDispatch(List.of(
            section("west-depot",0,0,20,0),section("main",20,0,100,0),
            section("east-depot",100,0,120,0),section("branch",20,0,20,80),
            section("isolated",1000,0,1020,0)));}
    @Test void physicalConnectionsIncludeBranchesAndLeaveIndependentComponentsConcurrent(){
        var dispatch=plan();int west=dispatch.component("west-depot"),east=dispatch.component("east-depot"),branch=dispatch.component("branch"),other=dispatch.component("isolated");
        assertEquals(west,east);assertEquals(west,branch);assertNotEquals(west,other);assertEquals(-1,dispatch.component("unknown"));
        assertTrue(dispatch.admit(west,10,100,50,List.of(new SingleTrackDispatch.Train(100,10,false,true))));
        assertTrue(dispatch.admit(other,20,200,50,List.of(new SingleTrackDispatch.Train(200,20,false,true))));
    }
    @Test void actualOnRouteTrainBlocksEveryOtherDepotUntilItReturns(){
        var dispatch=plan();int component=dispatch.component("main");
        assertFalse(dispatch.admit(component,20,200,100,List.of(new SingleTrackDispatch.Train(100,10,true,true),new SingleTrackDispatch.Train(200,20,false,true))));
        assertFalse(dispatch.admit(component,10,100,150,List.of(new SingleTrackDispatch.Train(100,10,false,true),new SingleTrackDispatch.Train(200,20,true,true))));
        assertTrue(dispatch.admit(component,10,100,200,List.of(new SingleTrackDispatch.Train(100,10,false,true),new SingleTrackDispatch.Train(200,20,false,true))));
    }
    @Test void firstActualTimetableOpportunityWinsBeforeStrictRotationAndSameQuantumExclusion(){
        var dispatch=plan();int component=dispatch.component("main");
        var idle=List.of(new SingleTrackDispatch.Train(100,10,false,true),new SingleTrackDispatch.Train(200,20,false,true));
        // The higher-ID depot's real native slot occurs first. The lower-ID
        // idle vehicle must not reserve a component until its later schedule.
        assertTrue(dispatch.admit(component,20,200,50,idle));
        assertFalse(dispatch.admit(component,10,100,50,idle));
        dispatch.started(component,20,200,50);
        assertFalse(dispatch.admit(component,10,100,50,idle));
        assertFalse(dispatch.admit(component,20,200,100,idle));
        assertTrue(dispatch.admit(component,10,100,100,idle));dispatch.started(component,10,100,100);
        assertTrue(dispatch.admit(component,20,200,150,idle));
    }
    @Test void unsuccessfulNativeStartupDoesNotConsumeTheTurnOrAcceptAnUnknownTrain(){
        var dispatch=plan();int component=dispatch.component("main");
        var idle=List.of(new SingleTrackDispatch.Train(100,10,false,true),new SingleTrackDispatch.Train(200,20,false,true),new SingleTrackDispatch.Train(300,30,false,false));
        assertFalse(dispatch.admit(component,10,999,50,idle));
        assertFalse(dispatch.admit(component,30,300,50,idle));
        assertTrue(dispatch.admit(component,20,200,50,idle));
        // Native door cooldown prevented actual departure; no started callback.
        // Another actual native opportunity can claim the next quantum.
        assertTrue(dispatch.admit(component,10,100,100,idle));
        assertFalse(dispatch.admit(component,20,200,100,idle));
        dispatch.started(component,10,100,100);
        assertFalse(dispatch.admit(component,10,100,150,idle));
        assertTrue(dispatch.admit(component,20,200,150,idle));
    }
    @Test void twoParkedVehiclesPerSidingKeepCapacityButCannotClaimTheSameOccupiedService(){
        var dispatch=plan();int component=dispatch.component("main");
        var idle=List.of(new SingleTrackDispatch.Train(100,10,false,true),new SingleTrackDispatch.Train(101,10,false,true),
                new SingleTrackDispatch.Train(200,20,false,true),new SingleTrackDispatch.Train(201,20,false,true));
        assertTrue(dispatch.admit(component,10,100,50,idle));
        assertFalse(dispatch.admit(component,10,101,50,idle));
        assertFalse(dispatch.admit(component,20,200,50,idle));
        dispatch.started(component,10,100,50);
        var occupied=List.of(new SingleTrackDispatch.Train(100,10,true,true),new SingleTrackDispatch.Train(101,10,false,true),
                new SingleTrackDispatch.Train(200,20,false,true),new SingleTrackDispatch.Train(201,20,false,true));
        assertFalse(dispatch.admit(component,20,200,100,occupied));
        assertFalse(dispatch.admit(component,10,101,100,occupied));
        assertFalse(dispatch.admit(component,10,101,150,idle));
        assertTrue(dispatch.admit(component,20,200,150,idle));
    }
}

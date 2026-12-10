package com.huntersandgates.test;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BoardingPadProgressTest {
    record Door(long vehicle,int car,int doorway) {}
    @Test void reachingThePadContinuesThroughTheNativeDoorAfterLeavingThePad(){
        var progress=new BoardingPadProgress<Door>();var door=new Door(8,0,1);
        assertFalse(progress.towardDoor(door,4));
        assertTrue(progress.towardDoor(door,.01));
        assertTrue(progress.towardDoor(door,.16),"After advancing from the pad, input must continue into the doorway rather than turn back");
        assertTrue(progress.towardDoor(door,.81));
    }
    @Test void differentVehicleAndDoorwayNeedTheirOwnSupportedApproach(){
        var progress=new BoardingPadProgress<Door>();
        assertTrue(progress.towardDoor(new Door(8,0,1),.01));
        assertFalse(progress.towardDoor(new Door(8,0,2),2));
        assertTrue(progress.towardDoor(new Door(8,0,2),.01));
        assertFalse(progress.towardDoor(new Door(9,0,2),2));
    }
    @Test void losingTheDoorOrInvalidGeometryRequiresANewApproach(){
        var progress=new BoardingPadProgress<Door>();var door=new Door(8,0,1);
        assertTrue(progress.towardDoor(door,.01));progress.clear();
        assertFalse(progress.towardDoor(door,2));
        assertTrue(progress.towardDoor(door,.01));assertFalse(progress.towardDoor(null,Double.NaN));
        assertFalse(progress.towardDoor(door,2));
    }
}

package com.huntersandgates.test;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BoardingWaypointProgressTest {
    @Test void lowerHalfStepDoesNotSkipTheStair(){
        assertFalse(BoardingWaypointProgress.reached(.01,.5,true));
        assertFalse(BoardingWaypointProgress.reached(.01,-.5,true));
    }
    @Test void airborneApproachMustLandBeforeConsumingTheWaypoint(){
        assertFalse(BoardingWaypointProgress.reached(.01,.37839995384216,false));
        assertFalse(BoardingWaypointProgress.reached(.01,0,false));
        assertTrue(BoardingWaypointProgress.reached(.01,0,true));
    }
    @Test void landingAtAnotherWaypointDoesNotAdvanceThisOne(){
        assertFalse(BoardingWaypointProgress.reached(1,0,true));
    }
}

package com.huntersandgates.platform.extensions;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ControlWindowTest {
    @Test void responseWindowStartsAfterActualCrossOwnerRelease(){
        var w=new ControlWindow();Object a=new Object(),b=new Object();
        assertEquals(200,w.freeTicks(0));w.observe(a,0,15);
        assertEquals(0,w.freeTicks(15));assertEquals(14,w.freeTicks(29));assertEquals(15,w.freeTicks(30));
        w.observe(b,20,40);assertEquals(0,w.freeTicks(40));w.ended(b,41);
        assertEquals(14,w.freeTicks(55));assertEquals(15,w.freeTicks(56));
    }
    @Test void repeatedCrossOwnerControlsHaveDiminishingDurationAndSeventyTickBudget(){
        var w=new ControlWindow();
        assertEquals(40,w.quote(0,200,0,false));
        var a=new Object();w.observe(a,0,40);w.accepted();
        assertEquals(0,w.quote(20,40,0,false));
        w.ended(a,40);assertEquals(20,w.quote(40,40,0,false));
        var b=new Object();w.observe(b,40,20);w.accepted();w.ended(b,60);
        assertEquals(10,w.quote(60,40,0,false));
        var c=new Object();w.observe(c,60,10);w.accepted();w.ended(c,70);
        assertEquals(0,w.quote(70,40,0,false));
        // Four seconds of freedom resets the sequence, but not the rolling budget.
        assertEquals(0,w.quote(150,40,0,false));
        assertEquals(40,w.quote(240,40,0,false));
    }
    @Test void legacyOverlapCountsOnceAndRealEarlyReleaseAllowsFreedom(){
        var w=new ControlWindow();Object a=new Object(),b=new Object();
        w.observe(a,0,100);w.observe(b,10,80);
        assertEquals(0,w.quote(50,40,0,false));
        w.ended(a,30);w.ended(b,30);
        assertEquals(30,w.covered(-100,100));
        assertEquals(40,w.quote(110,40,0,false));
        assertEquals(20,w.quote(110,40,.5,false));
        assertEquals(0,w.quote(110,40,1,false));
    }
}

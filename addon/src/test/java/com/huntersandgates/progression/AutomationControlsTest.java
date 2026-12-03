package com.huntersandgates.progression;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AutomationControlsTest{
    @Test void selectingAndTrainingAnotherFamilyCannotEraseSavedControls(){
        var controls=AutomationControls.DEFAULT.toggle("offense",false).limits(12,4,50);
        var previous=PowerPortfolio.EMPTY.acquire("sans").configure("sans",controls);
        var next=previous.acquire("fire").select("fire");assertEquals(controls,next.controlsFor("sans"));assertTrue(next.preserves(previous));
        var stale=new PowerPortfolio(next.primary(),next.families(),next.fusions(),next.revision()+1);
        assertFalse(stale.preserves(previous),"A legacy writer cannot silently discard saved family preferences");
        assertThrows(IllegalArgumentException.class,()->previous.configure("time",controls));
    }
    @Test void nativeReservesAndVisibleAllocationCannotBeBypassedWithInvalidPreferences(){
        for(int[] values:new int[][]{{5,8,25},{33,8,25},{16,0,25},{16,17,25},{16,8,-1},{16,8,91}})
            assertThrows(IllegalArgumentException.class,()->AutomationControls.DEFAULT.limits(values[0],values[1],values[2]));
        assertThrows(IllegalArgumentException.class,()->AutomationControls.DEFAULT.toggle("grant_system",true));
    }
}

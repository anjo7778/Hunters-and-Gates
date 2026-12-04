package com.huntersandgates.society.commerce;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.WorkshopMotionPlan.Action.*;

class WorkshopMotionPlanTest {
    @Test void oneShotVisualsNeverReplayWithinSameTransaction(){
        var first=WorkshopMotionPlan.next(null,LOAD_CRYSTAL,100).orElseThrow();
        assertTrue(WorkshopMotionPlan.next(first,LOAD_CRYSTAL,200).isEmpty());
        assertTrue(WorkshopMotionPlan.next(first,CHARGED,111).isEmpty());
        var charged=WorkshopMotionPlan.next(first,CHARGED,120).orElseThrow();
        assertTrue(WorkshopMotionPlan.next(charged,LOAD_CRYSTAL,220).isEmpty());
        assertTrue(WorkshopMotionPlan.next(charged,CHARGED,220).isEmpty());
        assertEquals(2,charged.played().size());
    }
    @Test void shapingAndAssemblyHaveDifferentNativeSwingCadence(){
        var shaped=WorkshopMotionPlan.next(null,SHAPE,100).orElseThrow();
        assertTrue(WorkshopMotionPlan.next(shaped,SHAPE,111).isEmpty());
        assertTrue(WorkshopMotionPlan.next(shaped,SHAPE,112).isPresent());
        var assembled=WorkshopMotionPlan.next(null,ASSEMBLE,100).orElseThrow();
        assertTrue(WorkshopMotionPlan.next(assembled,ASSEMBLE,123).isEmpty());
        assertTrue(WorkshopMotionPlan.next(assembled,ASSEMBLE,124).isPresent());
        assertTrue(WorkshopMotionPlan.next(shaped,SHAPE,99).isEmpty());
        assertTrue(WorkshopMotionPlan.next(shaped,null,200).isEmpty());
    }
    @Test void stalledOrReversedClockCannotProduceContinuingMotion(){
        assertFalse(WorkshopMotionPlan.processingWindow(100,50,99));
        assertTrue(WorkshopMotionPlan.processingWindow(100,50,100));
        assertTrue(WorkshopMotionPlan.processingWindow(100,50,170));
        assertFalse(WorkshopMotionPlan.processingWindow(100,50,171));
        assertFalse(WorkshopMotionPlan.processingWindow(0,0,0));
        assertTrue(WorkshopMotionPlan.processingWindow(Long.MAX_VALUE-1,50,Long.MAX_VALUE));
    }
}

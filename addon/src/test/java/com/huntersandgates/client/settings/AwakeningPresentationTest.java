package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AwakeningPresentationTest {
    @Test void absoluteProbabilityScaleDoesNotInventChance(){
        assertEquals(0,AwakeningPresentation.barPixels(100,0));
        assertEquals(1,AwakeningPresentation.barPixels(100,.01));
        assertEquals(25,AwakeningPresentation.barPixels(100,.25));
        assertEquals(100,AwakeningPresentation.barPixels(100,1));
        assertEquals(100,AwakeningPresentation.barPixels(100,1.00000001));
        assertEquals(0,AwakeningPresentation.barPixels(100,Double.NaN));
        assertEquals(0,AwakeningPresentation.barPixels(100,-.25));
        assertEquals(0,AwakeningPresentation.barPixels(0,1));
    }
    @Test void rowCaptionsAndBarsFitBothLayoutModes(){
        for(boolean dense:new boolean[]{false,true}){
            int controlBottom=(dense?4:22)+20;
            assertTrue(AwakeningPresentation.weightLabelY(dense)>=controlBottom);
            assertTrue(AwakeningPresentation.oddsY(dense)>=AwakeningPresentation.weightLabelY(dense)+9);
            assertTrue(AwakeningPresentation.oddsY(dense)+14<=AwakeningPresentation.itemHeight(dense)-4);
        }
    }
}

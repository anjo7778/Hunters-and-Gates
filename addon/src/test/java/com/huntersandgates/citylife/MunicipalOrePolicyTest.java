package com.huntersandgates.citylife;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalOrePolicyTest {
    @Test void lastViableOriginalPickaxeRetainsTheEntireNaturalReplacementWear(){
        assertFalse(MunicipalOrePolicy.preservesReplacementWear(87,8,80,0));
        assertTrue(MunicipalOrePolicy.preservesReplacementWear(88,8,80,0));
        assertTrue(MunicipalOrePolicy.preservesReplacementWear(8,8,80,80));
        assertFalse(MunicipalOrePolicy.preservesReplacementWear(8,8,80,79));
        assertTrue(MunicipalOrePolicy.preservesReplacementWear(8,8,0,0),"An unproved future recipe cannot invent a reserve or deny original founding work");
        assertFalse(MunicipalOrePolicy.preservesReplacementWear(7,8,0,100));
        assertFalse(MunicipalOrePolicy.preservesReplacementWear(200,8,129,0));
        assertFalse(MunicipalOrePolicy.preservesReplacementWear(200,0,80,0));
        assertFalse(MunicipalOrePolicy.preservesReplacementWear(200,8,-1,0));
        assertFalse(MunicipalOrePolicy.preservesReplacementWear(200,8,80,-1));
    }

    @Test void everyAuthoredCellCanBeConsumedOnlyOnceAndUnknownBitsAreRejected(){
        var random=new Random(6026);
        for(int n=0;n<100;n++){
            var ids=new ArrayList<Integer>();for(int i=0;i<48;i++)ids.add(i);Collections.shuffle(ids,random);
            long mask=0;
            for(int i=0;i<48;i++){
                int cell=ids.get(i);assertTrue(MunicipalOrePolicy.canExtract(mask,cell));
                mask=MunicipalOrePolicy.extract(mask,cell);
                assertFalse(MunicipalOrePolicy.canExtract(mask,cell));assertEquals(i+1,Long.bitCount(mask));
            }
            assertEquals(MunicipalOrePolicy.MASK,mask);
        }
        assertFalse(MunicipalOrePolicy.validMask(1L<<48));
        assertFalse(MunicipalOrePolicy.canExtract(-1,0));
        assertThrows(IllegalArgumentException.class,()->MunicipalOrePolicy.extract(1,0));
    }
    @Test void workUsesElapsedNativeTicksAndResetsAcrossLongGaps(){
        var work=MunicipalOrePolicy.observe(null,100);
        for(int i=0;i<1000;i++)work=MunicipalOrePolicy.observe(work,100);
        assertEquals(0,work.ticks());
        for(int tick=110;tick<=160;tick+=10)work=MunicipalOrePolicy.observe(work,tick);
        assertTrue(work.complete());assertEquals(60,work.ticks());
        work=MunicipalOrePolicy.observe(work,181);assertEquals(0,work.ticks());
        work=MunicipalOrePolicy.observe(work,190);assertEquals(9,work.ticks());
        work=MunicipalOrePolicy.observe(work,189);assertEquals(0,work.ticks());
    }
}

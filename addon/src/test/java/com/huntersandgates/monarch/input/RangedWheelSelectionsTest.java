package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedPreferences;
import com.huntersandgates.families.sans.ranged.RangedWheelSelections;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedWheelSelectionsTest {
    private static final UUID SESSION=UUID.fromString("2fb4ec2d-ae89-44f2-85d4-e403d6c2e8ba");
    private MonarchWheelChoiceCommand choice(RangedWheelSelections.Field field,long value){
        return new MonarchWheelChoiceCommand(SESSION,1,field.wheel.position,1,0,field.wireId,value);
    }
    @Test void eachEditPreservesEveryUnrelatedSectionAndDoesNotAdvanceTheRevision(){
        var original=RangedPreferences.DEFAULT;
        var changed=RangedWheelSelections.prepare(original,choice(RangedWheelSelections.Field.BLASTER_TYPE,2)).orElseThrow();
        assertEquals(RangedPreferences.BlasterType.TITAN,changed.gaster().type());
        assertEquals(original.gaster().formation(),changed.gaster().formation());
        assertEquals(original.bones(),changed.bones());assertEquals(original.gravity(),changed.gravity());
        assertEquals(original.authority(),changed.authority());assertEquals(original.revision(),changed.revision());
    }
    @Test void everyKnownFieldHasAnAdmittedZeroAndRejectsAnUnboundedValueExceptExactReserve(){
        for(var field:RangedWheelSelections.Field.values()){
            assertTrue(RangedWheelSelections.prepare(RangedPreferences.DEFAULT,choice(field,0)).isPresent(),field.name());
            if(field!=RangedWheelSelections.Field.RESERVE)
                assertTrue(RangedWheelSelections.prepare(RangedPreferences.DEFAULT,choice(field,9_007_199_254_740_991L)).isEmpty(),field.name());
        }
        assertEquals(9_007_199_254_740_991.0,RangedWheelSelections.prepare(RangedPreferences.DEFAULT,
                choice(RangedWheelSelections.Field.RESERVE,9_007_199_254_740_991L)).orElseThrow().reserveMana());
    }
    @Test void wrongWheelUnknownFieldAndStaleRevisionCannotRewritePreferences(){
        assertTrue(RangedWheelSelections.prepare(RangedPreferences.DEFAULT,
                new MonarchWheelChoiceCommand(SESSION,1,3,1,0,0,1)).isEmpty());
        assertTrue(RangedWheelSelections.prepare(RangedPreferences.DEFAULT,
                new MonarchWheelChoiceCommand(SESSION,1,2,1,0,63,1)).isEmpty());
        assertTrue(RangedWheelSelections.prepare(RangedPreferences.DEFAULT,
                new MonarchWheelChoiceCommand(SESSION,1,2,1,1,0,1)).isEmpty());
    }
    @Test void manualFractionsAndQuantitiesRemainExactAndZeroMeansAuto(){
        var manual=RangedWheelSelections.prepare(RangedPreferences.DEFAULT,choice(RangedWheelSelections.Field.BLASTER_OUTPUT,375)).orElseThrow();
        assertEquals(.375,manual.gaster().outputFraction());
        var automatic=RangedWheelSelections.prepare(manual,choice(RangedWheelSelections.Field.BLASTER_OUTPUT,0)).orElseThrow();
        assertEquals(0,automatic.gaster().outputFraction());
        assertEquals(384,RangedWheelSelections.prepare(automatic,choice(RangedWheelSelections.Field.BONE_QUANTITY,384)).orElseThrow().bones().quantity());
        assertTrue(RangedWheelSelections.prepare(automatic,choice(RangedWheelSelections.Field.BONE_QUANTITY,385)).isEmpty());
    }
}

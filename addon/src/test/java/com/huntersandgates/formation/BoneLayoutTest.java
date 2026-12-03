package com.huntersandgates.formation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.formation.FormationLayout.Point;

class BoneLayoutTest {
    @Test void everyBonePatternRemainsFiniteAndInsideTheLoadedFieldBudget(){
        for(var pattern:BoneLayout.Pattern.values())for(int count:new int[]{1,4,8,16,32,64})for(int age:new int[]{0,30,1200})for(int i=0;i<count;i++){
            if(pattern==BoneLayout.Pattern.CATACLYSM)continue; // Exact 24-cell geometry tested separately.
            var p=BoneLayout.offset(pattern,i,count,new Point(0,1,0),age,12);
            assertTrue(p.lengthSquared()<=256.000001,pattern+" "+count);
        }
        assertThrows(IllegalArgumentException.class,()->BoneLayout.offset(BoneLayout.Pattern.STORM,64,64,new Point(0,0,1),0,12));
    }
}

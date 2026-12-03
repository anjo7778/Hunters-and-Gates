package com.huntersandgates.families.sans;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.families.sans.SkeletalCataclysmRules.*;

final class SkeletalCataclysmRulesTest {
    @Test void exactWavesAreDisjointAndTelegraphed(){
        assertTrue(valid(24,20,40));
        assertFalse(valid(25,20,40));assertFalse(valid(24,1,40));assertFalse(valid(24,20,41));
        for(int tick=-5;tick<=100;tick++){
            int total=0;
            for(int i=0;i<NODES;i++){
                boolean expected=tick>=20+(i/8)*16&&tick<28+(i/8)*16;
                assertEquals(expected,active(i,tick));assertEquals(tick>=0&&tick<start(i),marker(i,tick));
                assertFalse(active(i,tick)&&marker(i,tick));
                if(active(i,tick)){total++;assertTrue(localAge(i,tick)>=CHARGE&&localAge(i,tick)<CHARGE+WINDOW);}
                assertTrue(radius(i)>0&&radius(i)<=5.1);assertTrue(Double.isFinite(angle(i)));
            }
            assertTrue(total==0||total==8);
        }
        assertThrows(IllegalArgumentException.class,()->wave(-1));assertThrows(IllegalArgumentException.class,()->wave(24));
    }
    @Test void threeRingsHaveDistinctFixedGeometry(){
        var points=new java.util.HashSet<com.huntersandgates.formation.FormationLayout.Point>();
        for(int i=0;i<NODES;i++){
            var a=com.huntersandgates.formation.BoneLayout.offset(com.huntersandgates.formation.BoneLayout.Pattern.CATACLYSM,i,NODES,new com.huntersandgates.formation.FormationLayout.Point(0,0,1),0,20);
            var b=com.huntersandgates.formation.BoneLayout.offset(com.huntersandgates.formation.BoneLayout.Pattern.CATACLYSM,i,NODES,new com.huntersandgates.formation.FormationLayout.Point(0,1,0),60,20);
            assertEquals(a,b);assertTrue(points.add(a));assertEquals(radius(i)*radius(i),a.lengthSquared(),1e-7);
        }
    }
}

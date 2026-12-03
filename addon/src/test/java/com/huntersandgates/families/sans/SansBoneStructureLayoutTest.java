package com.huntersandgates.families.sans;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SansBoneStructureLayoutTest {
    @Test void fortressHasAnActualTwoBlockExitAndFiniteHealthBudget(){
        var pieces=SansBoneStructureLayout.Kind.FORTRESS.panels();assertEquals(8,pieces.size());
        for(var panel:pieces){
            assertTrue(panel.width()<=7&&panel.depth()<=7&&panel.height()==3);
            if(panel.z()==3.35)assertTrue(panel.x()-panel.width()/2>=.999999||panel.x()+panel.width()/2<=-.999999);
            assertTrue(Math.hypot(Math.abs(panel.x())+panel.width()/2,Math.abs(panel.z())+panel.depth()/2)<=5);
        }
        assertEquals(2,SansBoneStructureLayout.Kind.FORTRESS.healthFraction);
        assertEquals(24,SansBoneStructureLayout.Kind.FORTRESS.buildTicks);
        assertEquals(240,SansBoneStructureLayout.Kind.FORTRESS.lifeTicks);
    }
    @Test void cageCanLoseAnyWholeWallAndPlatformIsExactlyThreeByThree(){
        assertEquals(4,SansBoneStructureLayout.Kind.CAGE.panels().size());
        for(var panel:SansBoneStructureLayout.Kind.CAGE.panels())assertTrue(Math.hypot(Math.abs(panel.x())+panel.width()/2,Math.abs(panel.z())+panel.depth()/2)<=2);
        var platform=SansBoneStructureLayout.Kind.PLATFORM.panels().getFirst();
        assertEquals(3,platform.width());assertEquals(3,platform.depth());assertTrue(platform.height()<.5);
        assertThrows(IllegalArgumentException.class,()->new SansBoneStructureLayout.Panel(0,0,0,9,3,1));
    }
}

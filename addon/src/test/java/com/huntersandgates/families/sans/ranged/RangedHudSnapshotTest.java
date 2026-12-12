package com.huntersandgates.families.sans.ranged;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RangedHudSnapshotTest {
    private static RangedHudSnapshot hud(boolean active,int tier,boolean gate,int gateTicks,int verdict){
        return new RangedHudSnapshot(3,0,4,0,32,0,"READY","AUTO","AUTO","AUTO","BARRAGE",
                active,false,0,false,0,false,0,false,tier,gate,gateTicks,verdict);
    }
    @Test void lockedClocksDifferFromClearedClocks(){
        assertNotEquals(hud(false,0,false,-1,-1),hud(false,0,false,0,0));
    }
    @Test void originalConstructorsStartLocked(){
        assertEquals(hud(false,0,false,-1,-1),new RangedHudSnapshot(3,0,4,0,32,0,"READY","AUTO","AUTO","AUTO","BARRAGE",
                false,false,0,false,0,false,0));
    }
    @Test void invalidHallIntensityIsRejected(){
        for(int tier:new int[]{-1,4,Integer.MAX_VALUE})assertThrows(IllegalArgumentException.class,()->hud(true,tier,false,0,0));
    }
    @Test void activityRequiredForLiveSources(){
        assertThrows(IllegalArgumentException.class,()->hud(false,1,false,0,-1));
        assertThrows(IllegalArgumentException.class,()->hud(false,0,true,20,-1));
    }
    @Test void invalidAndLockedActiveClocksRejected(){
        assertThrows(IllegalArgumentException.class,()->hud(true,0,true,-1,-1));
        assertThrows(IllegalArgumentException.class,()->hud(true,0,false,-2,-1));
        assertThrows(IllegalArgumentException.class,()->hud(true,0,false,0,-2));
    }
    @Test void multiplePaidSourcesCanCoexistWithIndependentCooldowns(){
        var s=hud(true,3,true,75,21);
        assertTrue(s.gateActive());assertEquals(3,s.hallTier());
        assertEquals(75,s.gateRecovery());assertEquals(21,s.verdictRecovery());
    }
}

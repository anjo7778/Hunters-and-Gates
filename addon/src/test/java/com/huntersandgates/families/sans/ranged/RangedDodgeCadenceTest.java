package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
final class RangedDodgeCadenceTest {
    @Test void queriesCannotManufactureFatigueOrSpendableResources(){var c=new RangedDodgeCadence();for(int i=0;i<100;i++){assertEquals(1,c.weightMultiplier(10));assertTrue(c.available(10));}}
    @Test void actualMovementsIncreaseBoundedWorkAndCannotRepeatWithinATick(){var c=new RangedDodgeCadence();for(int i=0;i<20;i++)c.moved(i);assertEquals(3,c.weightMultiplier(19));assertFalse(c.available(19));assertThrows(IllegalStateException.class,()->c.moved(19));}
    @Test void actualNativeTimeDecaysRepeatedMovementFatigue(){var c=new RangedDodgeCadence();for(int i=0;i<8;i++)c.moved(i);assertEquals(3,c.weightMultiplier(7));assertEquals(2,c.weightMultiplier(27));assertEquals(1,c.weightMultiplier(167));}
    @Test void staleNativeTimeCannotResetCadence(){var c=new RangedDodgeCadence();c.moved(20);assertThrows(IllegalArgumentException.class,()->c.weightMultiplier(19));}
}

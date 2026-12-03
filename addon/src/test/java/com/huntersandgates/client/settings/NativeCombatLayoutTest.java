package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeCombatLayoutTest {
    @Test void boundedNativeStripAndLabelSpace(){
        for(int w=0;w<=1920;w++)for(int h=0;h<=1080;h+=9){
            if(NativeCombatLayout.skillStrip(w,h)){
                int x=NativeCombatLayout.stripX(w), chip=NativeCombatLayout.pageChipWidth(w);
                assertTrue(x>=0&&x+162<=w);
                assertTrue(x-chip-3>=0);
                assertTrue(w/2+74+NativeCombatLayout.selectedLabelWidth(w)<=w-34);
                assertTrue(chip>=18&&chip<=28);
            }
        }
        assertEquals("P1",NativeCombatLayout.pageLabel(1));assertEquals("P2",NativeCombatLayout.pageLabel(2));
        assertThrows(IllegalArgumentException.class,()->NativeCombatLayout.pageLabel(3));
    }
    @Test void resourceFillCannotOverflowOrInventMana(){
        for(int w=0;w<=400;w++)for(int n=-20;n<=120;n++){
            int expected=(int)Math.round(w*Math.clamp(n/100d,0d,1d));
            assertEquals(expected,NativeCombatLayout.fillPixels(n,100,w));
        }
        assertEquals(0,NativeCombatLayout.fillPixels(Double.NaN,100,12));
        assertEquals(0,NativeCombatLayout.fillPixels(100,0,12));
        assertEquals(0,NativeCombatLayout.fillPixels(100,Double.POSITIVE_INFINITY,12));
        assertEquals(12,NativeCombatLayout.fillPixels(Double.MAX_VALUE,Double.MAX_VALUE,12));
        assertEquals("—",NativeCombatLayout.amount(Double.NaN));
        assertEquals("350",NativeCombatLayout.amount(350));
        assertTrue(NativeCombatLayout.amount(1e40).contains("e+40"));
    }
}

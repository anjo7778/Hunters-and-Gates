package com.huntersandgates.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneCivicLayoutTest {
    @Test void everyUsableViewportSeparatesNavigationReadingAndActions(){
        for(int w=0;w<=1920;w+=13)for(int h=0;h<=1080;h+=11)for(int font:new int[]{9,11,16,32})for(int tabs:new int[]{8,12}){
            var l=new PhoneCivicLayout(w,h,font,tabs);
            assertTrue(l.left>=0&&l.top>=0&&l.left+l.width<=w&&l.top+l.height<=h);
            if(!l.ready){assertEquals(0,l.capacity);continue;}
            assertTrue(l.capacity>=1&&l.pitch>=font+2);
            assertTrue(l.bodyTop+4+(l.capacity-1)*l.pitch+font<=l.bodyBottom-4);
            assertTrue(l.textX+l.textWidth<=l.scrollX-3&&l.scrollX+16<=l.width-8);
            assertTrue(l.bodyTop+21+16<=l.bodyBottom);
            for(int i=0;i<tabs;i++){
                assertTrue(l.navX(i)>=8&&l.navY(i)>=24&&l.navX(i)+l.navWidth()<=l.width-8);
                assertTrue(l.wide?l.navX(i)+l.navWidth()<=l.bodyX-8:l.navY(i)+18<=l.bodyTop-3);
                assertTrue(l.navY(i)+18<=l.actionY());
                if(i>0&&l.navY(i)==l.navY(i-1))assertEquals(l.navX(i-1)+l.navWidth()+3,l.navX(i));
            }
            assertTrue(l.navY(tabs-1)+18<=l.footerY());
            assertTrue(l.pairedActionX(0)>=l.bodyX&&l.pairedActionWidth()>0);
            assertEquals(l.pairedActionX(0)+l.pairedActionWidth()+4,l.pairedActionX(1));
            assertTrue(l.pairedActionX(1)+l.pairedActionWidth()<=l.width-8);
            assertTrue(l.actionX()>=l.bodyX+44&&l.actionX()+l.actionWidth()==l.width-8);
            assertEquals(l.bodyX,l.pairedActionX(0));
            assertTrue(l.bodyBottom+5==l.actionY()&&l.actionY()+18<=l.footerY());
            for(int i=0;i<3;i++)assertTrue(l.footerX(i)>=8&&l.footerX(i)+l.footerWidth()<=l.width-8&&l.footerY()+18<=l.height-7);
        }
    }
    @Test void ordinaryAutoAndDesktopRemainUsable(){
        assertViewportModes(8);
        assertViewportModes(12);
        assertThrows(IllegalArgumentException.class,()->new PhoneCivicLayout(960,540,9,8).navX(8));
        assertThrows(IllegalArgumentException.class,()->new PhoneCivicLayout(960,540,9,12).navX(12));
        assertThrows(IllegalArgumentException.class,()->new PhoneCivicLayout(960,540,9).navX(PhoneCivicLayout.TABS));
    }
    private static void assertViewportModes(int tabs){
        var auto=new PhoneCivicLayout(320,180,9,tabs);
        var ordinary=new PhoneCivicLayout(480,270,9,tabs);
        var desktop=new PhoneCivicLayout(960,540,9,tabs);
        assertTrue(auto.ready&&!auto.wide&&auto.capacity>=3);
        assertTrue(ordinary.ready&&!ordinary.wide&&ordinary.capacity>auto.capacity);
        assertTrue(desktop.ready&&desktop.wide&&desktop.capacity>ordinary.capacity);
        assertFalse(new PhoneCivicLayout(150,130,9,tabs).ready);
        assertThrows(IllegalArgumentException.class,()->desktop.navX(tabs));
    }
}

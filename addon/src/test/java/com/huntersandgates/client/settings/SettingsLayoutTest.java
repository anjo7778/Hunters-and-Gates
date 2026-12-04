package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SettingsLayoutTest {
    @Test void responsiveLayoutFitsCommonMinecraftGuiSizes() {
        int[][] sizes = {{320,240},{426,240},{480,270},{600,300},{640,360},
                {836,470},{960,540},{1280,720},{1920,1080}};
        for (int[] size : sizes) for (boolean creation : new boolean[]{false,true})
                for (boolean warning : new boolean[]{false,true}) {
            var l = new SettingsLayout(size[0],size[1],creation,warning);
            String label = size[0] + "x" + size[1] + " creation=" + creation + " warning=" + warning;
            assertTrue(l.left >= 0 && l.left + l.width <= size[0], label);
            assertTrue(l.bodyX >= l.left && l.bodyX + l.bodyWidth <= l.left+l.width, label);
            assertTrue(l.filterY + 20 <= l.listTop, label);
            assertTrue(l.listBottom > l.listTop && l.listBottom <= l.bottom, label);
            assertTrue(l.footerY > l.bottom && l.footerY + 20 <= size[1], label);
            for (int i=0;i<(creation?5:7);i++) {
                assertTrue(l.navButtonWidth(i) > 0 && l.navX(i) >= l.left, label);
                assertTrue(l.navX(i)+l.navButtonWidth(i) <= l.left+l.width, label);
                assertTrue(l.navY(i)+l.navButtonHeight() <= l.bodyTop, label);
            }
            if(l.wide) {
                assertEquals(l.left,l.bodyX,label);
                assertTrue(l.bodyX+l.bodyWidth<l.detailX, label);
                assertEquals(l.left+l.width,l.detailX+l.detailWidth,label);
                assertTrue(l.bodyTop+184 <= l.bottom,label);
            }
        }
    }

    @Test void desktopAndCompactLayoutsHaveDifferentNavigation() {
        var desktop = new SettingsLayout(836,470,false,true);
        var compact = new SettingsLayout(426,240,false,true);
        assertTrue(desktop.wide);
        assertEquals(7,desktop.navColumns);
        assertEquals(1,desktop.navRows);
        assertTrue(desktop.banner);
        assertFalse(compact.wide);
        assertEquals(2,compact.navRows);
        assertFalse(compact.banner);
        assertEquals(0,compact.detailWidth);
    }
}

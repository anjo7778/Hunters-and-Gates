package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.Page;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SocietyPageLayoutTest {
    @Test void commonGuiScalesRetainUsableRecordViewport(){
        for(int[] screen:new int[][]{{480,270},{640,360},{960,540},{1920,1080},{320,240}}){
            var layout=new CivicLayout(screen[0],screen[1],true,79,16,false);
            var tabs=CivicTabs.directory(layout.left,layout.width,Page.values().length);
            for(boolean metrics:new boolean[]{false,layout.wide}){
                var d=new SocietyPageLayout(tabs.bodyTop(),layout.bottom,screen[1],metrics);
                assertTrue(d.listHeight>=48);
                assertTrue(d.listTop+d.listHeight<=layout.bottom);
                if(d.searchInBody)assertTrue(d.filterY+18<=d.listTop);
                else assertEquals(screen[1]-72,d.filterY);
                if(metrics)assertTrue(d.metricsY+40<=d.listTop);
            }
        }
    }

    @Test void ordinaryCompactViewportCanReachFirstRecordActions(){
        var layout=new CivicLayout(480,270,true,79,16,false);
        var tabs=CivicTabs.directory(layout.left,layout.width,Page.values().length);
        var d=new SocietyPageLayout(tabs.bodyTop(),layout.bottom,270,false);
        assertFalse(d.searchInBody);
        assertTrue(d.listHeight>=90);
        // Four pixels of native list padding plus header and two action rows.
        assertTrue(4+33+2*22<=d.listHeight);
    }

    @Test void tightViewportsRetainFooterSearch(){
        var d=new SocietyPageLayout(88,161,240,false);
        assertFalse(d.showHeading);
        assertFalse(d.searchInBody);
        assertEquals(168,d.filterY);
        assertEquals(69,d.listHeight);
    }
}

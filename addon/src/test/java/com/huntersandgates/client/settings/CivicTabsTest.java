package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CivicTabsTest {
    @Test void topTabsFitCommonWidthsWithoutOverlap(){
        for(int width=304;width<=1100;width+=4)for(int count:new int[]{4,5,8}){
            var tabs=new CivicTabs(8,width,count,count==8?60:96);
            for(int i=0;i<count;i++){
                assertTrue(tabs.width(i)>0);
                assertTrue(tabs.x(i)>=tabs.left&&tabs.x(i)+tabs.width(i)<=tabs.left+tabs.width);
                assertTrue(tabs.y(i)+CivicTabs.HEIGHT<tabs.bodyTop());
                for(int j=i+1;j<count;j++)assertTrue(tabs.x(i)+tabs.width(i)<=tabs.x(j)
                    ||tabs.x(j)+tabs.width(j)<=tabs.x(i)||tabs.y(i)+CivicTabs.HEIGHT<=tabs.y(j));
            }
        }
        assertEquals(1,new CivicTabs(8,944,8,72).rows);
        assertEquals(2,new CivicTabs(8,464,8,72).rows);
    }
    @Test void wideSocietyKeepsInspectorButUsesFullLeftContentArea(){
        var layout=new CivicLayout(960,540,true,79,16,false);
        assertTrue(layout.wide);
        assertEquals(0,layout.railWidth);
        assertEquals(layout.left,layout.bodyX);
        assertEquals(layout.left+layout.width,layout.detailX+layout.detailWidth);
        assertTrue(layout.bodyWidth>=700);
    }
}

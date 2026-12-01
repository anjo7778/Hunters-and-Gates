package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ChoiceLayoutTest {
    @Test void menusStayWithinCommonScaledViewports(){
        for(int[] screen:new int[][]{{320,180},{320,240},{480,270},{640,360},{960,540},{1920,1080}}){
            for(int options:new int[]{1,4,12,13,74}){
                for(boolean resized:new boolean[]{false,true}){
                    for(int anchorY:new int[]{0,screen[1]/2,screen[1]-20}){
                        var d=new ChoiceLayout(screen[0],screen[1],screen[0]-80,anchorY,72,20,options,options>12,resized);
                        assertTrue(d.x>=0&&d.x+d.width<=screen[0]);
                        assertTrue(d.y>=0&&d.y+d.height<=screen[1]);
                        assertTrue(d.rows>=1&&d.rows<=options);
                        assertTrue(d.optionY(d.rows-1)+d.optionHeight<=d.footerY-4);
                        if(options>12)assertTrue(d.searchY+18<=d.firstOptionY);
                        assertTrue(8+d.pagerWidth*2+4<d.width-d.cancelWidth-8);
                    }
                }
            }
        }
    }
}

package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CivicStyleTest {
    @Test void flatActionStatesAreSharedAndOpaque(){
        for(boolean active:new boolean[]{false,true})for(boolean selected:new boolean[]{false,true})
            for(boolean hover:new boolean[]{false,true})for(boolean tab:new boolean[]{false,true}){
                var paint=CivicStyle.action(active,selected,hover,tab);
                assertEquals(255,paint.surface()>>>24);
                assertEquals(255,paint.edge()>>>24);
                assertEquals(selected?CivicStyle.ACCENT:0,paint.indicator());
                assertEquals(active||selected?CivicStyle.TEXT:CivicStyle.MUTED,paint.text());
                if(selected)assertEquals(CivicStyle.SELECTED,paint.surface());
                else if(!active)assertEquals(CivicStyle.DISABLED,paint.surface());
                else if(hover)assertEquals(CivicStyle.HOVER,paint.surface());
            }
    }
    @Test void bitmapHeadingsNeverUseFractionalScale(){
        assertEquals(1,CivicStyle.fontScale(1f));
        assertEquals(1,CivicStyle.fontScale(1.25f));
        assertEquals(1,CivicStyle.fontScale(1.5f));
        assertEquals(2,CivicStyle.fontScale(2f));
    }
    @Test void normalAndMutedTextRemainLegibleOnAllSurfaces(){
        for(int surface:new int[]{CivicStyle.BACKGROUND,CivicStyle.PANEL,CivicStyle.HEADER,
                CivicStyle.BUTTON,CivicStyle.HOVER,CivicStyle.SELECTED,CivicStyle.DISABLED}){
            assertTrue(contrast(CivicStyle.TEXT,surface)>=4.5);
            assertTrue(contrast(CivicStyle.MUTED,surface)>=4.5);
        }
    }
    private static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    private static double luminance(int c){return .2126*channel(c>>16)+.7152*channel(c>>8)+.0722*channel(c);}
    private static double channel(int c){double n=(c&255)/255d;return n<=.04045?n/12.92:Math.pow((n+.055)/1.055,2.4);}
}

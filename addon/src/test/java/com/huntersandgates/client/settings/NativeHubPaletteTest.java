package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeHubPaletteTest {
    @Test void originalSlateSurfacesBecomeLighterBlueAndRetainAlpha(){
        for(int c:new int[]{0xff0e1520,0xff182335,0xff29415d,0xe0131b29}){
            int actual=NativeHubPalette.surface(c);
            assertNotEquals(c,actual);
            assertEquals(c>>>24,actual>>>24);
            assertTrue(((actual>>>8)&255)>((c>>>8)&255));
            assertTrue((actual&255)>(c&255));
        }
    }
    @Test void mutedTextBecomesReadableWithoutChangingSemanticAccents(){
        int label=0xff98a8bb;
        int actual=NativeHubPalette.label(label);
        assertNotEquals(label,actual);
        assertEquals(label>>>24,actual>>>24);
        assertEquals(actual&0xffffff,NativeHubPalette.label(label&0xffffff));
        for(int c:new int[]{0xff54fcfc,0xff56c5fc,0xff52e695,0xffffcc66,0xffff5555,0xffc07cff,0xffe6f2fc,0xff777777,0xff303030}){
            assertEquals(c,NativeHubPalette.label(c));
            assertEquals(c,NativeHubPalette.surface(c));
        }
    }
    @Test void lowOpacityOverlaysAndBlackShadowsKeepTheirOriginalColor(){
        for(int c:new int[]{0x800e1520,0xff000000,0x00182235,0xff3d3028,0xff20321c})
            assertEquals(c,NativeHubPalette.surface(c));
    }
    @Test void otherGuiCallsRemainUnthemedOutsideBoundRender(){
        var scope=new NativeHubPalette.Scope();
        assertFalse(scope.active());
        assertEquals(0xff0e1520,scope.surface(0xff0e1520));
        assertEquals(0xff98a8bb,scope.label(0xff98a8bb));
        assertEquals(0,scope.surfaces());assertEquals(0,scope.labels());
        scope.begin();
        try{
            assertTrue(scope.active());
            assertNotEquals(0xff0e1520,scope.surface(0xff0e1520));
            assertNotEquals(0xff98a8bb,scope.label(0xff98a8bb));
            assertEquals(0xffff5555,scope.label(0xffff5555));
            assertEquals(1,scope.surfaces());assertEquals(1,scope.labels());
            assertThrows(IllegalStateException.class,scope::begin);
        }finally{scope.end();}
        assertFalse(scope.active());
        assertEquals(0xff0e1520,scope.surface(0xff0e1520));
        assertEquals(0xff98a8bb,scope.label(0xff98a8bb));
        assertEquals(1,scope.surfaces());assertEquals(1,scope.labels());
        scope.begin();
        assertEquals(0,scope.surfaces());assertEquals(0,scope.labels());
        scope.reset();
        assertFalse(scope.active());
        assertEquals(0xff0e1520,scope.surface(0xff0e1520));
    }
}

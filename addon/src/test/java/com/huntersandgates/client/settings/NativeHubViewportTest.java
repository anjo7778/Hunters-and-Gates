package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeHubViewportTest {
    @Test void renderAndNativePointerUseTheSameTransform(){
        for(int w=320;w<=1920;w+=16)for(int h=240;h<=1080;h+=12){
            var v=NativeHubViewport.fit(w,h);
            assertTrue(v.framed());
            assertTrue(v.x()>=NativeHubViewport.SIDE-1e-8);
            assertTrue(v.y()>=NativeHubViewport.TOP-1e-8);
            assertTrue(v.right()<=w-NativeHubViewport.SIDE+1e-8);
            assertTrue(v.bottom()<=h-NativeHubViewport.BOTTOM+1e-8);
            assertEquals(w*.37,v.nativeX(v.actualX(w*.37)),1e-7);
            assertEquals(h*.63,v.nativeY(v.actualY(h*.63)),1e-7);
            assertTrue(v.contains(v.actualX(w*.37),v.actualY(h*.63)));
            assertFalse(v.contains(v.homeX()+v.homeWidth()/2d,v.homeY()+8));
            assertTrue(v.homeHit(v.homeX()+v.homeWidth()/2d,v.homeY()+8));
            assertTrue(v.fullHit(v.fullX()+v.homeWidth()/2d,v.homeY()+8));
            assertFalse(v.homeHit(v.fullX()+v.homeWidth()/2d,v.homeY()+8));
        }
    }
    @Test void unsupportedSmallViewportRemainsNativeFullSize(){
        var v=NativeHubViewport.fit(300,200);
        assertFalse(v.framed());assertEquals(1,v.scale());assertEquals(100,v.nativeX(100));
        assertFalse(v.homeHit(20,185));
    }
}

package com.huntersandgates.appearance;
import java.util.List;
import com.huntersandgates.appearance.EffectMesh.Point;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativePortalFitTest {
    @Test void fitsRealPlaneInsteadOfSmallCollisionBox(){
        var fit=NativePortalFit.fit(List.of(new Point(-4,0,14),new Point(4,0,14),
                new Point(4,8,14),new Point(-4,8,14)),new Point(0,0,1),new Point(0,1,0)).orElseThrow();
        assertEquals(4,fit.modelHalfWidth(),1e-6);
        assertEquals(4,fit.modelHalfHeight(),1e-6);
        assertEquals(4.88,fit.halfWidth(),1e-6);
        assertEquals(4,fit.center().y(),1e-6);
        assertEquals("native-plane",fit.alignment());
    }
    @Test void failsClosedForInvalidOrOversizedGeometry(){
        var forward=new Point(0,0,1);var up=new Point(0,1,0);
        assertTrue(NativePortalFit.fit(List.of(Point.ZERO),forward,up).isEmpty());
        assertTrue(NativePortalFit.fit(List.of(Point.ZERO,Point.ZERO,Point.ZERO,Point.ZERO),forward,up).isEmpty());
        assertTrue(NativePortalFit.fit(List.of(new Point(-9,0,14),new Point(9,0,14),
                new Point(9,8,14),new Point(-9,8,14)),forward,up).isEmpty());
    }
}

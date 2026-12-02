package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.appearance.SkinShellEdges.*;

class SkinShellEdgesTest {
    @Test void transparentAndOpaqueMasks(){
        var transparent=capture(64,(x,y)->0);
        for(Part p:Part.values())assertTrue(transparent.edges(p,true).isEmpty());
        var opaque=capture(64,(x,y)->255);
        assertEquals(192,opaque.edges(Part.HAT,true).size());
        assertEquals(156,opaque.edges(Part.JACKET,true).size());
        assertTrue(opaque.edges(Part.RIGHT_SLEEVE,true).size()<opaque.edges(Part.RIGHT_SLEEVE,false).size());
    }
    @Test void oneOpaqueCellProducesFourWallsWithActualColorSample(){
        int x=20*16+2,y=36*16+3;
        var mask=capture(1024,(px,py)->px==x&&py==y?255:0);
        var edges=mask.edges(Part.JACKET,true);
        assertEquals(4,edges.size());
        for(var e:edges){
            assertEquals((x+.5)/1024,e.sample().u());
            assertEquals((y+.5)/1024,e.sample().v());
        }
    }
    @Test void boundEndpointsStayOnTriangleAndTransparentFaceIsExcluded(){
        var edge=new Edge(new Uv(.25,.25),new Uv(.25,.50),new Uv(.26,.375));
        var s=bind(edge,new Uv(.25,.25),new Uv(.5,.375),new Uv(.25,.5));
        assertNotNull(s);
        assertEquals(1,s.start().a(),1e-8);
        assertEquals(1,s.end().c(),1e-8);
        assertNull(bind(edge,new Uv(.25,.25),new Uv(0,.375),new Uv(.25,.5)));
    }
    @Test void splitAcrossNativeTrianglesCoversEntireEdge(){
        var edge=new Edge(new Uv(.125,.25),new Uv(.375,.25),new Uv(.25,.26));
        var a=new Uv(0,0);var b=new Uv(.5,0);var c=new Uv(.5,.5);var d=new Uv(0,.5);
        var s1=bind(edge,a,b,c);var s2=bind(edge,a,c,d);
        assertNotNull(s1);assertNotNull(s2);
        assertEquals(.25, s1.start().c()*.5+s1.start().b()*.5,1e-9);
        assertEquals(.375,s1.end().c()*.5+s1.end().b()*.5,1e-9);
        assertEquals(.125,s2.start().b()*.5,1e-9);
        assertEquals(.25,s2.end().b()*.5,1e-9);
    }
    @Test void eightKSamplingIsBounded(){
        int[] count={0};
        var mask=capture(8192,(x,y)->{assertTrue(x>=0&&x<8192&&y>=0&&y<8192);count[0]++;return 0;});
        assertEquals(4,mask.density());assertEquals(256*256*16,count[0]);
        assertThrows(IllegalArgumentException.class,()->capture(16384,(x,y)->255));
    }
}

package com.huntersandgates.appearance;

import com.huntersandgates.appearance.EffectMesh.Point;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class EffectMeshTest {
    @Test void qualityNeverRemovesCoreAndBoundsGeometry() {
        int previous=0;
        for(var quality:VisualQuality.values()) {
            assertEquals(2,quality.corePlanes());
            assertTrue(quality.beamQuads()>previous);
            assertTrue(quality.beamQuads()<=8);
            previous=quality.beamQuads();
        }
        assertEquals(2,VisualQuality.LOW.beamQuads());
        assertEquals(8,VisualQuality.CINEMATIC.beamQuads());
    }

    @Test void arbitraryAndVerticalBeamsKeepTheExactLongitudinalEndpoints() {
        Point start=new Point(1,2,3);
        for(Point end:new Point[]{new Point(5,8,11),new Point(1,8,3),new Point(5,2,3)}) {
            Point direction=end.sub(start).unit();
            double length=Math.sqrt(end.sub(start).lengthSquared());
            // Observer exactly on the axis exercises the stable fallback.
            var quads=EffectMesh.beam(start,end,start,0.3,4);
            assertEquals(4,quads.size());
            for(var quad:quads) {
                assertEquals(0,quad.a().sub(start).dot(direction),1e-9);
                assertEquals(0,quad.d().sub(start).dot(direction),1e-9);
                assertEquals(length,quad.b().sub(start).dot(direction),1e-9);
                assertEquals(length,quad.c().sub(start).dot(direction),1e-9);
                assertEquals(.09,quad.a().sub(start).lengthSquared(),1e-9);
                assertEquals(1,quad.normal().lengthSquared(),1e-9);
            }
        }
    }

    @Test void invalidAndDegenerateGeometryFailsClosed() {
        Point zero=Point.ZERO,end=new Point(0,0,1);
        assertTrue(EffectMesh.beam(zero,zero,zero,.1,2).isEmpty());
        assertTrue(EffectMesh.beam(zero,end,zero,Double.NaN,2).isEmpty());
        assertTrue(EffectMesh.beam(zero,end,zero,1,9).isEmpty());
        assertTrue(EffectMesh.beam(zero,new Point(0,0,257),zero,1,2).isEmpty());
        assertTrue(EffectMesh.beam(zero,new Point(Double.POSITIVE_INFINITY,0,1),zero,.1,2).isEmpty());
        assertTrue(EffectMesh.billboard(zero,end,end,1,1).isEmpty());
    }

    @Test void billboardHasIndependentOrthogonalDimensions() {
        var quad=EffectMesh.billboard(Point.ZERO,new Point(2,0,0),new Point(1,2,0),.5,1).getFirst();
        assertEquals(1,quad.b().sub(quad.a()).lengthSquared(),1e-9);
        assertEquals(4,quad.d().sub(quad.a()).lengthSquared(),1e-9);
        assertEquals(0,quad.b().sub(quad.a()).dot(quad.d().sub(quad.a())),1e-9);
    }

    @Test void localQualitySurvivesReloadAndInvalidFileFallsBack(@TempDir Path dir) throws Exception {
        Path file=dir.resolve("config/visual-quality.txt");
        assertEquals(VisualQuality.BALANCED,VisualQualityStore.load(file));
        for(var quality:VisualQuality.values()) {
            VisualQualityStore.save(file,quality);
            assertEquals(quality,VisualQualityStore.load(file));
        }
        Files.writeString(file,"9:future");
        assertEquals(VisualQuality.BALANCED,VisualQualityStore.load(file));
        assertEquals("9:future",Files.readString(file));
        Files.writeString(file,"x".repeat(100));
        assertEquals(VisualQuality.BALANCED,VisualQualityStore.load(file));
        assertThrows(IllegalArgumentException.class,()->VisualQuality.fromId("unknown"));
    }
}

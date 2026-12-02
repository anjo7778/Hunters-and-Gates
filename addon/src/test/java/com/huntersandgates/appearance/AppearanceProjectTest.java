package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.io.*;
import java.util.Base64;
import java.nio.ByteBuffer;
import static org.junit.jupiter.api.Assertions.*;

class AppearanceProjectTest {
    @TempDir Path folder;
    private static byte[] png(){return ByteBuffer.allocate(33).putLong(0x89504e470d0a1a0aL).putInt(13).putInt(0x49484452).putInt(1024).putInt(1024).array();}
    private static String project(String fields){
        return "{\"schema\":\"hd-skin-studio\",\"version\":2,\"mode\":\"cinematic\",\"sourcePNG\":\"data:image/png;base64,"+
            Base64.getEncoder().encodeToString(png())+"\",\"settings\":{"+fields+"}}";
    }
    @Test void studioV2ReadsNumericStringsAndCinematicDefaults()throws IOException{
        var selected=AppearanceProject.parse(project("\"body\":\"slim\",\"bodyContour\":false,\"chestProjection\":\"0.85\",\"chestHeight\":\"7.85\",\"hipWidth\":\"1.075\",\"shoulderWidth\":\"1.025\",\"layerGap\":\"0.08\",\"clothShell\":\"0.14\""));
        assertTrue(selected.slim());assertTrue(selected.shape().enabled());assertEquals(7.85,selected.shape().chestHeight());
        assertEquals(.85,selected.shape().chestProjection());assertEquals(1.075,selected.shape().hipWidth());
        var path=folder.resolve("profile.avatar");
        LocalSkinFile.write(path,selected.png(),selected.slim(),selected.shape());
        var reloaded=LocalSkinFile.read(path);
        assertArrayEquals(selected.png(),reloaded.png());assertEquals(selected.shape(),reloaded.shape());assertTrue(reloaded.slim());
        LocalSkinFile.write(path,reloaded.png(),false,reloaded.shape().enabled(false));
        assertFalse(LocalSkinFile.read(path).slim());assertFalse(LocalSkinFile.read(path).shape().enabled());
    }
    @Test void legacyV1RestoresWithoutShaping()throws IOException{
        Path path=folder.resolve("v1.avatar");
        try(var out=new DataOutputStream(Files.newOutputStream(path))){
            out.writeInt(0x48474101);out.writeByte(1);out.writeInt(png().length);out.write(png());
        }
        var restored=LocalSkinFile.read(path);
        assertTrue(restored.slim());assertEquals(BodyShape.DEFAULT,restored.shape());
    }
    @Test void rejectsExternalSourceAndInvalidSettings(){
        assertThrows(IllegalArgumentException.class,()->AppearanceProject.parse(project("\"body\":\"slim\",\"chestProjection\":\"NaN\"")));
        assertThrows(IllegalArgumentException.class,()->AppearanceProject.parse(project("\"body\":\"slim\",\"chestProjection\":2")));
        assertThrows(IllegalArgumentException.class,()->AppearanceProject.parse(project("\"body\":\"other\"")));
        assertThrows(IllegalArgumentException.class,()->AppearanceProject.parse(project("\"bodyContour\":\"true\"")));
        assertThrows(IllegalArgumentException.class,()->AppearanceProject.parse(project("").replace("data:image/png;base64,","https://example.invalid/")));
    }
    @Test void layerVisibilityRemainsIndependentOfContourAndPreservesOrdinaryFastPath(){
        var flat=AppearanceProject.parse(project("\"body\":\"slim\",\"artworkFirst\":true,\"bodyContour\":false,\"layers\":false")).shape();
        assertFalse(flat.enabled());assertFalse(flat.layers());assertTrue(flat.requiresNativeMesh());
        var point=new BodyShape.Point(1.58,7.8,2);
        assertEquals(point,flat.deform(BodyShape.Part.TORSO,point));
        assertFalse(flat.layers(true).requiresNativeMesh());
        assertFalse(BodyShape.DEFAULT.requiresNativeMesh());
        assertTrue(BodyShape.DEFAULT.enabled(true).requiresNativeMesh());
        assertTrue(flat.enabled(true).requiresNativeMesh());
    }
    @Test void studioContourDisplacesOnlyFrontAndMaintainsFiniteNormal(){
        var s=BodyShape.DEFAULT.enabled(true);
        var front=new BodyShape.Point(1.58,7.8,2);
        assertTrue(s.deform(BodyShape.Part.TORSO,front).z()>2.7);
        var back=new BodyShape.Point(1.58,7.8,-2);
        // The Studio hip term also slightly displaces the back; chest projection itself must not.
        assertEquals(s.chest(0).deform(BodyShape.Part.TORSO,back).z(),s.deform(BodyShape.Part.TORSO,back).z(),1e-8);
        assertEquals(front,s.enabled(false).deform(BodyShape.Part.TORSO,front));
        var side=new BodyShape.Point(4,7.8,2);
        assertEquals(2,s.deform(BodyShape.Part.TORSO,side).z(),1e-8);
        var n=s.normal(BodyShape.Part.TORSO,new BodyShape.Point(2,7,2),new BodyShape.Point(0,0,1));
        assertEquals(1,Math.sqrt(n.x()*n.x()+n.y()*n.y()+n.z()*n.z()),1e-8);
        assertTrue(n.z()>0);
    }
}

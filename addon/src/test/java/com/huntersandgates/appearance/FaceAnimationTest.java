package com.huntersandgates.appearance;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class FaceAnimationTest {
    @TempDir Path folder;
    private static byte[] header(int n){return ByteBuffer.allocate(33).putLong(0x89504e470d0a1a0aL)
        .putInt(13).putInt(0x49484452).putInt(n).putInt(n).array();}
    private static String uri(int n){return "data:image/png;base64,"+Base64.getEncoder().encodeToString(header(n));}
    private static JsonObject project(){
        var root=new JsonObject();root.addProperty("schema","hd-skin-studio");root.addProperty("version",2);
        root.addProperty("sourcePNG",uri(1024));root.add("settings",new JsonObject());
        var face=new JsonObject();face.addProperty("version",1);face.addProperty("mode","painted-uv");face.addProperty("nativeFaceSize",128);
        var blink=new JsonArray();blink.add(JsonNull.INSTANCE);
        for(int i=0;i<12;i++)blink.add(uri(128));
        face.add("blinkFrames",blink);var mouth=new JsonObject();
        for(String key:List.of("soft","wide","round","narrow"))mouth.addProperty(key,uri(128));
        face.add("mouthFrames",mouth);root.add("faceAnimation",face);
        return root;
    }
    @Test void importsAndPersistsAuthoredFrames()throws Exception{
        var selection=AppearanceProject.parse(project().toString());
        assertEquals(12,selection.face().blink().size());assertEquals(4,selection.face().mouth().size());
        var path=folder.resolve("animated.avatar");
        LocalSkinFile.write(path,selection.png(),true,selection.shape(),selection.face());
        var reload=LocalSkinFile.read(path);
        assertArrayEquals(selection.png(),reload.png());assertEquals(128,reload.face().faceSize());
        for(int i=0;i<12;i++)assertArrayEquals(selection.face().blink().get(i),reload.face().blink().get(i));
        for(int i=0;i<4;i++)assertArrayEquals(selection.face().mouth().get(i),reload.face().mouth().get(i));
        LocalSkinFile.write(path,reload.png(),false,reload.shape().enabled(true),reload.face());
        assertNotNull(LocalSkinFile.read(path).face());
    }
    @Test void rejectsWrongSizeRemoteUriAndMalformedCount(){
        var root=project();var face=root.getAsJsonObject("faceAnimation");
        face.getAsJsonObject("mouthFrames").addProperty("soft",uri(64));
        assertThrows(IllegalArgumentException.class,()->AppearanceProject.parse(root.toString()));
        face.getAsJsonObject("mouthFrames").addProperty("soft","https://invalid.example/frame.png");
        assertThrows(IllegalArgumentException.class,()->AppearanceProject.parse(root.toString()));
        var invalid=project();invalid.getAsJsonObject("faceAnimation").getAsJsonArray("blinkFrames").remove(1);
        assertThrows(IllegalArgumentException.class,()->AppearanceProject.parse(invalid.toString()));
    }
    @Test void timingAndCompositionAreIndependent(){
        assertEquals(0,FaceAnimation.blinkPose(0,12));assertEquals(12,FaceAnimation.blinkPose(4450,12));
        assertEquals(0,FaceAnimation.blinkPose(4699,12));assertEquals(0,FaceAnimation.blinkPose(4450,0));
        assertEquals(1,FaceAnimation.mouthPose(111,900));assertEquals(2,FaceAnimation.mouthPose(222,900));
        assertEquals(0,FaceAnimation.mouthPose(900,900));
        assertEquals(0xff112233,FaceAnimation.over(0xff112233,0x00123456));
        assertEquals(0xffaabbcc,FaceAnimation.over(0xff112233,0xffaabbcc));
        assertEquals(0xff808080,FaceAnimation.over(0xff000000,0x80ffffff));
        assertEquals(0x80abcdef,FaceAnimation.over(0x00000000,0x80abcdef));
    }
}

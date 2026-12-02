package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PaintedJudgmentMaskTest {
    @TempDir Path dir;
    static byte[] header(int n){return ByteBuffer.allocate(33).putLong(0x89504e470d0a1a0aL)
        .putInt(13).putInt(0x49484452).putInt(n).putInt(n).array();}
    @Test void channelsPreserveAnatomicalSideAndTransparency(){
        assertEquals(0x44ffffff,FaceAnimation.glowPixel(0xff005544,false));
        assertEquals(0x55ffffff,FaceAnimation.glowPixel(0xff005544,true));
        assertEquals(0,FaceAnimation.glowPixel(0x0000ffff,true));
        assertEquals(0,FaceAnimation.glowPixel(0xff00ff00,false));
    }
    @Test void exactPoseCountAndWorldLocalPersistence()throws Exception{
        var blink=Collections.nCopies(12,header(128));var mouth=Collections.nCopies(4,header(128));
        var masks=Collections.nCopies(13,header(128));String hash="a".repeat(64);
        assertThrows(IllegalArgumentException.class,()->new FaceAnimation(128,blink,mouth,hash,List.of(header(128))));
        assertThrows(IllegalArgumentException.class,()->new FaceAnimation(128,blink,mouth,"",masks));
        assertThrows(IllegalArgumentException.class,()->new FaceAnimation(128,blink,mouth,hash,Collections.nCopies(13,header(64))));
        var face=new FaceAnimation(128,blink,mouth,hash,masks);
        var path=dir.resolve("avatar.avatar");LocalSkinFile.write(path,header(1024),false,BodyShape.DEFAULT,face);
        var saved=LocalSkinFile.read(path);assertEquals(13,saved.face().eyeGlowMasks().size());
        assertEquals(hash,saved.face().sourceHash());
        for(byte[] mask:saved.face().eyeGlowMasks())assertArrayEquals(header(128),mask);
        LocalSkinFile.write(path,saved.png(),true,saved.shape().enabled(true),saved.face());
        assertEquals(13,LocalSkinFile.read(path).face().eyeGlowMasks().size());
        var older=new FaceAnimation(128,blink,mouth,hash);
        LocalSkinFile.write(path,header(1024),false,BodyShape.DEFAULT,older);
        assertTrue(LocalSkinFile.read(path).face().eyeGlowMasks().isEmpty());
    }
}

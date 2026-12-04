package com.huntersandgates.bestiary;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SlimeRigTest {
    private static SlimeRig load() throws IOException {
        return SlimeRig.load(i->SlimeRigTest.class.getResourceAsStream(
            "/assets/huntersgates/"+SlimeRig.RESOURCE+i+".json"));
    }
    @Test void originalTopologyAndAllFiveAnimationsRemainRenderable() throws IOException {
        SlimeRig rig=load();
        assertEquals(1520,SlimeRig.INDICES/3);
        for(int i=0;i<SlimeRig.INDICES;i++)assertTrue(rig.index(i)>=0 && rig.index(i)<SlimeRig.VERTICES);
        for(int i=0;i<SlimeRig.VERTICES;i++){
            assertTrue(rig.u(i)>=0 && rig.u(i)<=1 && rig.v(i)>=0 && rig.v(i)<=1);
        }
        for(var clip:SlimeRig.Clip.values()){
            float[] start=rig.sample(clip,0).positions();
            boolean moved=false;
            for(float t=0;t<=clip.lengthTicks();t+=.5f){
                var pose=rig.sample(clip,t);
                for(int i=0;i<start.length;i+=3){
                    for(int j=0;j<3;j++){
                        float x=pose.positions()[i+j];
                        assertTrue(Float.isFinite(x)&&Math.abs(x)<16,"Bounded finite position");
                        moved|=Math.abs(x-start[i+j])>.001f;
                    }
                    float[] n=pose.normals();
                    float length=n[i]*n[i]+n[i+1]*n[i+1]+n[i+2]*n[i+2];
                    assertEquals(1f,length,.002f,"Normalized skinned normal");
                }
            }
            assertTrue(moved,"Source clip must deform geometry: "+clip);
        }
    }
    @Test void timingLoopsAndClampsWithoutInventingNewFrames() throws IOException {
        SlimeRig rig=load();
        assertArrayEquals(rig.sample(SlimeRig.Clip.IDLE,2).positions(),
            rig.sample(SlimeRig.Clip.IDLE,42).positions(),.000001f);
        assertArrayEquals(rig.sample(SlimeRig.Clip.DEATH,8).positions(),
            rig.sample(SlimeRig.Clip.DEATH,100).positions(),.000001f);
        assertThrows(IllegalArgumentException.class,()->rig.sample(SlimeRig.Clip.BITE,Float.NaN));
        assertThrows(IOException.class,()->SlimeRig.decode(new byte[18008]));
        assertThrows(IOException.class,()->SlimeRig.load(i->null));
    }
}

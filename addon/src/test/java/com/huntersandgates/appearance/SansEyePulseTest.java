package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SansEyePulseTest {
    @Test void replicatedFormationAgeCannotReplayFadeInWhenClientPartialTickWraps(){
        var newborn=new SansEyePulse.Cue(SansEyePulse.Kind.BLASTER,0xE6FF303D,0,36,2913,
                SansEyeSettings.Side.LEFT,false,false);
        assertEquals(0, SansEyePulse.opacity(newborn,.8351070880889893));
        assertEquals(0, SansEyePulse.opacity(newborn,.00010704994201660156));
        var visible=new SansEyePulse.Cue(SansEyePulse.Kind.BLASTER,0xE6FF303D,1,36,2913,
                SansEyeSettings.Side.LEFT,false,false);
        assertTrue(SansEyePulse.opacity(visible,0)>0);
        assertEquals(SansEyePulse.opacity(visible,.8351070880889893),
                SansEyePulse.opacity(visible,.00010704994201660156));
        assertEquals(SansEyePulse.opacity(visible,0),SansEyePulse.opacity(visible.withSide(SansEyeSettings.Side.RIGHT),1));
        assertEquals(0, SansEyePulse.opacity(new SansEyePulse.Cue(SansEyePulse.Kind.BLASTER,0xE6FF303D,36,36,2913,
                SansEyeSettings.Side.LEFT,false,false),0));
        var steady=SansEyePulse.selectForSettings(visible,true,0xE6FF303D,SansEyeSettings.Side.LEFT,5,1);
        assertTrue(steady.interpolateAge());
        assertNotEquals(SansEyePulse.opacity(steady,0),SansEyePulse.opacity(steady,1));
    }
    private static SansEyePulse.Cue cue(SansEyePulse.Kind k,int age,int life,int id){
        return new SansEyePulse.Cue(k,0xE6FF303D,age,life,id);
    }
    @Test void animationIsFiniteAndExpires(){
        for(var kind:SansEyePulse.Kind.values()){
            for(int i=0;i<16;i++){
                var c=cue(kind,i,16,1);
                double alpha=SansEyePulse.opacity(c,.5);
                assertTrue(alpha>=0&&alpha<=1);
            }
            assertEquals(0,SansEyePulse.opacity(cue(kind,0,16,1),0));
            assertEquals(0,SansEyePulse.opacity(cue(kind,16,16,1),0));
            assertEquals(0,SansEyePulse.opacity(cue(kind,15,16,1),1));
            assertEquals(0,SansEyePulse.opacity(cue(kind,5,16,1),Double.NaN));
            assertTrue(SansEyePulse.opacity(cue(kind,4,16,1),0)>.5);
        }
    }
    @Test void overlappingCastsHaveStablePriority(){
        var bone=cue(SansEyePulse.Kind.BONE,1,12,5);
        var shortcut=cue(SansEyePulse.Kind.SHORTCUT,8,16,4);
        var blaster=cue(SansEyePulse.Kind.BLASTER,12,40,3);
        assertEquals(blaster,SansEyePulse.preferred(blaster,bone));
        assertEquals(blaster,SansEyePulse.preferred(shortcut,blaster));
        assertEquals(shortcut,SansEyePulse.preferred(bone,shortcut));
        var recent=cue(SansEyePulse.Kind.BLASTER,2,40,2);
        assertEquals(recent,SansEyePulse.preferred(blaster,recent));
        assertEquals(recent,SansEyePulse.preferred(recent,blaster));
        assertEquals(bone,SansEyePulse.preferred(bone,cue(SansEyePulse.Kind.BLASTER,40,40,7)));
        assertNull(SansEyePulse.preferred(null,cue(SansEyePulse.Kind.BONE,-1,12,1)));
        assertNull(SansEyePulse.preferred(null,new SansEyePulse.Cue(SansEyePulse.Kind.BONE,0,3,12,1)));
    }
}

package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SansEyeSettingsTest {
    @Test void allModesAndSidesRoundTrip(){
        for(var mode:SansEyeSettings.Mode.values())for(var side:SansEyeSettings.Side.values()){
            var preference=new SansEyeSettings(mode,side);
            assertEquals(preference,SansEyeSettings.decode(preference.encode()).orElseThrow());
        }
        assertEquals(SansEyeSettings.DEFAULT,SansEyeSettings.decode("1:progressive:left").orElseThrow());
        for(String bad:new String[]{"","2:off:left","1:invalid:left","1:off:invalid","1:off:left:extra"})
            assertTrue(SansEyeSettings.decode(bad).isEmpty());
    }
    @Test void modesSeparateAwakeningFromEarnedMastery(){
        var mode=SansEyeSettings.Mode.PROGRESSIVE;
        assertTrue(mode.allowsPulse(false));
        assertFalse(mode.steady(false,false));
        assertTrue(mode.steady(false,true));
        assertTrue(SansEyeSettings.Mode.ALWAYS_ON.steady(false,false));
        assertFalse(SansEyeSettings.Mode.CAST_ONLY.steady(true,true));
        assertFalse(SansEyeSettings.Mode.COMBAT_ONLY.allowsPulse(false));
        assertTrue(SansEyeSettings.Mode.COMBAT_ONLY.steady(true,false));
        assertFalse(SansEyeSettings.Mode.OFF.allowsPulse(true));
        assertFalse(SansEyeSettings.Mode.OFF.steady(true,true));
    }
    @Test void steadyGlowDoesNotFadeAtCastBoundaries(){
        var cue=new SansEyePulse.Cue(SansEyePulse.Kind.BONE,0xE6FF303D,0,121,1,SansEyeSettings.Side.RIGHT,true);
        assertTrue(SansEyePulse.opacity(cue,0)>.5);
        assertEquals(SansEyeSettings.Side.LEFT,cue.withSide(SansEyeSettings.Side.LEFT).side());
        assertEquals(0,SansEyePulse.opacity(cue,Double.NaN));
        assertEquals(0,SansEyePulse.opacity(new SansEyePulse.Cue(SansEyePulse.Kind.BONE,0xE6FF303D,121,121,1,
                SansEyeSettings.Side.LEFT,true),0));
    }
}

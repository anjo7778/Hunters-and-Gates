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
    @Test void steadyModesKeepTheirBaselineThroughActualCastSelection(){
        for(var mode:new SansEyeSettings.Mode[]{SansEyeSettings.Mode.ALWAYS_ON,
                SansEyeSettings.Mode.COMBAT_ONLY,SansEyeSettings.Mode.PROGRESSIVE}){
            boolean steady=mode.steady(true,true);
            for(int phase:new int[]{0,43,119}){
                var idle=SansEyePulse.selectForSettings(null,steady,0xE6FF303D,SansEyeSettings.Side.RIGHT,phase,1);
                for(int age:new int[]{0,1,30,31}){
                    var cast=new SansEyePulse.Cue(SansEyePulse.Kind.BLASTER,0xE6FF303D,age,31,2);
                    var selected=SansEyePulse.selectForSettings(cast,steady,0xE6FF303D,SansEyeSettings.Side.RIGHT,phase,1);
                    assertTrue(selected.steady());
                    assertEquals(SansEyeSettings.Side.RIGHT,selected.side());
                    assertEquals(age<31?SansEyePulse.Kind.BLASTER:SansEyePulse.Kind.BONE,selected.kind());
                    assertEquals(age<31?2:1,selected.sourceId());
                    for(double partial:new double[]{0,.5,1}){
                        assertEquals(SansEyePulse.opacity(idle,partial),SansEyePulse.opacity(selected,partial));
                        assertTrue(SansEyePulse.opacity(selected,partial)>.5);
                    }
                }
            }
        }
    }
    @Test void castOnlySelectionKeepsNativeAgeTintAndExpiry(){
        for(boolean steady:new boolean[]{SansEyeSettings.Mode.CAST_ONLY.steady(true,true),
                SansEyeSettings.Mode.PROGRESSIVE.steady(false,false)}){
            var cast=new SansEyePulse.Cue(SansEyePulse.Kind.BLASTER,0xE6FF303D,0,31,2);
            var selected=SansEyePulse.selectForSettings(cast,steady,0xE632ADFF,SansEyeSettings.Side.RIGHT,43,1);
            assertEquals(cast.withSide(SansEyeSettings.Side.RIGHT),selected);
            assertEquals(0, SansEyePulse.opacity(selected,0));
            assertNull(SansEyePulse.selectForSettings(null,steady,0xE632ADFF,SansEyeSettings.Side.RIGHT,43,1));
            var expired=new SansEyePulse.Cue(SansEyePulse.Kind.BLASTER,0xE6FF303D,31,31,2);
            assertNull(SansEyePulse.selectForSettings(expired,steady,0xE632ADFF,SansEyeSettings.Side.RIGHT,43,1));
        }
        var cast=new SansEyePulse.Cue(SansEyePulse.Kind.BLASTER,0xE6FF303D,0,31,2);
        assertEquals(cast.argb(),SansEyePulse.selectForSettings(cast,true,0xE632ADFF,
                SansEyeSettings.Side.RIGHT,43,1).argb());
    }
}

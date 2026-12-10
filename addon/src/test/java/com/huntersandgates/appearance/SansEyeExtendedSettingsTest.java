package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SansEyeExtendedSettingsTest {
    @Test void legacySettingsRemainByteCompatibleAndEditsPreserveNewChoices(){
        var legacy=SansEyeSettings.decode("1:combat_only:right").orElseThrow();
        assertEquals("1:combat_only:right",legacy.encode());
        var extended=legacy.withSide(SansEyeSettings.Side.BOTH).withPattern(SansEyeSettings.Pattern.DUAL)
                .withSecondaryRgb(0x10aaee).withGlowPermille(375).withEffects(false);
        assertEquals(extended, SansEyeSettings.decode(extended.encode()).orElseThrow());
        var changed=extended.withMode(SansEyeSettings.Mode.ALWAYS_ON);
        assertEquals(extended.side(),changed.side());assertEquals(extended.pattern(),changed.pattern());
        assertEquals(extended.secondaryRgb(),changed.secondaryRgb());assertEquals(375,changed.glowPermille());assertFalse(changed.effects());
    }
    @Test void completeVersionTwoChoicesRoundTripIncludingBothEyesAndZeroGlow(){
        for(var mode:SansEyeSettings.Mode.values())for(var side:SansEyeSettings.Side.values())
            for(var pattern:SansEyeSettings.Pattern.values())for(int rgb:new int[]{0,0xffffff,0x10aaee}){
                var value=new SansEyeSettings(mode,side,pattern,rgb,0,false);
                assertEquals(value, SansEyeSettings.decode(value.encode()).orElseThrow());
            }
    }
    @Test void futurePartialAmbiguousAndNoncanonicalRecordsStayUnrecognized(){
        for(String raw:new String[]{"1:always_on:both","2:off:left","3:off:left:solid:ffffff:1000:1",
                "2:off:left:solid:FFFFFF:1000:1","2:off:left:solid:ffffff:0100:1",
                "2:off:left:solid:ffffff:1001:1","2:off:left:solid:ffffff:1000:2",
                "2:off:left:solid:ffffffff:1000:1","2:off:left:solid:ffffff:1000:1:extra"})
            assertTrue(SansEyeSettings.decode(raw).isEmpty(),raw);
        assertThrows(IllegalArgumentException.class,()->new SansEyeSettings(SansEyeSettings.Mode.OFF,
                SansEyeSettings.Side.LEFT, SansEyeSettings.Pattern.SOLID,0x1000000,1000,true));
    }
}

package com.huntersandgates.test.client;

import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.appearance.SansEyePulse;

/** Test-only proof of actual head-layer vertex submissions, not a screenshot/UV alignment claim. */
public final class NativeEyeLayerSmoke {
    private static boolean crimsonBlasterSubmitted;
    private NativeEyeLayerSmoke(){}
    public static void observe(SansEyePulse.Cue cue,int quads){
        if(cue!=null&&cue.kind()==SansEyePulse.Kind.BLASTER&&quads>0
                &&cue.argb()==SansAppearance.preset("crimson").glowArgb(SansAppearance.Channel.EYE))
            crimsonBlasterSubmitted=true;
    }
    public static boolean crimsonBlasterSubmitted(){return crimsonBlasterSubmitted;}
}

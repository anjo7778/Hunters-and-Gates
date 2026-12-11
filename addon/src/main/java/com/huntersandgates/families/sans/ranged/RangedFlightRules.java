package com.huntersandgates.families.sans.ranged;

/** Provisional personal flight limits. Original native development supplies
 * the stage; these numbers grant neither flight nor a payment exemption. */
public final class RangedFlightRules {
    public static final String ROOT="sans_soul_levitation";
    public static final int INTERVAL_TICKS=20;
    private static final int[] HEIGHT={4,6,8,12,16,24,32,48,64};
    private static final double[] SPEED={.012,.016,.020,.025,.030,.040,.050,.060,.060};
    private RangedFlightRules(){}
    public static int maximumHeight(RangedDevelopmentLimits stage){return HEIGHT[java.util.Objects.requireNonNull(stage).ordinal()];}
    public static float speed(RangedDevelopmentLimits stage,double nativeMovement){
        if(!Double.isFinite(nativeMovement)||nativeMovement<=0)throw new IllegalArgumentException("Positive native movement required");
        return (float)Math.min(SPEED[java.util.Objects.requireNonNull(stage).ordinal()],Math.max(.001,nativeMovement*.3));
    }
    /** Each interval prepays the entire allowed movement rate, including
     * sprint. It is never priced from the inflated size of the native bank. */
    public static int workload(float permittedSpeed){
        if(!Float.isFinite(permittedSpeed)||permittedSpeed<=0||permittedSpeed>.060001f)
            throw new IllegalArgumentException("Bounded permitted native flight speed required");
        return Math.max(1,(int)Math.ceil(permittedSpeed*100-1e-6));
    }
}

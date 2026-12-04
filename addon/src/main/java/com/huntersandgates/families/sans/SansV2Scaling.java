package com.huntersandgates.families.sans;

/** Stable abstract refinement. Loaded entity, target and chunk budgets are deliberately separate. */
public final class SansV2Scaling {
    private SansV2Scaling(){}
    public static double refinement(double level,int evolution,double cycles){
        if(!Double.isFinite(level)||level<1||evolution<0||evolution>5||!Double.isFinite(cycles)||cycles<0)return 0;
        return Math.log1p(Math.max(0,level-100)/100)*.06+evolution*.10+Math.log1p(cycles)*.025;
    }
    public static double efficiency(double refinement){return 1/(1+.18*valid(refinement));}
    public static int ticks(int original,double refinement){
        if(original<1)throw new IllegalArgumentException("Positive native duration required");
        return Math.max(1,(int)Math.ceil(original/(1+.12*valid(refinement))));
    }
    public static double durability(double original,double refinement){
        if(!Double.isFinite(original)||original<=0)throw new IllegalArgumentException("Positive finite durability required");
        return Math.min(Float.MAX_VALUE/16.0,original*(1+.35*valid(refinement)));
    }
    public static double precision(double refinement){return 1+.12*valid(refinement);}
    public static double recovery(double refinement){return Math.min(.20,.03*valid(refinement));}
    private static double valid(double value){if(!Double.isFinite(value)||value<0)throw new IllegalArgumentException("Finite refinement required");return value;}
}

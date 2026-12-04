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
    /** Qualitative gains approach finite simulation bounds; they never grant an advanced technique. */
    public static double growth(double refinement){double r=valid(refinement);return r/(1+r);}
    public static double reach(double original,double refinement,double ceiling){
        if(!Double.isFinite(original)||!Double.isFinite(ceiling)||original<=0||ceiling<original)
            throw new IllegalArgumentException("Positive bounded native range required");
        return Math.min(ceiling,original*(1+.5*growth(refinement)));
    }
    public static int controlCapacity(int original,double refinement,int ceiling){
        if(original<1||ceiling<original||ceiling>128)throw new IllegalArgumentException("Bounded logical control capacity required");
        return original+(int)Math.floor((ceiling-original)*growth(refinement));
    }
    public static int soulStrength(int requested,double refinement){
        if(requested<1||requested>72000)throw new IllegalArgumentException("Bounded native control duration required");
        return Math.min(72000,(int)Math.ceil(requested*(1+.25*growth(refinement))));
    }
    public static double parallelDisplacement(double refinement){return 12*(1+growth(refinement));}
    public static double spatialStop(double refinement){return 3-.75*growth(refinement);}
    public static double observedVelocityWeight(double refinement){return .5+.35*growth(refinement);}
    /** Only actual owner-bound Karma may improve effectiveness, always within the original paid package. */
    public static double karmicEffectiveness(double fraction,int karma,double refinement){
        if(!Double.isFinite(fraction)||fraction<0||fraction>1||karma<0)throw new IllegalArgumentException("Finite paid Karma fraction required");
        return fraction+(1-fraction)*.5*growth(refinement)*Math.min(8,karma)/8.0;
    }
    private static double valid(double value){if(!Double.isFinite(value)||value<0)throw new IllegalArgumentException("Finite refinement required");return value;}
}

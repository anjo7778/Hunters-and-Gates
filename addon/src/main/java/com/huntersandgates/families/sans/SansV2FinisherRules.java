package com.huntersandgates.families.sans;

/** Fractions of one existing paid package. No target health assignment or unconditional execution. */
public final class SansV2FinisherRules {
    private SansV2FinisherRules(){}
    public static double effectiveness(int karma,int vulnerability,double health,double maximum){
        if(karma<0||vulnerability<0||!Double.isFinite(health)||!Double.isFinite(maximum)||health<=0||maximum<=0)return 0;
        double wound=1-Math.clamp(health/maximum,0,1);
        return Math.min(1,.55+.20*Math.min(8,karma)/8.0+.15*Math.min(3,vulnerability)/3.0+.10*wound);
    }
}

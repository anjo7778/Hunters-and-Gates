package com.huntersandgates.families.sans;

/** Initial manifestation is paid once; native melee and safe form changes do not spend SLR mana. */
public final class OsteoforgeSkillRules {
    public static final String ID="sans_osteoforge";
    public static final int LEVEL=5, PERCENT=5, COOLDOWN=60, SUMMON=22, MORPH=12;
    private OsteoforgeSkillRules(){}
    public static int price(double maximum){
        if(!Double.isFinite(maximum)||maximum<=0)return -1;
        double cost=Math.ceil(maximum*(PERCENT/100.0));
        return cost>=1&&cost<=Integer.MAX_VALUE?(int)cost:-1;
    }
    public static boolean eligible(boolean player,int level){return player&&level>=LEVEL;}
    public static double smooth(double fraction){
        if(!Double.isFinite(fraction))throw new IllegalArgumentException("Nonfinite presentation time");
        double t=Math.max(0,Math.min(1,fraction));return t*t*(3-2*t);
    }
    /** Presentation-only: 0–8 gather, 8–15 rise, 15–19 travel, 19–22 catch. */
    public static Pose pose(double tick,boolean morph){
        if(!Double.isFinite(tick))throw new IllegalArgumentException("Nonfinite presentation time");
        if(morph){double t=Math.clamp(tick/MORPH,0,1);return new Pose(1,1,smooth(t),.7+.3*Math.abs(2*t-1));}
        return new Pose(smooth((tick-8)/7),smooth((tick-15)/4),0,.1+.9*smooth((tick-8)/7));
    }
    public record Pose(double rise,double flight,double morph,double scale){}
}

package com.huntersandgates.families.sans;

/** Bounded staggered-sweep timing and yaw. No entity, damage or resource mutations. */
public final class BlasterminationRules {
    public static final String ID="sans_blastermination";
    public static final int LEVEL=81;
    private BlasterminationRules(){}
    public static boolean validTiming(int nodes,int charge,int duration,int gap){
        return nodes>=2&&nodes<=16&&charge>=24&&charge<=1200&&gap>=1&&gap<=8
                &&duration<=1200&&duration>(nodes-1)*gap+4;
    }
    /** Every lane starts at its fixed telegraphed aim and then sweeps in alternating directions. */
    public static double angle(int index,double firingAge){
        if(index<0||index>=64||!Double.isFinite(firingAge))throw new IllegalArgumentException("Invalid sweep sample");
        return (index%2==0?1:-1)*.42*Math.sin(Math.clamp(firingAge,0,1200)*.065);
    }
}

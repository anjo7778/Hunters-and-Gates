package com.huntersandgates.destruction;

/** Terrain strength is separate from health damage. Unrestricted still has finite work budgets. */
public enum DestructionProfile {
    FRAIL_BREACH(.6,1.2,16,false,false), HEAVY_IMPACT(1.4,8,96,false,true),
    BEAM(1.2,12,128,false,false), FIRE(.8,5,64,true,false), COLOSSUS(2.8,30,256,false,true);
    private final double force,hardness;
    private final int blocks;
    private final boolean fire,collapse;
    DestructionProfile(double force,double hardness,int blocks,boolean fire,boolean collapse) {
        this.force=force;this.hardness=hardness;this.blocks=blocks;this.fire=fire;this.collapse=collapse;
    }
    public double force(double power) {
        return !Double.isFinite(power)||power<0?0:force*Math.clamp(Math.log1p(power),1,8);
    }
    public double maxHardness(DestructionPolicy.Mode mode) {
        return switch(mode) {
            case OFF,VISUAL->0;case LIMITED->Math.min(hardness,3);case REALISTIC->hardness;case UNRESTRICTED->100;
        };
    }
    public int blockLimit(DestructionPolicy.Mode mode) {
        return switch(mode) {
            case OFF,VISUAL->0;case LIMITED->Math.min(blocks,24);case REALISTIC->blocks;case UNRESTRICTED->Math.min(512,blocks*2);
        };
    }
    public boolean fire(){return fire;}
    public boolean collapse(){return collapse;}
}

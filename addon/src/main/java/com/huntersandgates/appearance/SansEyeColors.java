package com.huntersandgates.appearance;

/** Deterministic cosmetic color samples. Does not change cast cues or combat warnings. */
public final class SansEyeColors {
    private SansEyeColors(){}
    public record Sample(int first,int second,boolean effects){}
    public static Sample sample(int primary,SansEyeSettings settings,long worldTick,double partialTick){
        if(settings==null||!Double.isFinite(partialTick)||partialTick<0||partialTick>1)
            return new Sample(0,0,false);
        int secondary=(primary&0xff000000)|settings.secondaryRgb();
        double opacity=settings.glowPermille()/1000.0;
        int first=primary,second=primary;
        switch(settings.pattern()){
            case SOLID -> {}
            case ALTERNATING -> first=second=Math.floorMod(worldTick,40)<20?primary:secondary;
            case DUAL -> second=secondary;
            case PULSE -> opacity*=.35+.65*(.5+.5*Math.cos((Math.floorMod(worldTick,40)+partialTick)*Math.PI/20));
        }
        return new Sample(alpha(first,opacity),alpha(second,opacity),settings.effects());
    }
    private static int alpha(int color,double factor){return (int)Math.round((color>>>24)*factor)<<24|(color&0xffffff);}
}

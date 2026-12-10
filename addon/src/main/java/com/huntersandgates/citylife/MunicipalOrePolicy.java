package com.huntersandgates.citylife;

/** Strict finite receipt and actual observed tick progression for one public
 * stockpile. Same-tick scheduler repeats never contribute work. */
final class MunicipalOrePolicy {
    static final int CELL_COUNT=48, WORK_TICKS=60, MAX_GAP=20;
    static final long MASK=(1L<<CELL_COUNT)-1;
    private MunicipalOrePolicy(){}
    static boolean validMask(long mask){return mask>=0&&(mask&~MASK)==0;}
    static boolean canExtract(long mask,int index){
        return validMask(mask)&&index>=0&&index<CELL_COUNT&&(mask&(1L<<index))==0;
    }
    static long extract(long mask,int index){
        if(!canExtract(mask,index))throw new IllegalArgumentException("Unavailable finite ore cell");
        return mask|(1L<<index);
    }
    /** Four desired ore/fuel cells may each require one32-cell original face.
     * Unknown/incomplete bootstrap proofs pass reserve0; no new tool is assumed. */
    static boolean preservesReplacementWear(int remaining,int current,int replacement,int backup){
        return current<=8&&preservesExcavationWear(remaining,current,replacement,backup);
    }
    /** Eight current cobblestones, or the same eight-unit recovery hold
     * plus construction progress, may each have a32-cell original prefix.
     * The actual single original tool still bounds usable wear at commit. */
    static boolean preservesExcavationWear(int remaining,int current,int replacement,int backup){
        return remaining>=0&&current>0&&current<=16*32&&remaining>=current&&replacement>=0&&replacement<=4*32&&backup>=0
                &&(replacement==0||remaining-current>=replacement||backup>=replacement);
    }
    record Work(long last,int ticks){
        Work{
            if(last<0||ticks<0||ticks>WORK_TICKS)throw new IllegalArgumentException("Invalid work");
        }
        boolean complete(){return ticks==WORK_TICKS;}
    }
    static Work observe(Work previous,long now){
        if(now<0)throw new IllegalArgumentException("Invalid world tick");
        if(previous==null||now<previous.last()||now-previous.last()>MAX_GAP)return new Work(now,0);
        if(now==previous.last())return previous;
        return new Work(now,Math.min(WORK_TICKS,previous.ticks()+(int)(now-previous.last())));
    }
}

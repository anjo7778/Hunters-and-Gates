package com.huntersandgates.citylife;

/** Strict finite receipt and actual observed tick progression for one public
 * stockpile. Same-tick scheduler repeats never contribute work. */
final class MunicipalOrePolicy {
    static final int CELL_COUNT=48, WORK_TICKS=60, MAX_GAP=20;
    static final long MASK=(1L<<CELL_COUNT)-1;
    static final int OPERATING_CELL_COUNT=63;
    static final long OPERATING_MASK=Long.MAX_VALUE;
    private MunicipalOrePolicy(){}
    static boolean validMask(long mask){return mask>=0&&(mask&~MASK)==0;}
    static boolean validOperatingMask(long mask){return mask>=0&&(mask&~OPERATING_MASK)==0;}
    static boolean canExtractOperating(long mask,int index){
        return validOperatingMask(mask)&&index>=0&&index<OPERATING_CELL_COUNT&&(mask&(1L<<index))==0;
    }
    static long extractOperating(long mask,int index){
        if(!canExtractOperating(mask,index))throw new IllegalArgumentException("Unavailable finite operating source cell");
        return mask|(1L<<index);
    }
    static boolean canExtract(long mask,int index){
        return validMask(mask)&&index>=0&&index<CELL_COUNT&&(mask&(1L<<index))==0;
    }
    static long extract(long mask,int index){
        if(!canExtract(mask,index))throw new IllegalArgumentException("Unavailable finite ore cell");
        return mask|(1L<<index);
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

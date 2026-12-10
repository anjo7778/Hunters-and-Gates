package com.huntersandgates.monarch;

import java.util.List;

/** Sixteen isolated flat chambers. Only the dedicated trial dimension may be built here. */
public final class MonarchSoloTrialLayout {
    public static final int SPACING=64,SIZE=32,FLOOR=80,ROOF=92;
    private MonarchSoloTrialLayout(){}
    public record Point(int x,int y,int z){}
    public static int origin(int slot){
        if(slot<0||slot>=MonarchSoloTrialState.SLOTS)throw new IllegalArgumentException("Unknown private chamber");
        return slot*SPACING;
    }
    public static Point entry(int slot){return new Point(origin(slot)+16,FLOOR+1,4);}
    public static Point boss(int slot){return new Point(origin(slot)+16,FLOOR+1,25);}
    public static List<Point> guards(int slot){
        int x=origin(slot);return List.of(new Point(x+12,FLOOR+1,13),new Point(x+14,FLOOR+1,13),
                new Point(x+17,FLOOR+1,25),new Point(x+19,FLOOR+1,25));
    }
    public static boolean inside(int slot,double x,double y,double z){
        int origin=origin(slot);
        return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)&&x>=origin+1&&x<origin+SIZE-1
                &&z>=1&&z<SIZE-1&&y>=FLOOR+.8&&y<ROOF-1;
    }
}

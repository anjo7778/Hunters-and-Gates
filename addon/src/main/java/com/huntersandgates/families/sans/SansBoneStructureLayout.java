package com.huntersandgates.families.sans;

import java.util.List;

/** Exact physical pieces. The fortress's south opening is always two blocks wide. */
public final class SansBoneStructureLayout {
    public record Panel(double x,double y,double z,double width,double height,double depth) {
        public Panel {
            if(!Double.isFinite(x+y+z+width+height+depth)||width<=0||height<=0||depth<=0||Math.max(width,depth)>8||height>3)
                throw new IllegalArgumentException("Invalid bounded bone panel");
        }
    }
    public enum Kind {
        PLATFORM("bone_platform",2,8,10,240,.5),
        CAGE("bone_cage",5,12,20,120,.5),
        FORTRESS("bone_fortress",18,12,24,240,2),
        WALL("bone_wall",0,16,12,100,.75);
        public final String handler;public final double percent,placement,healthFraction;public final int buildTicks,lifeTicks;
        Kind(String handler,double percent,double placement,int buildTicks,int lifeTicks,double healthFraction){
            this.handler=handler;this.percent=percent;this.placement=placement;this.buildTicks=buildTicks;this.lifeTicks=lifeTicks;this.healthFraction=healthFraction;
        }
        public int duration(){return buildTicks+lifeTicks;}
        public List<Panel> panels(){return switch(this){
            case PLATFORM->List.of(new Panel(0,0,0,3,.25,3));
            case WALL->List.of(new Panel(0,0,0,5,3,.35));
            case CAGE->List.of(new Panel(0,0,-1.25,2.8,3,.3),new Panel(-1.25,0,0,.3,3,2.2),
                    new Panel(1.25,0,0,.3,3,2.2),new Panel(0,0,1.25,2.8,3,.3));
            case FORTRESS->List.of(new Panel(-1.675,0,-3.35,3.35,3,.35),new Panel(1.675,0,-3.35,3.35,3,.35),
                    new Panel(-3.35,0,-1.675,.35,3,3.35),new Panel(-3.35,0,1.675,.35,3,3.35),
                    new Panel(3.35,0,-1.675,.35,3,3.35),new Panel(3.35,0,1.675,.35,3,3.35),
                    new Panel(-2.175,0,3.35,2.35,3,.35),new Panel(2.175,0,3.35,2.35,3,.35));
        };}
        public static Kind fromHandler(String id){for(var kind:values())if(("sans:"+kind.handler).equals(id))return kind;return null;}
    }
    private SansBoneStructureLayout(){}
}

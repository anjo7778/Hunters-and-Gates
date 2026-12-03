package com.huntersandgates.formation;

import com.huntersandgates.families.sans.BlasterminationRules;

/** Pure deterministic formation geometry, shared by server simulation and diagnostics. */
public final class FormationLayout {
    public enum Shape { WALL,CROSSFIRE,ORBIT,DOME,TUNNEL,RAIN,WEDGE }
    public enum Mode { PARALLEL,SIMULTANEOUS,SEQUENTIAL,SWEEP,CONVERGE,INDEPENDENT,TRACKING,STAGGERED_SWEEP }
    public record Point(double x,double y,double z) {
        public static final Point UP=new Point(0,1,0);
        public Point {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException("Nonfinite formation geometry");
        }
        public Point add(Point p){return new Point(x+p.x,y+p.y,z+p.z);}
        public Point subtract(Point p){return new Point(x-p.x,y-p.y,z-p.z);}
        public Point scale(double s){return new Point(x*s,y*s,z*s);}
        public double lengthSquared(){return x*x+y*y+z*z;}
        public Point normal(){double n=Math.sqrt(lengthSquared());return n<1e-9?new Point(0,0,1):scale(1/n);}
        public Point cross(Point p){return new Point(y*p.z-z*p.y,z*p.x-x*p.z,x*p.y-y*p.x);}
    }
    private FormationLayout(){}
    /** Offsets are bounded to sixteen blocks. Wall row zero is the lowest row. */
    public static Point offset(Shape shape,int index,int count,int columns,double spacing,Point aim,double age){
        if(count<1||count>64||index<0||index>=count||columns<1||columns>16||spacing<.5||spacing>2.5)throw new IllegalArgumentException("Invalid bounded formation layout");
        var forward=aim.normal();var horizontal=new Point(forward.x,0,forward.z).normal();
        var side=new Point(horizontal.z,0,-horizontal.x);
        double angle=Math.PI*2*index/count;
        Point result=switch(shape){
            case WALL -> side.scale((index%columns-(Math.min(columns,count)-1)*.5)*spacing)
                    .add(Point.UP.scale(index/columns*spacing)).subtract(horizontal.scale(2));
            case CROSSFIRE -> side.scale((index%2==0?-1:1)*(2.5+(index/2%3)*spacing))
                    .add(Point.UP.scale(index/6*spacing)).subtract(horizontal.scale(1.5));
            case ORBIT -> new Point(Math.cos(angle+age*.025)*3,1+Math.sin(angle*2)*.6,Math.sin(angle+age*.025)*3);
            case DOME -> {
                double height=.4+3.4*(index+.5)/count;
                double radius=Math.sqrt(Math.max(0,16-height*height));
                double phi=index*2.399963229728653;
                yield new Point(Math.cos(phi)*radius,height,Math.sin(phi)*radius);
            }
            case TUNNEL -> {
                int ringSize=Math.min(8,count);double phi=Math.PI*2*(index%ringSize)/ringSize;
                yield side.scale(Math.cos(phi)*2.5).add(Point.UP.scale(2.5+Math.sin(phi)*2.5))
                        .add(horizontal.scale((index/ringSize)*spacing));
            }
            case RAIN -> side.scale((index%columns-(Math.min(columns,count)-1)*.5)*spacing)
                    .add(horizontal.scale(3+index/columns*spacing)).add(Point.UP.scale(5+(index%3)*.35));
            case WEDGE -> side.scale((index%2==0?-1:1)*(1+index/2*.35))
                    .add(horizontal.scale(-2-index/2*.45)).add(Point.UP.scale(index%3*.6));
        };
        return result.lengthSquared()>256?result.normal().scale(16):result;
    }
    public static Point direction(Mode mode,Point origin,Point aim,Point target,int index,int count,double firingAge){
        if(mode==Mode.STAGGERED_SWEEP){
            var forward=target.subtract(origin).normal();
            double angle=BlasterminationRules.angle(index,firingAge);
            return new Point(forward.x*Math.cos(angle)+forward.z*Math.sin(angle),forward.y,
                    forward.z*Math.cos(angle)-forward.x*Math.sin(angle)).normal();
        }
        if(mode==Mode.CONVERGE||mode==Mode.INDEPENDENT||mode==Mode.TRACKING||mode==Mode.SIMULTANEOUS||mode==Mode.SEQUENTIAL)return target.subtract(origin).normal();
        var forward=aim.normal();
        if(mode!=Mode.SWEEP)return forward;
        double angle=Math.sin(firingAge*.045)*.5+(index-(count-1)*.5)*.008;
        return new Point(forward.x*Math.cos(angle)+forward.z*Math.sin(angle),forward.y,
                forward.z*Math.cos(angle)-forward.x*Math.sin(angle)).normal();
    }
    public static int offsetTicks(Mode mode,int index,int gap){return mode==Mode.SEQUENTIAL||mode==Mode.STAGGERED_SWEEP?index*gap:0;}
    public static int capacity(int masteryOrdinal){return switch(masteryOrdinal){case 0->1;case 1->4;case 2->8;case 3->16;case 4->32;default->64;};}
}

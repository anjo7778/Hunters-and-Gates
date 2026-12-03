package com.huntersandgates.families.sans;

import static com.huntersandgates.families.sans.ColossusBeamGeometry.*;

/** Dependency-free geometry checks; no Minecraft world or renderer is simulated. */
public final class ColossusBeamGeometryChecks {
    private static int checks;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    private static Box box(double x,double y,double z,double r){return new Box(new Vec(x-r,y-r,z-r),new Vec(x+r,y+r,z+r));}
    public static void main(String[] args){
        Vec mouth=new Vec(10,5,-7);
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
            if(x==0&&y==0&&z==0)continue;
            double n=Math.sqrt(x*x+y*y+z*z),dx=x/n,dy=y/n,dz=z/n;
            var beam=aim(mouth,new Vec(mouth.x()+x,mouth.y()+y,mouth.z()+z),24).orElseThrow();
            check(beam.mouth().equals(mouth),"Mouth anchor");
            check(Math.abs(beam.length()-24)<1e-8,"Range in every direction");
            check(Math.abs(beam.end().x()-mouth.x()-24*dx)<1e-8&&Math.abs(beam.end().y()-mouth.y()-24*dy)<1e-8&&Math.abs(beam.end().z()-mouth.z()-24*dz)<1e-8,"Aim alignment");
            check(beam.hits(box(mouth.x()+10*dx,mouth.y()+10*dy,mouth.z()+10*dz,.3)),"Target in beam");
            check(!beam.hits(box(mouth.x()-5*dx,mouth.y()-5*dy,mouth.z()-5*dz,.3)),"No backward damage");
            check(!beam.hits(box(mouth.x()+26*dx,mouth.y()+26*dy,mouth.z()+26*dz,.3)),"No extra range");
            var clipped=beam.clip(8);
            check(Math.abs(clipped.length()-8)<1e-8,"Block clipping");
            check(clipped.hits(box(mouth.x()+4*dx,mouth.y()+4*dy,mouth.z()+4*dz,.3)),"Target before block");
            check(!clipped.hits(box(mouth.x()+10*dx,mouth.y()+10*dy,mouth.z()+10*dz,.3)),"No hit through block");
            check(clipped.clip(20).equals(clipped),"Cannot re-extend clipped ray");
            check(!beam.clip(0).hits(box(mouth.x(),mouth.y(),mouth.z(),1)),"Unloaded path cannot damage");
            check(!beam.clip(Double.NaN).hits(box(mouth.x(),mouth.y(),mouth.z(),1)),"Invalid path cannot damage");
        }
        var b=aim(new Vec(0,0,0),new Vec(1,0,0),10).orElseThrow();
        check(!b.hits(new Box(new Vec(10,-1,-1),new Vec(11,1,1))),"Blocked endpoint excluded");
        check(b.hits(new Box(new Vec(9,-1,-1),new Vec(10,1,1))),"Near-side bounds included");
        check(!b.hits(box(5,1,0,.3)),"Parallel miss");
        check(aim(mouth,mouth,10).isEmpty(),"No zero aim");
        check(aim(mouth,new Vec(1,1,1),49).isEmpty(),"Bounded range");
        check(aim(mouth,new Vec(1,1,1),Double.NaN).isEmpty(),"No NaN range");
        check(aim(new Vec(-Double.MAX_VALUE,0,0),new Vec(Double.MAX_VALUE,0,0),24).isEmpty(),"No overflow ray");
        System.out.println("Colossus beam geometry: "+checks+" checks passed");
    }
}

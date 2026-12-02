package com.huntersandgates.families.sans;

import static com.huntersandgates.families.sans.ColossusRig.*;
import java.util.*;

public final class ColossusRigChecks {
    private static int count;
    private static void check(boolean v,String name){if(!v)throw new AssertionError(name);count++;}
    private static V v(double x,double y,double z){return new V(x,y,z);}
    public static void main(String[] args){
        var near=mesh(false);var far=mesh(true);
        check(!far.isEmpty()&&near.size()>far.size()&&near.size()<=18000&&far.size()<=6500,"LOD mesh budgets");
        for(var mesh:List.of(near,far)){
            check(mesh.stream().map(Face::joint).distinct().count()==Joint.values().length,"All joints modeled");
            check(mesh.stream().map(Face::material).distinct().count()==Material.values().length,"All material channels modeled");
            for(var face:mesh){check(face.b().sub(face.a()).cross(face.c().sub(face.a())).length()>1e-9,"No degenerate faces");}
        }
        V anchor=v(.3,2.1,-1.4);
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
            if(x==0&&y==0&&z==0)continue;
            V ray=v(x,y,z).unit();var p=pose("beam_fire",10,1,v(0,0,1),anchor,ray);
            check(p.mouth().sub(anchor).length()<1e-9,"Rendered muzzle matches server ray start");
            check(p.beamDirection().dot(ray)>1-1e-9,"Skull axis matches server beam including vertical");
            var ordinary=pose("idle",10,0,ray,null,null);
            check(ordinary.mouth().sub(mouth(V.ZERO,ray)).length()<1e-9,"Shared default mouth transform");
            for(var tr:p.joints().values()){
                check(Math.abs(tr.right().dot(tr.up()))<1e-9&&Math.abs(tr.up().dot(tr.forward()))<1e-9&&Math.abs(tr.right().dot(tr.forward()))<1e-9,"Orthogonal joints");
                check(Math.abs(tr.right().length()-1)<1e-9&&Math.abs(tr.up().length()-1)<1e-9&&Math.abs(tr.forward().length()-1)<1e-9,"Unit bases");
            }
        }
        V forward=v(0,0,1);var idle=pose("idle",0,0,forward,null,null);
        check(!pose("fly",10,0,forward,null,null).joints().get(Joint.WING_L).equals(idle.joints().get(Joint.WING_L)),"Wing motion");
        check(!pose("walk",5,0,forward,null,null).joints().get(Joint.FORE_L).equals(idle.joints().get(Joint.FORE_L)),"Walking motion");
        check(!pose("claw",0,1,forward,null,null).joints().get(Joint.FORE_L).equals(idle.joints().get(Joint.FORE_L)),"Claw motion");
        check(!pose("bite",0,1,forward,null,null).joints().get(Joint.JAW).equals(idle.joints().get(Joint.JAW)),"Bite motion");
        check(!pose("tail_sweep",0,1,forward,null,null).joints().get(Joint.TAIL_3).equals(idle.joints().get(Joint.TAIL_3)),"Tail motion");
        check(!pose("ground_slam",0,1,forward,null,null).joints().get(Joint.FORE_R).equals(idle.joints().get(Joint.FORE_R)),"Slam motion");
        System.out.printf("Colossus rig: %d checks passed; %d close and %d distant triangles%n",count,near.size(),far.size());
    }
}

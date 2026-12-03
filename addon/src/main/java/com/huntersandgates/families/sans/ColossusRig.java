package com.huntersandgates.families.sans;

import java.util.*;

/** Original procedural skeletal-dragon mesh and rigid-joint animation, no external assets. */
public final class ColossusRig {
    public static final double MUZZLE_DISTANCE=1.65,HEAD_HEIGHT=2.35;
    public enum Joint { BODY, HEAD, JAW, FORE_L, FORE_R, HIND_L, HIND_R, WING_L, WING_R, TAIL_1, TAIL_2, TAIL_3 }
    public enum Material { BONE, SKULL, DARK, EYE, TIP }
    public record V(double x,double y,double z){
        public static final V ZERO=new V(0,0,0);
        public V {if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException("Nonfinite rig coordinate");}
        public V add(V b){return new V(x+b.x,y+b.y,z+b.z);}
        public V sub(V b){return new V(x-b.x,y-b.y,z-b.z);}
        public V mul(double a){return new V(x*a,y*a,z*a);}
        public double dot(V b){return x*b.x+y*b.y+z*b.z;}
        public V cross(V b){return new V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        public double length(){return Math.hypot(Math.hypot(x,y),z);}
        public V unit(){double n=length();return n<1e-9||!Double.isFinite(n)?new V(0,0,1):mul(1/n);}
    }
    public record Transform(V origin,V right,V up,V forward){
        public V direction(V p){return right.mul(p.x).add(up.mul(p.y)).add(forward.mul(p.z));}
        public V point(V p){return origin.add(direction(p));}
        public Transform child(V offset,double pitch,double yaw,double roll){
            var r=rot(new V(1,0,0),pitch,yaw,roll);var u=rot(new V(0,1,0),pitch,yaw,roll);var f=rot(new V(0,0,1),pitch,yaw,roll);
            return new Transform(point(offset),direction(r),direction(u),direction(f));
        }
    }
    public record Face(Joint joint,Material material,V a,V b,V c){}
    public record Pose(Map<Joint,Transform> joints){
        public Pose{joints=Map.copyOf(joints);}
        public V mouth(){return joints.get(Joint.HEAD).point(v(0,0,MUZZLE_DISTANCE));}
        public V beamDirection(){return joints.get(Joint.HEAD).forward();}
    }
    private static final List<Face> CLOSE=build(12,6),DISTANT=build(6,3);
    private ColossusRig(){}
    private static V v(double x,double y,double z){return new V(x,y,z);}
    public static List<Face> mesh(boolean distant){return distant?DISTANT:CLOSE;}
    public static V mouth(V origin,V facing){return origin.add(v(0,HEAD_HEIGHT,0)).add(facing.unit().mul(MUZZLE_DISTANCE));}
    private static Transform basis(V origin,V forward){
        V f=forward.unit(),r=v(f.z,0,-f.x);
        if(r.length()<1e-8)r=v(1,0,0);else r=r.unit();
        return new Transform(origin,r,f.cross(r).unit(),f);
    }
    private static V rot(V p,double x,double y,double z){
        double c=Math.cos(x),s=Math.sin(x);p=v(p.x,p.y*c-p.z*s,p.y*s+p.z*c);
        c=Math.cos(y);s=Math.sin(y);p=v(p.x*c+p.z*s,p.y,-p.x*s+p.z*c);
        c=Math.cos(z);s=Math.sin(z);return v(p.x*c-p.y*s,p.x*s+p.y*c,p.z);
    }
    /** Facing and optional authoritative beam coordinates are relative to the rendered entity origin. */
    public static Pose pose(String phase,double ticks,double progress,V facing,V beamMouth,V beamDirection){
        Objects.requireNonNull(facing);if(!Double.isFinite(ticks))ticks=0;
        progress=Double.isFinite(progress)?Math.max(0,Math.min(1,progress)):0;
        if(phase==null)phase="idle";
        boolean fly=phase.equals("fly"),walk=phase.equals("walk"),beam=phase.startsWith("beam_");
        double t=ticks*.22,wind=Math.sin(progress*Math.PI/2),impact=phase.endsWith("_impact")?1-progress:0;
        double gait=walk?Math.sin(t)*.54:fly?-.23:.04*Math.sin(t*.5);
        double flap=fly?.12+.62*Math.sin(t*.8):-.25+.04*Math.sin(t*.5);
        double slam=phase.startsWith("ground_slam")?.30*Math.max(wind,impact):0;
        double swipe=phase.startsWith("claw")?.95*Math.max(wind,impact):0;
        double tail=phase.startsWith("tail_sweep")?1.05*Math.max(wind,impact):.16*Math.sin(t*.55);
        double jaw=beam?.49+.16*wind:phase.startsWith("bite")?.65*Math.max(wind,impact):.06;
        V horizontal=v(facing.x,0,facing.z);Transform root=basis(V.ZERO,horizontal);
        var result=new EnumMap<Joint,Transform>(Joint.class);
        result.put(Joint.BODY,root);
        V look=beam&&beamDirection!=null?beamDirection.unit():facing.unit();
        V muzzle=beam&&beamMouth!=null?beamMouth:mouth(V.ZERO,look);
        Transform head=basis(muzzle.sub(look.mul(MUZZLE_DISTANCE)),look);
        result.put(Joint.HEAD,head);result.put(Joint.JAW,head.child(v(0,-.16,.57),jaw,0,0));
        result.put(Joint.FORE_L,root.child(v(.57,1.75,.57),gait-swipe-slam,0,0));
        result.put(Joint.FORE_R,root.child(v(-.57,1.75,.57),-gait-slam,0,0));
        result.put(Joint.HIND_L,root.child(v(.54,1.55,-.85),-gait,0,0));
        result.put(Joint.HIND_R,root.child(v(-.54,1.55,-.85),gait,0,0));
        result.put(Joint.WING_L,root.child(v(.55,2.05,-.45),0,fly?.08:.50,flap));
        result.put(Joint.WING_R,root.child(v(-.55,2.05,-.45),0,fly?-.08:-.50,-flap));
        var t1=root.child(v(0,1.55,-1.2),.08,tail*.45,0);
        var t2=t1.child(v(0,-.18,-1.02),.07,tail*.7,0);
        result.put(Joint.TAIL_1,t1);result.put(Joint.TAIL_2,t2);result.put(Joint.TAIL_3,t2.child(v(0,-.12,-.85),.10,tail*.55,0));
        return new Pose(result);
    }
    private static List<Face> build(int sides,int bands){
        var b=new Builder(sides,bands);var body=Joint.BODY;var head=Joint.HEAD;var jaw=Joint.JAW;
        var bone=Material.BONE;var skull=Material.SKULL;var dark=Material.DARK;var tip=Material.TIP;
        // Spine, sternum, separated curved ribs and pelvic plates.
        b.tube(body,bone,v(0,2.05,-1.35),v(0,2.20,.75),.20,.25);
        b.tube(body,bone,v(0,1.22,-.82),v(0,1.25,.65),.13,.16);
        for(int i=0;i<6;i++){
            double z=.64-i*.30,w=.56+.16*Math.sin((i+1)*Math.PI/7);
            b.ellipsoid(body,bone,v(0,2.12,z),v(.29,.19,.18));
            b.tube(body,tip,v(0,2.20,z),v(0,2.53,z-.16),.14,.025);
            for(int s:new int[]{-1,1})b.path(body,bone,.10,v(s*.08,2.06,z),v(s*w,1.88,z+.06),v(s*w*.88,1.48,z-.04),v(s*.10,1.24,z-.12));
        }
        for(int s:new int[]{-1,1}){
            b.ellipsoid(body,bone,v(s*.46,1.72,.6),v(.34,.42,.27));
            b.ellipsoid(body,bone,v(s*.44,1.64,-.94),v(.33,.28,.43));
            b.tube(body,bone,v(s*.38,2.01,.6),v(s*.34,2.31,.10),.16,.13);
        }
        // Original long Gaster-inspired skull: separate brow, cheekbones, socket masks, swept crests, teeth.
        b.ellipsoid(head,skull,v(0,.04,.45),v(.55,.49,.61));
        b.ellipsoid(head,skull,v(0,.09,1.05),v(.40,.29,.60));
        b.ellipsoid(head,dark,v(0,.00,1.56),v(.24,.115,.07));
        for(int s:new int[]{-1,1}){
            b.ellipsoid(head,dark,v(s*.414,.12,.76),v(.15,.20,.25));
            b.ellipsoid(head,Material.EYE,v(s*.51,.13,.84),v(.075,.098,.115));
            b.tube(head,skull,v(s*.34,.31,.4),v(s*.45,.27,1.04),.15,.11);
            b.path(head,skull,.115,v(s*.5,-.02,.40),v(s*.52,-.14,.89),v(s*.27,-.09,1.47));
            b.tube(head,skull,v(s*.37,.35,.33),v(s*.65,.64,-.18),.21,.13);
            b.tube(head,tip,v(s*.65,.64,-.18),v(s*.84,.60,-.90),.13,.012);
            b.tube(head,skull,v(s*.45,.15,.06),v(s*.73,.27,-.56),.14,.018);
            for(int i=0;i<5;i++){double z=.84+i*.145,x=s*(.39-i*.035);b.tube(head,tip,v(x,-.085,z),v(x,-.23,z+.025),.061,.012);}
            b.path(jaw,skull,.12,v(s*.39,0,0),v(s*.39,-.08,.44),v(s*.18,-.06,1.03),v(0,-.055,1.04));
            for(int i=0;i<4;i++){double z=.35+i*.16,x=s*(.35-i*.052);b.tube(jaw,tip,v(x,-.04,z),v(x,.09,z-.02),.05,.009);}
        }
        // Four legs, joint knuckles and three curved claw tips per foot.
        for(var j:List.of(Joint.FORE_L,Joint.FORE_R,Joint.HIND_L,Joint.HIND_R)){
            boolean hind=j==Joint.HIND_L||j==Joint.HIND_R;double s=j==Joint.FORE_L||j==Joint.HIND_L?1:-1;
            V knee=v(s*.18,-.62,hind?.30:-.16),ankle=v(s*.10,-1.34,hind?-.20:.24);
            b.tube(j,bone,V.ZERO,knee,.19,.14);b.ellipsoid(j,bone,knee,v(.19,.18,.19));
            b.tube(j,bone,knee,ankle,.135,.095);b.tube(j,bone,knee.add(v(s*.11,0,0)),ankle.add(v(s*.09,0,0)),.068,.06);
            b.ellipsoid(j,bone,ankle,v(.19,.12,.21));
            for(int i=-1;i<=1;i++){V toe=ankle.add(v(i*.15,-.05,.30));b.tube(j,bone,ankle,toe,.085,.062);b.tube(j,tip,toe,toe.add(v(i*.045,-.07,.16)),.062,.01);}
        }
        // Skeletal batlike wings with long articulated fingers, no opaque membrane.
        for(int s:new int[]{-1,1}){
            Joint j=s>0?Joint.WING_L:Joint.WING_R;V elbow=v(s*1.0,.37,-.20),wrist=v(s*2.05,.52,-.67);
            b.tube(j,bone,V.ZERO,elbow,.18,.14);b.ellipsoid(j,bone,elbow,v(.17,.17,.17));
            b.tube(j,bone,elbow,wrist,.13,.10);b.tube(j,bone,elbow.add(v(0,-.12,-.05)),wrist,.07,.07);
            b.ellipsoid(j,bone,wrist,v(.15,.14,.14));
            for(int i=0;i<4;i++){
                V knuckle=v(s*(2.55+i*.10),.34-i*.04,-1.05-i*.45),end=v(s*(3.12-i*.32),.06-i*.07,-1.38-i*.59);
                b.tube(j,bone,wrist,knuckle,.082,.05);b.tube(j,tip,knuckle,end,.05,.008);
            }
            b.tube(j,tip,wrist,wrist.add(v(s*.32,.25,.20)),.09,.012);
        }
        // Three independently posed tail sections and vertebral spurs.
        for(var j:List.of(Joint.TAIL_1,Joint.TAIL_2,Joint.TAIL_3)){
            int i=j.ordinal()-Joint.TAIL_1.ordinal();double len=i==0?1.02:i==1?.85:.85,r=.18-i*.045;
            b.tube(j,bone,V.ZERO,v(0,i==0?-.18:-.12,-len),r,i==2?.012:r*.72);
            for(int k=0;k<3;k++){double z=-len*k/3;b.ellipsoid(j,bone,v(0,-.05*k,z),v(r*1.3,r,r*.9));b.tube(j,tip,v(0,r*.6,z),v(0,r*2,z-.17),r*.65,.008);}
        }
        return List.copyOf(b.faces);
    }
    private static final class Builder {
        final List<Face> faces=new ArrayList<>();final int sides,bands;
        Builder(int sides,int bands){this.sides=sides;this.bands=bands;}
        void tri(Joint j,Material m,V a,V b,V c){if(b.sub(a).cross(c.sub(a)).length()>1e-9)faces.add(new Face(j,m,a,b,c));}
        void quad(Joint j,Material m,V a,V b,V c,V d){tri(j,m,a,b,c);tri(j,m,a,c,d);}
        void path(Joint j,Material m,double r,V... points){for(int i=1;i<points.length;i++)tube(j,m,points[i-1],points[i],r,r);for(int i=1;i<points.length-1;i++)ellipsoid(j,m,points[i],v(r,r,r));}
        void tube(Joint j,Material m,V a,V b,double ra,double rb){
            var frame=basis(a,b.sub(a));double length=b.sub(a).length();
            for(int i=0;i<sides;i++){
                double u=2*Math.PI*i/sides,w=2*Math.PI*(i+1)/sides;
                V p=frame.point(v(ra*Math.cos(u),ra*Math.sin(u),0)),q=frame.point(v(ra*Math.cos(w),ra*Math.sin(w),0));
                V r=frame.point(v(rb*Math.cos(w),rb*Math.sin(w),length)),s=frame.point(v(rb*Math.cos(u),rb*Math.sin(u),length));
                quad(j,m,p,q,r,s);tri(j,m,a,q,p);tri(j,m,b,s,r);
            }
        }
        V ball(V c,V r,double lat,double lon){return c.add(v(r.x*Math.cos(lat)*Math.cos(lon),r.y*Math.sin(lat),r.z*Math.cos(lat)*Math.sin(lon)));}
        void ellipsoid(Joint j,Material m,V center,V radii){
            for(int k=0;k<bands;k++)for(int i=0;i<sides;i++){
                double a=-Math.PI/2+Math.PI*k/bands,b=-Math.PI/2+Math.PI*(k+1)/bands,u=2*Math.PI*i/sides,w=2*Math.PI*(i+1)/sides;
                quad(j,m,ball(center,radii,a,u),ball(center,radii,a,w),ball(center,radii,b,w),ball(center,radii,b,u));
            }
        }
    }
}

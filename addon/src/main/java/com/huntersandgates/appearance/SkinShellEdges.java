package com.huntersandgates.appearance;

import java.util.*;

/**
 * Adapted from our original SAO SkinReliefMesh (284763658d64a730f5b440287c7bf10825d528e7).
 * Bounded UV alpha-edge masks. The full-resolution outer texture is NOT replaced or
 * resampled; only the extra edge geometry uses this coarse grid.
 */
public final class SkinShellEdges {
    public enum Part { HAT,JACKET,RIGHT_SLEEVE,LEFT_SLEEVE,RIGHT_PANTS,LEFT_PANTS }
    @FunctionalInterface public interface Alpha { int at(int x,int y); }
    public record Uv(double u,double v){}
    public record Edge(Uv start,Uv end,Uv sample){}
    public record Bary(double a,double b,double c){}
    public record Segment(Bary start,Bary end,Bary opaqueSample){}
    private record Rect(int x,int y,int w,int h){}
    private record FaceKey(Part part,boolean slim){}
    public static final int MAX_EDGES=20_000;
    public static final int MAX_BOUND_SEGMENTS=32_000;
    public static final class BudgetExceededException extends IllegalArgumentException {
        public BudgetExceededException(String message){super(message);}
    }
    private SkinShellEdges(){}

    public static void requireBoundSegmentBudget(int count){
        if(count>MAX_BOUND_SEGMENTS)throw new BudgetExceededException("Native skin shell geometry exceeds budget");
    }

    /** At most 256^2 cells, each with at most sixteen reads. No NativeImage reference retained.
     * Stores an actual opaque source texel center for wall sampling, never an invented color.
     */
    public static final class Mask {
        private final int grid,density;
        private final int[] samples;
        private final int size;
        private final Map<FaceKey,List<Edge>> edges=new HashMap<>();
        private Mask(int size,int density,int[] samples){
            this.size=size;this.density=density;this.grid=64*density;this.samples=samples;
        }
        public int density(){return density;}
        public List<Edge> edges(Part part,boolean slim){
            return edges.computeIfAbsent(new FaceKey(part,slim),key->buildEdges(this,part,slim));
        }
        private boolean opaque(int x,int y){return samples[y*grid+x]>=0;}
        private Uv sample(int x,int y){
            int pixel=samples[y*grid+x];
            if(pixel<0)throw new IllegalArgumentException("Transparent edge sample");
            return new Uv((pixel%size+.5)/size,(pixel/size+.5)/size);
        }
    }
    public static Mask capture(int size,Alpha alpha){
        SkinPngRules.decodedBytes(size);
        Objects.requireNonNull(alpha);
        int density=Math.min(4,size/64),grid=64*density,step=size/grid;
        int[] samples=new int[grid*grid];Arrays.fill(samples,-1);
        int taps=Math.min(step,4);
        for(int y=0;y<grid;y++)for(int x=0;x<grid;x++){
            int chosen=-1,best=-1;
            for(int j=0;j<taps;j++)for(int i=0;i<taps;i++){
                int px=x*step+((2*i+1)*step)/(2*taps),py=y*step+((2*j+1)*step)/(2*taps);
                int a=alpha.at(px,py);
                if(a>=128&&a>best){chosen=py*size+px;best=a;}
            }
            samples[y*grid+x]=chosen;
        }
        return new Mask(size,density,samples);
    }
    private static List<Rect> faces(Part part,boolean slim){
        int x,y,w,h,d;
        switch(part){
            case HAT->{x=32;y=0;w=8;h=8;d=8;}
            case JACKET->{x=16;y=32;w=8;h=12;d=4;}
            case RIGHT_SLEEVE->{x=40;y=32;w=slim?3:4;h=12;d=4;}
            case LEFT_SLEEVE->{x=48;y=48;w=slim?3:4;h=12;d=4;}
            case RIGHT_PANTS->{x=0;y=32;w=4;h=12;d=4;}
            case LEFT_PANTS->{x=0;y=48;w=4;h=12;d=4;}
            default->throw new IllegalArgumentException("Unknown skin overlay");
        }
        return List.of(new Rect(x+d,y,w,d),new Rect(x+d+w,y,w,d),
                new Rect(x,y+d,d,h),new Rect(x+d,y+d,w,h),
                new Rect(x+d+w,y+d,d,h),new Rect(x+2*d+w,y+d,w,h));
    }
    private static List<Edge> buildEdges(Mask m,Part part,boolean slim){
        List<Edge> out=new ArrayList<>();
        int density=m.density;double unit=1.0/m.grid;
        for(var face:faces(part,slim)){
            int left=face.x*density,top=face.y*density,right=left+face.w*density,bottom=top+face.h*density;
            // Atlas face borders are closed independently. At two opaque adjoining
            // faces the walls are inside the continuous outer shell, not on its surface.
            for(int y=top;y<bottom;y++)for(int x=left;x<right;x++)if(m.opaque(x,y)){
                double a=x*unit,b=y*unit,c=(x+1)*unit,d=(y+1)*unit;
                Uv color=m.sample(x,y);
                if(x==left||!m.opaque(x-1,y))out.add(new Edge(new Uv(a,b),new Uv(a,d),color));
                if(x==right-1||!m.opaque(x+1,y))out.add(new Edge(new Uv(c,d),new Uv(c,b),color));
                if(y==top||!m.opaque(x,y-1))out.add(new Edge(new Uv(c,b),new Uv(a,b),color));
                if(y==bottom-1||!m.opaque(x,y+1))out.add(new Edge(new Uv(a,d),new Uv(c,d),color));
                if(out.size()>MAX_EDGES)throw new BudgetExceededException("Skin shell edge budget exceeded");
            }
        }
        return List.copyOf(out);
    }
    /** The native exporter may jitter integer UV boundaries by <0.001 model pixel. */
    private static Uv snap(Uv p){
        return new Uv(snap(p.u),snap(p.v));
    }
    private static double snap(double u){
        double grid=u*64,r=Math.rint(grid);
        return Math.abs(grid-r)<.0015?r/64:u;
    }
    private static Bary weights(Uv p,Uv a,Uv b,Uv c,double det){
        double x=((b.v-c.v)*(p.u-c.u)+(c.u-b.u)*(p.v-c.v))/det;
        double y=((c.v-a.v)*(p.u-c.u)+(a.u-c.u)*(p.v-c.v))/det;
        return new Bary(x,y,1-x-y);
    }
    private static double coord(Bary p,int i){return i==0?p.a:i==1?p.b:p.c;}
    private static Bary mix(Bary a,Bary b,double t){
        double x=Math.max(0,a.a+(b.a-a.a)*t),y=Math.max(0,a.b+(b.b-a.b)*t),z=Math.max(0,a.c+(b.c-a.c)*t),sum=x+y+z;
        return new Bary(x/sum,y/sum,z/sum);
    }
    /** Clip a wall to a prepared, subdivided native face triangle.
     * Reject the transparent side when two UV faces share a line. Outer wall
     * positions can then be interpolated from the exact same posed face triangle.
     */
    public static Segment bind(Edge edge,Uv a0,Uv b0,Uv c0){
        Uv a=snap(a0),b=snap(b0),c=snap(c0),s=edge.start,e=edge.end;
        double minU=Math.min(a.u,Math.min(b.u,c.u)),maxU=Math.max(a.u,Math.max(b.u,c.u));
        double minV=Math.min(a.v,Math.min(b.v,c.v)),maxV=Math.max(a.v,Math.max(b.v,c.v));
        if(Math.max(s.u,e.u)<minU-1e-8||Math.min(s.u,e.u)>maxU+1e-8||
                Math.max(s.v,e.v)<minV-1e-8||Math.min(s.v,e.v)>maxV+1e-8)return null;
        double du=e.u-s.u,dv=e.v-s.v,length=Math.hypot(du,dv);
        if(length<1e-9)return null;
        double nu=-dv/length,nv=du/length,opaque=nu*(edge.sample.u-s.u)+nv*(edge.sample.v-s.v);
        if(Math.abs(opaque)<1e-9)return null;
        double sign=Math.signum(opaque);
        double owner=Math.max(sign*(nu*(a.u-s.u)+nv*(a.v-s.v)),
                Math.max(sign*(nu*(b.u-s.u)+nv*(b.v-s.v)),sign*(nu*(c.u-s.u)+nv*(c.v-s.v))));
        if(owner<=1e-8)return null;
        double det=(b.v-c.v)*(a.u-c.u)+(c.u-b.u)*(a.v-c.v);
        if(Math.abs(det)<1e-12)return null;
        Bary ws=weights(s,a,b,c,det),we=weights(e,a,b,c,det);
        double start=0,end=1;
        for(int k=0;k<3;k++){
            double initial=coord(ws,k),delta=coord(we,k)-initial;
            if(Math.abs(delta)<1e-10){if(initial<-1e-7)return null;}
            else if(delta>0)start=Math.max(start,-initial/delta);
            else end=Math.min(end,-initial/delta);
        }
        if(end-start<=1e-6)return null;
        return new Segment(mix(ws,we,start),mix(ws,we,end),weights(edge.sample,a,b,c,det));
    }
}

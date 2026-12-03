package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.Crisis;
import java.util.ArrayList;
import java.util.List;

/** North-up block-coordinate schematic. Marker centers do not imply a cleared/occupied area. */
final class IncidentMapLayout {
    record Point(int x,int y) {}
    record Plot(Point origin,List<Point> witnesses) {
        Plot { witnesses=List.copyOf(witnesses); }
    }
    static Plot fit(Crisis crisis,int width,int height){
        if(width<16||height<16)throw new IllegalArgumentException("Map too small");
        long minX=crisis.originX(),maxX=minX,minZ=crisis.originZ(),maxZ=minZ;
        for(var r:crisis.markers()){
            long x=r.x()*256L+128,z=r.z()*256L+128;
            minX=Math.min(minX,x);maxX=Math.max(maxX,x);minZ=Math.min(minZ,z);maxZ=Math.max(maxZ,z);
        }
        double cx=(minX+maxX)/2d,cz=(minZ+maxZ)/2d;
        double scale=Math.min((width-14)/Math.max(512d,maxX-minX),(height-14)/Math.max(512d,maxZ-minZ));
        var points=new ArrayList<Point>();
        for(var r:crisis.markers())points.add(point(r.x()*256L+128,r.z()*256L+128,cx,cz,scale,width,height));
        return new Plot(point(crisis.originX(),crisis.originZ(),cx,cz,scale,width,height),points);
    }
    private static Point point(long x,long z,double cx,double cz,double scale,int width,int height){
        return new Point((int)Math.round(width/2d+(x-cx)*scale),(int)Math.round(height/2d+(z-cz)*scale));
    }
}

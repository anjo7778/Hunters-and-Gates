package com.huntersandgates.immersion;

import java.util.List;

/** Public reported-area geometry only; a farther point is not a certified shelter. */
public final class EmergencyStagingPolicy {
    public static final double MIN_GAIN = 2;
    private static final double EPSILON = 1e-6;
    public record Site(int x,int z) {}
    private EmergencyStagingPolicy() {}

    private static boolean finite(double... values) {
        for(double value:values)if(!Double.isFinite(value))return false;
        return true;
    }
    private static double squared(double x,double z,Site site) {
        double dx=x-site.x(),dz=z-site.z();
        return dx*dx+dz*dz;
    }
    public static double distance(double x,double z,List<Site> sites) {
        if(!finite(x,z)||sites==null||sites.isEmpty())return Double.NaN;
        double nearest=Double.POSITIVE_INFINITY;
        for(Site site:sites)nearest=Math.min(nearest,squared(x,z,site));
        return Math.sqrt(nearest);
    }
    /** Require progress away from the closest observed area and no approach to any other observed area. */
    public static boolean improves(double originX,double originZ,double x,double z,List<Site> sites) {
        if(!finite(originX,originZ,x,z)||sites==null||sites.isEmpty())return false;
        if(distance(x,z,sites)-distance(originX,originZ,sites)<MIN_GAIN)return false;
        return segmentAllowed(originX,originZ,originX,originZ,x,z,sites);
    }
    /** Even a path segment between otherwise acceptable nodes must not approach a reported area. */
    public static boolean segmentAllowed(double originX,double originZ,double fromX,double fromZ,
                                         double toX,double toZ,List<Site> sites) {
        if(!finite(originX,originZ,fromX,fromZ,toX,toZ)||sites==null||sites.isEmpty())return false;
        double dx=toX-fromX,dz=toZ-fromZ,length=dx*dx+dz*dz;
        if(!Double.isFinite(length))return false;
        for(Site site:sites){
            double t=length==0?0:((site.x()-fromX)*dx+(site.z()-fromZ)*dz)/length;
            t=Math.max(0,Math.min(1,t));
            double nearest=squared(fromX+t*dx,fromZ+t*dz,site);
            if(!Double.isFinite(nearest)||nearest+EPSILON<squared(originX,originZ,site))return false;
        }
        return true;
    }
}

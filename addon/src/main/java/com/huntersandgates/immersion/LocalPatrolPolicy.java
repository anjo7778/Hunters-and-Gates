package com.huntersandgates.immersion;

/** Pure bounds for short, local, noncombat walking duties. */
public final class LocalPatrolPolicy {
    public static final int RADIUS = 12;
    public static final int CHECK_INTERVAL = 20;
    public static final int REST_TICKS = 80;
    public static final int PATH_TIMEOUT = 240;
    public static final int MAX_PATH_NODES = 32;
    public static final int STARTS_PER_TICK = 4;
    private static final int[][] OFFSETS = {{6,0},{4,4},{0,6},{-4,4},{-6,0},{-4,-4},{0,-6},{4,-4}};
    public record Offset(int x,int z) {}
    private LocalPatrolPolicy() {}

    public static Offset waypoint(int index) {
        int[] p = OFFSETS[Math.floorMod(index,OFFSETS.length)];
        return new Offset(p[0],p[1]);
    }

    public static boolean within(double x,double y,double z,int anchorX,int anchorY,int anchorZ) {
        if (!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)) return false;
        double dx=x-(anchorX+.5), dz=z-(anchorZ+.5);
        return dx*dx+dz*dz<=RADIUS*RADIUS && Math.abs(y-anchorY)<=3;
    }

    public static boolean completed(double startX,double startZ,double x,double y,double z,
                                    int goalX,int goalY,int goalZ,boolean pathFinished) {
        if (!pathFinished||!Double.isFinite(startX)||!Double.isFinite(startZ)
                ||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))return false;
        double dx=x-startX,dz=z-startZ,gx=x-(goalX+.5),gz=z-(goalZ+.5);
        return dx*dx+dz*dz>=9 && gx*gx+gz*gz<=2.25 && Math.abs(y-goalY)<=1;
    }

    public static boolean expired(long started,long now) {
        return started<0 || now<started || now-started>=PATH_TIMEOUT;
    }
}

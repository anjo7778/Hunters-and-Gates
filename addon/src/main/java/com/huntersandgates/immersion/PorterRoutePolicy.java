package com.huntersandgates.immersion;

/** Bounded physical approach to an existing secured resource site. */
public final class PorterRoutePolicy {
    public static final int SEARCH_RANGE=32, WORK_RANGE=16, MIN_CLEARANCE=4, GOAL_CLEARANCE=8;
    public static final int MAX_NODES=48, TIMEOUT=300, RETRY=100, CHECK_INTERVAL=40, STARTS_PER_TICK=2;
    private PorterRoutePolicy(){}
    public static boolean within(double squaredDistance,int radius){
        return Double.isFinite(squaredDistance)&&squaredDistance>=0&&radius>0&&radius<=SEARCH_RANGE
                &&squaredDistance<=(long)radius*radius;
    }
    public static boolean clear(double dx,double dz){
        return Double.isFinite(dx)&&Double.isFinite(dz)&&dx*dx+dz*dz>=MIN_CLEARANCE*MIN_CLEARANCE;
    }
    public static boolean pathSize(int nodes){return nodes>0&&nodes<=MAX_NODES;}
    public static boolean expired(long started,long now){return started<0||now<started||now-started>=TIMEOUT;}
    public static double approachCoordinate(double gate,double offset,double horizontalDistance){
        if(!Double.isFinite(gate)||!Double.isFinite(offset)||!Double.isFinite(horizontalDistance)
                ||horizontalDistance<GOAL_CLEARANCE)return Double.NaN;
        return gate+offset/horizontalDistance*GOAL_CLEARANCE;
    }
}

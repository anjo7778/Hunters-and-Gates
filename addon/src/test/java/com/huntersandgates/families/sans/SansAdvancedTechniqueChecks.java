package com.huntersandgates.families.sans;

import static com.huntersandgates.families.sans.SansAdvancedTechniqueRules.*;

public final class SansAdvancedTechniqueChecks {
    private static int count;
    private static void check(boolean condition) { if (!condition) throw new AssertionError("Check " + count); count++; }
    private static void equal(double actual, double expected) { check(Math.abs(actual - expected) < .0001); }
    public static void main(String[] args) {
        for (int max = 1; max <= 1000; max++) {
            for (int hp = 1; hp <= max; hp++) {
                double heal = reconstruction(hp, max);
                check(heal >= 0 && heal <= max-hp && heal <= max*.30+0.0001);
            }
        }
        equal(reconstruction(50,100),30); equal(reconstruction(90,100),10);
        equal(reconstruction(0,100),0); equal(reconstruction(-1,100),0);
        equal(reconstruction(Float.NaN,100),0); equal(reconstruction(1,Float.POSITIVE_INFINITY),0);
        for (long start : new long[]{0, 100, Long.MAX_VALUE - RECONSTRUCTION_TICKS}) {
            for (int i = 0; i <= RECONSTRUCTION_TICKS; i++) {
                long now = start+i, prev = i==0 ? start : now-1;
                check(channel(start,prev,now,true,false,0,50,50)==(i==RECONSTRUCTION_TICKS?Channel.COMPLETE:Channel.WAIT));
                check(channel(start,prev,now,false,false,0,50,50)==Channel.INTERRUPT);
                check(channel(start,prev,now,true,true,0,50,50)==Channel.INTERRUPT);
                check(channel(start,prev,now,true,false,.25001,50,50)==Channel.INTERRUPT);
                check(channel(start,prev,now,true,false,0,49,50)==Channel.INTERRUPT);
                check(channel(start,prev,now,true,false,0,0,50)==Channel.INTERRUPT);
            }
        }
        check(channel(100,100,102,true,false,0,50,50)==Channel.INTERRUPT);
        check(channel(100,103,102,true,false,0,50,50)==Channel.INTERRUPT);
        check(channel(100,100,100,true,false,Double.NaN,50,50)==Channel.INTERRUPT);
        check(channel(100,100,100,true,false,.25,51,50)==Channel.WAIT);
        for(int i=0;i<=1000;i++) {
            double r=i/1000.;
            equal(slow(r), .65*(1-r));
            equal(vertical(.42,r),.42*(1-slow(r)));
            equal(vertical(-.8,r),-.8);
            check(slow(r)>=0 && slow(r)<=.65);
        }
        equal(slow(Double.NaN),0); equal(slow(-1),.65); equal(slow(2),0);
        System.out.println("Sans advanced technique rules: "+count+" checks passed");
    }
}

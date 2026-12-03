package com.huntersandgates.platform.extensions;

import java.util.*;

/** One target's actual control history, shared by all new sources; no saved progression. */
public final class ControlWindow {
    private record Interval(long start,long end){}
    private final Map<Object,Interval> windows=new IdentityHashMap<>();
    private int sequence;
    public void observe(Object source,long tick,int duration){
        if(source==null||duration<1||duration>72000)throw new IllegalArgumentException("Invalid observed control");
        prune(tick);windows.put(source,new Interval(tick,tick+duration));
    }
    public void ended(Object source,long tick){
        var old=windows.get(source);if(old!=null)windows.put(source,new Interval(old.start,Math.max(old.start,Math.min(old.end,tick))));
        prune(tick);
    }
    public int quote(long tick,int requested,double resistance,boolean blocked){
        prune(tick);
        if(blocked||requested<1||!Double.isFinite(resistance)||resistance>=1)return 0;
        long last=windows.values().stream().mapToLong(Interval::end).max().orElse(Long.MIN_VALUE/2);
        if(last>tick)return 0;
        if(tick-last>=80)sequence=0;
        double multiplier=switch(sequence){case 0->1;case 1->.5;case 2->.25;default->0;};
        int duration=(int)Math.floor(Math.min(40,requested)*multiplier*(1-Math.max(0,resistance)));
        return Math.max(0,Math.min(duration,70-covered(tick-200,tick)));
    }
    public void accepted(){sequence=Math.min(3,sequence+1);}
    /** Meaningful freedom starts after the latest actual control interval ends, including other owners. */
    public int freeTicks(long tick){
        prune(tick);
        long end=windows.values().stream().mapToLong(Interval::end).max().orElse(tick-200);
        return (int)Math.max(0,Math.min(200,tick-end));
    }
    public int covered(long from,long until){
        var intervals=windows.values().stream().filter(i->i.end>from&&i.start<until).sorted(Comparator.comparingLong(Interval::start)).toList();
        long cursor=from,total=0;
        for(var i:intervals){long begin=Math.max(cursor,Math.max(from,i.start)),end=Math.min(until,i.end);if(end>begin){total+=end-begin;cursor=end;}}
        return (int)Math.min(Integer.MAX_VALUE,total);
    }
    private void prune(long tick){windows.values().removeIf(i->i.end<=tick-200);}
}

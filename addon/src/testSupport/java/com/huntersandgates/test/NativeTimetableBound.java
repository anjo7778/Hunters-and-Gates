package com.huntersandgates.test;

import java.util.HashSet;
import java.util.List;

/** Test-only bound derived from a frozen, finite native single-track timetable.
 * It does not advance a clock, reserve a turn, or predict an unadmitted departure. */
public final class NativeTimetableBound {
    public static final String POLICY="finite_native_ferry_rotation_v1";
    public static final String TRAIN_POLICY="finite_native_train_rotation_v1";
    public static final long QUANTUM_MILLIS=50,STOP_GRACE_MILLIS=10_000,MAX_BUDGET_MILLIS=2_700_000;
    public static final int MAX_SIDINGS=64,MAX_DEPARTURES=65_536;
    public record Schedule(long siding,long circuitMillis,long repeatMillis,List<Long> departures,
                           boolean active,boolean servesItinerary) {
        public Schedule {
            if(departures==null||departures.isEmpty()||departures.size()>MAX_DEPARTURES)
                throw new IllegalArgumentException("Missing or oversized native departure table");
            departures=List.copyOf(departures);
        }
    }
    public record Bound(long entryMillis,long residualMillis,long rotationMillis,long budgetMillis,long deadlineMillis) {
        public long budgetTicks(){return budgetMillis/QUANTUM_MILLIS;}
    }
    private NativeTimetableBound(){}

    public static long maximumGap(Schedule schedule){
        if(schedule.circuitMillis()<=0||schedule.repeatMillis()<=0)
            throw new IllegalArgumentException("Native circuit and finite repeat must be positive");
        var slots=schedule.departures();long first=slots.getFirst(),last=slots.getLast();
        if(first<0)throw new IllegalArgumentException("Negative native departure");
        long gap=Math.subtractExact(Math.addExact(first,schedule.repeatMillis()),last);
        if(gap<=0)throw new IllegalArgumentException("Native slots do not form a finite cycle");
        for(int index=1;index<slots.size();index++){
            long distance=Math.subtractExact(slots.get(index),slots.get(index-1));
            if(distance<=0)throw new IllegalArgumentException("Native slots are not strictly increasing");
            gap=Math.max(gap,distance);
        }
        return gap;
    }

    public static Bound calculate(long entryMillis,List<Schedule> schedules){
        if(entryMillis<0||schedules==null||schedules.isEmpty()||schedules.size()>MAX_SIDINGS)
            throw new IllegalArgumentException("Missing or oversized native component");
        long residual=0,rotation=0;int slots=0,active=0;boolean serves=false;var ids=new HashSet<Long>();
        for(var schedule:schedules){
            if(!ids.add(schedule.siding()))throw new IllegalArgumentException("Duplicate native siding");
            slots=Math.addExact(slots,schedule.departures().size());
            if(slots>MAX_DEPARTURES)throw new IllegalArgumentException("Native component departure bound exceeded");
            long circuitWithGrace=Math.addExact(schedule.circuitMillis(),STOP_GRACE_MILLIS+QUANTUM_MILLIS);
            rotation=Math.addExact(rotation,Math.addExact(maximumGap(schedule),circuitWithGrace));
            if(schedule.active()){active++;residual=circuitWithGrace;}
            serves|=schedule.servesItinerary();
        }
        if(active>1||!serves)throw new IllegalArgumentException("Component is occupied by opposing vehicles or does not serve the itinerary");
        // The currently active vehicle may already have passed the boarding
        // platform. Allow its remaining circuit, then one complete fair siding
        // rotation, including its own next opportunity. This is deliberately
        // independent of incidental native ID order and first-departure phase.
        long sum=Math.addExact(rotation,residual);
        long budget=Math.multiplyExact(Math.floorDiv(Math.addExact(sum,QUANTUM_MILLIS-1),QUANTUM_MILLIS),QUANTUM_MILLIS);
        if(budget>MAX_BUDGET_MILLIS)throw new IllegalArgumentException("Finite native wait exceeds the unchanged whole-client bound");
        return new Bound(entryMillis,residual,rotation,budget,Math.addExact(entryMillis,budget));
    }
}

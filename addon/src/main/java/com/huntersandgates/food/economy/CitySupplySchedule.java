package com.huntersandgates.food.economy;

import java.util.Collection;
import java.util.Optional;

/** Transient fairness cursor only; cargo and financial ownership remain in the saved ledgers. */
public final class CitySupplySchedule {
    public static final long INTERVAL_TICKS=200;
    private long lastTick=-1;
    private String after;

    /** Visit at most one enrolled destination per interval. Advance the cursor
     * even when its route is blocked; skipped time never grants catch-up work. */
    public Optional<String> next(long now,Collection<String> enrolled){
        if(now<0||enrolled==null||lastTick>=0&&(now<lastTick||now-lastTick<INTERVAL_TICKS))return Optional.empty();
        lastTick=now;
        String first=null,next=null;
        for(String id:enrolled){
            if(id==null||id.isBlank())continue;
            if(first==null||id.compareTo(first)<0)first=id;
            if((after==null||id.compareTo(after)>0)&&(next==null||id.compareTo(next)<0))next=id;
        }
        if(next==null)next=first;
        if(next!=null)after=next;
        return Optional.ofNullable(next);
    }
}

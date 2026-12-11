package com.huntersandgates.families.sans.ranged;

import java.util.*;

/** Bounded transient combat arithmetic. This private-runtime-owned table is
 * neither damage, paid funding, progression nor a transferable target right.
 * Only the native adapter supplies actual opaque confirmed-damage facts. */
final class RangedKarmaLedger {
    static final int TARGETS=128,SOURCES=16,EVENTS_PER_TICK=256;
    static final double TARGET_MAX=32,TARGET_RATE=4,SOURCE_RATE=2,DECAY_PER_TICK=.05;
    private static final class Window {long at;double used;Window(long at){this.at=at;}}
    private static final class Mark {
        double amount,paid;long at;final Window total;final Map<UUID,Window> sources=new HashMap<>();
        Mark(long at){this.at=at;total=new Window(at);}
    }
    private final IdentityHashMap<Object,Mark> marks=new IdentityHashMap<>();
    private final Set<UUID> events=new HashSet<>();
    private boolean initialized;private int nativeTick;private long clock;
    private void advance(int tick){
        if(!initialized){initialized=true;nativeTick=tick;return;}
        long elapsed=Integer.toUnsignedLong(tick-nativeTick);
        if(elapsed>Integer.MAX_VALUE)throw new IllegalArgumentException("Stale native Karma clock");
        if(elapsed>0){clock=Math.addExact(clock,elapsed);nativeTick=tick;events.clear();}
    }
    private double decay(Mark mark){
        double before=mark.amount;mark.amount=Math.max(0,before-(clock-mark.at)*DECAY_PER_TICK);
        mark.paid=before>0?Math.min(mark.amount,mark.paid*(mark.amount/before)):0;mark.at=clock;return mark.amount;
    }
    private static void reset(Window window,long now){if(now-window.at>=20){window.at=now;window.used=0;}}
    double record(Object originalBody,UUID originalInvocation,UUID event,double actualHealthLost,int tick){
        return record(originalBody,originalInvocation,event,actualHealthLost,tick,true);
    }
    double hostile(Object originalBody,UUID originalAttacker,UUID event,double actualHealthLost,int tick){
        return record(originalBody,originalAttacker,event,actualHealthLost,tick,false);
    }
    private double record(Object originalBody,UUID originalInvocation,UUID event,double actualHealthLost,int tick,boolean paid){
        if(originalBody==null||originalInvocation==null||event==null||!Double.isFinite(actualHealthLost)||actualHealthLost<=0)return 0;
        advance(tick);
        if(events.contains(event)||events.size()>=EVENTS_PER_TICK)return 0;
        events.add(event);var mark=marks.get(originalBody);
        if(mark==null){
            if(marks.size()>=TARGETS)marks.entrySet().removeIf(e->decay(e.getValue())<=0);
            if(marks.size()>=TARGETS)return 0;
            mark=new Mark(clock);marks.put(originalBody,mark);
        }
        decay(mark);reset(mark.total,clock);
        mark.sources.entrySet().removeIf(e->clock-e.getValue().at>=20);
        var source=mark.sources.get(originalInvocation);
        if(source==null){if(mark.sources.size()>=SOURCES)return 0;source=new Window(clock);mark.sources.put(originalInvocation,source);}
        double gain=Math.max(0,Math.min(actualHealthLost*.1,Math.min(TARGET_MAX-mark.amount,Math.min(TARGET_RATE-mark.total.used,SOURCE_RATE-source.used))));
        mark.amount+=gain;if(paid)mark.paid+=gain;mark.total.used+=gain;source.used+=gain;return gain;
    }
    double amount(Object originalBody,int tick){advance(tick);var mark=marks.get(originalBody);return mark==null?0:decay(mark);}
    double paidAmount(Object originalBody,int tick){advance(tick);var mark=marks.get(originalBody);if(mark==null)return 0;decay(mark);return mark.paid;}
    int targets(){return marks.size();}
    void clear(){marks.clear();events.clear();}
}

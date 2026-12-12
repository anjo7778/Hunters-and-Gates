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
        double amount,paid;long at,revision;final Window total;final Map<UUID,Window> sources=new HashMap<>();
        Mark(long at){this.at=at;total=new Window(at);}
    }
    /** Same-ledger, original-body, same-native-tick arithmetic reservation.
     * This is never payment, an effect lease or a native damage right. Only a
     * separately funded Verdict source may use a successful consumption. */
    static final class Quote {
        private final RangedKarmaLedger ledger;private final Object body;private final Mark mark;
        private final long revision,clock;private final int tick;private final double amount,paid;
        private boolean consumed;
        private Quote(RangedKarmaLedger ledger,Object body,Mark mark){
            this.ledger=ledger;this.body=body;this.mark=mark;revision=mark.revision;clock=ledger.clock;tick=ledger.nativeTick;amount=mark.amount;paid=mark.paid;
        }
        double amount(){return amount;}double paidAmount(){return paid;}
    }
    static final class Consumed {
        private final double amount,paid;
        private Consumed(double amount,double paid){this.amount=amount;this.paid=paid;}
        double amount(){return amount;}double paidAmount(){return paid;}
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
    double recordHallContact(Object body,UUID invocation,UUID event,double actualHealthLost,int tick,JudgmentHallFootprint<?> pulse,boolean contested){
        return record(body,invocation,event,actualHealthLost,tick,true,pulse.markRate(contested));
    }
    private double record(Object originalBody,UUID originalInvocation,UUID event,double actualHealthLost,int tick,boolean paid){
        return record(originalBody,originalInvocation,event,actualHealthLost,tick,paid,.1);
    }
    private double record(Object originalBody,UUID originalInvocation,UUID event,double actualHealthLost,int tick,boolean paid,double rate){
        if(originalBody==null||originalInvocation==null||event==null||!Double.isFinite(actualHealthLost)||actualHealthLost<=0)return 0;
        advance(tick);
        if(events.contains(event)||events.size()>=EVENTS_PER_TICK)return 0;
        events.add(event);var mark=marks.get(originalBody);
        if(mark==null){
            // A spent/decayed zero still owns its original gain windows.
            // Reclaiming it before those expire would let table pressure
            // erase the same target/source rate limits after consumption.
            if(marks.size()>=TARGETS)marks.entrySet().removeIf(e->{var old=e.getValue();return decay(old)<=0
                    &&clock-old.total.at>=20&&old.sources.values().stream().allMatch(window->clock-window.at>=20);});
            if(marks.size()>=TARGETS)return 0;
            mark=new Mark(clock);marks.put(originalBody,mark);
        }
        decay(mark);reset(mark.total,clock);
        mark.sources.entrySet().removeIf(e->clock-e.getValue().at>=20);
        var source=mark.sources.get(originalInvocation);
        if(source==null){if(mark.sources.size()>=SOURCES)return 0;source=new Window(clock);mark.sources.put(originalInvocation,source);}
        double gain=Math.max(0,Math.min(actualHealthLost*rate,Math.min(TARGET_MAX-mark.amount,Math.min(TARGET_RATE-mark.total.used,SOURCE_RATE-source.used))));
        mark.amount+=gain;if(paid)mark.paid+=gain;mark.total.used+=gain;source.used+=gain;if(gain>0)mark.revision++;return gain;
    }
    double amount(Object originalBody,int tick){advance(tick);var mark=marks.get(originalBody);return mark==null?0:decay(mark);}
    double paidAmount(Object originalBody,int tick){advance(tick);var mark=marks.get(originalBody);if(mark==null)return 0;decay(mark);return mark.paid;}
    Quote quote(Object originalBody,int tick){
        if(originalBody==null)return null;advance(tick);var mark=marks.get(originalBody);
        return mark==null||decay(mark)<=0?null:new Quote(this,originalBody,mark);
    }
    /** Spend the exact quoted mark BEFORE a native effect attempt. Refusal,
     * native immunity or zero actual damage never restores it. Keep original
     * per-target/per-source windows and seen events: consumption cannot farm
     * another same-window gain or turn hostile evidence into paid provenance. */
    Consumed consume(Quote quote,Object originalBody,int tick){
        return consume(quote,originalBody,tick,TARGET_MAX);
    }
    /** A finite paid Verdict budget may spend only its originally priced
     * portion. Later new marks remain in this SAME ledger with their original
     * windows; no delayed quote or saved credit is adopted. */
    Consumed consume(Quote quote,Object originalBody,int tick,double maximum){
        if(!Double.isFinite(maximum)||maximum<=0||maximum>TARGET_MAX)return null;
        if(quote==null||quote.ledger!=this||quote.body!=originalBody||quote.consumed)return null;
        advance(tick);var mark=marks.get(originalBody);
        if(tick!=quote.tick||clock!=quote.clock||mark!=quote.mark||mark.revision!=quote.revision
                ||Double.compare(decay(mark),quote.amount)!=0||Double.compare(mark.paid,quote.paid)!=0)return null;
        double amount=Math.min(maximum,mark.amount),paid=mark.paid*(amount/mark.amount);
        quote.consumed=true;mark.amount-=amount;mark.paid=Math.max(0,mark.paid-paid);mark.revision++;return new Consumed(amount,paid);
    }
    int targets(){return marks.size();}
    void clear(){marks.clear();events.clear();}
}

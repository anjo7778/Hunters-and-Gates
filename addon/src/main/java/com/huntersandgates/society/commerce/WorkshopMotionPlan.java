package com.huntersandgates.society.commerce;

import java.util.*;

/** Pure presentation cadence. A visual pulse never changes a transaction. */
final class WorkshopMotionPlan {
    enum Action {
        LOAD_CRYSTAL(12,false), CHARGED(12,false), SHAPE(12,true),
        ASSEMBLE(24,true), INSPECT(12,false), COLLECT(12,false);
        final int interval;final boolean repeat;
        Action(int interval,boolean repeat){this.interval=interval;this.repeat=repeat;}
    }
    record Pulse(long at,Set<Action> played){
        Pulse{if(at<0)throw new IllegalArgumentException("Invalid presentation tick");played=Set.copyOf(played);}
    }
    static Optional<Pulse> next(Pulse previous,Action action,long now){
        if(action==null||now<0)return Optional.empty();
        if(previous!=null&&(now<previous.at()||now-previous.at()<action.interval
                ||!action.repeat&&previous.played().contains(action)))return Optional.empty();
        var played=EnumSet.noneOf(Action.class);
        if(previous!=null)played.addAll(previous.played());
        played.add(action);
        return Optional.of(new Pulse(now,played));
    }
    /** Elapsed time only bounds the visual activity. It is not a
     * progress estimate, completion test or authority for crafting. */
    static boolean processingWindow(long started,int duration,long now){
        return started>=0&&duration>0&&now>=started&&now-started<=duration+20L;
    }
    private WorkshopMotionPlan(){}
}

package com.huntersandgates.food.economy;

import java.util.UUID;

/** One transient, bounded scheduling opportunity; no cargo, funds, worker
 * assignment, persisted clock or delivery authority. Existing work always
 * continues. Only new competing local dispatches may be deferred. */
public final class RegionalDispatchWindow {
    public static final long MAX_HOLD_TICKS=1200, LOCAL_TURN_TICKS=400;
    public record Turn(String route,String supplier,UUID driver,long openedAt,long deadline) {}
    private Turn turn;
    private long nextOpen;

    public Turn current(long now){
        return turn!=null&&now>=turn.openedAt()&&now<turn.deadline()?turn:null;
    }
    public void expire(long now){if(turn!=null&&current(now)==null)finish(now);}
    public boolean begin(long now,String route,String supplier,UUID driver){
        expire(now);
        if(turn!=null||now<0||now<nextOpen||now>Long.MAX_VALUE-MAX_HOLD_TICKS
                ||route==null||route.isBlank()||supplier==null||supplier.isBlank()||driver==null)return false;
        turn=new Turn(route,supplier,driver,now,now+MAX_HOLD_TICKS);return true;
    }
    public boolean holdsLocal(long now,String supplier,UUID driver){
        var active=current(now);
        return active!=null&&active.supplier().equals(supplier)&&active.driver().equals(driver);
    }
    public void finish(long now){
        if(turn==null)return;
        turn=null;nextOpen=now>Long.MAX_VALUE-LOCAL_TURN_TICKS?Long.MAX_VALUE:Math.max(0,now)+LOCAL_TURN_TICKS;
    }
}

package com.huntersandgates.monarch.input;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Action.*;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Kind.*;

/** One server-issued connection/profile session. Owns input leases only.
 * Every emitted cast intent must still enter real native ability admission,
 * quote, payment and cooldown; this class never authorizes effects or resources. */
public final class MonarchInputSession {
    private static final int REPEAT_LEASE=15,INTERACTION_LEASE=40,REPLAY_WINDOW=256;
    private static final class Held {
        final long gesture;
        final MonarchInputArbiter.Kind mode;
        long expires,lastAttempt;
        Held(long gesture,MonarchInputArbiter.Kind mode,long expires,long now){
            this.gesture=gesture;this.mode=mode;this.expires=expires;lastAttempt=now;
        }
    }
    private final UUID session;
    private final BooleanSupplier nativeContext;
    private final Consumer<MonarchInputArbiter.Intent> sink;
    private final EnumMap<MonarchInputArbiter.Action,Held> active=new EnumMap<>(MonarchInputArbiter.Action.class);
    private final LinkedHashSet<Long> finished=new LinkedHashSet<>();
    private long sequence,highestGesture,lastTick=-1,lastPrimaryAttempt=-1;
    private long messageTick=-1;
    private int messages;
    private boolean retired;

    public MonarchInputSession(UUID session,BooleanSupplier nativeContext,Consumer<MonarchInputArbiter.Intent> sink){
        this.session=Objects.requireNonNull(session);this.nativeContext=Objects.requireNonNull(nativeContext);this.sink=Objects.requireNonNull(sink);
        if(session.equals(new UUID(0,0)))throw new IllegalArgumentException("Server session identity required");
    }
    private void time(long tick){
        if(tick<0||tick<lastTick||tick>Long.MAX_VALUE-INTERACTION_LEASE)throw new IllegalArgumentException("Monotonic native tick required");
        lastTick=tick;
    }
    private boolean newGesture(long id){
        if(finished.contains(id)||id<highestGesture-REPLAY_WINDOW||active.values().stream().anyMatch(h->h.gesture==id))return false;
        highestGesture=Math.max(highestGesture,id);return true;
    }
    private void finish(long id){
        highestGesture=Math.max(highestGesture,id);finished.add(id);
        while(finished.size()>REPLAY_WINDOW)finished.remove(finished.iterator().next());
    }
    private boolean messageAllowed(long tick,boolean stopping){
        if(messageTick!=tick){messageTick=tick;messages=0;}
        if(messages<33)messages++;
        return messages<=32||stopping;
    }
    private void emit(MonarchInputArbiter.Action action,MonarchInputArbiter.Kind kind,long id){sink.accept(new MonarchInputArbiter.Intent(action,kind,id));}
    private boolean wheelOpen(){return active.values().stream().anyMatch(h->h.mode==OPEN_WHEEL||h.mode==BEGIN_PRECISION);}
    public boolean receive(MonarchInputCommand input,long tick){
        Objects.requireNonNull(input);time(tick);
        if(retired||!session.equals(input.session())||input.sequence()<=sequence)return false;
        sequence=input.sequence();
        var action=input.action();var kind=input.intent();var held=active.get(action);
        if(!messageAllowed(tick,kind==CANCEL||kind==HOLD_END)){finish(input.gesture());return false;}
        if(kind==CANCEL){
            if(held!=null&&held.gesture==input.gesture()){
                active.remove(action);finish(input.gesture());emit(action,CANCEL,input.gesture());
            }else finish(input.gesture());
            return true;
        }
        // Releasing an existing input lease is cleanup, including during a
        // flood or lost gameplay context. It cannot admit another paid action.
        // Do not perform an unbounded native admission lookup for stop packets.
        if(kind==HOLD_END){
            if(held==null||held.gesture!=input.gesture()||held.mode!=HOLD_BEGIN)return false;
            active.remove(action);finish(input.gesture());emit(action,HOLD_END,input.gesture());return true;
        }
        if(!nativeContext.getAsBoolean()){finish(input.gesture());cancel();return false;}
        if(kind==HOLD_HEARTBEAT){
            if(held==null||held.gesture!=input.gesture()||tick>held.expires)return false;
            held.expires=tick+(held.mode==HOLD_BEGIN?REPEAT_LEASE:INTERACTION_LEASE);return true;
        }
        if(kind==SAVE_WHEEL||kind==COMMIT_PRECISION){
            if(held==null||held.gesture!=input.gesture()||tick>held.expires
                    ||kind==SAVE_WHEEL&&held.mode!=OPEN_WHEEL
                    ||kind==COMMIT_PRECISION&&held.mode!=BEGIN_PRECISION)return false;
            active.remove(action);finish(input.gesture());emit(action,kind,input.gesture());return true;
        }
        if(active.containsKey(action)||!newGesture(input.gesture()))return false;
        if(kind==OPEN_WHEEL||kind==BEGIN_PRECISION){
            boolean allowed=kind==BEGIN_PRECISION?action==MOBILITY:
                    action==FORMATION||action==FIRING||action==SECONDARY_CAST||action==CONTROL||action==UTILITY||action==AUTHORITY;
            if(!allowed){finish(input.gesture());return false;}
            cancel();
            if(retired||!nativeContext.getAsBoolean()){finish(input.gesture());return false;}
            active.put(action,new Held(input.gesture(),kind,tick+INTERACTION_LEASE,tick));
            emit(action,kind,input.gesture());return true;
        }
        if(wheelOpen()){finish(input.gesture());return false;}
        if(kind==HOLD_BEGIN&&action==PRIMARY_CAST){
            active.put(action,new Held(input.gesture(),kind,tick+REPEAT_LEASE,tick));
            attemptPrimary(input.gesture(),tick);return true;
        }
        boolean instant=kind==PRESS&&(action==PERSISTENT||action==FOCUS||action==EMERGENCY)
                ||kind==TAP&&(action==RECALL||action==SECONDARY_CAST||action==CONTROL||action==MOBILITY||action==UTILITY||action==AUTHORITY)
                ||kind==DISMISS_ALL&&action==RECALL;
        if(!instant){finish(input.gesture());return false;}
        finish(input.gesture());emit(action,kind,input.gesture());return true;
    }
    /** Must run on the server's native input thread. The handler separately
     * rechecks ownership, adopted mode, unlocked choices and the exact stored
     * revision before a settings-only compare-and-set. It must never cast.
     * Invalid/stale/denied edits cannot be retried on the same wheel gesture.
     * The selection replaces SAVE_WHEEL, rather than following that packet. */
    public boolean receiveChoice(MonarchWheelChoiceCommand input,long tick,
            Predicate<MonarchWheelChoiceCommand> nativeSettingsUpdate){
        Objects.requireNonNull(input);Objects.requireNonNull(nativeSettingsUpdate);time(tick);
        if(retired||!session.equals(input.session())||input.sequence()<=sequence)return false;
        sequence=input.sequence();
        boolean admitted=messageAllowed(tick,false);
        var held=active.get(input.action());
        if(held==null||held.mode!=OPEN_WHEEL||held.gesture!=input.gesture())return false;
        active.remove(input.action());finish(input.gesture());
        if(!admitted||tick>held.expires)return false;
        if(!nativeContext.getAsBoolean()){cancel();return false;}
        // Remove the lease before invoking native code, including callbacks
        // which synchronously close a menu, retire a session or receive input.
        return nativeSettingsUpdate.test(input);
    }
    public void tick(long now){
        time(now);
        if(retired||!nativeContext.getAsBoolean()){cancel();return;}
        for(var entry:new ArrayList<>(active.entrySet()))if(active.get(entry.getKey())==entry.getValue()&&now>entry.getValue().expires){
            var action=entry.getKey();var held=entry.getValue();active.remove(action);finish(held.gesture);emit(action,CANCEL,held.gesture);
        }
        var primary=active.get(PRIMARY_CAST);
        if(primary!=null&&primary.mode==HOLD_BEGIN&&now>primary.lastAttempt&&!wheelOpen()&&!retired&&nativeContext.getAsBoolean()){
            primary.lastAttempt=now;
            // No backlog and at most one fresh native attempt per server tick.
            // A failed quote/cooldown does not queue a later paid cast.
            attemptPrimary(primary.gesture,now);
        }
    }
    private void attemptPrimary(long gesture,long now){
        // Release/re-press packets share one clock across all gestures.
        if(lastPrimaryAttempt==now)return;
        lastPrimaryAttempt=now;emit(PRIMARY_CAST,HOLD_BEGIN,gesture);
    }
    public void cancel(){
        var prior=new EnumMap<>(active);active.clear();
        prior.forEach((action,held)->{finish(held.gesture);emit(action,CANCEL,held.gesture);});
    }
    public void retire(){retired=true;cancel();}
}

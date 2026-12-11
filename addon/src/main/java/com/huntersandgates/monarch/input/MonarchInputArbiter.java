package com.huntersandgates.monarch.input;

import java.util.EnumMap;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** Client input intent only. No ability, target, cooldown or payment permission.
 * The ordinary Minecraft bindings supply edges; native server admission owns
 * every request. Wheel/precision releases can never also dispatch a tap. */
public final class MonarchInputArbiter {
    public enum Action {
        PRIMARY_CAST(1,Mode.REPEAT), FORMATION(2,Mode.WHEEL), FIRING(3,Mode.WHEEL),
        PERSISTENT(4,Mode.IMMEDIATE), RECALL(5,Mode.RECALL), FOCUS(6,Mode.IMMEDIATE),
        SECONDARY_CAST(7,Mode.TAP_WHEEL), CONTROL(8,Mode.TAP_WHEEL),
        MOBILITY(9,Mode.PRECISION), UTILITY(10,Mode.TAP_WHEEL),
        AUTHORITY(11,Mode.TAP_WHEEL), EMERGENCY(12,Mode.IMMEDIATE);
        public final int position;
        private final Mode mode;
        Action(int position,Mode mode){this.position=position;this.mode=mode;}
    }
    private enum Mode { IMMEDIATE,REPEAT,WHEEL,TAP_WHEEL,PRECISION,RECALL }
    public enum Kind { PRESS,TAP,HOLD_BEGIN,HOLD_HEARTBEAT,HOLD_END,OPEN_WHEEL,
        SAVE_WHEEL,BEGIN_PRECISION,COMMIT_PRECISION,DISMISS_ALL,CANCEL }
    public record Intent(Action action,Kind kind,long gesture) {
        public Intent { Objects.requireNonNull(action);Objects.requireNonNull(kind);
            if(gesture<1)throw new IllegalArgumentException("Positive local gesture required"); }
    }
    private static final int HOLD_TICKS=5,HEARTBEAT_TICKS=5;
    private static final class Press {
        final long id,started;
        long heartbeat;
        boolean expanded,cancelled;
        Press(long id,long tick){this.id=id;started=tick;heartbeat=tick;}
    }
    private final EnumMap<Action,Press> active=new EnumMap<>(Action.class);
    private final java.util.EnumSet<Action> suppressed=java.util.EnumSet.allOf(Action.class);
    private final Consumer<Intent> sink;
    private final LongSupplier gestureIds;
    private long sequence,lastTick=-1;
    private Action expanded;

    public MonarchInputArbiter(Consumer<Intent> sink){this.sink=Objects.requireNonNull(sink);gestureIds=null;}
    /** The connected client shares its monotonic network sequence with
     * settings edits. Local intent is still not server admission authority. */
    public MonarchInputArbiter(Consumer<Intent> sink,LongSupplier gestureIds){this.sink=Objects.requireNonNull(sink);this.gestureIds=Objects.requireNonNull(gestureIds);}
    private long nextGesture(){
        try{
            if(sequence==Long.MAX_VALUE)throw new IllegalStateException("Input gesture space exhausted");
            long next=gestureIds==null?sequence+1:gestureIds.getAsLong();
            if(next<=sequence)throw new IllegalStateException("Input gesture IDs must remain positive and monotonic");
            sequence=next;return next;
        }catch(RuntimeException invalid){cancel();throw invalid;}
    }
    private void emit(Action action,Kind kind,Press press){sink.accept(new Intent(action,kind,press.id));}

    /** Called once for every mapping in a client tick. allowed includes only
     * normal gameplay or this exact owned wheel; ordinary menus, lost focus,
     * death, identity/session change and disconnect must cancel the arbiter. */
    public void update(Action action,boolean down,long tick,boolean allowed){
        Objects.requireNonNull(action);
        if(tick<0||lastTick>tick)throw new IllegalArgumentException("Monotonic client tick required");
        lastTick=tick;
        if(!allowed){
            if(down)suppressed.add(action);else suppressed.remove(action);
            cancel();return;
        }
        if(suppressed.contains(action)){if(!down)suppressed.remove(action);return;}
        var press=active.get(action);
        if(!down){
            if(press!=null){active.remove(action);release(action,press,tick);}
            return;
        }
        if(press==null){
            press=new Press(nextGesture(),tick);active.put(action,press);
            if(action.mode==Mode.IMMEDIATE)emit(action,Kind.PRESS,press);
            if(action.mode==Mode.REPEAT)emit(action,Kind.HOLD_BEGIN,press);
        }
        if(press.cancelled)return;
        if(action.mode==Mode.REPEAT){
            if(tick-press.heartbeat>=HEARTBEAT_TICKS){press.heartbeat=tick;emit(action,Kind.HOLD_HEARTBEAT,press);}
            return;
        }
        if(press.expanded){
            if(action.mode!=Mode.RECALL&&tick-press.heartbeat>=HEARTBEAT_TICKS){
                press.heartbeat=tick;emit(action,Kind.HOLD_HEARTBEAT,press);
            }
            return;
        }
        if(tick-press.started<HOLD_TICKS)return;
        if(action.mode==Mode.WHEEL||action.mode==Mode.TAP_WHEEL||action.mode==Mode.PRECISION){
            // Opening a wheel or precision view stops previously held new-cast
            // intents. Already paid autonomous sources have their own server leases.
            var cancelled=new EnumMap<Action,Press>(Action.class);
            for(var entry:active.entrySet())if(entry.getKey()!=action&&!entry.getValue().cancelled){
                entry.getValue().cancelled=true;cancelled.put(entry.getKey(),entry.getValue());
            }
            expanded=action;press.expanded=true;press.heartbeat=tick;
            // Establish state before UI callbacks. Closing an old screen may
            // synchronously cancel this entire session; never reopen after it.
            cancelled.forEach((old,previous)->emit(old,Kind.CANCEL,previous));
            if(active.get(action)!=press||press.cancelled||expanded!=action)return;
            emit(action,action.mode==Mode.PRECISION?Kind.BEGIN_PRECISION:Kind.OPEN_WHEEL,press);
        }else if(action.mode==Mode.RECALL){
            press.expanded=true;emit(action,Kind.DISMISS_ALL,press);
        }
    }
    private void release(Action action,Press press,long tick){
        if(expanded==action)expanded=null;
        if(press.cancelled)return;
        if(action.mode==Mode.REPEAT){emit(action,Kind.HOLD_END,press);return;}
        if(action.mode==Mode.IMMEDIATE)return;
        if(press.expanded){
            if(action.mode==Mode.PRECISION)emit(action,Kind.COMMIT_PRECISION,press);
            else if(action.mode!=Mode.RECALL)emit(action,Kind.SAVE_WHEEL,press);
            return;
        }
        // A delayed release cannot synthesize a tap when the hold threshold
        // elapsed without an actual wheel/precision frame being presented.
        if(tick-press.started>=HOLD_TICKS){emit(action,Kind.CANCEL,press);return;}
        if(action.mode!=Mode.WHEEL)emit(action,Kind.TAP,press);
    }
    public void cancel(){
        var prior=new EnumMap<>(active);
        suppressed.addAll(prior.keySet());
        active.clear();expanded=null;
        prior.forEach((action,press)->{if(!press.cancelled){press.cancelled=true;emit(action,Kind.CANCEL,press);}});
    }
    /** A native Screen resets KeyMappings even when its physical initiating key
     * is held. The client host retains this suppression until the real focused
     * release event, independently of that synthetic mapping reset. */
    public void suppressUntilRelease(Action action){
        Objects.requireNonNull(action);var press=active.remove(action);suppressed.add(action);
        if(expanded==action)expanded=null;
        if(press!=null&&!press.cancelled){press.cancelled=true;emit(action,Kind.CANCEL,press);}
    }
    /** Cancel the selected wheel without releasing unrelated ordinary inputs. */
    public void dismissWheel(){
        if(expanded==null)return;
        var press=active.get(expanded);
        if(press!=null&&!press.cancelled){press.cancelled=true;emit(expanded,Kind.CANCEL,press);}
        expanded=null;
    }
}

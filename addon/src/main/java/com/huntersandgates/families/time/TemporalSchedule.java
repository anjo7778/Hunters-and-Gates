package com.huntersandgates.families.time;

import java.util.*;

/** At most three pending real interactions. Orders local event slots, never the world's clock. */
public final class TemporalSchedule {
    public enum Kind { STRIKE, STASIS }
    public record Action(int id,UUID target,Kind kind) {
        public Action { Objects.requireNonNull(target); Objects.requireNonNull(kind); if(id<0 || id>2) throw new IllegalArgumentException("Invalid temporal action identity"); }
    }
    public record Slot(int dueTick,Action action) {}
    private final List<Slot> slots;
    private final Set<Integer> consumed=new HashSet<>();
    private boolean reordered;
    public TemporalSchedule(List<Slot> initial) {
        if(initial==null || initial.isEmpty() || initial.size()>3) throw new IllegalArgumentException("Unsafe temporal allocation");
        slots=new ArrayList<>(initial); int prior=-1; var ids=new HashSet<Integer>();
        for(var slot:slots) {
            if(slot==null || slot.action()==null || slot.dueTick()<1 || slot.dueTick()>180 || slot.dueTick()<=prior || !ids.add(slot.action().id()))
                throw new IllegalArgumentException("Invalid temporal ordering");
            prior=slot.dueTick();
        }
    }
    /** Consumes before invoking native effects, including denied or interrupted outcomes. */
    public List<Action> takeDue(int elapsed) {
        if(elapsed<0) return List.of(); var due=new ArrayList<Action>(3);
        for(var slot:slots) if(slot.dueTick()<=elapsed && consumed.add(slot.action().id())) due.add(slot.action());
        return List.copyOf(due);
    }
    public boolean reorderPending(int elapsed) {
        if(reordered || elapsed<0) return false;
        var pending=new ArrayList<Integer>(3);
        for(int i=0;i<slots.size();i++) if(slots.get(i).dueTick()>elapsed && !consumed.contains(slots.get(i).action().id())) pending.add(i);
        if(pending.size()<2) return false;
        int first=pending.get(0),second=pending.get(1); var a=slots.get(first); var b=slots.get(second);
        slots.set(first,new Slot(a.dueTick(),b.action())); slots.set(second,new Slot(b.dueTick(),a.action())); reordered=true; return true;
    }
    public List<Slot> slots() { return List.copyOf(slots); }
    public boolean consumed(int id) { return consumed.contains(id); }
    public int resolved() { return consumed.size(); }
    public boolean reordered() { return reordered; }
}

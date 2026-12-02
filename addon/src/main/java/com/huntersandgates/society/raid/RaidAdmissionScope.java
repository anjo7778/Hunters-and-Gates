package com.huntersandgates.society.raid;

import java.util.*;

/** Bounded invocation-local evidence, by object identity, not a raid owner. */
final class RaidAdmissionScope<T> {
    private static final int LIMIT=64;
    private final Set<T> candidates=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<T> invalidated=Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean invalid;

    void offer(T gate){
        Objects.requireNonNull(gate);
        if(invalid||invalidated.contains(gate)||candidates.contains(gate))return;
        if(candidates.size()+invalidated.size()>=LIMIT){invalidateAll();return;}
        candidates.add(gate);
    }
    void invalidate(T gate){
        Objects.requireNonNull(gate);
        if(invalid||invalidated.contains(gate))return;
        candidates.remove(gate);
        if(candidates.size()+invalidated.size()>=LIMIT){invalidateAll();return;}
        invalidated.add(gate);
    }
    boolean take(T gate){
        if(invalid||!candidates.contains(gate))return false;
        invalidate(gate);
        return true;
    }
    void invalidateAll(){invalid=true;candidates.clear();invalidated.clear();}
    List<T> candidates(){return invalid?List.of():List.copyOf(candidates);}
}

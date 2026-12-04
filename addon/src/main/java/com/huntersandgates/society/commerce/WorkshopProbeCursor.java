package com.huntersandgates.society.commerce;

import java.util.*;
import java.util.function.Function;

/** Transient bounded scheduling hints. Never a reservation or saved authority. */
final class WorkshopProbeCursor {
    private String last;
    private String pendingMode;

    /**
     * First visit respects the caller's ordered preference. Later visits
     * resume after the last actually examined candidate, not the end of an
     * unused window. A mode-change target gets one fresh validation first.
     */
    <T> List<T> window(List<T> ordered,Function<T,String> key,int limit){
        if(limit<1||ordered.isEmpty())return List.of();
        var index=new LinkedHashMap<String,T>();
        for(var candidate:ordered)index.putIfAbsent(key.apply(candidate),candidate);
        var keys=List.copyOf(index.keySet());
        if(keys.isEmpty())return List.of();
        var selected=new LinkedHashSet<String>();
        if(pendingMode!=null&&index.containsKey(pendingMode))selected.add(pendingMode);
        pendingMode=null;
        int after=last==null?-1:keys.indexOf(last);
        int start=after<0?0:(after+1)%keys.size();
        for(int step=0;step<keys.size()&&selected.size()<limit;step++)
            selected.add(keys.get((start+step)%keys.size()));
        return selected.stream().map(index::get).toList();
    }

    void examined(String recipe){last=Objects.requireNonNull(recipe);}
    void modeChanged(String recipe){pendingMode=Objects.requireNonNull(recipe);}

    /** A busy world cannot accumulate a transient cursor for every NPC ever seen. */
    static final class Pool {
        private final int capacity;
        private final LinkedHashMap<UUID,WorkshopProbeCursor> entries=new LinkedHashMap<>(16,.75F,true);
        Pool(int capacity){if(capacity<1)throw new IllegalArgumentException("Invalid cursor capacity");this.capacity=capacity;}
        WorkshopProbeCursor forWorker(UUID id){
            Objects.requireNonNull(id);
            var cursor=entries.computeIfAbsent(id,ignored->new WorkshopProbeCursor());
            if(entries.size()>capacity)entries.pollFirstEntry();
            return cursor;
        }
        int size(){return entries.size();}
    }
}

package com.huntersandgates.transport.service;

import java.util.*;
import java.util.function.ToDoubleFunction;

/** Immutable, derived samples near each chunk; original native paths remain authoritative. */
final class RailChunkSamples {
    private RailChunkSamples() {}
    static long key(int x,int z){return (x&0xffffffffL)|((z&0xffffffffL)<<32);}
    static <T> Map<Long,List<T>> index(List<T> samples,int radius,ToDoubleFunction<T> x,ToDoubleFunction<T> z){
        Map<Long,List<T>> buckets=new HashMap<>();
        for(T sample:samples){
            double px=x.applyAsDouble(sample),pz=z.applyAsDouble(sample);
            for(int cz=Math.floorDiv((int)Math.floor(pz)-radius,16);cz<=Math.floorDiv((int)Math.ceil(pz)+radius,16);cz++)
                for(int cx=Math.floorDiv((int)Math.floor(px)-radius,16);cx<=Math.floorDiv((int)Math.ceil(px)+radius,16);cx++)
                    buckets.computeIfAbsent(key(cx,cz),ignored->new ArrayList<>()).add(sample);
        }
        buckets.replaceAll((key,value)->List.copyOf(value));
        // Packed Long chunk coordinates frequently share a hash (notably x==z).
        // Retain HashMap's tree bins instead of Map.copyOf's linear-probe table.
        return Collections.unmodifiableMap(buckets);
    }
}

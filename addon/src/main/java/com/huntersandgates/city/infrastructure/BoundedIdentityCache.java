package com.huntersandgates.city.infrastructure;

import java.util.LinkedHashMap;
import java.util.Objects;

/** Small synchronized LRU for immutable values whose owners have identity,
 * rather than coordinate/value equality. Both retained count and weight are bounded. */
final class BoundedIdentityCache<K,V> {
    private static final class Key<K> {
        final K owner;
        Key(K owner){this.owner=Objects.requireNonNull(owner);}
        @Override public int hashCode(){return System.identityHashCode(owner);}
        @Override public boolean equals(Object other){return other instanceof Key<?> key&&owner==key.owner;}
    }
    private record Entry<V>(V value,long weight) {}
    private final int maxEntries;
    private final long maxWeight;
    private final LinkedHashMap<Key<K>,Entry<V>> entries=new LinkedHashMap<>(16,.75f,true);
    private long weight;
    BoundedIdentityCache(int maxEntries,long maxWeight){
        if(maxEntries<1||maxWeight<1)throw new IllegalArgumentException("Cache bounds must be positive");
        this.maxEntries=maxEntries;this.maxWeight=maxWeight;
    }
    synchronized V get(K owner){
        var entry=entries.get(new Key<>(owner));return entry==null?null:entry.value();
    }
    synchronized void put(K owner,V value,long valueWeight){
        Objects.requireNonNull(value);
        if(valueWeight<0)throw new IllegalArgumentException("Cache weight must not be negative");
        var key=new Key<>(owner);var previous=entries.remove(key);
        if(previous!=null)weight-=previous.weight();
        if(valueWeight>maxWeight)return;
        while(entries.size()>=maxEntries||weight>maxWeight-valueWeight){
            var oldest=entries.entrySet().iterator();var removed=oldest.next();
            weight-=removed.getValue().weight();oldest.remove();
        }
        entries.put(key,new Entry<>(value,valueWeight));weight+=valueWeight;
    }
    synchronized int size(){return entries.size();}
    synchronized long weight(){return weight;}
}

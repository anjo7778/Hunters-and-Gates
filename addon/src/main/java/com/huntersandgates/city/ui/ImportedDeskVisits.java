package com.huntersandgates.city.ui;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Server-thread-only desk bindings for one loaded level. Closed offices stay
 * reserved. The existing institution service still validates each transaction.
 */
final class ImportedDeskVisits<P,D,C> {
    record Click<D,C>(String office, D desk, C position, long tick) {}
    private static final long MAX_AGE = 1200L;
    private final Set<String> reserved;
    private final Map<String,D> active = new HashMap<>();
    private final Map<P,Click<D,C>> clicks = new IdentityHashMap<>();
    private final Set<D> previous = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    ImportedDeskVisits(Set<String> offices) {
        reserved = Set.copyOf(offices);
        if (reserved.isEmpty() || reserved.stream().anyMatch(String::isBlank))
            throw new IllegalArgumentException("Expected explicit reserved facilities");
    }

    boolean reserved(String office) { return reserved.contains(office); }

    boolean active(String office,D desk) { return desk!=null && active.get(office)==desk; }

    /** Resolve by the exact live installation. Reading directions cannot create a transaction. */
    <R> java.util.Optional<R> directions(String office,
            java.util.function.Function<D,java.util.Optional<R>> read) {
        D desk=active.get(office);
        if(desk==null)return java.util.Optional.empty();
        var route=read.apply(desk);
        return active(office,desk) ? route : java.util.Optional.empty();
    }

    void activate(String office, D desk) {
        if (!reserved(office) || active.containsKey(office) || !previous.add(Objects.requireNonNull(desk)))
            throw new IllegalStateException("Expected a fresh installation for a closed, reserved office");
        active.put(office,desk);
    }

    void close(String office, D expected) {
        if (expected==null || active.get(office)!=expected) return;
        active.remove(office);
        clicks.values().removeIf(c -> c.office().equals(office));
    }

    void forget(P player) { clicks.remove(player); }

    boolean observe(P player, String office, C pos, long now, Predicate<D> live) {
        forget(player);
        D desk=active.get(office);
        if (desk==null || player==null || pos==null || now<0 || !live.test(desk) || active.get(office)!=desk)
            return false;
        clicks.put(player,new Click<>(office,desk,pos,now));
        return true;
    }

    Click<D,C> current(P player,long now,boolean reading) {
        var click=clicks.get(player);
        return click==null?null:take(player,click.office(),now,reading);
    }

    Click<D,C> take(P player, String office, long now, boolean reading) {
        var click=clicks.remove(player);
        if (click==null || !click.office().equals(office) || now<click.tick() || now-click.tick()>=MAX_AGE
                || active.get(office)!=click.desk()) return null;
        if (reading) clicks.put(player,click);
        return click;
    }
}

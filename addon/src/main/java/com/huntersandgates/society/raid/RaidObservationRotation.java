package com.huntersandgates.society.raid;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

/** Stable round-robin over the native loaded list, with O(budget) retained candidates. */
public final class RaidObservationRotation {
    private RaidObservationRotation() {}

    public static <T> List<T> select(Iterable<T> loaded, UUID after, int budget,
                                     Function<T,UUID> identity, Predicate<T> eligible) {
        if (loaded == null || budget < 1 || budget > 8) return List.of();
        Objects.requireNonNull(identity); Objects.requireNonNull(eligible);
        Comparator<UUID> order = Comparator.comparingInt((UUID id) ->
                after != null && id.compareTo(after) <= 0 ? 1 : 0).thenComparing(Comparator.naturalOrder());
        var selected = new TreeMap<UUID,T>(order);
        for (T value : loaded) {
            if (value == null || !eligible.test(value)) continue;
            UUID id = identity.apply(value);
            if (id == null) continue;
            selected.putIfAbsent(id,value);
            if (selected.size() > budget) selected.pollLastEntry();
        }
        return List.copyOf(selected.values());
    }
}

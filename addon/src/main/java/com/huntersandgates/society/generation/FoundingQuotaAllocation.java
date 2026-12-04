package com.huntersandgates.society.generation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Exact, deterministic population proposal using explicit native quota constraints. No mutation. */
public final class FoundingQuotaAllocation {
    private static final int MAX_GUILDS = 1024;
    private static final int MAX_COUNT = 50_000;
    public enum Decision { ALLOCATED, CAPACITY_EXCEEDED, BELOW_MINIMUM, ABOVE_MAXIMUM }

    public record Bounds(int minimum, int preferred, int maximum) {
        public Bounds {
            if (minimum < 0 || preferred < minimum || maximum < preferred || maximum > MAX_COUNT)
                throw new IllegalArgumentException("Invalid quota bounds");
        }
        public static Bounds fixed(int count) { return new Bounds(count, count, count); }
    }

    public record Result(Decision decision, long minimum, long maximum, int independentSlots,
                         Map<String, Integer> guildSlots) {
        public Result {
            Objects.requireNonNull(decision);
            guildSlots = Collections.unmodifiableMap(new TreeMap<>(guildSlots));
        }
        public boolean feasible() { return decision == Decision.ALLOCATED; }
        public long allocated() { return independentSlots + guildSlots.values().stream().mapToLong(Integer::longValue).sum(); }
    }

    private record Share(String id, long remainder) {}
    private FoundingQuotaAllocation() {}

    /**
     * Preserve the independent preference whenever feasible, then distribute the
     * remaining adjustment proportionally to each guild's available headroom.
     * Largest remainders, with definition-ID tie breaks, produce an exact sum.
     * No guild is removed and no minimum or maximum is crossed. Bounds must
     * already account for leadership and native constraints in the same units.
     */
    public static Result allocate(int requested, int recordCapacity, Bounds independents,
                                  Map<String, Bounds> guilds) {
        Objects.requireNonNull(independents); Objects.requireNonNull(guilds);
        if (requested <= 0 || recordCapacity <= 0 || guilds.size() > MAX_GUILDS)
            throw new IllegalArgumentException("Invalid quota request");
        var sorted = new TreeMap<String, Bounds>();
        long minGuild = 0, maxGuild = 0, preferredGuild = 0;
        for (var entry : guilds.entrySet()) {
            String id = entry.getKey(); Bounds b = entry.getValue();
            if (id == null || id.isBlank() || id.length() > 256 || b == null)
                throw new IllegalArgumentException("Invalid guild quota identity");
            sorted.put(id, b);
            minGuild += b.minimum(); maxGuild += b.maximum(); preferredGuild += b.preferred();
        }
        long minimum = minGuild + independents.minimum(), maximum = maxGuild + independents.maximum();
        if (requested > recordCapacity || requested > MAX_COUNT)
            return rejected(Decision.CAPACITY_EXCEEDED, minimum, maximum);
        if (requested < minimum) return rejected(Decision.BELOW_MINIMUM, minimum, maximum);
        if (requested > maximum) return rejected(Decision.ABOVE_MAXIMUM, minimum, maximum);
        long lower = Math.max(independents.minimum(), requested - maxGuild);
        long upper = Math.min(independents.maximum(), requested - minGuild);
        int independent = (int) Math.max(lower, Math.min(upper, independents.preferred()));
        long delta = requested - independent - preferredGuild;
        boolean grow = delta >= 0;
        long adjustment = Math.abs(delta);
        long capacity = grow ? maxGuild - preferredGuild : preferredGuild - minGuild;
        var result = new TreeMap<String, Integer>();
        var shares = new ArrayList<Share>();
        long assigned = 0;
        for (var entry : sorted.entrySet()) {
            Bounds b = entry.getValue();
            int room = grow ? b.maximum() - b.preferred() : b.preferred() - b.minimum();
            long product = adjustment * room;
            int portion = capacity == 0 ? 0 : (int) (product / capacity);
            result.put(entry.getKey(), b.preferred() + (grow ? portion : -portion));
            assigned += portion;
            if (room > portion) shares.add(new Share(entry.getKey(), capacity == 0 ? 0 : product % capacity));
        }
        shares.sort(Comparator.comparingLong(Share::remainder).reversed().thenComparing(Share::id));
        long remaining = adjustment - assigned;
        if (remaining < 0 || remaining > shares.size()) throw new IllegalStateException("Quota remainder invariant failed");
        for (int i = 0; i < remaining; i++) {
            var share = shares.get(i);
            result.compute(share.id(), (id, count) -> count + (grow ? 1 : -1));
        }
        var allocation = new Result(Decision.ALLOCATED, minimum, maximum, independent, result);
        if (allocation.allocated() != requested) throw new IllegalStateException("Quota sum invariant failed");
        return allocation;
    }

    private static Result rejected(Decision reason, long minimum, long maximum) {
        return new Result(reason, minimum, maximum, 0, Map.of());
    }
}

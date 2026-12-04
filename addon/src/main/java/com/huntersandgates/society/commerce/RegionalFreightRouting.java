package com.huntersandgates.society.commerce;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.function.BiPredicate;

/** Bounded abstract freight routing over adjacent registered countries; no physical vehicle authority. */
public final class RegionalFreightRouting {
    public static final int MAX_REGIONS = 32;
    public static final int MAX_LEG_DAYS = 2048;
    private static final long BLOCKS_PER_DAY = 4096;

    public record Region(int id, int minX, int minZ, int maxX, int maxZ, int capitalX, int capitalZ) {
        public Region {
            if (!validId(id) || minX >= maxX || minZ >= maxZ || minX < -2_000_000 || minZ < -2_000_000
                    || maxX > 2_000_000 || maxZ > 2_000_000 || capitalX < minX || capitalX >= maxX
                    || capitalZ < minZ || capitalZ >= maxZ) throw new IllegalArgumentException("Invalid freight region");
        }
        public boolean adjacent(Region other) {
            return (maxX == other.minX || minX == other.maxX) && Math.max(minZ, other.minZ) < Math.min(maxZ, other.maxZ)
                    || (maxZ == other.minZ || minZ == other.maxZ) && Math.max(minX, other.minX) < Math.min(maxX, other.maxX);
        }
    }

    public record Leg(int from, int to, int days) {
        public Leg {
            if (!validId(from) || !validId(to) || from == to || days < 1 || days > MAX_LEG_DAYS)
                throw new IllegalArgumentException("Invalid freight leg");
        }
    }

    /** A stopped shipment retains its exact work. Missing days cannot be credited as travel. */
    public record Transit(Leg leg, int workedDays, long lastCycle) {
        public Transit {
            Objects.requireNonNull(leg);
            if (workedDays < 0 || workedDays > leg.days() || lastCycle < 0)
                throw new IllegalArgumentException("Invalid freight progress");
        }
        public boolean arrived() { return workedDays == leg.days(); }
        public Transit observe(long cycle, boolean permitted) {
            if (cycle < 0) throw new IllegalArgumentException("Invalid freight cycle");
            if (cycle <= lastCycle || arrived()) return this;
            return new Transit(leg, workedDays + (permitted ? 1 : 0), cycle);
        }
    }

    private record Search(int region, int cost, int firstHop) {}
    private RegionalFreightRouting() {}

    private static boolean validId(int id) { return id >= 0 && id < MAX_REGIONS; }
    private static Leg leg(Region from, Region to) {
        long distance = Math.abs((long) from.capitalX() - to.capitalX()) + Math.abs((long) from.capitalZ() - to.capitalZ());
        return new Leg(from.id(), to.id(), (int) Math.max(1, (distance + BLOCKS_PER_DAY - 1) / BLOCKS_PER_DAY));
    }

    /** Deterministic shortest legal route, returning just its first leg. Replan only at a regional stop. */
    public static Optional<Leg> nextLeg(Collection<Region> regions, int from, int to,
                                        BiPredicate<Integer, Integer> permitted) {
        Objects.requireNonNull(regions); Objects.requireNonNull(permitted);
        if (!validId(from) || !validId(to) || regions.size() > MAX_REGIONS)
            throw new IllegalArgumentException("Invalid freight route request");
        Region[] map = new Region[MAX_REGIONS];
        for (Region region : regions) {
            Objects.requireNonNull(region);
            if (map[region.id()] != null) throw new IllegalArgumentException("Duplicate freight region");
            map[region.id()] = region;
        }
        if (from == to || map[from] == null || map[to] == null) return Optional.empty();
        int[] cost = new int[MAX_REGIONS], firstHop = new int[MAX_REGIONS];
        Arrays.fill(cost, Integer.MAX_VALUE); Arrays.fill(firstHop, Integer.MAX_VALUE);
        var queue = new PriorityQueue<Search>(Comparator.comparingInt(Search::cost)
                .thenComparingInt(Search::firstHop).thenComparingInt(Search::region));
        cost[from] = 0; firstHop[from] = from; queue.add(new Search(from, 0, from));
        while (!queue.isEmpty()) {
            Search step = queue.remove(); int here = step.region();
            if (step.cost() != cost[here] || step.firstHop() != firstHop[here]) continue;
            if (here == to) return Optional.of(leg(map[from], map[step.firstHop()]));
            for (int next = 0; next < MAX_REGIONS; next++) {
                if (map[next] == null || !map[here].adjacent(map[next]) || !permitted.test(here, next)) continue;
                int candidate = step.cost() + leg(map[here], map[next]).days();
                int hop = here == from ? next : step.firstHop();
                if (candidate < cost[next] || candidate == cost[next] && hop < firstHop[next]) {
                    cost[next] = candidate; firstHop[next] = hop;
                    queue.add(new Search(next, candidate, hop));
                }
            }
        }
        return Optional.empty();
    }
}

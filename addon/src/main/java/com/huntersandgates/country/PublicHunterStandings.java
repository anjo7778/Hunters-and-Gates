package com.huntersandgates.country;

import java.util.*;

/** National standings use disclosed records only, never native XP, level or private power. */
public final class PublicHunterStandings {
    public static final int MAX_HUNTERS = 16_384;
    public static final int LIMIT = 10;
    private static final List<String> RANKS = List.of("E", "D", "C", "B", "A", "S", "SS", "SSS", "EX", "X");

    public record Entry(UUID id, int nationality, String name, String rank, String guild,
                        long rescues, long clears, long discoveries) {
        public Entry {
            Objects.requireNonNull(id); Objects.requireNonNull(name); Objects.requireNonNull(guild);
            if (nationality < 0 || nationality >= 32 || name.isBlank() || name.length() > 256 || guild.length() > 128
                    || !RANKS.contains(rank) || rescues < 0 || clears < 0 || discoveries < 0)
                throw new IllegalArgumentException("Invalid public Hunter standing");
        }
    }

    private static final Comparator<Entry> ORDER = Comparator.comparingInt((Entry entry) -> RANKS.indexOf(entry.rank())).reversed()
            .thenComparing(Comparator.comparingLong(Entry::rescues).reversed())
            .thenComparing(Comparator.comparingLong(Entry::clears).reversed())
            .thenComparing(Comparator.comparingLong(Entry::discoveries).reversed())
            .thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER).thenComparing(Entry::name).thenComparing(Entry::id);

    private PublicHunterStandings() {}

    /** At most ten candidates per nationality retained; stable ordering regardless of iteration order. */
    public static Map<Integer, List<Entry>> top(Collection<Entry> disclosed) {
        Objects.requireNonNull(disclosed);
        if (disclosed.size() > MAX_HUNTERS) throw new IllegalArgumentException("Public Hunter registry exceeds capacity");
        var seen = new HashSet<UUID>();
        var byCountry = new TreeMap<Integer, PriorityQueue<Entry>>();
        for (var entry : disclosed) {
            if (entry == null || !seen.add(entry.id())) throw new IllegalArgumentException("Duplicate public Hunter identity");
            var queue = byCountry.computeIfAbsent(entry.nationality(), ignored -> new PriorityQueue<>(LIMIT, ORDER.reversed()));
            if (queue.size() < LIMIT) queue.add(entry);
            else if (ORDER.compare(entry, queue.element()) < 0) { queue.remove(); queue.add(entry); }
        }
        var result = new TreeMap<Integer, List<Entry>>();
        byCountry.forEach((country, queue) -> result.put(country, queue.stream().sorted(ORDER).toList()));
        return Collections.unmodifiableMap(result);
    }
}

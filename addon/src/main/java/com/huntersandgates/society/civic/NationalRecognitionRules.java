package com.huntersandgates.society.civic;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Earned civic distinction, separate from native rank, innate power and the player's System. */
public final class NationalRecognitionRules {
    public static final long MIN_CLEARS = 40, MIN_RESCUES = 8, MIN_SERVICE_DAYS = 28;
    public static final int REVIEW_PERIOD = 14;
    private static final List<String> RANKS = List.of("E","D","C","B","A","S","SS","SSS","EX","X");

    public record Candidate(UUID hunter, String rank, long registeredCycle, long clears, long rescues, boolean eligible) {
        public Candidate {
            Objects.requireNonNull(hunter);
            if (!RANKS.contains(rank) || registeredCycle < 0 || clears < 0 || rescues < 0)
                throw new IllegalArgumentException("Invalid national recognition evidence");
        }
        public boolean qualifies(long cycle) {
            return eligible && RANKS.indexOf(rank) >= 5 && cycle >= registeredCycle
                    && cycle - registeredCycle >= MIN_SERVICE_DAYS && clears >= MIN_CLEARS && rescues >= MIN_RESCUES;
        }
    }

    public record Award(UUID hunter, int country, long cycle, String rank, long clears, long rescues, List<UUID> voters) {
        public Award {
            Objects.requireNonNull(hunter);
            voters = List.copyOf(voters);
            if (country < 0 || country >= 32 || cycle < MIN_SERVICE_DAYS || cycle % REVIEW_PERIOD != 0
                    || RANKS.indexOf(rank) < 5 || clears < MIN_CLEARS || rescues < MIN_RESCUES
                    || voters.size() < 2 || voters.size() > 5 || voters.contains(hunter)
                    || new HashSet<>(voters).size() != voters.size()) throw new IllegalArgumentException("Invalid national distinction");
        }
    }

    private NationalRecognitionRules() {}

    public static Optional<Candidate> select(long cycle, Collection<Candidate> candidates) {
        if (cycle < 0 || candidates == null || candidates.size() > 16_384)
            throw new IllegalArgumentException("Invalid national review");
        var seen = new HashSet<UUID>();
        for (var candidate : candidates)
            if (candidate == null || !seen.add(candidate.hunter())) throw new IllegalArgumentException("Duplicate national candidate");
        if (cycle == 0 || cycle % REVIEW_PERIOD != 0) return Optional.empty();
        return candidates.stream().filter(candidate -> candidate.qualifies(cycle))
                .sorted(Comparator.comparingLong(Candidate::rescues).reversed()
                        .thenComparing(Comparator.comparingLong(Candidate::clears).reversed())
                        .thenComparing(Comparator.comparingInt((Candidate c) -> RANKS.indexOf(c.rank())).reversed())
                        .thenComparing(Candidate::hunter)).findFirst();
    }
}

package com.huntersandgates.society.civic;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Optional;

/** Deterministic bilateral license-recognition agenda; no border or raid authority. */
public final class RecognitionSummitRules {
    public static final int PERIOD = 14;
    public static final int EVIDENCE_WINDOW = 60;
    public record Candidate(int first, int second, int firstToSecond, int secondToFirst,
                            int firstDelegates, int secondDelegates, boolean cooperative,
                            boolean mutualAidAllowed, boolean explicitDecision) {
        public Candidate {
            if (first < 0 || second <= first || second > 31 || firstToSecond < 0 || secondToFirst < 0
                    || firstToSecond > 8192 || secondToFirst > 8192
                    || firstDelegates < 0 || firstDelegates > 5 || secondDelegates < 0 || secondDelegates > 5)
                throw new IllegalArgumentException("Invalid bilateral summit evidence");
        }
        public boolean eligible() {
            return cooperative && mutualAidAllowed && !explicitDecision && firstDelegates >= 2 && secondDelegates >= 2
                    && firstToSecond >= 1 && secondToFirst >= 1 && firstToSecond + secondToFirst >= 3;
        }
    }
    private RecognitionSummitRules() {}

    public static Optional<Candidate> choose(long cycle, Collection<Candidate> candidates) {
        if (cycle < 0 || candidates == null || candidates.size() > 496)
            throw new IllegalArgumentException("Invalid summit agenda");
        var seen = new HashSet<Integer>();
        for (var c : candidates) {
            if (c == null || !seen.add(c.first() * 32 + c.second())) throw new IllegalArgumentException("Duplicate summit pair");
        }
        if (cycle == 0 || cycle % PERIOD != 0) return Optional.empty();
        return candidates.stream().filter(Candidate::eligible)
                .sorted(Comparator.<Candidate>comparingInt(c -> Math.min(c.firstToSecond(), c.secondToFirst())).reversed()
                        .thenComparing(Comparator.comparingInt((Candidate c) -> c.firstToSecond() + c.secondToFirst()).reversed())
                        .thenComparingInt(Candidate::first).thenComparingInt(Candidate::second)).findFirst();
    }
}

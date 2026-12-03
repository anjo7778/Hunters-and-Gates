package com.huntersandgates.society.generation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeMap;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.Domain;

/** Rare founding candidates within the existing planned population, not extra NPCs or earned rewards. */
public final class OriginalEliteCandidates {
    public enum Rank { S, SS, SSS, EX, X }
    public record Candidate(int foundingSlot, String name, String nativeOrigin, Rank proposedRank) {}
    private static final int WORLD_NAMESPACE = 0;
    private static final int MAX_ORIGINS = 256;
    private static final int MAX_RESERVED = 65_536;
    private static final int RANK_BUCKETS = 1_000_000;

    private OriginalEliteCandidates() {}

    /**
     * Provisional starting distribution per million slots: S 8000, SS 1500,
     * SSS 400, EX 90, X 10; all other slots stay with ordinary native generation.
     * Neither a national title nor an actual registered rank is granted here.
     * Population capacity and era-specific balance must be validated separately.
     */
    public static List<Candidate> plan(SocietyGenerationPlan plan, Collection<String> nativeOrigins,
                                       Collection<String> reservedPeople) {
        Objects.requireNonNull(plan); Objects.requireNonNull(nativeOrigins); Objects.requireNonNull(reservedPeople);
        if (plan.mode() != SocietyGenerationPlan.Mode.ORIGINAL || nativeOrigins.isEmpty()
                || nativeOrigins.size() > MAX_ORIGINS || reservedPeople.size() > MAX_RESERVED)
            throw new IllegalArgumentException("Invalid elite founding input");
        var origins = new TreeMap<String, String>();
        for (String origin : nativeOrigins) {
            if (origin == null || origin.isBlank() || origin.length() > 128
                    || origin.codePoints().anyMatch(Character::isISOControl))
                throw new IllegalArgumentException("Invalid native origin");
            // Deterministically select one spelling even when the input is reordered.
            origins.merge(normalize(origin), origin.strip(), (a, b) -> a.compareTo(b) <= 0 ? a : b);
        }
        var originList = List.copyOf(origins.values());
        var used = new HashSet<String>();
        for (String name : reservedPeople) if (name != null && !name.isBlank()) used.add(normalize(name));
        var result = new ArrayList<Candidate>();
        int nameSlot = 0;
        for (int slot = 0; slot < plan.population().target(); slot++) {
            Rank rank = rankForBucket(plan.draw(Domain.HUNTER, WORLD_NAMESPACE, slot, "founding_elite_rank", RANK_BUCKETS));
            if (rank == null) continue;
            String name = null;
            while (nameSlot < OriginalSocietyCandidates.PERSON_NAME_CAPACITY && name == null) {
                String candidate = OriginalSocietyCandidates.person(plan, Domain.HUNTER, WORLD_NAMESPACE, nameSlot++).name();
                if (used.add(normalize(candidate))) name = candidate;
            }
            if (name == null) throw new IllegalStateException("Elite founding name namespace exhausted");
            String origin = originList.get(plan.draw(Domain.HUNTER, WORLD_NAMESPACE, slot, "founding_elite_origin", originList.size()));
            result.add(new Candidate(slot, name, origin, rank));
        }
        return List.copyOf(result);
    }

    static Rank rankForBucket(int bucket) {
        if (bucket < 0 || bucket >= RANK_BUCKETS) throw new IllegalArgumentException("Invalid elite rank bucket");
        if (bucket < 10) return Rank.X;
        if (bucket < 100) return Rank.EX;
        if (bucket < 500) return Rank.SSS;
        if (bucket < 2000) return Rank.SS;
        if (bucket < 10_000) return Rank.S;
        return null;
    }

    private static String normalize(String value) { return value.strip().toLowerCase(Locale.ROOT); }
}

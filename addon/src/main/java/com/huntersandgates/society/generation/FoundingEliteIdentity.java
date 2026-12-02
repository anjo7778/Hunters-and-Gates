package com.huntersandgates.society.generation;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.Domain;
import static com.huntersandgates.society.generation.OriginalEliteCandidates.Rank;

/** Stable founding-slot identity and provisional innate bands, not a native XP award. */
public final class FoundingEliteIdentity {
    public record PowerBaseline(long innate, long ceiling) {}
    private FoundingEliteIdentity() {}

    public static UUID id(SocietyGenerationPlan plan, int slot) {
        validate(plan, slot);
        String key = "huntersgates:founding-elite:v" + plan.version() + ":" + plan.seed() + ":" + slot;
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    public static PowerBaseline baseline(SocietyGenerationPlan plan, int slot, Rank rank,
                                         long nativeInnate, long nativeCeiling) {
        validate(plan, slot);
        Objects.requireNonNull(rank);
        if (nativeInnate <= 0 || nativeCeiling < nativeInnate)
            throw new IllegalArgumentException("Invalid native awakening baseline");
        long floor = switch (rank) {
            case S -> 1; case SS -> 13_000; case SSS -> 34_000; case EX -> 90_000; case X -> 240_000;
        };
        long upper = switch (rank) {
            case S -> 13_000; case SS -> 34_000; case SSS -> 90_000; case EX -> 240_000; case X -> Long.MAX_VALUE;
        };
        if (nativeInnate >= upper) throw new IllegalArgumentException("Native baseline already exceeds proposed rank band");
        long proposed = rank == Rank.S ? nativeInnate : floor + plan.draw(Domain.HUNTER, 0, slot,
                "founding_elite_innate", (int) (floor / 4));
        long innate = Math.max(nativeInnate, proposed);
        // Preserve the native factory's existing headroom; no extra mastery XP.
        return new PowerBaseline(innate, Math.addExact(innate, nativeCeiling - nativeInnate));
    }

    private static void validate(SocietyGenerationPlan plan, int slot) {
        Objects.requireNonNull(plan);
        if (plan.mode() != SocietyGenerationPlan.Mode.ORIGINAL || slot < 0 || slot >= plan.population().target())
            throw new IllegalArgumentException("Invalid elite founding slot");
    }
}

package com.huntersandgates.families.sans;

import com.huntersandgates.policy.AuthorityLedger;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Ordered journal validation for genuine completed Hall encounters; native room logic is the sole fact producer. */
public final class JudgmentAuthorityProof {
    public static final String ATTUNEMENT = "judgment_native_attunement";
    public static final String PARTIAL = "judgment_partial_concordance";
    private static final List<String> COMPLETE = List.of("judgment_authority_restraint", "judgment_authority_resistance",
            "judgment_authority_coordination", "judgment_authority_finale");
    private JudgmentAuthorityProof() {}
    public static List<String> objectives(AuthorityLedger.Stage stage) {
        return stage == AuthorityLedger.Stage.ATTUNED ? List.of(ATTUNEMENT) : stage == AuthorityLedger.Stage.PARTIAL ? List.of(PARTIAL)
                : stage == AuthorityLedger.Stage.COMPLETE ? COMPLETE : List.of();
    }
    public static UUID encounter(UUID attempt, String objective) {
        return UUID.nameUUIDFromBytes((attempt + ":" + objective).getBytes(StandardCharsets.UTF_8));
    }
    public static Set<UUID> qualifyingFacts(AuthorityLedger.Attempt attempt) {
        if (attempt == null || !attempt.monarch().equals("judgment") || attempt.status() == AuthorityLedger.AttemptStatus.ABANDONED) return Set.of();
        var required = objectives(attempt.stage());
        if (required.isEmpty() || attempt.facts().size() != required.size()) return Set.of();
        long previous = attempt.startedAt();
        var result = new LinkedHashSet<UUID>();
        for (int i = 0; i < required.size(); i++) {
            String objective = required.get(i);
            var found = attempt.facts().values().stream().filter(f -> f.objective().equals(objective)).toList();
            if (found.size() != 1) return Set.of();
            var fact = found.getFirst();
            int minimum = attempt.stage() == AuthorityLedger.Stage.ATTUNED ? 0 : attempt.stage() == AuthorityLedger.Stage.PARTIAL ? 600 : i < 3 ? 1200 : 1;
            if (!fact.encounter().equals(encounter(attempt.id(), objective)) || fact.target() == null
                    || fact.nativeCast() != null || fact.target().equals(attempt.holder().id())
                    || attempt.stage() == AuthorityLedger.Stage.ATTUNED && !attempt.fragment().equals(fact.target())
                    || fact.tick() < previous || fact.tick() - previous < minimum) return Set.of();
            previous = fact.tick(); result.add(fact.event());
        }
        if (attempt.status() == AuthorityLedger.AttemptStatus.COMPLETED && !attempt.qualifyingFacts().equals(result)) return Set.of();
        return Set.copyOf(result);
    }
}

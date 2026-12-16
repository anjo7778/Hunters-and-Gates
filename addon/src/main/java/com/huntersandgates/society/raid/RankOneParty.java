package com.huntersandgates.society.raid;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/** The observed rank-one independent selector admits E through C, with at most three slots.
 * These bounds cannot grant admission or replace the native candidate filter. */
public final class RankOneParty {
    static final int SLOTS = 3;

    private RankOneParty() {}

    public record Candidate(UUID id, int rankScore, long power) {}

    /** Optimistic lower bounds on unmet demand from a fresh shortlist, never a team or clearance. */
    public record Shortage(int eligible, int missingHunters, long missingPower) {}

    static Shortage shortage(List<GateRaidRoster.Hunter> pool, Function<UUID, Candidate> current, long required) {
        if (required <= 0) throw new IllegalArgumentException("Missing E Gate requirement");
        var eligible = RaidRecruitment.invitees(List.of(), pool).stream()
                .map(hunter -> {
                    var candidate = current.apply(hunter.id());
                    if (candidate == null || !hunter.id().equals(candidate.id()))
                        throw new IllegalArgumentException("Stale shortlist");
                    return candidate;
                })
                .filter(RankOneParty::eligible)
                .sorted(Comparator.comparingLong(Candidate::power).reversed()).toList();
        long gap = required;
        for (int i = 0; i < Math.min(SLOTS, eligible.size()); i++)
            gap = Math.max(0, gap - eligible.get(i).power());
        return new Shortage(eligible.size(), Math.max(0, GateRaidRoster.Gate.E.minimum - eligible.size()), gap);
    }

    private static boolean eligible(Candidate member) {
        return member.id() != null && member.power() >= 0
                && member.rankScore() >= 1 && member.rankScore() <= 3;
    }

    public static boolean fits(List<Candidate> group) {
        if (group.isEmpty() || group.size() > SLOTS) return false;
        var ids = new HashSet<UUID>();
        for (var member : group) {
            if (!eligible(member) || !ids.add(member.id())) return false;
        }
        return true;
    }

    /** An ordinary E roster still needs its third member when the pair already has enough power. */
    static boolean completes(List<Candidate> pair, Candidate next, long required) {
        if (pair.size() != 2 || required <= 0 || !fits(List.of(pair.getFirst(), pair.getLast(), next))) return false;
        long gap = required - pair.getFirst().power();
        return gap <= pair.getLast().power() || next.power() >= gap - pair.getLast().power();
    }
}

package com.huntersandgates.society.raid;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.IntToLongFunction;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;

/** Conservative pre-commit raid choices. Never raises the native threat, grants admission or resolves combat. */
public final class TacticalRaidReadiness {
    private TacticalRaidReadiness() {}

    /** Each list is an actual existing native squad, not the sum of the entire guild. */
    public static Risk bestRisk(List<List<Member>> squads, long threatPower) {
        Objects.requireNonNull(squads);
        if (squads.isEmpty() || squads.size() > 50) throw new IllegalArgumentException("Invalid native squad snapshot");
        Risk best = Risk.UNAVAILABLE;
        for (var squad : squads) {
            var report = assess(squad, threatPower, Context.UNKNOWN);
            // Match approveSelected: the remaining members are not a second deployable squad.
            if (report.ready() != report.rosterSize()) continue;
            var risk = report.risk();
            if (risk.ordinal() < best.ordinal()) best = risk;
        }
        return best;
    }

    /** Unscouted high-risk minimum threat reduces willingness; critical danger defers new preparation. */
    public static double startChance(double nativeChance, Risk minimumThreatRisk) {
        if (!Double.isFinite(nativeChance) || nativeChance < 0 || nativeChance > 1)
            throw new IllegalArgumentException("Invalid native raid start chance");
        return nativeChance * switch (Objects.requireNonNull(minimumThreatRisk)) {
            case LOW, GUARDED -> 1.0;
            case HIGH -> .35;
            case CRITICAL, UNAVAILABLE -> 0.0;
        };
    }

    /** Pick the highest guarded-or-better threat at or below the native proposal; native admission still applies. */
    public static int prepareThreat(List<List<Member>> squads, int nativeThreat, IntToLongFunction threatPower) {
        Objects.requireNonNull(threatPower);
        if (nativeThreat < 1 || nativeThreat > 9) throw new IllegalArgumentException("Invalid native threat");
        for (int threat = nativeThreat; threat >= 1; threat--)
            if (bestRisk(squads, threatPower.applyAsLong(threat)).ordinal() <= Risk.GUARDED.ordinal()) return threat;
        return 1;
    }

    public enum Response { MAINTAIN, SEEK_AID, WITHDRAW, UNAVAILABLE, RECHECK }

    /**
     * Advice for an existing engagement, never a dispatch, clear or loss. Supply the exact
     * active roster from its owner and the current requirement for the same observed threat.
     * Never use the private rank of an unscouted Gate or reduce the threat to fit the team.
     */
    public static Response reassess(List<UUID> deployed, List<Member> current, long observedPower) {
        if (current == null || current.size() > 50 || current.stream().anyMatch(Objects::isNull)
                || !RaidRecruitment.sameMembers(deployed, current.stream().map(Member::id).toList()))
            return Response.RECHECK;
        var report = assess(current, observedPower, Context.UNKNOWN);
        return switch (report.risk()) {
            case UNAVAILABLE -> Response.UNAVAILABLE;
            case CRITICAL -> Response.WITHDRAW;
            case HIGH -> Response.SEEK_AID;
            case LOW, GUARDED -> report.ready() == report.rosterSize() ? Response.MAINTAIN : Response.SEEK_AID;
        };
    }

    /** Never edit the native selected party or its counters; decline the entire uncommitted unsafe party. */
    public static boolean approveSelected(List<Member> selected, long threatPower) {
        var result = assess(selected, threatPower, Context.UNKNOWN);
        return result.ready() == result.rosterSize() && result.risk().ordinal() < Risk.CRITICAL.ordinal();
    }
}

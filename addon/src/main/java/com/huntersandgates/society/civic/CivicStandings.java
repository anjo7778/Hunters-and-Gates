package com.huntersandgates.society.civic;

import com.huntersandgates.society.civic.CivicService.LeaderboardEntry;
import java.util.*;

/** Final cut over the complete server-owned category sources. No inferred city or branch rights. */
final class CivicStandings {
    private CivicStandings() {}

    private static final Comparator<LeaderboardEntry> ORDER = Comparator.comparing(LeaderboardEntry::category)
            .thenComparing(Comparator.comparingLong(LeaderboardEntry::score).reversed())
            .thenComparing(LeaderboardEntry::name).thenComparing(LeaderboardEntry::id);

    /** Native scores are supplied only by CivicService after matching the actual profile to its key. */
    static List<LeaderboardEntry> select(CivicState state, List<LeaderboardEntry> candidates,
                                         int country, int limit) {
        if (limit < 1 || limit > 128) throw new IllegalArgumentException("Invalid standings limit");
        if (country < -1) return List.of();
        var selected = new ArrayList<LeaderboardEntry>();
        var seen = new HashSet<UUID>();
        String category = null;
        for (var row : candidates.stream().filter(r -> published(state, r, country)).sorted(ORDER).toList()) {
            if (!row.category().equals(category)) {
                category = row.category();
                seen.clear();
            }
            if (seen.size() < limit && seen.add(row.id())) selected.add(row);
        }
        return List.copyOf(selected);
    }

    private static boolean published(CivicState state, LeaderboardEntry row, int country) {
        if (row == null || row.id() == null || row.category() == null || row.country() < 0
                || country >= 0 && country != row.country() || row.score() <= 0
                || row.name() == null || row.name().isBlank()) return false;
        // Guild rows originate only in the native guild and country join, never the Hunter registry.
        if (row.category().equals("GUILD_CLEARS") || row.category().equals("GUILD_RESCUES")) return true;
        var profile = state.publicProfile(row.id()).orElse(null);
        if (profile == null || profile.country() != row.country() || !profile.name().equals(row.name())
                || !profile.title().equals(row.title())) return false;
        return switch (row.category()) {
            case "RESCUES" -> row.score() == profile.rescues();
            case "DISCOVERIES" -> row.score() == profile.discoveries();
            case "COMPETITION_WINS" -> row.score() == state.competitions().wins(row.id());
            case "RAID_CLEARS" -> true;
            case "SOLO_CLEARS", "EMERGENCY_RESPONSES" -> state.registration(row.id()).player();
            default -> false;
        };
    }
}

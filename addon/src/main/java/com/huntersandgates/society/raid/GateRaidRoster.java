package com.huntersandgates.society.raid;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Ordinary Association roster rules. No permit, power, capacity, entry or enforcement decisions. */
public final class GateRaidRoster {
    private GateRaidRoster() {}

    public enum Rank {
        UNKNOWN, E, D, C, B, A, S, SS, SSS, EX, X, GOD;

        public static Rank registered(String value) {
            if (value == null) return UNKNOWN;
            try { return Rank.valueOf(value); }
            catch (IllegalArgumentException unrecognized) { return UNKNOWN; }
        }
    }

    public enum Gate {
        E(3, Rank.E, 3), D(5, Rank.D, 2), C(8, Rank.C, 4),
        B(10, Rank.A, 3), A(15, Rank.A, 10),
        // Special authorization specifies multiple S Hunters, no additional ordinary headcount.
        S(0, Rank.S, 2);

        public final int minimum;
        public final Rank quotaRank;
        public final int quota;

        Gate(int minimum, Rank quotaRank, int quota) {
            this.minimum = minimum;
            this.quotaRank = quotaRank;
            this.quota = quota;
        }

        public boolean countsForQuota(Rank rank) {
            return switch (this) {
                case E, D, C -> rank.compareTo(quotaRank) >= 0;
                case B, A, S -> rank == quotaRank;
            };
        }

        public static Gate assessed(int rank) {
            return switch (rank) {
                case 1 -> E;
                case 2 -> D;
                case 3 -> C;
                case 4 -> B;
                case 5 -> A;
                case 6 -> S;
                default -> throw new IllegalArgumentException("No reviewed Gate roster rule for rank " + rank);
            };
        }
    }

    public enum Issue { DUPLICATE, CONFLICTING_RECORDS, DECEASED, UNLICENSED, UNRANKED, UNAVAILABLE, RESERVED }
    public enum Special { GUILD_COORDINATION, ASSOCIATION_APPROVAL }

    /** One current identity, independent of whether the participant is a player or an NPC.
     * Reserved means committed elsewhere. Licensed includes recognition at this destination. */
    public record Hunter(UUID id, Rank rank, boolean alive, boolean licensed, boolean available, boolean reserved) {
        public Hunter {
            Objects.requireNonNull(id);
            Objects.requireNonNull(rank);
        }

        public Set<Issue> issues() {
            var result = EnumSet.noneOf(Issue.class);
            if (!alive) result.add(Issue.DECEASED);
            if (!licensed) result.add(Issue.UNLICENSED);
            if (rank == Rank.UNKNOWN) result.add(Issue.UNRANKED);
            if (!available) result.add(Issue.UNAVAILABLE);
            if (reserved) result.add(Issue.RESERVED);
            return Set.copyOf(result);
        }
    }

    /** The A quota can be satisfied by one S. Missing ranks are included in missing headcount. */
    public record Report(Gate gate, int eligible, int qualifying, int sHunters,
                         Map<UUID, Set<Issue>> issues) {
        public Report {
            Objects.requireNonNull(gate);
            var copy = new HashMap<UUID, Set<Issue>>();
            issues.forEach((id, flags) -> copy.put(id, Set.copyOf(flags)));
            issues = Map.copyOf(copy);
        }

        public int missingHunters() { return Math.max(0, gate.minimum - eligible); }
        public int missingRank() {
            if (gate == Gate.A && sHunters > 0) return 0;
            return Math.max(0, gate.quota - qualifying);
        }
        public boolean oneSInstead() { return gate == Gate.A && missingRank() > 0; }
        public int minimumAdditions() {
            return Math.max(missingHunters(), oneSInstead() ? 1 : missingRank());
        }
        public boolean rosterMet() { return issues.isEmpty() && minimumAdditions() == 0; }

        /** Aggregate counts cannot identify the approved party. Use OrdinarySGroup.review for proof. */
        @Deprecated
        public Set<Special> missingSpecial(boolean guildCoordinated, boolean associationApproved) {
            return gate == Gate.S ? Set.of(Special.GUILD_COORDINATION, Special.ASSOCIATION_APPROVAL) : Set.of();
        }
    }

    public static Report inspect(Gate gate, List<Hunter> roster) {
        var unique = new HashMap<UUID, Hunter>();
        var issues = new HashMap<UUID, Set<Issue>>();
        for (var hunter : roster) {
            var previous = unique.putIfAbsent(hunter.id(), hunter);
            var flags = hunter.issues();
            if (previous == null && flags.isEmpty()) continue;
            var found = issues.computeIfAbsent(hunter.id(), id -> EnumSet.noneOf(Issue.class));
            found.addAll(flags);
            if (previous != null) {
                found.add(Issue.DUPLICATE);
                if (!previous.equals(hunter)) found.add(Issue.CONFLICTING_RECORDS);
            }
        }
        int eligible = 0, qualifying = 0, sHunters = 0;
        for (var hunter : unique.values()) {
            var flags = issues.get(hunter.id());
            // Count an identical repeated row once, but require a clean roster before dispatch.
            if (flags != null && !(flags.size() == 1 && flags.contains(Issue.DUPLICATE))) continue;
            eligible++;
            if (gate.countsForQuota(hunter.rank())) qualifying++;
            if (hunter.rank() == Rank.S) sHunters++;
        }
        return new Report(gate, eligible, qualifying, sHunters, issues);
    }
}

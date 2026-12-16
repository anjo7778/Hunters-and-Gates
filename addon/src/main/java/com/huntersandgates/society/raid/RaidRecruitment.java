package com.huntersandgates.society.raid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import static com.huntersandgates.society.raid.GateRaidRoster.*;

/** Read-only invitation planning. Never enroll, reserve, dispatch or substitute for a signed roster. */
public final class RaidRecruitment {
    private RaidRecruitment() {}

    public enum Need { EQUIPMENT, CONDITION, HEALING, ABILITIES, COMPOSITION, TACTICS, UNVERIFIED }
    public enum Status { PROPOSAL, RECRUIT, RECHECK, AT_CAPACITY, UNSUPPORTED_CAPACITY, SEARCH_LIMIT }

    /** The encounter owner supplies real deficits. There is no universal power or class quota. */
    public record Combat(long missingPower, Set<Need> needs) {
        public Combat {
            if (missingPower < 0) throw new IllegalArgumentException("Negative power shortfall");
            needs = Set.copyOf(needs);
        }
        public boolean ready() { return missingPower == 0 && needs.isEmpty(); }
    }

    /** Permission to consider these people, including destination restrictions. Never a final entry permit. */
    public record Review(boolean permitted, boolean compatible, Combat combat) {
        public Review { Objects.requireNonNull(combat); }
    }

    public record Plan(Status status, List<Hunter> party, List<Hunter> invitations, Report roster, Review review) {
        public Plan {
            party = List.copyOf(party);
            invitations = List.copyOf(invitations);
        }
    }

    // Existing tactical assessment is bounded to 50. Never use this bound as a native capacity grant.
    private static final int MAX_TEAM = 50;
    private static final int MAX_VISITS = 512;

    /**
     * Compare the original reservation IDs with the entire observed party, before any deduplication.
     * Callers must use the existing owner's reservation evidence, never rebuild it from arrivals.
     * Identity continuity alone cannot prove the correct group, eligibility, capacity or permission.
     */
    public static boolean sameMembers(List<UUID> reserved, List<UUID> observed) {
        if (reserved == null || observed == null || reserved.isEmpty() || reserved.size() > MAX_TEAM
                || reserved.size() != observed.size()) return false;
        var remaining = new HashSet<UUID>();
        for (var id : reserved) if (id == null || !remaining.add(id)) return false;
        for (var id : observed) if (!remaining.remove(id)) return false;
        return remaining.isEmpty();
    }

    /**
     * Fixed members stay in order. Supply only current native candidates, in native preference order.
     * The reviewer must be read-only and support partial parties. Re-run on live identities after
     * acceptances or reload. Never reuse a plan as permission, even if the UUIDs appear unchanged.
     */
    public static Plan plan(Gate gate, int capacity, List<Hunter> fixed, List<Hunter> candidates,
                            Function<List<Hunter>, Review> reviewer) {
        var base = List.copyOf(fixed);
        var roster = inspect(gate, base);
        if (!roster.issues().isEmpty() || base.size() > MAX_TEAM)
            return new Plan(Status.RECHECK, base, List.of(), roster, unverified());
        if (capacity < Math.max(gate.minimum, gate.quota) || capacity < base.size())
            return new Plan(Status.UNSUPPORTED_CAPACITY, base, List.of(), roster, unverified());
        var check = Objects.requireNonNull(reviewer.apply(base));
        if (!check.permitted() || !check.compatible())
            return new Plan(Status.RECHECK, base, List.of(), roster, check);
        if (roster.rosterMet() && check.combat().ready())
            return new Plan(Status.PROPOSAL, base, List.of(), roster, check);
        int limit = Math.min(capacity, MAX_TEAM);
        if (base.size() + Math.max(1, roster.minimumAdditions()) > limit)
            return new Plan(Status.AT_CAPACITY, base, List.of(), roster, check);
        if (!bounded(candidates.size()))
            return new Plan(Status.SEARCH_LIMIT, base, List.of(), roster, check);

        var pool = invitees(base, candidates);

        // Fewest invitations first. A weak or incompatible first choice cannot hide a legal
        // alternative of the same size. Stop explicitly on budget exhaustion, never claim scarcity.
        var search = new Search(gate, base.size(), pool, reviewer);
        var party = new ArrayList<>(base);
        int maximum = Math.min(limit - base.size(), pool.size());
        for (int add = Math.max(1, roster.minimumAdditions()); add <= maximum; add++) {
            var result = search.find(party, 0, add);
            if (result != null) return result;
            if (search.exhausted) return new Plan(Status.SEARCH_LIMIT, base, List.of(), roster, check);
        }
        return new Plan(Status.RECRUIT, base, List.of(), roster, check);
    }

    static boolean bounded(int count) { return count <= MAX_VISITS; }

    static List<Hunter> invitees(List<Hunter> base, List<Hunter> candidates) {
        if (!bounded(candidates.size())) throw new IllegalArgumentException("Outside bounded shortlist");
        // Never pick the favorable half of a conflicting snapshot or reuse a fixed identity.
        var seen = new HashSet<UUID>();
        for (var hunter : base) seen.add(hunter.id());
        var rows = new HashMap<UUID, Hunter>();
        for (var hunter : candidates) {
            var prior = rows.putIfAbsent(hunter.id(), hunter);
            if (prior != null && !prior.equals(hunter)) seen.add(hunter.id());
        }
        var pool = new ArrayList<Hunter>();
        for (var hunter : candidates)
            if (seen.add(hunter.id()) && hunter.issues().isEmpty()) pool.add(hunter);
        return pool;
    }

    private static Review unverified() {
        return new Review(false, false, new Combat(0, Set.of(Need.UNVERIFIED)));
    }

    private static final class Search {
        final Gate gate;
        final int fixed;
        final List<Hunter> pool;
        final Function<List<Hunter>, Review> reviewer;
        int visits;
        boolean exhausted;

        Search(Gate gate, int fixed, List<Hunter> pool, Function<List<Hunter>, Review> reviewer) {
            this.gate = gate;
            this.fixed = fixed;
            this.pool = pool;
            this.reviewer = reviewer;
        }

        Plan find(ArrayList<Hunter> party, int start, int remaining) {
            if (++visits > MAX_VISITS) {
                exhausted = true;
                return null;
            }
            var roster = inspect(gate, party);
            if (roster.minimumAdditions() > remaining) return null;
            if (remaining == 0) {
                var snapshot = List.copyOf(party);
                var review = reviewer.apply(snapshot);
                if (!review.permitted() || !review.compatible() || !review.combat().ready()) return null;
                return new Plan(Status.PROPOSAL, snapshot, snapshot.subList(fixed, snapshot.size()), roster, review);
            }
            for (int i = start; i <= pool.size() - remaining; i++) {
                party.add(pool.get(i));
                var result = find(party, i + 1, remaining - 1);
                party.removeLast();
                if (result != null || exhausted) return result;
            }
            return null;
        }
    }
}

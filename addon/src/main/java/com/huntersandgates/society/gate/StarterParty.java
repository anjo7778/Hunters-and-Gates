package com.huntersandgates.society.gate;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** One same-role substitution for a filled but insufficient entry-level party.
 * The caller supplies only the original selector's remaining eligible pool.
 * This computes a proposal. Only the native owner may reserve or admit it. */
public final class StarterParty {
    private StarterParty() {}

    public record Member(UUID id, String role, String rank, long power) {
        boolean eligible() {
            return id != null && role != null && !role.isBlank() && power > 0
                    && ("E".equals(rank) || "D".equals(rank));
        }
    }
    public record Swap(int seat, int candidate, long previous, long proposed) {}

    public static Optional<Swap> propose(int rank, int seats, long player, long required,
                                         List<Member> party, List<Member> available) {
        if (rank != 1 || seats != 4 || party.size() != seats || player <= 0 || required <= player)
            return Optional.empty();
        var ids = new HashSet<UUID>();
        long total = player;
        for (var h : party) {
            if (h == null || !h.eligible() || !ids.add(h.id()) || h.power() >= required - total)
                return Optional.empty();
            total += h.power();
        }
        Swap best = null;
        for (int i = 0; i < available.size(); ++i) {
            Member next = available.get(i);
            if (next == null || !next.eligible()) continue;
            if (!ids.add(next.id())) return Optional.empty();
            for (int seat = 0; seat < seats; ++seat) {
                Member old = party.get(seat);
                if (!next.role().equals(old.role()) || !(old.rank().equals("E") || next.rank().equals("D"))) continue;
                long rest = total - old.power();
                if (next.power() > Long.MAX_VALUE - rest || next.power() + rest < required) continue;
                long proposal = rest + next.power();
                // Keep the native order for equal surpluses.
                if (best == null || proposal < best.proposed()) best = new Swap(seat, i, total, proposal);
            }
        }
        return Optional.ofNullable(best);
    }
}

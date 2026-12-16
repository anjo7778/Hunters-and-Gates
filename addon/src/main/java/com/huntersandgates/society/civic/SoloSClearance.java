package com.huntersandgates.society.civic;

import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Association evidence supplied by trusted server owners. No private stats, money or client claims.
 * Decisions concern only the solo exception. They are never entry credentials or consumable permits. */
public final class SoloSClearance {
    private static final UUID NIL = new UUID(0, 0);

    private SoloSClearance() {}

    public enum Action { DENY, ELIGIBLE_ONCE, PROVISIONAL, PERMANENT }
    public enum Reason { NOT_S_GATE, INACTIVE_LICENSE, INSUFFICIENT_EVIDENCE, DEMONSTRATED, PRIOR_SOLO_CLEARS }
    public enum Route { REEVALUATION, SOLO_A_CLEAR, S_MONSTER_DEFEAT, OTHER_ACHIEVEMENT, WITNESSED_COMBAT }
    public enum Finding { ACCEPTED, WRONG_HUNTER, NOT_VOLUNTARY, UNVERIFIED, INSUFFICIENT, SELF_REPORT, NOT_EYEWITNESS }
    public enum WitnessKind { OFFICIAL, HUNTER, OTHER }
    public enum Scene { RAID, DUNGEON_BREAK, OTHER }
    public record Considered(Route route, Finding finding) {}

    public sealed interface Evidence permits Reevaluation, Achievement, Witness, EscapedMonsterDefeat, CombatWitness {
        UUID hunter();
        Route route();
        Finding finding();
        default Finding finding(CivicState reviewer) { return finding(); }
    }

    public record Reevaluation(UUID hunter, boolean optedIn, boolean official, boolean demonstrated) implements Evidence {
        public Route route() { return Route.REEVALUATION; }
        public Finding finding() {
            if (!optedIn) return Finding.NOT_VOLUNTARY;
            if (!official) return Finding.UNVERIFIED;
            return demonstrated ? Finding.ACCEPTED : Finding.INSUFFICIENT;
        }
    }

    public record Achievement(UUID hunter, Route route, boolean verified) implements Evidence {
        public Achievement {
            if (route != Route.SOLO_A_CLEAR && route != Route.S_MONSTER_DEFEAT && route != Route.OTHER_ACHIEVEMENT)
                throw new IllegalArgumentException("Expected an achievement route");
        }
        public Finding finding() {
            // A generic achievement flag cannot bind a particular casualty to a Hunter.
            if (!verified || route == Route.S_MONSTER_DEFEAT) return Finding.UNVERIFIED;
            return route == Route.OTHER_ACHIEVEMENT ? Finding.INSUFFICIENT : Finding.ACCEPTED;
        }
    }

    /**
     * Read through the current world's existing owners on the server thread. Return null if
     * unavailable, disputed or uncommitted. Credit must name the individual monster's confirmed
     * rank and the credited Hunter's stable ID, never a Gate rank, responder list or entity view.
     */
    public interface MonsterRecords {
        MonsterDisasters disasters();
        MonsterCredit creditedDefeat(UUID creature);
    }

    public record MonsterCredit(UUID incident, UUID creature, UUID creditedHunter, int confirmedMonsterRank) {
        @Override public String toString() { return "MonsterCredit"; }
    }

    /** An application-time reference only. The owner supplies the creature key, never a packet. */
    public static Evidence escapedMonsterDefeat(UUID hunter, UUID creature, MonsterRecords owner) {
        return new EscapedMonsterDefeat(hunter, creature, owner);
    }

    private record EscapedMonsterDefeat(UUID hunter, UUID creature, MonsterRecords owner) implements Evidence {
        public Route route() { return Route.S_MONSTER_DEFEAT; }

        public Finding finding() {
            if (owner == null || creature == null || hunter == null || creature.equals(hunter))
                return Finding.UNVERIFIED;
            var disasters = owner.disasters();
            if (disasters == null) return Finding.UNVERIFIED;
            var credit = owner.creditedDefeat(creature);
            if (credit == null || !creature.equals(credit.creature()) || credit.incident() == null
                    || credit.creditedHunter() == null) return Finding.UNVERIFIED;
            var incident = disasters.incident(credit.incident()).orElse(null);
            // Colony losses share the loss book. Require this tracked escape's own death too.
            if (incident == null || !incident.hasConfirmedLoss(creature)
                    || incident.members().stream().noneMatch(member -> creature.equals(member.id())
                        && member.status() == MonsterDisasters.MemberStatus.DEAD)) return Finding.UNVERIFIED;
            if (!hunter.equals(credit.creditedHunter())) return Finding.WRONG_HUNTER;
            if (credit.confirmedMonsterRank() <= 0) return Finding.UNVERIFIED;
            return credit.confirmedMonsterRank() == 6 ? Finding.ACCEPTED : Finding.INSUFFICIENT;
        }

        @Override public String toString() { return "EscapedMonsterDefeat"; }
    }

    /** Legacy unbound statements can explain a denial. Only CombatWitness can prove a witnessed feat. */
    public record Witness(UUID hunter, UUID observer, WitnessKind kind, Scene scene,
                          boolean firsthand, boolean credible, boolean demonstrated) implements Evidence {
        public Route route() { return Route.WITNESSED_COMBAT; }
        public Finding finding() {
            if (Objects.equals(observer, hunter)) return Finding.SELF_REPORT;
            if (observer == null || !credible || (kind != WitnessKind.OFFICIAL && kind != WitnessKind.HUNTER))
                return Finding.UNVERIFIED;
            if (!firsthand || (scene != Scene.RAID && scene != Scene.DUNGEON_BREAK)) return Finding.NOT_EYEWITNESS;
            return demonstrated ? Finding.UNVERIFIED : Finding.INSUFFICIENT;
        }
    }

    public record Decision(UUID hunter, GateKey gate, Action action, Reason reason, int credited,
                           List<Considered> considered) {
        public Decision { considered = List.copyOf(considered); }
    }

    /** Supply the canonical raid ID and actual original participants, never survivor or reward lists. */
    public record Outcome(UUID hunter, UUID raid, GateKey gate, int confirmedRank, List<UUID> entrants,
                          boolean solo, boolean success, boolean verified) {
        public Outcome {
            Objects.requireNonNull(hunter);
            Objects.requireNonNull(raid);
            Objects.requireNonNull(gate);
            entrants = List.copyOf(entrants);
        }
        boolean qualifies() {
            return verified && success && solo && confirmedRank == 6
                    && !NIL.equals(hunter) && !NIL.equals(raid) && !NIL.equals(gate.gateId())
                    && entrants.size() == 1 && hunter.equals(entrants.getFirst());
        }
    }

    // Keep only the proofs needed for permanent clearance. Career counters belong to the raid owner.
    static final int PERMANENT_AT = 3;
    record Proof(UUID hunter, List<UUID> raids) {
        Proof {
            Objects.requireNonNull(hunter);
            raids = List.copyOf(raids);
            if (raids.isEmpty() || raids.size() > PERMANENT_AT || raids.size() != new HashSet<>(raids).size())
                throw new IllegalArgumentException("Invalid solo S proofs");
        }
    }

    // Old checkpoints accepted the native missing-ID sentinel. Leave their bytes
    // alone on review and retain only genuine IDs when the next clear commits.
    static Proof creditedProof(Proof saved) {
        if (saved == null || NIL.equals(saved.hunter())) return null;
        if (!saved.raids().contains(NIL)) return saved;
        var ids = new ArrayList<>(saved.raids());
        ids.remove(NIL);
        return ids.isEmpty() ? null : new Proof(saved.hunter(), ids);
    }

    static Decision review(CivicState reviewer, UUID hunter, GateKey gate, int rank, boolean active, int credited,
                           List<? extends Evidence> evidence) {
        Objects.requireNonNull(hunter);
        Objects.requireNonNull(gate);
        if (rank != 6 || NIL.equals(gate.gateId()))
            return new Decision(hunter, gate, Action.DENY, Reason.NOT_S_GATE, credited, List.of());
        if (!active || NIL.equals(hunter))
            return new Decision(hunter, gate, Action.DENY, Reason.INACTIVE_LICENSE, credited, List.of());
        if (credited > 0) return new Decision(hunter, gate,
                credited >= PERMANENT_AT ? Action.PERMANENT : Action.PROVISIONAL,
                Reason.PRIOR_SOLO_CLEARS, credited, List.of());
        var considered = new ArrayList<Considered>();
        boolean demonstrated = false;
        var reviewedCreatures = new HashSet<UUID>();
        var reviewedReports = new HashSet<CombatWitness.Report>();
        for (var item : evidence) {
            if (item instanceof EscapedMonsterDefeat defeat && hunter.equals(defeat.hunter())
                    && !reviewedCreatures.add(defeat.creature())) continue;
            if (item instanceof CombatWitness witness && !reviewedReports.add(witness.report())) continue;
            var finding = hunter.equals(item.hunter()) ? item.finding(reviewer) : Finding.WRONG_HUNTER;
            considered.add(new Considered(item.route(), finding));
            demonstrated |= finding == Finding.ACCEPTED;
        }
        return new Decision(hunter, gate, demonstrated ? Action.ELIGIBLE_ONCE : Action.DENY,
                demonstrated ? Reason.DEMONSTRATED : Reason.INSUFFICIENT_EVIDENCE, 0, considered);
    }
}

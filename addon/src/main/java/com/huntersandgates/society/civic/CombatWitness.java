package com.huntersandgates.society.civic;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import static com.huntersandgates.society.civic.SoloSClearance.*;

/** Private reference to one observed combat action. No registration, publication or permit mutation. */
public final class CombatWitness implements Evidence {
    public enum Assessment { UNVERIFIED, INSUFFICIENT, DEMONSTRATED }

    /** Incident is the source raid or break, not the Gate being applied for. */
    public record Report(UUID incident, int episode, Scene scene, UUID action, long cycle,
                         UUID hunter, UUID observer, WitnessKind kind) {
        @Override public String toString() { return "Combat report"; }
    }

    /** Keep other observers and any private combat details out of the reference. */
    public static final class Observation {
        private final Report observed;
        private final Assessment assessment;

        private Observation(Report observed, Assessment assessment) {
            this.observed = observed;
            this.assessment = assessment;
        }
    }

    /**
     * Supply the stable IDs seen by CivicEvents.witnesses at this action, never the raid party.
     * The native owner must exclude cancelled actions and authenticate the scene, actors and feat.
     * An unconfirmed action must not be returned by Records.firsthand.
     */
    public static Observation capture(CivicState civic, long cycle, Report report, List<UUID> directObservers,
                                      Assessment assessment) {
        if (report == null || report.cycle() != cycle || rejection(civic, cycle, report) != null
                || directObservers == null || !directObservers.contains(report.observer()) || assessment == null)
            return null;
        return new Observation(report, assessment);
    }

    /**
     * Server thread only. Resolve the current world's owners anew for each application.
     * Return null for unconfirmed, disputed, stale or withdrawn records. Only the original
     * authorized eyewitness of the committed action can supply a direct observation. Check
     * the exact incident and episode against their owner. Never reconstruct sight from a
     * roster, presence after the fact, a statement or a raid result.
     */
    public interface Records {
        CivicState civic();
        long currentCycle();
        Observation firsthand(UUID action, UUID observer);
    }

    private final Report report;
    private final Records records;

    public CombatWitness(Report report, Records records) {
        this.report = Objects.requireNonNull(report);
        this.records = records;
    }

    Report report() { return report; }
    @Override public UUID hunter() { return report.hunter(); }
    @Override public Route route() { return Route.WITNESSED_COMBAT; }

    private static Finding rejection(CivicState civic, long cycle, Report report) {
        var observer = report.observer();
        if (report.hunter() == null || observer == null || report.action() == null || report.incident() == null
                || report.episode() < 0 || report.cycle() < 0 || civic == null) return Finding.UNVERIFIED;
        if (observer.equals(report.hunter())) return Finding.SELF_REPORT;
        if (report.scene() != Scene.RAID && report.scene() != Scene.DUNGEON_BREAK) return Finding.NOT_EYEWITNESS;
        if (report.kind() != WitnessKind.HUNTER && report.kind() != WitnessKind.OFFICIAL) return Finding.UNVERIFIED;

        if (report.cycle() > cycle) return Finding.UNVERIFIED;
        var witness = civic.registration(observer);
        if (witness == null || witness.status() != CivicState.LicenseStatus.ACTIVE
                || witness.registeredCycle() > report.cycle() || civic.memorial(observer) != null)
            return Finding.UNVERIFIED;
        // Validate actual staff privately. The public job view intentionally hides concealed officials.
        if (report.kind() == WitnessKind.OFFICIAL && (witness.player() || civic.offices().stream()
                .noneMatch(office -> office.country() == witness.country() && office.staff().contains(observer))))
            return Finding.UNVERIFIED;

        return null;
    }

    /** An unbound lookup cannot establish the reviewing office's current authority. */
    @Override public Finding finding() { return Finding.UNVERIFIED; }

    @Override public Finding finding(CivicState reviewer) {
        if (reviewer == null || records == null || records.civic() != reviewer) return Finding.UNVERIFIED;
        var reason = rejection(reviewer, records.currentCycle(), report);
        if (reason != null) return reason;
        var source = records.firsthand(report.action(), report.observer());
        if (source == null) return Finding.NOT_EYEWITNESS;
        if (!hunter().equals(source.observed.hunter())) return Finding.WRONG_HUNTER;
        if (!report.equals(source.observed)) return Finding.UNVERIFIED;
        return switch (source.assessment) {
            case DEMONSTRATED -> Finding.ACCEPTED;
            case INSUFFICIENT -> Finding.INSUFFICIENT;
            case UNVERIFIED -> Finding.UNVERIFIED;
        };
    }
}

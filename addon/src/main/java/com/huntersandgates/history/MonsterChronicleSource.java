package com.huntersandgates.history;

import com.huntersandgates.country.CountryState;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietyState;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import static com.huntersandgates.history.WorldChronicle.*;

/** Read-only import of publicly witnessed native monster crises, not a second ecology or raid owner. */
public final class MonsterChronicleSource {
    public static final int MAX_BUDGET = 8;
    public record Progress(int next, int examined, int blocked, boolean changed) {}
    private MonsterChronicleSource() {}

    private static final List<Kind> EPISODE_REPORTS = List.of(
            Kind.MONSTER_RESPONDERS_RECORDED, Kind.MONSTER_INFESTATION_OBSERVED,
            Kind.MONSTER_EVACUATION_OBSERVED, Kind.MONSTER_DISASTER_OBSERVED,
            Kind.MONSTER_CONTAINMENT_OBSERVED, Kind.MONSTER_RECLAMATION_OBSERVED,
            Kind.MONSTER_RECOVERY_OBSERVED, Kind.MONSTER_RESOLUTION_OBSERVED);

    private static UUID id(MonsterDisasters.Incident incident, Kind kind) {
        return id(incident.id(), incident.civilEpisode(), kind);
    }

    private static UUID id(UUID incident, int episode, Kind kind) {
        return UUID.nameUUIDFromBytes(("huntersgates:history:monster-public:v1:" +
                incident + ":" + episode + ":" + kind.name())
                .getBytes(StandardCharsets.UTF_8));
    }

    /** Identity of the exact public civil episode, shared by optional story participation. */
    public static UUID rootId(MonsterDisasters.Incident incident) {
        return id(incident, Kind.MONSTER_INCIDENT_OBSERVED);
    }

    /** A restored incident ledger can trail either the inbox or the archive. The first
     * witnessed episode may be later than zero. Each episode required a distinct member. */
    static boolean retainedIncident(WorldChronicle history, UUID incident) {
        if (history.pendingCount() == 0 && history.archivedCount() == 0) return false;
        for (int episode = 0; episode < MonsterDisasters.MAX_MEMBERS_PER_INCIDENT; episode++) {
            UUID root = id(incident, episode, Kind.MONSTER_INCIDENT_OBSERVED);
            if (history.retainedEvent(root).isPresent()) return true;
        }
        return false;
    }

    /** Native resolution is checked separately. An unpolled episode has no public pair to compare. */
    static boolean consistentResolution(WorldChronicle history, MonsterDisasters.Incident prior,
                                        UUID region, long cycle) {
        UUID key = rootId(prior);
        UUID end = recoveryEvidenceId(prior, true);
        var root = history.retainedEvent(key).orElse(null);
        var resolved = history.retainedEvent(end).orElse(null);
        if (root == null || resolved == null) return root == null && resolved == null;
        return root.cycle() <= resolved.cycle() && resolved.cycle() <= cycle
                && root.equals(new Event(key, root.cycle(), region, Kind.MONSTER_INCIDENT_OBSERVED,
                        Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of()))
                && resolved.equals(new Event(end, resolved.cycle(), region, Kind.MONSTER_RESOLUTION_OBSERVED,
                        Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of(key)));
    }

    public static UUID recoveryEvidenceId(MonsterDisasters.Incident incident, boolean resolved) {
        return id(incident, resolved ? Kind.MONSTER_RESOLUTION_OBSERVED : Kind.MONSTER_RECOVERY_OBSERVED);
    }

    /** An original, native-tracked escape is distinct from a transferred or projected monster. */
    public static boolean trackedEscape(MonsterDisasters.Incident incident, UUID creature) {
        return incident.detected() && incident.members().stream().anyMatch(m -> m.id().equals(creature) &&
                m.status() == MonsterDisasters.MemberStatus.TRACKED);
    }

    /** Only an exact native loss receipt and dead member in the same civil episode are sufficient. */
    public static boolean confirmedEscape(MonsterDisasters.Incident incident, UUID creature, int episode) {
        return incident.detected() && incident.civilEpisode() == episode && incident.hasConfirmedLoss(creature) &&
                incident.members().stream().anyMatch(m -> m.id().equals(creature) &&
                        m.status() == MonsterDisasters.MemberStatus.DEAD);
    }

    /** The owner’s public report, rather than its concealed ecology phase, determines the milestone. */
    private static Kind reportedMilestone(MonsterSocietyState state, MonsterDisasters.Incident incident) {
        var ledger = state.disasters();
        return switch (ledger.reportedPhase(incident.id())) {
            case BREACH -> null;
            case INFESTATION -> Kind.MONSTER_INFESTATION_OBSERVED;
            case EVACUATION -> Kind.MONSTER_EVACUATION_OBSERVED;
            case DISASTER -> Kind.MONSTER_DISASTER_OBSERVED;
            case CONTAINMENT -> Kind.MONSTER_CONTAINMENT_OBSERVED;
            case RECLAMATION -> Kind.MONSTER_RECLAMATION_OBSERVED;
            case RECOVERY -> incident.nativeResolved() && ledger.canResolve(state, incident.id())
                    ? Kind.MONSTER_RECOVERY_OBSERVED : null;
            case RESOLVED -> incident.nativeResolved() && ledger.canResolve(state, incident.id())
                    ? Kind.MONSTER_RESOLUTION_OBSERVED : null;
        };
    }

    /**
     * The native monster calendar is not the Hunter Society clock. Each record
     * is dated when this chronicle first observes the public report, never when
     * the underlying incident supposedly occurred. Repeated observations keep
     * their original retained date, including after an interrupted save.
     */
    private static boolean retain(WorldChronicle history, Event candidate) {
        var old = history.retainedEvent(candidate.id());
        if (old.isPresent()) {
            var retained = old.get();
            return retained.cycle() <= candidate.cycle() && retained.region().equals(candidate.region()) &&
                    retained.kind() == candidate.kind() && retained.origin() == candidate.origin() &&
                    retained.visibility() == candidate.visibility() && retained.subjects().equals(candidate.subjects()) &&
                    retained.causes().equals(candidate.causes());
        }
        var result = history.capture(candidate);
        return result == Offer.QUEUED || result == Offer.ALREADY_QUEUED || result == Offer.ALREADY_RECORDED;
    }

    // Sibling milestones share a root, so checking only the candidate's own ID misses later reports.
    // Missed episodes have no root. Each episode requires a distinct member, bounding the lookback.
    private static boolean canObserve(WorldChronicle history, MonsterDisasters.Incident incident,
                                      Kind milestone, long cycle) {
        for (int episode = incident.civilEpisode(); episode >= 0; episode--) {
            var root = history.retainedEvent(id(incident.id(), episode, Kind.MONSTER_INCIDENT_OBSERVED));
            if (root.isEmpty()) continue;
            if (root.get().cycle() > cycle) return false;
            for (Kind kind : EPISODE_REPORTS) {
                var report = history.retainedEvent(id(incident.id(), episode, kind));
                if (report.isEmpty()) continue;
                if (report.get().cycle() > cycle) return false;
                // An older ecology save can arrive on a later Society cycle. A fresh
                // escape after clearance has its own civil episode and may start over.
                if (episode != incident.civilEpisode() || milestone == Kind.MONSTER_RESOLUTION_OBSERVED) continue;
                if (kind == Kind.MONSTER_RESOLUTION_OBSERVED) return false;
                if (kind == Kind.MONSTER_RECOVERY_OBSERVED && milestone != kind) return false;
            }
            break;
        }
        return true;
    }

    /** No private creature, Hunter, territory or coordinate is serialized into the public chronology. */
    private static boolean importIncident(WorldChronicle history, CountryState countries,
                                           MonsterSocietyState monsters, MonsterDisasters.Incident incident,
                                           long cycle) {
        if (!incident.detected()) return true;
        int country = countries.countryAt(incident.anchor().x(), incident.anchor().z());
        if (country < 0) return false; // No invented regional affiliation.
        UUID region = CivicChronicleSource.countryRegion(countries.seed(), country);
        Kind milestone = reportedMilestone(monsters, incident);
        if (!history.containsRegion(region) || !canObserve(history, incident, milestone, cycle)) return false;
        UUID root = rootId(incident);
        if (!retain(history, new Event(root, cycle, region, Kind.MONSTER_INCIDENT_OBSERVED,
                Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of()))) return false;

        // The source retains responder identities across episodes. In the initial
        // episode only, their existence is proof of a recorded response, not
        // necessarily a current deployment or physical combat.
        if (incident.civilEpisode() == 0 && !incident.responders().isEmpty()) {
            Kind kind = Kind.MONSTER_RESPONDERS_RECORDED;
            if (!retain(history, new Event(id(incident, kind), cycle, region, kind,
                    Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of(root)))) return false;
        }

        return milestone == null || retain(history, new Event(id(incident, milestone), cycle, region, milestone,
                Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of(root)));
    }

    /** Round-robin polling of the bounded native incident ledger, with no world generation or mutation. */
    public static Progress advance(WorldChronicle history, CountryState countries,
                                   MonsterSocietyState monsters, long cycle, int cursor, int budget) {
        Objects.requireNonNull(history);
        Objects.requireNonNull(countries);
        Objects.requireNonNull(monsters);
        if (cursor < 0 || budget < 1 || budget > MAX_BUDGET)
            throw new IllegalArgumentException("Invalid monster history cursor");
        if (history.seed() != countries.seed() || history.seed() != monsters.seed() || cycle < history.startCycle())
            return new Progress(0, 0, 0, false);
        var incidents = monsters.disasters().incidents();
        if (incidents.isEmpty()) return new Progress(0, 0, 0, false);
        cursor %= incidents.size();
        int count = Math.min(budget, incidents.size());
        int blocked = 0, pending = history.pendingCount(), archived = history.archivedCount();
        for (int i = 0; i < count; i++) {
            var incident = incidents.get(cursor);
            if (!importIncident(history, countries, monsters, incident, cycle)) blocked++;
            cursor = (cursor + 1) % incidents.size();
        }
        return new Progress(cursor, count, blocked,
                pending != history.pendingCount() || archived != history.archivedCount());
    }
}

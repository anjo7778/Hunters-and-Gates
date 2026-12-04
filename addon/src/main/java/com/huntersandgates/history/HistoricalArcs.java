package com.huntersandgates.history;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;
import static com.huntersandgates.history.WorldChronicle.*;

/**
 * Read-only emergent stories derived from disclosed causal records.
 * No narrative director creates crises, missions, rewards or outcomes.
 */
public final class HistoricalArcs {
    public static final int MAX_PAGE = 32;
    public static final int MAX_EVIDENCE = 32;
    public enum Stage { INCIDENT, RESPONSE, RECOVERY, RESOLVED }
    public record Chapter(UUID evidence, long cycle, Kind kind, Stage stage) {}
    /** Stage is the highest recorded milestone, not a live crisis-status claim. */
    public record Arc(UUID incident, UUID region, long started, Kind cause,
                      Stage stage, int chapterCount, List<Chapter> recentChapters) {
        public Arc { recentChapters = List.copyOf(recentChapters); }
    }

    private static final Comparator<Chapter> CHAPTER_ORDER =
            Comparator.comparingLong(Chapter::cycle).thenComparing(Chapter::evidence);
    private static final Comparator<Arc> ARC_ORDER =
            Comparator.comparingLong(Arc::started).reversed().thenComparing(Arc::incident);

    private record Link(UUID root, Stage stage) {}

    private static final class Builder {
        final Event root;
        final ArrayList<Chapter> chapters = new ArrayList<>();
        Stage stage = Stage.INCIDENT;

        Builder(Event root) {
            this.root = root;
            append(root, Stage.INCIDENT);
        }

        void append(Event event, Stage step) {
            chapters.add(new Chapter(event.id(), event.cycle(), event.kind(), step));
            if (step.ordinal() > stage.ordinal()) stage = step;
        }

        Arc view() {
            return new Arc(root.id(), root.region(), root.cycle(), root.kind(), stage,
                    chapters.size(), chapters.stream().sorted(CHAPTER_ORDER.reversed())
                    .limit(MAX_EVIDENCE).toList());
        }
    }

    private HistoricalArcs() {}

    private static boolean isIncident(Kind kind) {
        return kind == Kind.RAID_FAILED || kind == Kind.GATE_DISASTER || kind == Kind.MONSTER_THREAT ||
                kind == Kind.MONSTER_INCIDENT_OBSERVED || cityRoot(kind);
    }

    private static boolean cityRoot(Kind kind) {
        return kind == Kind.CITY_GATE_BREAK_REPORTED || kind == Kind.CITY_ESCAPE_REPORTED ||
                kind == Kind.CITY_FIRE_REPORTED || kind == Kind.CITY_ACCIDENT_REPORTED;
    }

    private static Stage cityObservation(Kind kind) {
        return switch (kind) {
            case CITY_EVACUATION_OBSERVED, CITY_RESPONSE_OBSERVED -> Stage.RESPONSE;
            case CITY_RECOVERY_OBSERVED -> Stage.RECOVERY;
            case CITY_CLOSED_OBSERVED -> Stage.RESOLVED;
            default -> null;
        };
    }

    private static Stage step(Kind kind) {
        return switch (kind) {
            case INVESTIGATION_OPENED, RESPONSE_STARTED, MONSTER_CONFLICT -> Stage.RESPONSE;
            case RECOVERY_STARTED -> Stage.RECOVERY;
            case CRISIS_RECOVERED, MONSTER_RECOVERY -> Stage.RESOLVED;
            // A linked leadership change can be part of a response; never invent one.
            case SUCCESSION -> Stage.RESPONSE;
            default -> null;
        };
    }

    /** Direct public observations of the native owner's current state are not fictional intervening events. */
    private static Stage monsterObservation(Kind kind) {
        return switch (kind) {
            case MONSTER_INFESTATION_OBSERVED, MONSTER_EVACUATION_OBSERVED, MONSTER_DISASTER_OBSERVED -> Stage.INCIDENT;
            case MONSTER_RESPONDERS_RECORDED, MONSTER_CONTAINMENT_OBSERVED, MONSTER_RECLAMATION_OBSERVED -> Stage.RESPONSE;
            case MONSTER_RECOVERY_OBSERVED -> Stage.RECOVERY;
            case MONSTER_RESOLUTION_OBSERVED -> Stage.RESOLVED;
            default -> null;
        };
    }

    private static boolean eligible(Event event, Predicate<UUID> mayDisclose) {
        return event.origin() == Origin.COMMITTED && event.visibility() == Visibility.PUBLIC &&
                event.subjects().stream().allMatch(mayDisclose);
    }

    /** A bounded regional archive. Each later chapter must cite an eligible earlier chapter. */
    public static List<Arc> crises(WorldChronicle history, UUID region, int offset, int limit,
                                    Predicate<UUID> mayDisclose) {
        Objects.requireNonNull(history);
        Objects.requireNonNull(region);
        Objects.requireNonNull(mayDisclose);
        if (!history.containsRegion(region) || offset < 0 || offset > MAX_EVENTS ||
                limit < 1 || limit > MAX_PAGE) throw new IllegalArgumentException("Invalid story page");
        var arcs = new LinkedHashMap<UUID, Builder>();
        var links = new HashMap<UUID, Link>();
        // Persisted insertion order is causal order: every archived cause exists
        // before its child. Do not sort by a same-day arbitrary UUID first.
        for (Event event : history.snapshot().events()) {
            if (!event.region().equals(region) || !eligible(event, mayDisclose)) continue;
            if (isIncident(event.kind())) {
                arcs.put(event.id(), new Builder(event));
                links.put(event.id(), new Link(event.id(), Stage.INCIDENT));
                continue;
            }
            Stage observed = monsterObservation(event.kind());
            boolean city = observed == null && cityObservation(event.kind()) != null;
            if (city) observed = cityObservation(event.kind());
            if (observed != null) {
                // Such observations require the exact disclosed incident root.
                // If the first public report already confirms recovery, retain
                // that actual observation without fabricating earlier chapters.
                if (event.causes().size() != 1) continue;
                UUID rootId = event.causes().getFirst();
                Builder incident = arcs.get(rootId);
                if (incident == null || (city ? !cityRoot(incident.root.kind()) : incident.root.kind() != Kind.MONSTER_INCIDENT_OBSERVED)) continue;
                incident.append(event, observed);
                links.put(event.id(), new Link(rootId, observed));
                continue;
            }
            Stage next = step(event.kind());
            if (next == null) continue;
            UUID root = null;
            boolean ambiguous = false, qualifyingCause = false;
            for (UUID causeId : event.causes()) {
                Link prior = links.get(causeId);
                if (prior == null) continue;
                if (root == null) root = prior.root();
                else if (!root.equals(prior.root())) ambiguous = true;
                // Resolution needs an explicit recovery chapter, not merely
                // passage of time, an unrelated victory, or a response report.
                if (next == Stage.RESPONSE && prior.stage() != Stage.RESOLVED ||
                        next == Stage.RECOVERY && (prior.stage() == Stage.RESPONSE || prior.stage() == Stage.RECOVERY) ||
                        next == Stage.RESOLVED && prior.stage() == Stage.RECOVERY)
                    qualifyingCause = true;
            }
            if (root == null || ambiguous || !qualifyingCause) continue;
            var arc = arcs.get(root);
            if ((event.kind() == Kind.MONSTER_CONFLICT || event.kind() == Kind.MONSTER_RECOVERY) &&
                    arc.root.kind() != Kind.MONSTER_THREAT) continue;
            arc.append(event, next);
            links.put(event.id(), new Link(root, next));
        }
        return arcs.values().stream().map(Builder::view).sorted(ARC_ORDER)
                .skip(offset).limit(limit).toList();
    }
}

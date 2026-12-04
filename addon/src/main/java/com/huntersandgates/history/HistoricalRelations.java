package com.huntersandgates.history;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import static com.huntersandgates.history.WorldChronicle.*;

/**
 * Historical relationships, not a diplomatic or combat authority. The
 * registered publisher must supply the actual committed parties and outcome.
 * Voluntary competition is not proof of hostility.
 */
public final class HistoricalRelations {
    public static final int MAX_EVIDENCE = 32;
    public enum Status { UNKNOWN, NEUTRAL, ALLIED, RIVALS, IN_CONFLICT, UNRESOLVED }
    public record View(UUID first, UUID second, UUID region, Status status,
                       List<UUID> currentEvidence, int completedCompetitions,
                       List<UUID> recentCompetitions) {
        public View {
            currentEvidence = List.copyOf(currentEvidence);
            recentCompetitions = List.copyOf(recentCompetitions);
        }
    }

    public record Succession(UUID evidence, long cycle, UUID region, UUID organization,
                             UUID outgoingLeader, UUID incomingLeader) {}

    private static final Comparator<Event> ORDER =
            Comparator.comparingLong(Event::cycle).thenComparing(Event::id);

    private HistoricalRelations() {}

    private static boolean disclosed(Event event, Predicate<UUID> mayDisclose) {
        return event.origin() == Origin.COMMITTED && event.visibility() == Visibility.PUBLIC &&
                event.subjects().stream().allMatch(mayDisclose);
    }

    private static Status status(Kind kind) {
        return switch (kind) {
            case ALLIANCE -> Status.ALLIED;
            case RIVALRY -> Status.RIVALS;
            case CONFLICT_STARTED -> Status.IN_CONFLICT;
            case RELATION_NEUTRAL, CONFLICT_ENDED -> Status.NEUTRAL;
            default -> null;
        };
    }

    /** A pair is unordered, but its relationship is scoped to its actual region. */
    public static Optional<View> between(WorldChronicle history, UUID region, UUID first, UUID second,
                                         Predicate<UUID> mayDisclose) {
        Objects.requireNonNull(history);
        Objects.requireNonNull(region);
        Objects.requireNonNull(first);
        Objects.requireNonNull(second);
        Objects.requireNonNull(mayDisclose);
        if (!history.containsRegion(region) || first.equals(second))
            throw new IllegalArgumentException("Invalid relationship scope");
        if (!mayDisclose.test(first) || !mayDisclose.test(second)) return Optional.empty();

        var transitions = new ArrayList<Event>();
        var competitions = new ArrayList<Event>();
        for (Event event : history.snapshot().events()) {
            if (!event.region().equals(region) || event.subjects().size() != 2 ||
                    !event.subjects().contains(first) || !event.subjects().contains(second) ||
                    !disclosed(event, mayDisclose)) continue;
            if (status(event.kind()) != null) transitions.add(event);
            if (event.kind() == Kind.COMPETITION_COMPLETED) competitions.add(event);
        }
        if (transitions.isEmpty() && competitions.isEmpty()) return Optional.empty();

        // If two conflicting transitions share a cycle and no causal reference
        // orders them, do not select a fictional winner using UUID ordering.
        var latest = new ArrayList<Event>();
        if (!transitions.isEmpty()) {
            long cycle = transitions.stream().mapToLong(Event::cycle).max().orElseThrow();
            var superseded = new HashSet<UUID>();
            for (Event event : transitions) if (event.cycle() == cycle) {
                latest.add(event);
                superseded.addAll(event.causes());
            }
            latest.removeIf(event -> superseded.contains(event.id()));
        }
        Status current = latest.isEmpty() ? Status.UNKNOWN : status(latest.getFirst().kind());
        if (latest.stream().map(event -> status(event.kind())).distinct().count() > 1)
            current = Status.UNRESOLVED;
        UUID a = first.compareTo(second) < 0 ? first : second;
        UUID b = a.equals(first) ? second : first;
        return Optional.of(new View(a, b, region, current,
                latest.stream().sorted(ORDER).limit(MAX_EVIDENCE).map(Event::id).toList(),
                competitions.size(), competitions.stream().sorted(ORDER.reversed())
                        .limit(MAX_EVIDENCE).map(Event::id).toList()));
    }

    /**
     * SUCCESSION subjects have the explicit ordered meaning
     * [organization, outgoing leader, incoming leader]. No transfer of
     * property, command, guild membership, rank or inheritance is performed here.
     */
    public static List<Succession> succession(WorldChronicle history, UUID organization, int limit,
                                               Predicate<UUID> mayDisclose) {
        Objects.requireNonNull(history);
        Objects.requireNonNull(organization);
        Objects.requireNonNull(mayDisclose);
        if (limit < 1 || limit > MAX_EVIDENCE) throw new IllegalArgumentException("Invalid succession limit");
        if (!mayDisclose.test(organization)) return List.of();
        return history.snapshot().events().stream()
                .filter(event -> event.kind() == Kind.SUCCESSION && event.subjects().size() == 3 &&
                        event.subjects().getFirst().equals(organization) && disclosed(event, mayDisclose))
                .sorted(ORDER.reversed()).limit(limit)
                .map(event -> new Succession(event.id(), event.cycle(), event.region(), organization,
                        event.subjects().get(1), event.subjects().get(2))).toList();
    }
}

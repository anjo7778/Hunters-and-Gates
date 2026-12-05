package com.huntersandgates.history;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import static com.huntersandgates.history.WorldChronicle.*;

/**
 * Optional, private participation in an existing public incident. The native
 * adapter, not this model or any client, verifies lethal-damage attribution.
 * No XP, items, payment, spawn, native clearance or civic counters are issued.
 */
public final class StoryDefense {
    public enum Status { NOT_STARTED, ACCEPTED, COMPLETED, ABANDONED, INCONSISTENT }
    public enum Action { RECORDED, QUEUED, NOT_ACTIVE, ALREADY_STARTED, INVALID, WAITING, FULL, CONFLICT }
    public record Claim(UUID player, UUID root, UUID creature, long acceptedCycle) {
        public Claim {
            Objects.requireNonNull(player); Objects.requireNonNull(root); Objects.requireNonNull(creature);
            if (player.equals(creature) || acceptedCycle < 0) throw new IllegalArgumentException("Invalid defense claim");
        }
    }
    public record JournalEntry(UUID root, long acceptedCycle, Status status) {}
    private StoryDefense() {}

    private static UUID identity(UUID player, UUID root, Kind kind) {
        return UUID.nameUUIDFromBytes(("huntersgates:story:defense:v1:" + player + ":" + root + ":" + kind)
                .getBytes(StandardCharsets.UTF_8));
    }
    private static Optional<Event> root(WorldChronicle history, UUID id) {
        return history.archivedEvent(id).filter(e -> e.kind() == Kind.MONSTER_INCIDENT_OBSERVED &&
                e.origin() == Origin.COMMITTED && e.visibility() == Visibility.PUBLIC && e.subjects().isEmpty());
    }
    private static Optional<Event> record(WorldChronicle history, UUID player, UUID root, Kind kind) {
        return history.retainedEvent(identity(player, root, kind));
    }
    private static boolean matching(Event e, Event parent, UUID player, Kind kind) {
        return e.kind() == kind && e.origin() == Origin.COMMITTED && e.visibility() == Visibility.PRIVATE &&
                e.region().equals(parent.region()) && e.cycle() >= parent.cycle() &&
                e.causes().equals(List.of(parent.id())) &&
                e.subjects().size() == (kind == Kind.STORY_DEFENSE_COMPLETED ? 2 : 1) &&
                e.subjects().getFirst().equals(player);
    }

    public static Status status(WorldChronicle history, UUID player, UUID incidentRoot) {
        Objects.requireNonNull(history); Objects.requireNonNull(player); Objects.requireNonNull(incidentRoot);
        var accepted = record(history, player, incidentRoot, Kind.STORY_DEFENSE_ACCEPTED);
        var completed = record(history, player, incidentRoot, Kind.STORY_DEFENSE_COMPLETED);
        var abandoned = record(history, player, incidentRoot, Kind.STORY_DEFENSE_ABANDONED);
        if (accepted.isEmpty()) return completed.isEmpty() && abandoned.isEmpty() ? Status.NOT_STARTED : Status.INCONSISTENT;
        var root = root(history, incidentRoot);
        if (root.isEmpty() || !matching(accepted.get(), root.get(), player, Kind.STORY_DEFENSE_ACCEPTED) ||
                (completed.isPresent() && abandoned.isPresent())) return Status.INCONSISTENT;
        if (completed.isPresent()) return matching(completed.get(), accepted.get(), player,
                Kind.STORY_DEFENSE_COMPLETED) ? Status.COMPLETED : Status.INCONSISTENT;
        if (abandoned.isPresent()) return matching(abandoned.get(), accepted.get(), player,
                Kind.STORY_DEFENSE_ABANDONED) ? Status.ABANDONED : Status.INCONSISTENT;
        return Status.ACCEPTED;
    }

    public static Action accept(WorldChronicle history, UUID player, UUID incidentRoot, long cycle) {
        var root = root(history, incidentRoot);
        if (root.isEmpty()) return Action.WAITING;
        if (cycle < root.get().cycle()) return Action.INVALID;
        if (status(history, player, incidentRoot) != Status.NOT_STARTED) return Action.ALREADY_STARTED;
        return direct(history.observe(new Event(identity(player, incidentRoot, Kind.STORY_DEFENSE_ACCEPTED),
                cycle, root.get().region(), Kind.STORY_DEFENSE_ACCEPTED, Origin.COMMITTED, Visibility.PRIVATE,
                List.of(player), List.of(root.get().id()))));
    }

    /** Called when lethal damage is observed, before final cancellation/death is known. */
    public static Optional<Claim> prepare(WorldChronicle history, UUID player, UUID incidentRoot, UUID creature) {
        if (status(history, player, incidentRoot) != Status.ACCEPTED || player.equals(creature)) return Optional.empty();
        var accepted = record(history, player, incidentRoot, Kind.STORY_DEFENSE_ACCEPTED).orElseThrow();
        return Optional.of(new Claim(player, incidentRoot, creature, accepted.cycle()));
    }

    /** The server calls this only after the native owner confirms the exact claimed death. */
    public static Action complete(WorldChronicle history, Claim claim, long cycle) {
        Objects.requireNonNull(claim);
        if (status(history, claim.player(), claim.root()) != Status.ACCEPTED) return Action.NOT_ACTIVE;
        var accepted = record(history, claim.player(), claim.root(), Kind.STORY_DEFENSE_ACCEPTED).orElseThrow();
        if (accepted.cycle() != claim.acceptedCycle() || cycle < accepted.cycle()) return Action.INVALID;
        var event = new Event(identity(claim.player(), claim.root(), Kind.STORY_DEFENSE_COMPLETED), cycle,
                accepted.region(), Kind.STORY_DEFENSE_COMPLETED, Origin.COMMITTED, Visibility.PRIVATE,
                List.of(claim.player(), claim.creature()), List.of(accepted.id()));
        return switch (history.capture(event)) {
            case QUEUED, ALREADY_QUEUED -> Action.QUEUED;
            case ALREADY_RECORDED -> Action.RECORDED;
            case FULL -> Action.FULL;
            case CONFLICT -> Action.CONFLICT;
        };
    }

    public static Action abandon(WorldChronicle history, UUID player, UUID incidentRoot, long cycle) {
        if (status(history, player, incidentRoot) != Status.ACCEPTED) return Action.NOT_ACTIVE;
        var accepted = record(history, player, incidentRoot, Kind.STORY_DEFENSE_ACCEPTED).orElseThrow();
        if (cycle < accepted.cycle()) return Action.INVALID;
        return direct(history.observe(new Event(identity(player, incidentRoot, Kind.STORY_DEFENSE_ABANDONED),
                cycle, accepted.region(), Kind.STORY_DEFENSE_ABANDONED, Origin.COMMITTED, Visibility.PRIVATE,
                List.of(player), List.of(accepted.id()))));
    }

    /** Only a server-authenticated player can request their own journal. No raw events are returned. */
    public static List<JournalEntry> journal(WorldChronicle history, UUID player, int limit) {
        Objects.requireNonNull(player);
        if (limit < 1 || limit > 32) throw new IllegalArgumentException("Invalid journal limit");
        return history.snapshot().events().stream()
                .filter(e -> e.kind() == Kind.STORY_DEFENSE_ACCEPTED && e.origin() == Origin.COMMITTED &&
                        e.visibility() == Visibility.PRIVATE && e.subjects().equals(List.of(player)) &&
                        e.causes().size() == 1 && e.id().equals(identity(player, e.causes().getFirst(), e.kind())))
                .map(e -> new JournalEntry(e.causes().getFirst(), e.cycle(),
                        status(history, player, e.causes().getFirst())))
                // An older accepted objective still protects time. Terminal
                // history must not bury the owner's explicit withdrawal action.
                // After each withdrawal the next retained active entry becomes
                // reachable, without evicting or rewriting any archived event.
                .sorted(Comparator.comparingInt((JournalEntry e) -> switch (e.status()) {
                            case ACCEPTED -> 0; case INCONSISTENT -> 1; default -> 2;
                        }).thenComparing(Comparator.comparingLong(JournalEntry::acceptedCycle).reversed())
                        .thenComparing(JournalEntry::root))
                .limit(limit).toList();
    }

    private static Action direct(Result result) {
        return switch (result) {
            case ADDED, DUPLICATE -> Action.RECORDED;
            case FULL -> Action.FULL;
            case CONFLICT -> Action.CONFLICT;
            case MISSING_CAUSE -> Action.WAITING;
        };
    }
}

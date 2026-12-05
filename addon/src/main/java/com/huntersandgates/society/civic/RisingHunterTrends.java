package com.huntersandgates.society.civic;

import com.huntersandgates.history.WorldChronicle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Read-only comparison of disclosed archived achievements. It owns no progression or historical facts. */
public final class RisingHunterTrends {
    public static final int WINDOW_CYCLES = 30;
    public static final String CATEGORY = "RISING_HUNTERS";
    public enum Status { AVAILABLE, HISTORY_UNCONFIGURED, HISTORY_UNREADABLE, INSUFFICIENT_HISTORY,
        CAPTURE_GAP, PENDING_FACTS, NATIVE_UNAVAILABLE, AMBIGUOUS_NATIVE_IDENTITY }

    /** Current original identity and career availability, never a power or talent assessment. */
    public record NativeIdentity(UUID id, boolean player, boolean active) {
        public NativeIdentity { Objects.requireNonNull(id); }
    }
    public record Windows(long previousStart, long recentStart, long endExclusive) {
        public Windows {
            if (previousStart < 0 || recentStart < previousStart || endExclusive < recentStart
                    || recentStart - previousStart != WINDOW_CYCLES || endExclusive - recentStart != WINDOW_CYCLES)
                throw new IllegalArgumentException("Invalid completed Society-cycle comparison");
        }
        public String description() {
            return "Completed Society cycles " + previousStart + "–" + (recentStart - 1) + " vs " + recentStart + "–"
                    + (endExclusive - 1) + "; " + WINDOW_CYCLES + " per window.";
        }
    }
    public record Entry(UUID id, String name, int country, long previous, long recent, long increase) {
        public Entry {
            Objects.requireNonNull(id); Objects.requireNonNull(name);
            if (name.isBlank() || name.length() > 80 || country < 0 || country > 31 || previous < 0
                    || recent > WorldChronicle.MAX_EVENTS || recent <= previous || increase != recent - previous)
                throw new IllegalArgumentException("Invalid disclosed achievement momentum");
        }
        public String evidence() {
            return recent + " recent vs " + previous + " previous archived raid/rescue/discovery facts; +" + increase
                    + " across equal " + WINDOW_CYCLES + "-cycle Society windows.";
        }
    }
    public record View(Status status, Windows windows, List<Entry> entries) {
        public View {
            Objects.requireNonNull(status); entries = List.copyOf(entries);
            if (entries.size() > 128 || status == Status.AVAILABLE && windows == null
                    || status != Status.AVAILABLE && !entries.isEmpty())
                throw new IllegalArgumentException("Invalid rising-Hunter projection");
        }
        public boolean available() { return status == Status.AVAILABLE; }
        public String notice() {
            return switch (status) {
                case AVAILABLE -> entries.isEmpty()
                        ? "Comparable public history is available; no Hunter has positive disclosed achievement momentum."
                        : "Disclosed achievement momentum: recent archived achievements minus the preceding equal window.";
                case HISTORY_UNCONFIGURED -> "Unavailable: world history is not configured; reading standings does not create it.";
                case HISTORY_UNREADABLE -> "Unavailable: original world history is unreadable or belongs to different country records.";
                case INSUFFICIENT_HISTORY -> "Unavailable: history must cover two complete " + WINDOW_CYCLES + "-cycle Society windows; the current cycle is excluded.";
                case CAPTURE_GAP -> "Unavailable: history records a capture gap and cannot prove a complete later comparison.";
                case PENDING_FACTS -> "Unavailable: relevant disclosed achievement facts in these windows are still pending archival.";
                case NATIVE_UNAVAILABLE -> "Unavailable: current original Hunter and public registration records are not readable together.";
                case AMBIGUOUS_NATIVE_IDENTITY -> "Unavailable: an original native identity has conflicting records; no ranking was inferred.";
            };
        }
        public String windowDescription() {
            return windows == null ? "Compares two equal windows of completed native Society cycles, not calendar days." : windows.description();
        }
    }
    private RisingHunterTrends() {}

    public static View unavailable(Status status) {
        if (status == Status.AVAILABLE) throw new IllegalArgumentException("An available comparison needs original records");
        return new View(status, null, List.of());
    }

    /**
     * currentCycle is the original native Society owner cycle. Its in-progress
     * facts are excluded. This method never drains, imports or creates history.
     */
    public static View project(WorldChronicle history, long currentCycle, int country, int limit,
            Collection<CivicState.Registration> registrations, Collection<NativeIdentity> nativeIdentities) {
        if (country < -1 || country > 31 || limit < 1 || limit > 128)
            throw new IllegalArgumentException("Choose an original country and 1–128 public entries");
        Objects.requireNonNull(registrations); Objects.requireNonNull(nativeIdentities);
        if (registrations.size() > CivicState.MAX_PEOPLE || nativeIdentities.size() > CivicState.MAX_PEOPLE * 2)
            return unavailable(Status.NATIVE_UNAVAILABLE);
        if (currentCycle < 0) return unavailable(Status.NATIVE_UNAVAILABLE);
        if (history == null) return unavailable(Status.HISTORY_UNCONFIGURED);
        if (currentCycle < WINDOW_CYCLES * 2L || history.startCycle() > currentCycle - WINDOW_CYCLES * 2L)
            return unavailable(Status.INSUFFICIENT_HISTORY);
        var windows = new Windows(currentCycle - WINDOW_CYCLES * 2L, currentCycle - WINDOW_CYCLES, currentCycle);
        // The saved diagnostic has only its first cycle plus a count. It cannot establish a later gap-free interval.
        if (history.captureGap().count() != 0) return new View(Status.CAPTURE_GAP, windows, List.of());

        var people = new HashMap<UUID, CivicState.Registration>(); var conflictingPeople = new HashSet<UUID>();
        for (var person : registrations) {
            Objects.requireNonNull(person); var previous = people.putIfAbsent(person.id(), person);
            if (previous != null && !previous.equals(person)) conflictingPeople.add(person.id());
        }
        // A conflicting disclosure is never resolved by choosing whichever duplicate was encountered first.
        conflictingPeople.forEach(people::remove);
        people.values().removeIf(person -> person.concealed() || person.status() != CivicState.LicenseStatus.ACTIVE
                || country >= 0 && person.country() != country);
        var identities = new HashMap<UUID, NativeIdentity>(); var conflictingNative = new HashSet<UUID>();
        for (var identity : nativeIdentities) {
            Objects.requireNonNull(identity); var previous = identities.putIfAbsent(identity.id(), identity);
            if (previous != null && !previous.equals(identity)) conflictingNative.add(identity.id());
        }
        if (conflictingNative.stream().anyMatch(people::containsKey))
            return new View(Status.AMBIGUOUS_NATIVE_IDENTITY, windows, List.of());
        people.values().removeIf(person -> {
            var nativeRecord = identities.get(person.id());
            return nativeRecord == null || !nativeRecord.active() || nativeRecord.player() != person.player();
        });
        var snapshot = history.snapshot();
        for (var pending : snapshot.pending()) if (relevant(pending, windows, people))
            return new View(Status.PENDING_FACTS, windows, List.of());
        var totals = new HashMap<UUID, long[]>();
        for (var event : snapshot.events()) if (relevant(event, windows, people)) {
            var count = totals.computeIfAbsent(event.subjects().getFirst(), ignored -> new long[2]);
            count[event.cycle() < windows.recentStart() ? 0 : 1]++;
        }
        var entries = new ArrayList<Entry>();
        for (var total : totals.entrySet()) {
            long[] counts = total.getValue(); if (counts[1] <= counts[0]) continue;
            var person = people.get(total.getKey());
            entries.add(new Entry(person.id(), person.name(), person.country(), counts[0], counts[1], counts[1] - counts[0]));
        }
        return new View(Status.AVAILABLE, windows, entries.stream()
                .sorted(Comparator.comparingLong(Entry::increase).reversed().thenComparing(Entry::name).thenComparing(Entry::id))
                .limit(limit).toList());
    }

    private static boolean relevant(WorldChronicle.Event event, Windows windows, Map<UUID, CivicState.Registration> people) {
        return event.cycle() >= windows.previousStart() && event.cycle() < windows.endExclusive()
                && event.origin() == WorldChronicle.Origin.COMMITTED && event.visibility() == WorldChronicle.Visibility.PUBLIC
                && (event.kind() == WorldChronicle.Kind.HUNTER_RAID_CLEAR || event.kind() == WorldChronicle.Kind.HUNTER_RESCUE
                        || event.kind() == WorldChronicle.Kind.HUNTER_DISCOVERY)
                && event.subjects().size() == 1 && event.causes().isEmpty() && people.containsKey(event.subjects().getFirst());
    }
}

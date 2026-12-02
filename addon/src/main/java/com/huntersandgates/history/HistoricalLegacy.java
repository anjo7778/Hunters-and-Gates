package com.huntersandgates.history;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import static com.huntersandgates.history.WorldChronicle.*;

/**
 * Read-only legacy projection over disclosed, committed historical facts.
 * An authoritative publisher must attribute an achievement to exactly one
 * Hunter. Ordinary ranks, rumors and generic organization reports do not count.
 * This model grants neither native achievements nor rank nor any other reward.
 */
public final class HistoricalLegacy {
    public static final int MAX_EVIDENCE = 32;
    public enum Career { UNKNOWN, RETIRED, DECEASED }
    public record View(UUID hunter, int achievements, List<UUID> recentAchievements,
                       Optional<UUID> recognition, Career career,
                       Optional<UUID> careerEvidence) {
        public View {
            recentAchievements = List.copyOf(recentAchievements);
            Objects.requireNonNull(recognition);
            Objects.requireNonNull(careerEvidence);
        }
        public boolean legendary() { return recognition.isPresent(); }
    }

    private static final Comparator<Event> ORDER =
            Comparator.comparingLong(Event::cycle).thenComparing(Event::id);

    private HistoricalLegacy() {}

    /**
     * Invoke only on the owning server thread with the current public-disclosure
     * policy. Do not expose the internal chronicle snapshot to clients.
     */
    public static Optional<View> view(WorldChronicle history, UUID hunter,
                                      Predicate<UUID> mayDisclose) {
        Objects.requireNonNull(history);
        Objects.requireNonNull(hunter);
        Objects.requireNonNull(mayDisclose);
        if (!mayDisclose.test(hunter)) return Optional.empty();

        var achievements = new HashMap<UUID, Event>();
        var records = new ArrayList<Event>();
        for (Event event : history.snapshot().events()) {
            if (event.origin() != Origin.COMMITTED || event.visibility() != Visibility.PUBLIC ||
                    !event.subjects().equals(List.of(hunter))) continue;
            switch (event.kind()) {
                case HUNTER_ACHIEVEMENT, HUNTER_RAID_CLEAR, HUNTER_RESCUE, HUNTER_DISCOVERY -> achievements.put(event.id(), event);
                case LEGEND_RECOGNIZED, HUNTER_RETIRED, HUNTER_DECEASED -> records.add(event);
                default -> { }
            }
        }
        if (achievements.isEmpty() && records.isEmpty()) return Optional.empty();
        records.sort(ORDER);
        UUID recognition = null, careerEvidence = null;
        Career career = Career.UNKNOWN;
        for (Event event : records) {
            switch (event.kind()) {
                case LEGEND_RECOGNIZED -> {
                    // Recognition must cite an earlier disclosed achievement of this Hunter.
                    // The authoritative issuer still owns its recognition decision.
                    if (recognition == null && event.causes().stream().anyMatch(id -> {
                        Event cause = achievements.get(id);
                        return cause != null && cause.cycle() <= event.cycle();
                    })) recognition = event.id();
                }
                case HUNTER_RETIRED -> {
                    if (career != Career.DECEASED) {
                        career = Career.RETIRED;
                        careerEvidence = event.id();
                    }
                }
                case HUNTER_DECEASED -> {
                    career = Career.DECEASED;
                    careerEvidence = event.id();
                }
                default -> { }
            }
        }
        var recent = achievements.values().stream().sorted(ORDER.reversed())
                .limit(MAX_EVIDENCE).map(Event::id).toList();
        if (achievements.isEmpty() && recognition == null && career == Career.UNKNOWN)
            return Optional.empty();
        return Optional.of(new View(hunter, achievements.size(), recent,
                Optional.ofNullable(recognition), career, Optional.ofNullable(careerEvidence)));
    }
}

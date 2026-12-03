package com.huntersandgates.history;

import com.huntersandgates.society.civic.CivicState;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Projection of an already committed, disclosed civic transaction. No native reward authority. */
public final class CivicHistoryFacts {
    // Initial balancing candidates, deliberately more demanding than the ordinary civic titles.
    public static final long LEGEND_RAIDS = 100, LEGEND_RESCUES = 20, LEGEND_DISCOVERIES = 10;
    private CivicHistoryFacts() {}

    private static UUID named(String text) {
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    public static UUID sourceId(CivicState.HistoryFact fact) {
        return named("huntersgates:history:civic-fact:v1:" + fact.kind() + ":" + fact.source());
    }

    public static WorldChronicle.Event event(CivicState.HistoryFact fact, long countrySeed) {
        Objects.requireNonNull(fact);
        var kind = switch (fact.kind()) {
            case RAID_CLEAR -> WorldChronicle.Kind.HUNTER_RAID_CLEAR;
            case RESCUE -> WorldChronicle.Kind.HUNTER_RESCUE;
            case DISCOVERY -> WorldChronicle.Kind.HUNTER_DISCOVERY;
            case RANK_CHANGE -> WorldChronicle.Kind.RANK_ASSESSMENT;
            case RETIREMENT -> WorldChronicle.Kind.HUNTER_RETIRED;
            case DEATH -> WorldChronicle.Kind.HUNTER_DECEASED;
        };
        return new WorldChronicle.Event(sourceId(fact), fact.cycle(),
                CivicChronicleSource.countryRegion(countrySeed, fact.country()), kind,
                WorldChronicle.Origin.COMMITTED, WorldChronicle.Visibility.PUBLIC,
                List.of(fact.hunter()), List.of());
    }

    /**
     * One recognition per achievement category, on the exact committed counter
     * crossing. No retroactive recognition on load, rank changes, or mere reports.
     * The caller must first durably accept the cited achievement.
     */
    public static Optional<WorldChronicle.Event> recognition(CivicState.HistoryFact fact, long countrySeed) {
        long threshold = switch (fact.kind()) {
            case RAID_CLEAR -> LEGEND_RAIDS;
            case RESCUE -> LEGEND_RESCUES;
            case DISCOVERY -> LEGEND_DISCOVERIES;
            default -> -1;
        };
        if (threshold < 0 || fact.committedTotal() != threshold) return Optional.empty();
        UUID recognition = named("huntersgates:history:legend:v1:" + fact.hunter() + ":" + fact.kind());
        return Optional.of(new WorldChronicle.Event(recognition, fact.cycle(),
                CivicChronicleSource.countryRegion(countrySeed, fact.country()),
                WorldChronicle.Kind.LEGEND_RECOGNIZED, WorldChronicle.Origin.COMMITTED,
                WorldChronicle.Visibility.PUBLIC, List.of(fact.hunter()), List.of(sourceId(fact))));
    }
}

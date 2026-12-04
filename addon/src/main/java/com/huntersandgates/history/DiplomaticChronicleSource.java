package com.huntersandgates.history;

import com.huntersandgates.country.CountryState;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** Read committed country policy changes. A closed diplomatic policy is not a war. */
public final class DiplomaticChronicleSource {
    public static final int MAX_BUDGET = 32;
    public record Progress(int next, int accepted, boolean blocked, boolean changed) {}
    private DiplomaticChronicleSource() {}

    public static WorldChronicle.Event project(long seed, CountryState.DiplomaticTransition transition) {
        var first = CivicChronicleSource.countryRegion(seed, transition.first());
        var second = CivicChronicleSource.countryRegion(seed, transition.second());
        var id = UUID.nameUUIDFromBytes(("huntersgates:history:diplomacy:v1:" + seed + ":" +
                transition.revision()).getBytes(StandardCharsets.UTF_8));
        var kind = switch (transition.relation()) {
            case COOPERATIVE -> WorldChronicle.Kind.DIPLOMACY_COOPERATIVE;
            case CLOSED -> WorldChronicle.Kind.DIPLOMACY_CLOSED;
            case NEUTRAL -> WorldChronicle.Kind.DIPLOMACY_NEUTRAL;
        };
        return new WorldChronicle.Event(id, transition.cycle(), first, kind, WorldChronicle.Origin.COMMITTED,
                WorldChronicle.Visibility.PUBLIC, List.of(first, second), List.of());
    }

    /**
     * The source journal is retained even after acceptance. The transient cursor
     * may restart at zero after reload; chronology IDs make replay idempotent.
     */
    public static Progress advance(WorldChronicle history, CountryState country, long currentCycle,
                                   int cursor, int budget) {
        if (cursor < 0 || cursor > country.diplomaticHistorySize() || budget < 1 || budget > MAX_BUDGET)
            throw new IllegalArgumentException("Invalid diplomatic import cursor");
        if (history.seed() != country.seed()) return new Progress(cursor, 0, true, false);
        int accepted = 0;
        boolean changed = false;
        for (int count = 0; count < budget && cursor < country.diplomaticHistorySize(); count++) {
            var source = country.diplomaticHistoryAt(cursor);
            // Old migrated histories have no exact revision floor: conservatively
            // exclude their ambiguous initial cycle rather than backfill it.
            if (source.cycle() < history.startCycle() ||
                    source.revision() <= history.countryRevisionFloor() ||
                    (history.migrated() && history.countryRevisionFloor() < 0 &&
                            source.cycle() == history.startCycle())) {
                cursor++;
                continue;
            }
            var event = project(country.seed(), source);
            if (source.cycle() > currentCycle || event.subjects().stream().anyMatch(id -> !history.containsRegion(id)))
                return new Progress(cursor, accepted, true, changed);
            int pending = history.pendingCount(), archived = history.archivedCount();
            var offer = history.capture(event);
            if (offer == WorldChronicle.Offer.FULL || offer == WorldChronicle.Offer.CONFLICT)
                return new Progress(cursor, accepted, true, changed);
            changed |= pending != history.pendingCount() || archived != history.archivedCount();
            cursor++;
            accepted++;
        }
        return new Progress(cursor, accepted, false, changed);
    }
}

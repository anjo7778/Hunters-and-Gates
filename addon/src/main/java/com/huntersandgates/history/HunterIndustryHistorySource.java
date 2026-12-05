package com.huntersandgates.history;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** First real Hunter-industry transaction per region; the caller authenticates the native receipt. */
public final class HunterIndustryHistorySource {
    private HunterIndustryHistorySource() {}

    public static UUID id(UUID region) {
        return UUID.nameUUIDFromBytes(("huntersgates:history:hunter-industry:v1:" + Objects.requireNonNull(region))
                .getBytes(StandardCharsets.UTF_8));
    }

    public static Optional<WorldChronicle.Event> first(WorldChronicle history, UUID region,
                                                      long cycle, UUID receipt) {
        Objects.requireNonNull(history); Objects.requireNonNull(receipt);
        if (!history.containsRegion(region) || cycle < history.startCycle())
            throw new IllegalArgumentException("Industry receipt outside its chronology");
        UUID id = id(region);
        if (history.retainedEvent(id).isPresent()) return Optional.empty();
        return Optional.of(new WorldChronicle.Event(id, cycle, region,
                WorldChronicle.Kind.HUNTER_INDUSTRY_OBSERVED, WorldChronicle.Origin.COMMITTED,
                WorldChronicle.Visibility.PUBLIC, List.of(receipt), List.of()));
    }
}

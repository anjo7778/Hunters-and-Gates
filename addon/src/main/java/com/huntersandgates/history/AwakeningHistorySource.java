package com.huntersandgates.history;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static com.huntersandgates.history.WorldChronicle.*;

/** Witness an uninterrupted native unawakened-to-awakened transition, never family adoption. */
public final class AwakeningHistorySource {
    public static final int MIN_BASELINE_TICKS = 40;

    /**
     * A fresh already-awakened entity supplies no event. Missing or interrupted
     * native observations invalidate the baseline; a settled awakened session
     * cannot generate another first-transition claim.
     */
    public static final class Witness {
        private int unawakened;
        private long previousTick = -1;
        private boolean settled;
        public boolean sample(long tick, boolean available, boolean awakened) {
            if (settled) return false;
            if (tick < 0 || !available || previousTick < 0 || tick != previousTick + 1)
                unawakened = 0;
            previousTick = tick;
            if (tick < 0 || !available) return false;
            if (awakened) {
                settled = true;
                return unawakened >= MIN_BASELINE_TICKS;
            }
            if (unawakened < MIN_BASELINE_TICKS) unawakened++;
            return false;
        }
        public boolean settled() { return settled; }
    }

    private AwakeningHistorySource() {}

    private static UUID id(UUID player, boolean disclosed) {
        return UUID.nameUUIDFromBytes(("huntersgates:history:awakening:v1:" + player + ":" + disclosed)
                .getBytes(StandardCharsets.UTF_8));
    }

    public static Event witnessed(UUID player, UUID region, long cycle) {
        return new Event(id(player, false), cycle, region, Kind.AWAKENING_WITNESSED_PRIVATE,
                Origin.COMMITTED, Visibility.PRIVATE, List.of(player), List.of());
    }

    /** Server-only retained evidence, including the durable inbox; never a current-state adoption. */
    public static Optional<Event> witnessedEvent(WorldChronicle history, UUID player) {
        return history.retainedEvent(id(player, false)).filter(e ->
                e.kind() == Kind.AWAKENING_WITNESSED_PRIVATE && e.origin() == Origin.COMMITTED &&
                e.visibility() == Visibility.PRIVATE && e.subjects().equals(List.of(player)) &&
                e.cycle() >= history.startCycle());
    }

    public static boolean hasWitness(WorldChronicle history, UUID player) {
        return witnessedEvent(history, player).isPresent();
    }

    /** The later public license transaction supplies disclosure. The public date is the disclosure cycle. */
    public static Optional<Event> disclose(WorldChronicle history, UUID player, long cycle, boolean permitted) {
        if (!permitted || history.retainedEvent(id(player, true)).isPresent()) return Optional.empty();
        return history.retainedEvent(id(player, false))
                .filter(e -> e.kind() == Kind.AWAKENING_WITNESSED_PRIVATE &&
                        e.origin() == Origin.COMMITTED && e.visibility() == Visibility.PRIVATE &&
                        e.subjects().equals(List.of(player)) && e.cycle() <= cycle)
                .map(e -> new Event(id(player, true), cycle, e.region(), Kind.AWAKENING,
                        Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of(e.id())));
    }
}

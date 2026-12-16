package com.huntersandgates.history;

import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.huntersandgates.history.WorldChronicle.*;

/** Autonomous NPC guild relations based on committed cooperation and recruitment/market competition. */
public final class GuildPolitics {
    public static final int WINDOW = 28, MIN_SIGNALS = 3;
    public enum Relation { NEUTRAL, ALLIED, RIVALS }
    public enum Signal { COOPERATION, CONTEST }
    public record Pair(UUID region, UUID first, UUID second) {
        public Pair {
            Objects.requireNonNull(region); Objects.requireNonNull(first); Objects.requireNonNull(second);
            if (first.equals(second)) throw new IllegalArgumentException("Same guild");
            if (first.compareTo(second) > 0) { UUID swap = first; first = second; second = swap; }
        }
        List<UUID> subjects() { return List.of(first, second); }
    }
    public record Decision(Pair pair, Relation relation, long cycle, UUID evidence) {}
    public record Update(boolean changed, boolean full, boolean conflict) {}
    private static final class Index {
        int cursor;
        final Map<Pair, Decision> decisions = new HashMap<>();
    }
    // Append-only history remains the sole durable state. The index never holds its weak key.
    private static final Map<WorldChronicle, Index> INDEX = new WeakHashMap<>();
    private GuildPolitics() {}

    private static UUID id(Pair pair, String domain, long cycle) {
        return UUID.nameUUIDFromBytes(("huntersgates:guild-politics:v1:" + pair.region() + ":" + pair.first() + ":" +
                pair.second() + ":" + domain + ":" + cycle).getBytes(StandardCharsets.UTF_8));
    }
    private static Kind kind(Signal signal) {
        return signal == Signal.COOPERATION ? Kind.GUILD_COOPERATION_OBSERVED : Kind.GUILD_CONTEST_OBSERVED;
    }
    private static Relation relation(Kind kind) {
        return switch (kind) {
            case ALLIANCE -> Relation.ALLIED;
            case RIVALRY -> Relation.RIVALS;
            case RELATION_NEUTRAL -> Relation.NEUTRAL;
            default -> null;
        };
    }
    private static synchronized Index index(WorldChronicle history) {
        var index = INDEX.computeIfAbsent(history, ignored -> new Index());
        while (index.cursor < history.archivedCount()) {
            var e = history.archivedAt(index.cursor++);
            var state = relation(e.kind());
            if (state == null || e.origin() != Origin.COMMITTED || e.visibility() != Visibility.PUBLIC ||
                    e.subjects().size() != 2) continue;
            var pair = new Pair(e.region(), e.subjects().get(0), e.subjects().get(1));
            if (!e.id().equals(id(pair, "decision", e.cycle()))) continue;
            var old = index.decisions.get(pair);
            if (old != null && (e.cycle() <= old.cycle() || !e.causes().contains(old.evidence()))) continue;
            index.decisions.put(pair, new Decision(pair, state, e.cycle(), e.id()));
        }
        return index;
    }
    public static synchronized Relation current(WorldChronicle history, Pair pair) {
        var old = index(history).decisions.get(pair);
        return old == null ? Relation.NEUTRAL : old.relation();
    }
    public static synchronized List<Decision> recent(WorldChronicle history, int limit) {
        if (limit < 1 || limit > 128) throw new IllegalArgumentException("Invalid guild relation page");
        return index(history).decisions.values().stream().sorted(Comparator.comparingLong(Decision::cycle).reversed()
                .thenComparing(Decision::evidence)).limit(limit).toList();
    }
    private static List<UUID> evidence(WorldChronicle history, Pair pair, Signal signal, long cycle) {
        var found = new ArrayList<UUID>();
        for (int ago = 0; ago < WINDOW && cycle >= ago; ago++) {
            long day = cycle - ago;
            var source = id(pair, signal.name(), day);
            history.retainedEvent(source).filter(e -> e.kind() == kind(signal) && e.region().equals(pair.region()) &&
                    e.cycle() == day && e.origin() == Origin.COMMITTED && e.visibility() == Visibility.PUBLIC &&
                    e.subjects().equals(pair.subjects())).ifPresent(e -> found.add(source));
        }
        return found;
    }
    /** One aggregate signal per pair and native cycle; only actual source hooks call this. */
    public static synchronized Update observe(WorldChronicle history, Pair pair, long cycle, Signal signal, boolean mayAlly) {
        if (cycle < history.startCycle() || !history.containsRegion(pair.region())) return new Update(false, false, true);
        var old = index(history).decisions.get(pair);
        var e = new Event(id(pair, signal.name(), cycle), cycle, pair.region(), kind(signal), Origin.COMMITTED,
                Visibility.PUBLIC, pair.subjects(), List.of());
        // A delayed replay can predate the latest decision. Only an exact archived match is harmless.
        if (old != null && cycle < old.cycle())
            return new Update(false, false, history.archivedEvent(e.id()).filter(e::equals).isEmpty());
        Result added = history.observe(e);
        if (added == Result.FULL) return new Update(false, true, false);
        if (added != Result.ADDED && added != Result.DUPLICATE) return new Update(false, false, true);
        boolean changed = added == Result.ADDED;
        // Current border policy can differ from the day of a replayed signal.
        // Only a fresh observation can change the pact, at most once per cycle.
        if (!changed || old != null && old.cycle() == cycle) return new Update(changed, false, false);
        var positive = evidence(history, pair, Signal.COOPERATION, cycle);
        var negative = evidence(history, pair, Signal.CONTEST, cycle);
        var prior = old == null ? Relation.NEUTRAL : old.relation();
        Relation desired = prior;
        if (mayAlly && positive.size() >= MIN_SIGNALS && positive.size() >= negative.size() + 2) desired = Relation.ALLIED;
        else if (negative.size() >= MIN_SIGNALS && negative.size() >= positive.size() + 2) desired = Relation.RIVALS;
        else if ((prior == Relation.ALLIED && (!mayAlly || negative.size() >= MIN_SIGNALS)) ||
                (prior == Relation.RIVALS && positive.size() >= MIN_SIGNALS)) desired = Relation.NEUTRAL;
        if (desired == prior) return new Update(changed, false, false);
        var causes = new ArrayList<UUID>();
        if (old != null) causes.add(old.evidence());
        positive.stream().limit(3).forEach(causes::add);
        negative.stream().limit(3).forEach(causes::add);
        Kind decision = switch (desired) { case ALLIED -> Kind.ALLIANCE; case RIVALS -> Kind.RIVALRY; case NEUTRAL -> Kind.RELATION_NEUTRAL; };
        Result result = history.observe(new Event(id(pair, "decision", cycle), cycle, pair.region(), decision,
                Origin.COMMITTED, Visibility.PUBLIC, pair.subjects(), causes));
        return new Update(changed || result == Result.ADDED, result == Result.FULL,
                result != Result.ADDED && result != Result.DUPLICATE && result != Result.FULL);
    }
}

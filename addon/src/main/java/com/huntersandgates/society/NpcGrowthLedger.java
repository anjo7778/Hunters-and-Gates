package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One server-thread-owned ledger per world. Domain state only: the upstream
 * NPC adapter must authenticate identities and authorize actual earned events.
 */
public final class NpcGrowthLedger {
    /** The exact curve and award limit are frozen at creation, not read from mutable config. */
    public record Curve(String id, Map<HumanRank, Long> thresholds, long maxTrainingAward) {
        public Curve {
            Objects.requireNonNull(id, "id");
            if (!id.matches("[a-z0-9_.-]{1,80}") || maxTrainingAward <= 0) {
                throw new IllegalArgumentException("Invalid curve ID or award limit");
            }
            thresholds = Map.copyOf(thresholds);
            if (thresholds.size() != HumanRank.values().length - 1 || thresholds.containsKey(HumanRank.X)) {
                throw new IllegalArgumentException("Expected a threshold for each nonterminal rank");
            }
            for (HumanRank rank : HumanRank.values()) {
                if (rank != HumanRank.X && thresholds.getOrDefault(rank, 0L) <= 0) {
                    throw new IllegalArgumentException("Missing or invalid threshold for " + rank);
                }
            }
        }

        long threshold(HumanRank rank) {
            Long value = thresholds.get(rank);
            if (value == null) throw new IllegalArgumentException("No next rank at X");
            return value;
        }
    }

    /** Private, server-side persisted record; not a client packet or GUI DTO. */
    public record Entry(UUID hunterId, NpcGrowthProfile growth, Curve curve, long lastSequence) {
        public Entry {
            Objects.requireNonNull(hunterId, "hunterId");
            Objects.requireNonNull(growth, "growth");
            Objects.requireNonNull(curve, "curve");
            if (lastSequence < 0 || (growth.currentRank() != growth.unlockedCeiling()
                    && growth.trainingProgress() >= curve.threshold(growth.currentRank()))) {
                throw new IllegalArgumentException("Invalid saved progression or event sequence");
            }
        }
    }

    public enum EventKind { TRAINING, REAWAKENING, REASSESSMENT }

    /**
     * A trusted server producer must allocate one contiguous sequence per hunter,
     * persist its assignment and reuse it for retries. Do not accept these from
     * clients. Sequence order is not a substitute for actual event authorization.
     */
    public record Event(long sequence, EventKind kind, long trainingUnits) {
        public Event {
            Objects.requireNonNull(kind, "kind");
            if (sequence <= 0 || (kind == EventKind.TRAINING ? trainingUnits <= 0 : trainingUnits != 0)) {
                throw new IllegalArgumentException("Invalid event sequence or training amount");
            }
        }
    }

    public enum Result { APPLIED, STALE, GAP, UNKNOWN_HUNTER, AWARD_LIMIT_EXCEEDED }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public NpcGrowthLedger() {}

    public static NpcGrowthLedger restore(List<Entry> snapshot) {
        var ledger = new NpcGrowthLedger();
        for (Entry entry : List.copyOf(snapshot)) {
            if (ledger.entries.putIfAbsent(entry.hunterId(), entry) != null) {
                throw new IllegalArgumentException("Duplicate saved hunter identity: " + entry.hunterId());
            }
        }
        return ledger;
    }

    /**
     * Only new, verified native hunter identities may call this. Existing
     * identities never reroll, even if the caller proposes different ranks.
     */
    public boolean register(UUID hunterId, HumanRank start, HumanRank unlocked,
                            HumanRank potential, Curve curve) {
        Objects.requireNonNull(hunterId, "hunterId");
        if (entries.containsKey(hunterId)) return false;
        var growth = NpcGrowthProfile.awaken(start, unlocked, potential);
        entries.put(hunterId, new Entry(hunterId, growth, curve, 0));
        return true;
    }

    public Optional<Entry> privateEntry(UUID hunterId) {
        return Optional.ofNullable(entries.get(Objects.requireNonNull(hunterId)));
    }

    public Optional<NpcGrowthProfile.PublicStatus> publicStatus(UUID hunterId) {
        return privateEntry(hunterId).map(e -> e.growth().publicStatus());
    }

    /** Immutable deterministic snapshot for the persistence adapter. */
    public List<Entry> snapshot() {
        var sorted = new ArrayList<>(entries.values());
        sorted.sort((a, b) -> a.hunterId().compareTo(b.hunterId()));
        return List.copyOf(sorted);
    }

    /**
     * One contiguous event stream per identity. Old events are ignored, gaps
     * remain unconsumed for ordered retry, and invalid rewards change nothing.
     * Even valid no-effect events at a ceiling consume their sequence.
     */
    public Result apply(UUID hunterId, Event event) {
        Objects.requireNonNull(event, "event");
        Entry old = entries.get(Objects.requireNonNull(hunterId));
        if (old == null) return Result.UNKNOWN_HUNTER;
        if (event.sequence() <= old.lastSequence()) return Result.STALE;
        if (event.sequence() - old.lastSequence() != 1) return Result.GAP;
        if (event.trainingUnits() > old.curve().maxTrainingAward()) return Result.AWARD_LIMIT_EXCEEDED;

        NpcGrowthProfile next = switch (event.kind()) {
            case TRAINING -> old.growth().train(event.trainingUnits(), old.curve()::threshold);
            case REAWAKENING -> old.growth().unlockCapacity();
            case REASSESSMENT -> old.growth().reassess();
        };
        entries.put(hunterId, new Entry(hunterId, next, old.curve(), event.sequence()));
        return Result.APPLIED;
    }
}

package com.huntersandgates.society;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Bounded evidence of an original terminal Fire training match; never an award capability. */
public record NativeSparringReceipt(UUID hunter, UUID opponent, UUID body, UUID opponentBody,
                                    UUID session, UUID opponentSession, UUID tournament, UUID match,
                                    long cycle, long startedTick, long completedTick, String outcome,
                                    UUID winner, long evolutionRevision, String catalogueFingerprint,
                                    List<Use> uses, List<Use> opponentUses) {
    public static final String RULE = "native-fire-sparring-v1";
    public static final int MIN_TICKS = 40, MAX_TICKS = 72_000;
    public static final List<String> TECHNIQUES = List.of("fire_1", "fire_2");
    private static final Set<String> OUTCOMES = Set.of("KNOCKOUT", "SURRENDER", "RING_OUT", "TIMEOUT");

    /** One distinct positive native fatigue payment and this invocation's actual nonlethal HP write. */
    public record Use(UUID cast, String ability, long paidTick, long hitTick, int fatigue,
                      long powerRevision, float healthBefore, float healthAfter) {
        public Use {
            Objects.requireNonNull(cast);
            if (!TECHNIQUES.contains(ability) || paidTick < 0 || hitTick < paidTick
                    || hitTick - paidTick > 1_200 || fatigue < 1 || fatigue > 100 || powerRevision < 0
                    || !Float.isFinite(healthBefore) || !Float.isFinite(healthAfter)
                    || healthAfter < 1 || (double) healthBefore - healthAfter < 1)
                throw new IllegalArgumentException("Invalid useful paid native sparring technique");
        }
    }

    public NativeSparringReceipt {
        Objects.requireNonNull(hunter); Objects.requireNonNull(opponent);
        Objects.requireNonNull(body); Objects.requireNonNull(opponentBody);
        Objects.requireNonNull(session); Objects.requireNonNull(opponentSession);
        Objects.requireNonNull(tournament); Objects.requireNonNull(match);
        if (hunter.equals(opponent) || body.equals(opponentBody) || session.equals(opponentSession)
                || cycle < 0 || startedTick < 0 || completedTick < startedTick
                || completedTick - startedTick < MIN_TICKS || completedTick - startedTick > MAX_TICKS
                || !OUTCOMES.contains(outcome) || winner == null && !"TIMEOUT".equals(outcome)
                || winner != null && !winner.equals(hunter) && !winner.equals(opponent)
                || evolutionRevision < 1 || catalogueFingerprint == null || catalogueFingerprint.length() != 64
                || !catalogueFingerprint.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("Invalid completed native sparring source");
        uses = List.copyOf(Objects.requireNonNull(uses));
        opponentUses = List.copyOf(Objects.requireNonNull(opponentUses));
        validateUses(uses, startedTick, completedTick);
        validateUses(opponentUses, startedTick, completedTick);
        var identities = new HashSet<UUID>();
        for (var use : uses) if (!identities.add(use.cast())) throw new IllegalArgumentException("Reused native sparring payment");
        for (var use : opponentUses) if (!identities.add(use.cast())) throw new IllegalArgumentException("Reused native sparring payment");
    }

    private static void validateUses(List<Use> values, long start, long end) {
        if (values.size() != TECHNIQUES.size()) throw new IllegalArgumentException("Both authored Fire techniques are required");
        for (int index = 0; index < values.size(); index++) {
            var use = Objects.requireNonNull(values.get(index));
            if (!TECHNIQUES.get(index).equals(use.ability()) || use.paidTick() < start || use.hitTick() > end)
                throw new IllegalArgumentException("Foreign or unordered native sparring technique");
        }
    }

    public NativeDisciplineTalents.Discipline discipline() { return NativeDisciplineTalents.Discipline.ARCANE; }

    /** Deterministic identity includes every durable source value, never an enum ordinal or record toString. */
    public UUID event() {
        var value = new StringBuilder("huntersgates:").append(RULE).append(':').append(hunter)
                .append(':').append(opponent).append(':').append(body).append(':').append(opponentBody)
                .append(':').append(session).append(':').append(opponentSession).append(':').append(tournament)
                .append(':').append(match).append(':').append(cycle).append(':').append(startedTick)
                .append(':').append(completedTick).append(':').append(outcome).append(':')
                .append(winner == null ? "tie" : winner).append(':').append(evolutionRevision)
                .append(':').append(catalogueFingerprint);
        appendUses(value, uses); appendUses(value, opponentUses);
        return UUID.nameUUIDFromBytes(value.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void appendUses(StringBuilder value, List<Use> uses) {
        for (var use : uses) value.append(':').append(use.cast()).append(':').append(use.ability())
                .append(':').append(use.paidTick()).append(':').append(use.hitTick()).append(':').append(use.fatigue())
                .append(':').append(use.powerRevision()).append(':').append(Float.floatToRawIntBits(use.healthBefore()))
                .append(':').append(Float.floatToRawIntBits(use.healthAfter()));
    }
}

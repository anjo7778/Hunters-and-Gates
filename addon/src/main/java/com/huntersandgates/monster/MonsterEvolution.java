package com.huntersandgates.monster;

import com.huntersandgates.society.EvolutionProgress;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/**
 * Progress of the ecology's existing individual identities, committed inside the
 * same checkpoint as their supplies, wounds and native objective receipts.
 * Neither the player nor a global difficulty level is an input.
 */
public final class MonsterEvolution {
    private static final int MAX_DECIMAL_DIGITS = 4_096;
    private static final long PRACTICE_XP = 30;
    public record Individual(UUID id, Region home, boolean exceptional, EvolutionProgress progress,
                             long observedDay, long objectiveSequence, long practices, long victories) {
        public Individual {
            Objects.requireNonNull(id); Objects.requireNonNull(home); Objects.requireNonNull(progress);
            if (observedDay < 0 || objectiveSequence < 0 || practices < 0 || victories < 0)
                throw new IllegalArgumentException("Invalid monster progression receipt");
        }
    }
    private final NavigableMap<UUID, Individual> individuals = new TreeMap<>();
    private final MonsterEssenceGrowth essence = new MonsterEssenceGrowth();
    public Optional<Individual> individual(UUID id) { return Optional.ofNullable(individuals.get(id)); }
    public int size() { return individuals.size(); }
    public MonsterEssenceGrowth essence() { return essence; }
    /** Original paid practice contributes this exact nonnegative floor; objective rewards may add more. */
    static BigInteger earnedPracticeXp(Individual individual) {
        return BigInteger.valueOf(individual.practices()).multiply(BigInteger.valueOf(PRACTICE_XP));
    }

    private static long settledSequence(MonsterSocietyState state, UUID id) {
        var current = state.objectives().current(id).orElse(null);
        return current == null ? 0 : current.terminal() ? current.sequence() : current.sequence() - 1;
    }
    private static boolean owns(MonsterSocietyState state, MonsterPresences.Lease lease, UUID id) {
        return lease != null && state.presence(lease.home()).filter(lease::equals).isPresent()
                && state.colony(lease.home()).filter(c -> !c.extinct()).isPresent()
                && state.presenceVitals(lease.home()).filter(v -> v.individualId().equals(id)).isPresent();
    }
    /** Migration captures existing evidence; it cannot award an old completed objective. */
    boolean observe(MonsterSocietyState state, MonsterPresences.Lease lease, UUID id, boolean enabled) {
        enabled = state.difficulty().individualGrowth(enabled);
        if (!owns(state, lease, id)) return false;
        var prior = individuals.get(id);
        if (prior == null) {
            if (!enabled) return false;
            individuals.put(id, new Individual(id, lease.home(), lease.role() == MonsterPresences.Role.EXCEPTIONAL,
                    EvolutionProgress.fromNative(1, 0), state.colony(lease.home()).orElseThrow().lastDay(),
                    settledSequence(state, id), 0, 0));
            return true;
        }
        // Disabled observation consumes receipts without banking them for re-enable.
        if (!enabled) return consume(state, lease, id, false, 0);
        return false;
    }
    /** Called only after the exact native objective owner accepts a confirmed death. */
    boolean consume(MonsterSocietyState state, MonsterPresences.Lease lease, UUID id, boolean enabled, long earnedXp) {
        enabled = state.difficulty().individualGrowth(enabled);
        if (earnedXp < 0 || earnedXp > 1_000 || !owns(state, lease, id)) return false;
        var prior = individuals.get(id); var plan = state.objectives().current(id).orElse(null);
        if (prior == null || plan == null || !plan.terminal() || plan.sequence() <= prior.objectiveSequence()) return false;
        boolean victory = enabled && plan.goal() == EliteObjectives.Goal.PURSUE_INTRUDER
                && plan.status() == EliteObjectives.Status.COMPLETED && earnedXp > 0;
        var progress = victory ? prior.progress().award(earnedXp, 1_000) : prior.progress();
        long victories = victory && prior.victories() < Long.MAX_VALUE ? prior.victories() + 1 : prior.victories();
        individuals.put(id, new Individual(id, prior.home(), prior.exceptional(), progress, prior.observedDay(),
                plan.sequence(), prior.practices(), victories));
        return true;
    }

    /**
     * At most two existing individuals per visited colony can practice. A real
     * surplus supply is paid; active bodies, wounds, starvation and conquest
     * prevent practice. The ecology's persisted day cursor provides the work
     * budget and replay boundary. No absent wall-clock time enters this method.
     */
    void visit(MonsterSocietyState state, Region home, long day, boolean enabled) {
        enabled = state.difficulty().individualGrowth(enabled);
        var colony = state.colony(home).orElseThrow();
        if (day != colony.lastDay()) throw new IllegalArgumentException("Training must use the committed ecological day");
        var survivors = state.knownIndividuals(home);
        var active = state.presence(home).orElse(null);
        // Ordinary dead identities have no remaining gameplay owner. Exceptional
        // history already has its own finite generation bound and retains legends.
        individuals.values().removeIf(p -> {
            boolean removed = p.home().equals(home) && !p.exceptional()
                    && survivors.stream().noneMatch(v -> v.individualId().equals(p.id()));
            if (removed) essence.retire(p.id());
            return removed;
        });
        for (var vitals : survivors) {
            var prior = individuals.get(vitals.individualId());
            if (prior == null) {
                if (enabled) individuals.put(vitals.individualId(), new Individual(vitals.individualId(), home,
                        vitals.role() == MonsterPresences.Role.EXCEPTIONAL, EvolutionProgress.fromNative(1, 0),
                        day, settledSequence(state, vitals.individualId()), 0, 0));
                continue;
            }
            if (day <= prior.observedDay()) continue;
            colony = state.colony(home).orElseThrow();
            boolean present = active != null && (active.role() == MonsterPresences.Role.EXCEPTIONAL) == prior.exceptional();
            boolean paid = enabled && !present && !colony.extinct() && vitals.healthFraction() >= .85F
                    && !state.campaigns().ruined(home) && !state.occupied(home)
                    && colony.stock() >= colony.population() * 2 + 2 && prior.practices() < Long.MAX_VALUE;
            var next = new Individual(prior.id(), home, prior.exceptional(),
                    paid ? prior.progress().award(PRACTICE_XP, 1_000) : prior.progress(), day,
                    Math.max(prior.objectiveSequence(), settledSequence(state, prior.id())),
                    prior.practices() + (paid ? 1 : 0), prior.victories());
            if (paid) state.adjustExpeditionRoster(home, 0, -1);
            next = essence.visit(state, vitals, next, day, enabled);
            individuals.put(prior.id(), next);
        }
    }

    /** Retire precisely the old ordinary identity; no successor inherits its XP. */
    void retire(UUID id) {
        var old = individuals.get(id);
        if (old != null && !old.exceptional()) { individuals.remove(id); essence.retire(id); }
    }

    /** Both output and durability grow from earned level; native attributes stay finite. */
    public static double strengthLog2(EvolutionProgress progress) {
        BigInteger level = progress.level();
        int shift = Math.max(0, level.bitLength() - 53);
        return .5 * (shift + Math.log(level.shiftRight(shift).doubleValue()) / Math.log(2));
    }

    void write(DataOutputStream out) throws IOException {
        out.writeInt(individuals.size());
        for (var value : individuals.values()) {
            out.writeLong(value.id().getMostSignificantBits()); out.writeLong(value.id().getLeastSignificantBits());
            out.writeInt(value.home().x()); out.writeInt(value.home().z()); out.writeBoolean(value.exceptional());
            decimal(out, value.progress().level()); decimal(out, value.progress().xp());
            out.writeInt(value.progress().fractionalXp()); out.writeLong(value.observedDay());
            out.writeLong(value.objectiveSequence()); out.writeLong(value.practices()); out.writeLong(value.victories());
        }
    }
    void read(DataInputStream in, MonsterSocietyState state) throws IOException {
        int size = in.readInt();
        if (size < 0 || size > MAX_COLONIES * (MAX_ELITE_GENERATIONS + 1))
            throw new IllegalArgumentException("Invalid monster progression population");
        for (int n = 0; n < size; n++) {
            UUID id = new UUID(in.readLong(), in.readLong()); var home = new Region(in.readInt(), in.readInt());
            int marker = in.readUnsignedByte(); if (marker > 1) throw new IllegalArgumentException("Invalid monster identity type");
            var progress = new EvolutionProgress(decimal(in), decimal(in), in.readInt());
            var value = new Individual(id, home, marker == 1, progress, in.readLong(), in.readLong(), in.readLong(), in.readLong());
            var colony = state.colony(home).orElseThrow(() -> new IllegalArgumentException("Missing monster progression home"));
            boolean known = value.exceptional() ? state.eliteHistory(home).stream().anyMatch(e -> e.id().equals(id))
                    : state.knownIndividuals(home).stream().anyMatch(v -> v.individualId().equals(id) && v.role() != MonsterPresences.Role.EXCEPTIONAL);
            if (!known || value.observedDay() < colony.founded() || value.observedDay() > colony.lastDay()
                    || value.objectiveSequence() > settledSequence(state, id)
                    || value.practices() > value.observedDay() - colony.founded()
                    || value.victories() > value.objectiveSequence() || individuals.putIfAbsent(id, value) != null)
                throw new IllegalArgumentException("Foreign or inconsistent monster progression receipt");
        }
    }
    private static void decimal(DataOutputStream out, BigInteger value) throws IOException {
        String text = value.toString();
        if (text.length() > MAX_DECIMAL_DIGITS) throw new IllegalStateException("Monster progression checkpoint needs a larger numeric codec");
        out.writeUTF(text);
    }
    private static BigInteger decimal(DataInputStream in) throws IOException {
        String text = in.readUTF();
        if (text.isEmpty() || text.length() > MAX_DECIMAL_DIGITS || !text.matches("0|[1-9][0-9]*"))
            throw new IllegalArgumentException("Invalid monster progression number");
        return new BigInteger(text);
    }
}

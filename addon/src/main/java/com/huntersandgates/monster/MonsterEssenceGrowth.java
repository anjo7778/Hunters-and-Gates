package com.huntersandgates.monster;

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
 * Optional, separately paid use of the original ecology's finite ESSENCE.
 * The resulting XP lives only in MonsterEvolution. These bounded receipts
 * record consumption, never a second mana capacity or spendable XP balance.
 */
public final class MonsterEssenceGrowth {
    public static final String PROFILE = "essence_v1";
    public static final int ESSENCE_COST = 2;
    public static final long RAW_XP = 15;
    private static final long MAX_SESSIONS = Long.MAX_VALUE / RAW_XP;

    /** This authored profile is fixed; changed prices/rewards require a new reviewed profile. */
    public record Policy(long revision, boolean enabled, long adoptedAfterDay, long selectedAfterDay) {
        private static final Policy ABSENT = new Policy(0, false, -1, -1);
        public Policy {
            if (revision == 0 ? enabled || adoptedAfterDay != -1 || selectedAfterDay != -1
                    : revision < 0 || adoptedAfterDay < 0 || selectedAfterDay < adoptedAfterDay
                        || enabled != ((revision & 1L) == 1L))
                throw new IllegalArgumentException("Invalid essence growth policy");
        }
        public static Policy absent() { return ABSENT; }
        public boolean adopted() { return revision > 0; }
        Policy select(boolean next, long day) {
            if (day < 0 || day < selectedAfterDay) throw new IllegalArgumentException("Invalid essence policy day");
            if (enabled == next) return this;
            if (revision == Long.MAX_VALUE) throw new IllegalArgumentException("Essence policy revision capacity reached");
            return new Policy(revision + 1, next, adopted() ? adoptedAfterDay : day, day);
        }
    }

    /** Present only after the first actual paid day for this exact original individual. */
    public record Receipt(UUID id, Region home, long firstPaidDay, long observedDay, long sessions, long essenceSpent) {
        public Receipt {
            Objects.requireNonNull(id); Objects.requireNonNull(home);
            if (firstPaidDay < 1 || observedDay < firstPaidDay || sessions < 1 || sessions > MAX_SESSIONS
                    || sessions - 1 > observedDay - firstPaidDay || essenceSpent != sessions * ESSENCE_COST)
                throw new IllegalArgumentException("Invalid essence consumption receipt");
        }
        public long earnedRawXp() { return sessions * RAW_XP; }
    }

    private Policy policy = Policy.absent();
    private final NavigableMap<UUID, Receipt> receipts = new TreeMap<>();
    public Policy policy() { return policy; }
    public Optional<Receipt> receipt(UUID id) { return Optional.ofNullable(receipts.get(id)); }
    public int size() { return receipts.size(); }

    boolean select(boolean enabled, long day) {
        var next = policy.select(enabled, day); if (next.equals(policy)) return false;
        policy = next; return true;
    }
    private static boolean essenceSpecies(Colony colony) {
        return (colony.species() == Species.UNDEAD || colony.species() == Species.DEMON)
                && resource(colony.species()) == Resource.ESSENCE;
    }
    private static boolean supported(MonsterSocietyState state, Colony colony) {
        return essenceSpecies(colony) && state.habitat(colony.region()) == Habitat.BLIGHTED;
    }

    /** Invoked only inside the original persisted per-colony visit, after feeding, healing and practice. */
    MonsterEvolution.Individual visit(MonsterSocietyState state, MonsterPresences.Vitals vitals,
                                      MonsterEvolution.Individual current, long day, boolean growthEnabled) {
        if (!policy.adopted()) return current;
        var colony = state.colony(current.home()).orElseThrow();
        if (day != colony.lastDay() || current.observedDay() != day
                || !vitals.home().equals(current.home()) || !vitals.individualId().equals(current.id()))
            throw new IllegalArgumentException("Essence growth needs the exact committed native individual and day");
        var old = receipts.get(current.id());
        if (old != null && day <= old.observedDay()) return current;
        var active = state.presence(current.home()).orElse(null);
        boolean projected = active != null && (active.role() == MonsterPresences.Role.EXCEPTIONAL) == current.exceptional();
        boolean paid = policy.enabled() && day > policy.selectedAfterDay()
                && state.difficulty().individualGrowth(growthEnabled) && supported(state, colony)
                && !projected && vitals.healthFraction() == 1F && !colony.extinct()
                && !state.campaigns().ruined(current.home()) && !state.occupied(current.home())
                && colony.stock() >= colony.population() * 2 + ESSENCE_COST
                && (old == null || old.sessions() < MAX_SESSIONS);
        if (!paid) {
            // Never-adopted individuals retain absence. Existing receipts consume disabled,
            // wounded, occupied or resource-starved days without banking future work.
            if (old != null) receipts.put(current.id(), new Receipt(old.id(), old.home(), old.firstPaidDay(), day,
                    old.sessions(), old.essenceSpent()));
            return current;
        }
        var next = new MonsterEvolution.Individual(current.id(), current.home(), current.exceptional(),
                current.progress().award(RAW_XP, 1_000), day, current.objectiveSequence(), current.practices(), current.victories());
        var receipt = new Receipt(current.id(), current.home(), old == null ? day : old.firstPaidDay(), day,
                old == null ? 1 : old.sessions() + 1, old == null ? ESSENCE_COST : old.essenceSpent() + ESSENCE_COST);
        // Compute and validate both transitions before the original finite stock is debited.
        state.adjustExpeditionRoster(current.home(), 0, -ESSENCE_COST);
        receipts.put(current.id(), receipt); return next;
    }
    void retire(UUID id) { receipts.remove(id); }

    void write(DataOutputStream out) throws IOException {
        if (!policy.adopted()) throw new IllegalStateException("Absent essence growth has no added save section");
        out.writeUTF(PROFILE); out.writeLong(policy.revision()); out.writeBoolean(policy.enabled());
        out.writeLong(policy.adoptedAfterDay()); out.writeLong(policy.selectedAfterDay());
        out.writeInt(receipts.size());
        for (var r : receipts.values()) {
            out.writeLong(r.id().getMostSignificantBits()); out.writeLong(r.id().getLeastSignificantBits());
            out.writeInt(r.home().x()); out.writeInt(r.home().z()); out.writeLong(r.firstPaidDay());
            out.writeLong(r.observedDay()); out.writeLong(r.sessions()); out.writeLong(r.essenceSpent());
        }
    }
    void read(DataInputStream in, MonsterSocietyState state) throws IOException {
        if (!PROFILE.equals(in.readUTF())) throw new IllegalArgumentException("Unknown essence growth profile");
        long revision = in.readLong(); int enabled = in.readUnsignedByte();
        if (enabled > 1) throw new IllegalArgumentException("Invalid essence enable marker");
        policy = new Policy(revision, enabled == 1, in.readLong(), in.readLong());
        if (!policy.adopted() || policy.selectedAfterDay() > state.completedDay())
            throw new IllegalArgumentException("Essence policy is outside its complete native day");
        int count = in.readInt();
        if (count < 0 || count > MAX_COLONIES * (MAX_ELITE_GENERATIONS + 1))
            throw new IllegalArgumentException("Invalid essence receipt population");
        for (int i = 0; i < count; i++) {
            var id = new UUID(in.readLong(), in.readLong()); var home = new Region(in.readInt(), in.readInt());
            var r = new Receipt(id, home, in.readLong(), in.readLong(), in.readLong(), in.readLong());
            var individual = state.evolution().individual(id).orElseThrow(() -> new IllegalArgumentException("Foreign essence individual"));
            var colony = state.colony(home).orElseThrow(() -> new IllegalArgumentException("Missing essence home"));
            // A later original habitat survey may stop future work; it cannot
            // invalidate already paid history for this same immutable species.
            if (!home.equals(individual.home()) || !essenceSpecies(colony)
                    || r.firstPaidDay() <= policy.adoptedAfterDay() || r.firstPaidDay() <= colony.founded()
                    || r.observedDay() != individual.observedDay()
                    || com.huntersandgates.society.EvolutionProgress.cumulativeCost(individual.progress().level())
                        .add(individual.progress().xp()).compareTo(MonsterEvolution.earnedPracticeXp(individual)
                            .add(BigInteger.valueOf(r.earnedRawXp()))) < 0
                    || receipts.putIfAbsent(id, r) != null)
                throw new IllegalArgumentException("Foreign or inconsistent essence receipt");
        }
    }
}

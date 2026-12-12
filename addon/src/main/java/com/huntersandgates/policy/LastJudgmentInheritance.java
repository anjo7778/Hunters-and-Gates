package com.huntersandgates.policy;

import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * Bounded encounter-origin history in the original Authority owner. Decoding this
 * record is not a native certificate factory or permission to publish an award.
 * Only the private encounter writer may advance it after its original paid
 * death and durable return observations. Fragment lineage is intentionally absent.
 */
public final class LastJudgmentInheritance {
    public static final int SCHEMA = 1;
    public static final int BASELINE_VERSION = 1;
    public static final String ORIGIN = "LAST_JUDGMENT";
    public static final String DIMENSION = "huntersgates:sans_judgment_dungeon";
    public enum State { RESERVED, ARMED, DEFEATED, RETURNED, FAILED_RETURN_PENDING, FAILED_RETURNED }

    /** A readout only. There is no public constructor, setter or evidence submission API. */
    public static final class PaidDeath {
        private final UUID actor, target, session, cast, paidEvent, deathEvent;
        private final int mana;
        private final double damage;
        private final long paidAt, diedAt, confirmedAt;
        private PaidDeath(UUID actor, UUID target, UUID session, UUID cast, UUID paidEvent, UUID deathEvent,
                          int mana, double damage, long paidAt, long diedAt, long confirmedAt) {
            this.actor = identity(actor); this.target = identity(target); this.session = identity(session);
            this.cast = identity(cast); this.paidEvent = identity(paidEvent); this.deathEvent = identity(deathEvent);
            if (mana <= 0 || !Double.isFinite(damage) || damage <= 0 || paidAt < 0 || diedAt < paidAt || confirmedAt <= diedAt)
                throw invalid("Unpaid or unconfirmed Last Judgment death");
            this.mana = mana; this.damage = damage; this.paidAt = paidAt; this.diedAt = diedAt; this.confirmedAt = confirmedAt;
        }
        public UUID actor() { return actor; } public UUID target() { return target; }
        public UUID session() { return session; } public UUID cast() { return cast; }
        public UUID paidEvent() { return paidEvent; } public UUID deathEvent() { return deathEvent; }
        public int mana() { return mana; } public double damage() { return damage; }
        public long paidAt() { return paidAt; } public long diedAt() { return diedAt; }
        public long confirmedAt() { return confirmedAt; }
    }

    public static final class Return {
        private final UUID actor, attempt, receipt;
        private final long at, revision;
        private Return(UUID actor, UUID attempt, UUID receipt, long at, long revision) {
            this.actor = identity(actor); this.attempt = identity(attempt); this.receipt = identity(receipt);
            if (at < 0 || revision <= 0) throw invalid("Invalid original return checkpoint");
            this.at = at; this.revision = revision;
        }
        public UUID actor() { return actor; } public UUID attempt() { return attempt; }
        public UUID receipt() { return receipt; } public long at() { return at; }
        public long revision() { return revision; }
    }

    private final UUID owner, attempt, boss, session;
    private final long admittedAt, reservedRevision;
    private final double homeX, homeY, homeZ;
    private final float homeYaw, homePitch;
    private final State state;
    private final PaidDeath death;
    private final Return returned;

    private LastJudgmentInheritance(UUID owner, UUID attempt, UUID boss, UUID session, long admittedAt,
                                    long reservedRevision, double homeX, double homeY, double homeZ,
                                    float homeYaw, float homePitch, State state, PaidDeath death, Return returned) {
        this.owner = identity(owner); this.attempt = identity(attempt); this.boss = identity(boss); this.session = identity(session);
        if (admittedAt < 0 || reservedRevision <= 0 || !Double.isFinite(homeX) || !Double.isFinite(homeY)
                || !Double.isFinite(homeZ) || Math.abs(homeX) > 29_999_000 || Math.abs(homeZ) > 29_999_000
                || Math.abs(homeY) > 30_000_000 || !Float.isFinite(homeYaw) || !Float.isFinite(homePitch))
            throw invalid("Invalid original Last Judgment reservation");
        this.admittedAt = admittedAt; this.reservedRevision = reservedRevision;
        this.homeX = homeX; this.homeY = homeY; this.homeZ = homeZ; this.homeYaw = homeYaw; this.homePitch = homePitch;
        this.state = Objects.requireNonNull(state); this.death = death; this.returned = returned;
        if ((state == State.DEFEATED || state == State.RETURNED) != (death != null)
                || (state == State.RETURNED || state == State.FAILED_RETURNED) != (returned != null))
            throw invalid("Incomplete Last Judgment terminal history");
        if (death != null && (!owner.equals(death.actor) || !boss.equals(death.target) || !session.equals(death.session)
                || death.paidAt < admittedAt)) throw invalid("Foreign Last Judgment paid death");
        if (returned != null && (!owner.equals(returned.actor) || !attempt.equals(returned.attempt)
                || returned.at < (death == null ? admittedAt : death.confirmedAt) || returned.revision <= reservedRevision))
            throw invalid("Foreign or premature Last Judgment return");
        var identities = new HashSet<UUID>();
        for (var id : new UUID[] { owner, attempt, boss, session }) if (!identities.add(id)) throw invalid("Reused encounter identity");
        if (death != null) for (var id : new UUID[] { death.cast, death.paidEvent, death.deathEvent })
            if (!identities.add(id)) throw invalid("Replayed paid death identity");
        if (returned != null && !identities.add(returned.receipt)) throw invalid("Replayed return receipt");
    }

    public UUID owner() { return owner; } public UUID attempt() { return attempt; }
    public UUID boss() { return boss; } public UUID session() { return session; }
    public long admittedAt() { return admittedAt; } public long reservedRevision() { return reservedRevision; }
    public State state() { return state; }
    public double homeX() { return homeX; } public double homeY() { return homeY; } public double homeZ() { return homeZ; }
    public float homeYaw() { return homeYaw; } public float homePitch() { return homePitch; }
    public Optional<PaidDeath> death() { return Optional.ofNullable(death); }
    public Optional<Return> returned() { return Optional.ofNullable(returned); }
    public boolean returnPending() { return state == State.RESERVED || state == State.ARMED || state == State.DEFEATED || state == State.FAILED_RETURN_PENDING; }
    /** Structural historical state, never a standalone gameplay entitlement. */
    public boolean returnedVictory() { return state == State.RETURNED; }

    Set<UUID> originalEvents() {
        // A native cast session is context, not a spent event: an admission
        // aborted before travel may retry without resetting unrelated sources.
        var events = new HashSet<UUID>(); events.add(attempt); events.add(boss);
        if (death != null) { events.add(death.cast); events.add(death.paidEvent); events.add(death.deathEvent); }
        if (returned != null) events.add(returned.receipt);
        return Set.copyOf(events);
    }

    /** No DTO writer: this capability is privately created by the original
     * current native encounter and is rechecked by the saved owner before use. */
    static LastJudgmentInheritance advance(com.huntersandgates.families.sans.ranged.RangedLastJudgmentTrial.NativeChange change,
                                          LastJudgmentInheritance previous, long revision) {
        if (change == null) throw invalid("Original native encounter change required");
        if (change.operation() == com.huntersandgates.families.sans.ranged.RangedLastJudgmentTrial.Change.RESERVE) {
            if (previous != null) throw invalid("Encounter reservation already exists");
            return new LastJudgmentInheritance(change.owner(), change.attempt(), change.boss(), change.session(), change.now(), revision,
                    change.homeX(), change.homeY(), change.homeZ(), change.homeYaw(), change.homePitch(), State.RESERVED, null, null);
        }
        if (previous == null || !previous.owner.equals(change.owner()) || !previous.attempt.equals(change.attempt())
                || !previous.boss.equals(change.boss()) || !previous.returnPending()) throw invalid("Foreign native encounter change");
        UUID session = previous.session; State next; PaidDeath death = previous.death; Return returned = null;
        switch (change.operation()) {
            case ARM -> {
                if (previous.state != State.RESERVED) throw invalid("Only original reserved custody can arm the boss");
                session = change.session(); next = State.ARMED;
            }
            case DEFEAT -> {
                if (previous.state != State.ARMED) throw invalid("No armed original encounter");
                var paid = change.paidDamage();
                if (paid == null) throw invalid("Original paid damage observation required");
                death = new PaidDeath(change.owner(), change.boss(), session, paid.nativeInvocation(), paid.event(), change.deathEvent(),
                        paid.entryManaPaid(), paid.actualHealthAndAbsorptionLost(), change.paidAt(), change.diedAt(), change.now());
                next = State.DEFEATED;
            }
            case FAIL -> {
                if (previous.state != State.RESERVED && previous.state != State.ARMED) throw invalid("Terminal native encounter cannot be failed again");
                next = State.FAILED_RETURN_PENDING;
            }
            case RETURN -> {
                if (previous.state != State.DEFEATED && previous.state != State.FAILED_RETURN_PENDING)
                    throw invalid("Original terminal encounter must precede return");
                returned = new Return(change.owner(), change.attempt(), change.returnReceipt(), change.now(), revision);
                next = previous.state == State.DEFEATED ? State.RETURNED : State.FAILED_RETURNED;
            }
            default -> throw invalid("Unknown native encounter change");
        }
        return new LastJudgmentInheritance(previous.owner, previous.attempt, previous.boss, session, previous.admittedAt,
                previous.reservedRevision, previous.homeX, previous.homeY, previous.homeZ, previous.homeYaw, previous.homePitch, next, death, returned);
    }

    static LastJudgmentInheritance read(CompoundTag tag) {
        keys(tag, Set.of("schema", "origin", "baseline", "dimension", "owner", "attempt", "boss", "session",
                "admitted_at", "reserved_revision", "home", "state"), Set.of("death", "returned"));
        if (integer(tag, "schema") != SCHEMA || integer(tag, "baseline") != BASELINE_VERSION
                || !ORIGIN.equals(string(tag, "origin")) || !DIMENSION.equals(string(tag, "dimension")))
            throw invalid("Unknown Last Judgment inheritance origin or baseline");
        var home = compound(tag, "home"); keys(home, Set.of("dimension", "x", "y", "z", "yaw", "pitch"), Set.of());
        if (!"minecraft:overworld".equals(string(home, "dimension"))) throw invalid("Original Overworld return required");
        PaidDeath death = null;
        if (tag.contains("death")) {
            var d = compound(tag, "death");
            keys(d, Set.of("actor", "target", "session", "cast", "paid_event", "death_event", "mana", "damage", "paid_at", "died_at", "confirmed_at"), Set.of());
            death = new PaidDeath(uuid(d, "actor"), uuid(d, "target"), uuid(d, "session"), uuid(d, "cast"),
                    uuid(d, "paid_event"), uuid(d, "death_event"), integer(d, "mana"), decimal(d, "damage"),
                    number(d, "paid_at"), number(d, "died_at"), number(d, "confirmed_at"));
        }
        Return returned = null;
        if (tag.contains("returned")) {
            var r = compound(tag, "returned"); keys(r, Set.of("actor", "attempt", "receipt", "at", "revision"), Set.of());
            returned = new Return(uuid(r, "actor"), uuid(r, "attempt"), uuid(r, "receipt"), number(r, "at"), number(r, "revision"));
        }
        return new LastJudgmentInheritance(uuid(tag, "owner"), uuid(tag, "attempt"), uuid(tag, "boss"), uuid(tag, "session"),
                number(tag, "admitted_at"), number(tag, "reserved_revision"), decimal(home, "x"), decimal(home, "y"), decimal(home, "z"),
                floating(home, "yaw"), floating(home, "pitch"), State.valueOf(string(tag, "state")), death, returned);
    }

    CompoundTag write() {
        var tag = new CompoundTag(); tag.putInt("schema", SCHEMA); tag.putString("origin", ORIGIN);
        tag.putInt("baseline", BASELINE_VERSION); tag.putString("dimension", DIMENSION);
        tag.putUUID("owner", owner); tag.putUUID("attempt", attempt); tag.putUUID("boss", boss); tag.putUUID("session", session);
        tag.putLong("admitted_at", admittedAt); tag.putLong("reserved_revision", reservedRevision); tag.putString("state", state.name());
        var home = new CompoundTag(); home.putString("dimension", "minecraft:overworld");
        home.putDouble("x", homeX); home.putDouble("y", homeY); home.putDouble("z", homeZ); home.putFloat("yaw", homeYaw); home.putFloat("pitch", homePitch);
        tag.put("home", home);
        if (death != null) {
            var d = new CompoundTag(); d.putUUID("actor", death.actor); d.putUUID("target", death.target); d.putUUID("session", death.session);
            d.putUUID("cast", death.cast); d.putUUID("paid_event", death.paidEvent); d.putUUID("death_event", death.deathEvent);
            d.putInt("mana", death.mana); d.putDouble("damage", death.damage); d.putLong("paid_at", death.paidAt);
            d.putLong("died_at", death.diedAt); d.putLong("confirmed_at", death.confirmedAt); tag.put("death", d);
        }
        if (returned != null) {
            var r = new CompoundTag(); r.putUUID("actor", returned.actor); r.putUUID("attempt", returned.attempt);
            r.putUUID("receipt", returned.receipt); r.putLong("at", returned.at); r.putLong("revision", returned.revision); tag.put("returned", r);
        }
        return tag;
    }

    private static UUID identity(UUID id) { AuthorityLedger.identity(id); return id; }
    private static UUID uuid(CompoundTag t, String key) { if (!t.hasUUID(key)) throw invalid("Invalid Last Judgment identity"); return identity(t.getUUID(key)); }
    private static long number(CompoundTag t, String key) { require(t, key, Tag.TAG_LONG); return t.getLong(key); }
    private static int integer(CompoundTag t, String key) { require(t, key, Tag.TAG_INT); return t.getInt(key); }
    private static double decimal(CompoundTag t, String key) { require(t, key, Tag.TAG_DOUBLE); return t.getDouble(key); }
    private static float floating(CompoundTag t, String key) { require(t, key, Tag.TAG_FLOAT); return t.getFloat(key); }
    private static String string(CompoundTag t, String key) { require(t, key, Tag.TAG_STRING); var s = t.getString(key); if (s.length() > 128) throw invalid("Oversized Last Judgment field"); return s; }
    private static CompoundTag compound(CompoundTag t, String key) { require(t, key, Tag.TAG_COMPOUND); return t.getCompound(key); }
    private static void require(CompoundTag t, String key, int type) { if (t == null || !t.contains(key, type)) throw invalid("Wrong Last Judgment field type"); }
    private static void keys(CompoundTag t, Set<String> required, Set<String> optional) {
        if (t == null || !t.getAllKeys().containsAll(required) || t.getAllKeys().stream().anyMatch(k -> !required.contains(k) && !optional.contains(k)))
            throw invalid("Unknown or missing Last Judgment field");
    }
    private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }
}

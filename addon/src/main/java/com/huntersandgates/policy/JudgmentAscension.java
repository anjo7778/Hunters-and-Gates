package com.huntersandgates.policy;

import com.huntersandgates.families.sans.ranged.RangedAscensionTrials;
import com.huntersandgates.families.sans.ranged.RangedLegacyRoutes;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Descendant encounter history in the original Authority owner. These readouts
 * are not certificates or submissions: only the private current native trial
 * may advance them. Old fragment stages and old trial flags remain separate. */
public final class JudgmentAscension {
    public static final int SCHEMA = 1, RULES = 1, MAX_ROOMS = 3, MAX_ROSTER = 8;
    public static final String DIMENSION = LastJudgmentInheritance.DIMENSION;
    public enum Kind {
        BEYOND_SOVEREIGN, DIVINE;
        public int rooms() { return this == BEYOND_SOVEREIGN ? 3 : 1; }
        public int rosterSize(int room) {
            if (room < 0 || room >= rooms()) throw invalid("Unknown ascension room");
            return this == DIVINE ? 1 : switch (room) { case 0 -> 8; case 1 -> 3; default -> 1; };
        }
    }
    public enum State { RESERVED, ARMED, QUALIFIED, RETURNED, FAILED_RETURN_PENDING, FAILED_RETURNED }
    public enum Mechanic { GASTER, BONES, JUDGMENT }

    public record Paid(UUID event, UUID source, UUID cast, String ability, UUID target, int mana, double damage, long at) {
        public Paid {
            distinct(event, source, cast, target); id(ability);
            if (mana <= 0 || !Double.isFinite(damage) || damage <= 0 || at < 0 || !paidRoute(ability))
                throw invalid("No original positive paid ascension outcome");
        }
    }
    public record Control(UUID event, UUID source, UUID cast, UUID target, int mana,
                          long appliedAt, long movedAt, double distance) {
        public Control {
            distinct(event, source, cast, target);
            if (mana <= 0 || appliedAt < 0 || movedAt <= appliedAt || !Double.isFinite(distance) || distance <= 0)
                throw invalid("No original paid useful gravity motion");
        }
    }
    public record Evasion(UUID event, UUID hazard, UUID attacker, UUID movementSource, UUID movementCast,
                          int movementMana, int attackMana, long movedAt, long attackedAt, long verifiedAt, double distance) {
        public Evasion {
            distinct(event, hazard, attacker, movementSource, movementCast);
            if (movementMana <= 0 || attackMana <= 0 || movedAt < 0 || attackedAt < movedAt || verifiedAt <= attackedAt
                    || !Double.isFinite(distance) || distance <= 0)
                throw invalid("No resolved original paid threat and useful evasion");
        }
    }
    public record Defeat(UUID body, Paid fatal, UUID deathEvent, long diedAt, long confirmedAt) {
        public Defeat {
            identity(body); identity(deathEvent); Objects.requireNonNull(fatal);
            if (!body.equals(fatal.target()) || deathEvent.equals(body) || deathEvent.equals(fatal.event())
                    || deathEvent.equals(fatal.cast()) || deathEvent.equals(fatal.source())
                    || diedAt != fatal.at() || confirmedAt <= diedAt)
                throw invalid("No same-body original paid fatal and later native death confirmation");
        }
    }
    public record RoomVictory(int room, List<UUID> roster, Map<Mechanic, Paid> useful, Control control,
                              Evasion evasion, List<Defeat> defeated, long at) {
        public RoomVictory {
            if (room < 0 || room >= MAX_ROOMS || at < 0 || useful == null || useful.size() > Mechanic.values().length)
                throw invalid("Invalid bounded ascension room");
            roster = bodies(roster); useful = Map.copyOf(useful); defeated = List.copyOf(defeated);
            if (roster.isEmpty() || defeated.size() != roster.size()) throw invalid("Every original room body must be defeated");
            var originals = new HashSet<UUID>(roster); var deaths = new HashSet<UUID>();
            var paid = new HashMap<UUID, Paid>(); var evidence = new HashSet<UUID>();
            for (var entry : useful.entrySet()) {
                var outcome = Objects.requireNonNull(entry.getValue());
                if (!matches(entry.getKey(), outcome.ability()) || !originals.contains(outcome.target()) || outcome.at() > at)
                    throw invalid("Foreign or ineffective required ascension mechanic");
                if (!evidence.add(outcome.event())) throw invalid("One outcome cannot satisfy two different mechanics");
                paid.put(outcome.event(), outcome);
            }
            for (var defeat : defeated) {
                if (defeat == null || !originals.contains(defeat.body()) || !deaths.add(defeat.body()) || defeat.confirmedAt() > at)
                    throw invalid("Missing, repeated or premature original roster death");
                var same = paid.putIfAbsent(defeat.fatal().event(), defeat.fatal());
                if (same != null && !same.equals(defeat.fatal())) throw invalid("Changed useful/fatal paid correspondence");
                if (same == null && !evidence.add(defeat.fatal().event()) || !evidence.add(defeat.deathEvent()))
                    throw invalid("Repeated original room death evidence");
            }
            if (control != null && (!originals.contains(control.target()) || control.movedAt() > at || !evidence.add(control.event())))
                throw invalid("Foreign or premature room control");
            if (evasion != null && (!originals.contains(evasion.attacker()) || evasion.verifiedAt() > at
                    || !evidence.add(evasion.event()) || !evidence.add(evasion.hazard())))
                throw invalid("Foreign or repeated original room threat");
            if (evidence.stream().anyMatch(originals::contains)) throw invalid("Body identity reused as room evidence");
            var context = new HashSet<UUID>();
            for (var outcome : paid.values()) { context.add(outcome.source()); context.add(outcome.cast()); }
            if (control != null) { context.add(control.source()); context.add(control.cast()); }
            if (evasion != null) { context.add(evasion.movementSource()); context.add(evasion.movementCast()); }
            if (context.stream().anyMatch(id -> evidence.contains(id) || originals.contains(id)))
                throw invalid("Native source context reused as room evidence");
        }
        public long firstAt() {
            long first = defeated.stream().mapToLong(d -> d.fatal().at()).min().orElseThrow();
            for (var paid : useful.values()) first = Math.min(first, paid.at());
            if (control != null) first = Math.min(first, control.appliedAt());
            if (evasion != null) first = Math.min(first, evasion.movedAt());
            return first;
        }
    }
    public record Return(UUID actor, UUID attempt, UUID receipt, long at, long revision) {
        public Return { distinct(actor, attempt, receipt); if (at < 0 || revision <= 0) throw invalid("Invalid native ascension return"); }
    }

    private final UUID owner, attempt, session, completionIdentity, completionReceipt, beyondAttempt, beyondReturn;
    private final Kind kind;
    private final long admittedAt, reservedRevision, updatedAt, revision, armedAt;
    private final double homeX, homeY, homeZ;
    private final float homeYaw, homePitch;
    private final State state;
    private final List<UUID> roster;
    private final List<RoomVictory> rooms;
    private final Return returned;

    private JudgmentAscension(UUID owner, UUID attempt, UUID session, Kind kind, UUID completionIdentity, UUID completionReceipt,
                              UUID beyondAttempt, UUID beyondReturn, long admittedAt, long reservedRevision, long updatedAt,
                              long revision, double homeX, double homeY, double homeZ, float homeYaw, float homePitch,
                              State state, long armedAt, List<UUID> roster, List<RoomVictory> rooms, Return returned) {
        distinct(owner, attempt, session, completionIdentity, completionReceipt);
        this.owner = owner; this.attempt = attempt; this.session = session; this.kind = Objects.requireNonNull(kind);
        this.completionIdentity = completionIdentity; this.completionReceipt = completionReceipt;
        this.beyondAttempt = beyondAttempt; this.beyondReturn = beyondReturn;
        if (kind == Kind.DIVINE) distinct(owner, attempt, session, completionIdentity, completionReceipt, beyondAttempt, beyondReturn);
        else if (beyondAttempt != null || beyondReturn != null) throw invalid("Beyond has no preceding Beyond award");
        if (admittedAt < 0 || updatedAt < admittedAt || reservedRevision <= 0 || revision < reservedRevision
                || !Double.isFinite(homeX) || !Double.isFinite(homeY) || !Double.isFinite(homeZ)
                || Math.abs(homeX) > 29_999_000 || Math.abs(homeZ) > 29_999_000 || Math.abs(homeY) > 30_000_000
                || !Float.isFinite(homeYaw) || !Float.isFinite(homePitch)) throw invalid("Invalid original ascension custody");
        this.admittedAt = admittedAt; this.reservedRevision = reservedRevision; this.updatedAt = updatedAt; this.revision = revision;
        this.homeX = homeX; this.homeY = homeY; this.homeZ = homeZ; this.homeYaw = homeYaw; this.homePitch = homePitch;
        this.state = Objects.requireNonNull(state); this.armedAt = armedAt; this.roster = bodies(roster);
        this.rooms = List.copyOf(rooms); this.returned = returned;
        if (this.rooms.size() > kind.rooms() || (state == State.RETURNED || state == State.FAILED_RETURNED) != (returned != null))
            throw invalid("Invalid ascension terminal history");
        boolean qualified = state == State.QUALIFIED || state == State.RETURNED;
        if (qualified != (this.rooms.size() == kind.rooms())) throw invalid("Qualification requires every original room");
        long previousAt = admittedAt;
        var events = new HashSet<UUID>(); events.add(attempt);
        for (int index = 0; index < this.rooms.size(); index++) {
            var room = this.rooms.get(index);
            validateRoom(kind, index, room);
            if (room.firstAt() < previousAt || room.at() > updatedAt) throw invalid("Premature or unordered room evidence");
            addRoomEvents(events, room); previousAt = room.at();
        }
        if (state == State.RESERVED || qualified) {
            if (!this.roster.isEmpty() || armedAt != -1 || state != State.RETURNED && updatedAt != previousAt)
                throw invalid("Only the next original room may be prepared");
        } else if (!this.roster.isEmpty()) {
            if (this.roster.size() != kind.rosterSize(this.rooms.size()) || armedAt < previousAt || armedAt > updatedAt)
                throw invalid("Invalid current original room reservation");
            for (var body : this.roster) add(events, body);
        } else if (state == State.ARMED || armedAt != -1) throw invalid("Armed encounter has no original room roster");
        if (state == State.ARMED && armedAt != updatedAt) throw invalid("Original ARM time is inconsistent");
        if ((state != State.RESERVED || !this.rooms.isEmpty()) && revision <= reservedRevision)
            throw invalid("Unadvanced ascension state");
        if (returned != null) {
            if (!owner.equals(returned.actor()) || !attempt.equals(returned.attempt()) || returned.at() != updatedAt
                    || returned.revision() != revision || returned.revision() <= reservedRevision)
                throw invalid("Foreign or premature ascension return");
            add(events, returned.receipt());
        }
        var context = nativeContext();
        for (var id : new UUID[] { owner, session, completionIdentity, completionReceipt }) if (events.contains(id))
            throw invalid("Parent or actor identity reused as ascension evidence");
        if (beyondAttempt != null && (events.contains(beyondAttempt) || events.contains(beyondReturn)))
            throw invalid("Beyond parent reused as Divine evidence");
        if (context.contains(owner) || context.contains(completionIdentity) || context.contains(completionReceipt)
                || beyondAttempt != null && (context.contains(beyondAttempt) || context.contains(beyondReturn)))
            throw invalid("Parent or actor identity reused as native source context");
        if (context.stream().anyMatch(events::contains)) throw invalid("Source context reused as an ascension event");
    }

    public UUID owner() { return owner; } public UUID attempt() { return attempt; } public UUID session() { return session; }
    public Kind kind() { return kind; } public State state() { return state; }
    public UUID completionIdentity() { return completionIdentity; } public UUID completionReceipt() { return completionReceipt; }
    public Optional<UUID> beyondAttempt() { return Optional.ofNullable(beyondAttempt); }
    public Optional<UUID> beyondReturn() { return Optional.ofNullable(beyondReturn); }
    public long admittedAt() { return admittedAt; } public long reservedRevision() { return reservedRevision; }
    public long updatedAt() { return updatedAt; } public long revision() { return revision; } public long armedAt() { return armedAt; }
    public double homeX() { return homeX; } public double homeY() { return homeY; } public double homeZ() { return homeZ; }
    public float homeYaw() { return homeYaw; } public float homePitch() { return homePitch; }
    public List<UUID> roster() { return roster; } public List<RoomVictory> rooms() { return rooms; }
    public int nextRoom() { return rooms.size(); } public Optional<Return> returned() { return Optional.ofNullable(returned); }
    public boolean returnedVictory() { return state == State.RETURNED; }
    public boolean returnPending() { return state != State.RETURNED && state != State.FAILED_RETURNED; }

    public boolean matches(JudgmentCompletion completion, JudgmentAscension beyond) {
        if (completion == null || !completion.completed() || !owner.equals(completion.owner())
                || !completionIdentity.equals(completion.identity()) || reservedRevision <= completion.revision()
                || completion.completion().filter(c -> completionReceipt.equals(c.receipt()) && admittedAt >= c.at()).isEmpty()) return false;
        if (kind == Kind.BEYOND_SOVEREIGN) return beyond == null;
        return beyond != null && beyond.kind == Kind.BEYOND_SOVEREIGN && beyond.returnedVictory() && owner.equals(beyond.owner)
                && beyondAttempt.equals(beyond.attempt) && completionIdentity.equals(beyond.completionIdentity)
                && completionReceipt.equals(beyond.completionReceipt) && beyond.returned().filter(r -> beyondReturn.equals(r.receipt())
                    && admittedAt >= r.at() && reservedRevision > r.revision()).isPresent();
    }
    public static Set<Mechanic> requiredMechanics(Kind kind, int room) {
        Objects.requireNonNull(kind).rosterSize(room);
        if (kind == Kind.DIVINE) return Set.of(Mechanic.JUDGMENT, Mechanic.GASTER);
        return switch (room) {
            case 0 -> Set.of(Mechanic.GASTER, Mechanic.BONES);
            case 1 -> Set.of();
            default -> Set.of(Mechanic.JUDGMENT, Mechanic.GASTER);
        };
    }
    public static boolean requiresControl(Kind kind, int room) { Objects.requireNonNull(kind).rosterSize(room); return kind == Kind.BEYOND_SOVEREIGN && room == 1; }
    public static boolean requiresEvasion(Kind kind, int room) { Objects.requireNonNull(kind).rosterSize(room); return kind == Kind.DIVINE || room == 1; }
    private static void validateRoom(Kind kind, int index, RoomVictory room) {
        if (room == null || room.room() != index || room.roster().size() != kind.rosterSize(index)
                || !room.useful().keySet().equals(requiredMechanics(kind, index))
                || requiresControl(kind, index) != (room.control() != null)
                || requiresEvasion(kind, index) != (room.evasion() != null)) throw invalid("Incomplete authored ascension room");
    }
    Set<UUID> originalEvents() {
        var events = new HashSet<UUID>(); events.add(attempt);
        for (var room : rooms) addRoomEvents(events, room);
        for (var body : roster) add(events, body);
        if (returned != null) add(events, returned.receipt());
        return Set.copyOf(events);
    }
    /** Native casts/sources and the session are context, not consumed events.
     * One paid multi-target invocation may produce several distinct real hits. */
    Set<UUID> nativeContext() {
        var context = new HashSet<UUID>(); context.add(session);
        for (var room : rooms) {
            for (var paid : room.useful().values()) { context.add(paid.source()); context.add(paid.cast()); }
            for (var defeat : room.defeated()) { context.add(defeat.fatal().source()); context.add(defeat.fatal().cast()); }
            if (room.control() != null) { context.add(room.control().source()); context.add(room.control().cast()); }
            if (room.evasion() != null) { context.add(room.evasion().movementSource()); context.add(room.evasion().movementCast()); }
        }
        return Set.copyOf(context);
    }
    private static void addRoomEvents(Set<UUID> events, RoomVictory room) {
        for (var body : room.roster()) add(events, body);
        var useful = new HashMap<UUID, Paid>();
        for (var paid : room.useful().values()) { add(events, paid.event()); useful.put(paid.event(), paid); }
        for (var defeat : room.defeated()) {
            if (!defeat.fatal().equals(useful.get(defeat.fatal().event()))) add(events, defeat.fatal().event());
            add(events, defeat.deathEvent());
        }
        if (room.control() != null) add(events, room.control().event());
        if (room.evasion() != null) { add(events, room.evasion().event()); add(events, room.evasion().hazard()); }
    }

    static JudgmentAscension advance(RangedAscensionTrials.NativeChange change, JudgmentAscension before, long revision) {
        if (change == null || change.completionParent() == null) throw invalid("Original completed parent required");
        if (change.operation() == RangedAscensionTrials.Change.RESERVE) {
            if (before != null || !change.roster().isEmpty()) throw invalid("Original attempt is already reserved");
            var completion = change.completionParent(); var beyond = change.beyondParent();
            var next = new JudgmentAscension(change.owner(), change.attempt(), change.session(), change.kind(), completion.identity(),
                    completion.completion().orElseThrow(() -> invalid("Complete return receipt required")).receipt(),
                    beyond == null ? null : beyond.attempt(), beyond == null ? null : beyond.returned().orElseThrow().receipt(),
                    change.now(), revision, change.now(), revision, change.homeX(), change.homeY(), change.homeZ(),
                    change.homeYaw(), change.homePitch(), State.RESERVED, -1, List.of(), List.of(), null);
            if (!next.matches(completion, beyond)) throw invalid("Ascension lacks its exact completed native parents");
            return next;
        }
        if (before == null || !before.returnPending() || !before.owner.equals(change.owner()) || !before.attempt.equals(change.attempt())
                || before.kind != change.kind() || !before.matches(change.completionParent(), change.beyondParent())
                || change.now() < before.updatedAt || revision <= before.revision) throw invalid("Foreign or stale native ascension change");
        var session = before.session; var roster = before.roster; var rooms = before.rooms;
        long armedAt = before.armedAt; State state; Return returned = null;
        switch (change.operation()) {
            case ARM -> {
                if (before.state != State.RESERVED || !before.rooms.isEmpty() && !session.equals(change.session()))
                    throw invalid("Only the next original room can be armed in its retained session");
                session = change.session(); roster = bodies(change.roster()); armedAt = change.now(); state = State.ARMED;
            }
            case ROOM -> {
                var victory = change.roomVictory();
                if (before.state != State.ARMED || !session.equals(change.session()) || victory == null
                        || !before.roster.equals(victory.roster()) || victory.firstAt() < before.armedAt || victory.at() != change.now())
                    throw invalid("No original armed room victory");
                validateRoom(before.kind, before.rooms.size(), victory);
                var completed = new ArrayList<>(before.rooms); completed.add(victory); rooms = List.copyOf(completed);
                roster = List.of(); armedAt = -1; state = rooms.size() == before.kind.rooms() ? State.QUALIFIED : State.RESERVED;
            }
            case FAIL -> {
                if (before.state != State.RESERVED && before.state != State.ARMED) throw invalid("Terminal encounter cannot fail again");
                state = State.FAILED_RETURN_PENDING;
            }
            case RETURN -> {
                if (before.state != State.QUALIFIED && before.state != State.FAILED_RETURN_PENDING)
                    throw invalid("Original terminal custody must precede return");
                returned = new Return(before.owner, before.attempt, change.returnReceipt(), change.now(), revision);
                state = before.state == State.QUALIFIED ? State.RETURNED : State.FAILED_RETURNED;
            }
            default -> throw invalid("Unknown native ascension change");
        }
        return new JudgmentAscension(before.owner, before.attempt, session, before.kind, before.completionIdentity, before.completionReceipt,
                before.beyondAttempt, before.beyondReturn, before.admittedAt, before.reservedRevision, change.now(), revision,
                before.homeX, before.homeY, before.homeZ, before.homeYaw, before.homePitch, state, armedAt, roster, rooms, returned);
    }

    CompoundTag write() {
        var t = new CompoundTag(); t.putInt("schema", SCHEMA); t.putInt("rules", RULES); t.putString("dimension", DIMENSION);
        t.putUUID("owner", owner); t.putUUID("attempt", attempt); t.putUUID("session", session); t.putString("kind", kind.name());
        t.putUUID("completion_identity", completionIdentity); t.putUUID("completion_receipt", completionReceipt);
        if (beyondAttempt != null) { t.putUUID("beyond_attempt", beyondAttempt); t.putUUID("beyond_return", beyondReturn); }
        t.putLong("admitted_at", admittedAt); t.putLong("reserved_revision", reservedRevision); t.putLong("updated_at", updatedAt);
        t.putLong("revision", revision); t.putString("state", state.name()); t.putLong("armed_at", armedAt);
        var home = new CompoundTag(); home.putString("dimension", "minecraft:overworld");
        home.putDouble("x", homeX); home.putDouble("y", homeY); home.putDouble("z", homeZ); home.putFloat("yaw", homeYaw); home.putFloat("pitch", homePitch);
        t.put("home", home); t.put("roster", writeBodies(roster));
        var completed = new ListTag(); for (var room : rooms) completed.add(writeRoom(room)); t.put("rooms", completed);
        if (returned != null) {
            var r = new CompoundTag(); r.putUUID("actor", returned.actor()); r.putUUID("attempt", returned.attempt());
            r.putUUID("receipt", returned.receipt()); r.putLong("at", returned.at()); r.putLong("revision", returned.revision()); t.put("returned", r);
        }
        return t;
    }
    static JudgmentAscension read(CompoundTag t) {
        keys(t, Set.of("schema", "rules", "dimension", "owner", "attempt", "session", "kind", "completion_identity", "completion_receipt",
                "admitted_at", "reserved_revision", "updated_at", "revision", "state", "armed_at", "home", "roster", "rooms"),
                Set.of("beyond_attempt", "beyond_return", "returned"));
        if (integer(t, "schema") != SCHEMA || integer(t, "rules") != RULES || !DIMENSION.equals(string(t, "dimension")))
            throw invalid("Unknown ascension source or rules");
        var home = compound(t, "home"); keys(home, Set.of("dimension", "x", "y", "z", "yaw", "pitch"), Set.of());
        if (!"minecraft:overworld".equals(string(home, "dimension"))) throw invalid("Original Overworld home required");
        var rooms = new ArrayList<RoomVictory>(); for (var raw : list(t, "rooms", MAX_ROOMS)) rooms.add(readRoom((CompoundTag) raw));
        Return returned = null;
        if (t.contains("returned")) {
            var r = compound(t, "returned"); keys(r, Set.of("actor", "attempt", "receipt", "at", "revision"), Set.of());
            returned = new Return(uuid(r, "actor"), uuid(r, "attempt"), uuid(r, "receipt"), number(r, "at"), number(r, "revision"));
        }
        return new JudgmentAscension(uuid(t, "owner"), uuid(t, "attempt"), uuid(t, "session"), Kind.valueOf(string(t, "kind")),
                uuid(t, "completion_identity"), uuid(t, "completion_receipt"), optionalUuid(t, "beyond_attempt"), optionalUuid(t, "beyond_return"),
                number(t, "admitted_at"), number(t, "reserved_revision"), number(t, "updated_at"), number(t, "revision"),
                decimal(home, "x"), decimal(home, "y"), decimal(home, "z"), floating(home, "yaw"), floating(home, "pitch"),
                State.valueOf(string(t, "state")), number(t, "armed_at"), readBodies(t, "roster"), rooms, returned);
    }
    private static CompoundTag writeRoom(RoomVictory room) {
        var t = new CompoundTag(); t.putInt("room", room.room()); t.put("roster", writeBodies(room.roster())); t.putLong("at", room.at());
        var useful = new ListTag();
        for (var mechanic : Mechanic.values()) {
            var paid = room.useful().get(mechanic); if (paid == null) continue;
            var row = new CompoundTag(); row.putString("mechanic", mechanic.name()); row.put("paid", writePaid(paid)); useful.add(row);
        }
        t.put("useful", useful);
        if (room.control() != null) {
            var c = room.control(); var row = new CompoundTag(); row.putUUID("event", c.event()); row.putUUID("source", c.source());
            row.putUUID("cast", c.cast()); row.putUUID("target", c.target()); row.putInt("mana", c.mana());
            row.putLong("applied_at", c.appliedAt()); row.putLong("moved_at", c.movedAt()); row.putDouble("distance", c.distance()); t.put("control", row);
        }
        if (room.evasion() != null) {
            var e = room.evasion(); var row = new CompoundTag(); row.putUUID("event", e.event()); row.putUUID("hazard", e.hazard());
            row.putUUID("attacker", e.attacker()); row.putUUID("movement_source", e.movementSource()); row.putUUID("movement_cast", e.movementCast());
            row.putInt("movement_mana", e.movementMana()); row.putInt("attack_mana", e.attackMana()); row.putLong("moved_at", e.movedAt());
            row.putLong("attacked_at", e.attackedAt()); row.putLong("verified_at", e.verifiedAt()); row.putDouble("distance", e.distance()); t.put("evasion", row);
        }
        var defeated = new ListTag();
        for (var d : room.defeated()) {
            var row = new CompoundTag(); row.putUUID("body", d.body()); row.put("fatal", writePaid(d.fatal())); row.putUUID("death_event", d.deathEvent());
            row.putLong("died_at", d.diedAt()); row.putLong("confirmed_at", d.confirmedAt()); defeated.add(row);
        }
        t.put("defeated", defeated); return t;
    }
    private static RoomVictory readRoom(CompoundTag t) {
        keys(t, Set.of("room", "roster", "at", "useful", "defeated"), Set.of("control", "evasion"));
        var useful = new EnumMap<Mechanic, Paid>(Mechanic.class);
        for (var raw : list(t, "useful", Mechanic.values().length)) {
            var row = (CompoundTag) raw; keys(row, Set.of("mechanic", "paid"), Set.of());
            if (useful.putIfAbsent(Mechanic.valueOf(string(row, "mechanic")), readPaid(compound(row, "paid"))) != null)
                throw invalid("Repeated ascension mechanic");
        }
        Control control = null; Evasion evasion = null;
        if (t.contains("control")) {
            var c = compound(t, "control"); keys(c, Set.of("event", "source", "cast", "target", "mana", "applied_at", "moved_at", "distance"), Set.of());
            control = new Control(uuid(c, "event"), uuid(c, "source"), uuid(c, "cast"), uuid(c, "target"), integer(c, "mana"),
                    number(c, "applied_at"), number(c, "moved_at"), decimal(c, "distance"));
        }
        if (t.contains("evasion")) {
            var e = compound(t, "evasion"); keys(e, Set.of("event", "hazard", "attacker", "movement_source", "movement_cast", "movement_mana",
                    "attack_mana", "moved_at", "attacked_at", "verified_at", "distance"), Set.of());
            evasion = new Evasion(uuid(e, "event"), uuid(e, "hazard"), uuid(e, "attacker"), uuid(e, "movement_source"), uuid(e, "movement_cast"),
                    integer(e, "movement_mana"), integer(e, "attack_mana"), number(e, "moved_at"), number(e, "attacked_at"), number(e, "verified_at"), decimal(e, "distance"));
        }
        var defeated = new ArrayList<Defeat>();
        for (var raw : list(t, "defeated", MAX_ROSTER)) {
            var d = (CompoundTag) raw; keys(d, Set.of("body", "fatal", "death_event", "died_at", "confirmed_at"), Set.of());
            defeated.add(new Defeat(uuid(d, "body"), readPaid(compound(d, "fatal")), uuid(d, "death_event"), number(d, "died_at"), number(d, "confirmed_at")));
        }
        return new RoomVictory(integer(t, "room"), readBodies(t, "roster"), useful, control, evasion, defeated, number(t, "at"));
    }
    private static CompoundTag writePaid(Paid paid) {
        var t = new CompoundTag(); t.putUUID("event", paid.event()); t.putUUID("source", paid.source()); t.putUUID("cast", paid.cast());
        t.putString("ability", paid.ability()); t.putUUID("target", paid.target()); t.putInt("mana", paid.mana());
        t.putDouble("damage", paid.damage()); t.putLong("at", paid.at()); return t;
    }
    private static Paid readPaid(CompoundTag t) {
        keys(t, Set.of("event", "source", "cast", "ability", "target", "mana", "damage", "at"), Set.of());
        return new Paid(uuid(t, "event"), uuid(t, "source"), uuid(t, "cast"), string(t, "ability"), uuid(t, "target"),
                integer(t, "mana"), decimal(t, "damage"), number(t, "at"));
    }
    private static ListTag writeBodies(List<UUID> bodies) {
        var rows = new ListTag(); for (var body : bodies) { var row = new CompoundTag(); row.putUUID("body", body); rows.add(row); } return rows;
    }
    private static List<UUID> readBodies(CompoundTag t, String key) {
        var bodies = new ArrayList<UUID>();
        for (var raw : list(t, key, MAX_ROSTER)) { var row = (CompoundTag) raw; keys(row, Set.of("body"), Set.of()); bodies.add(uuid(row, "body")); }
        return bodies;
    }
    private static List<UUID> bodies(List<UUID> bodies) {
        if (bodies == null || bodies.size() > MAX_ROSTER) throw invalid("Unbounded original ascension roster");
        var seen = new HashSet<UUID>(); for (var body : bodies) if (!seen.add(identity(body))) throw invalid("Repeated original roster body");
        return List.copyOf(bodies);
    }
    private static boolean paidRoute(String ability) {
        var route = RangedLegacyRoutes.route(ability).orElse(null);
        return route != null && switch (route.destination()) {
            case GASTER_DOMINION, BONE_DOMINION, FINAL_VERDICT, SOUL_GRAVITY -> true;
            default -> false;
        };
    }
    private static boolean matches(Mechanic mechanic, String ability) {
        var route = RangedLegacyRoutes.route(ability).orElse(null);
        return mechanic != null && route != null && route.destination() == switch (mechanic) {
            case GASTER -> RangedLegacyRoutes.Destination.GASTER_DOMINION;
            case BONES -> RangedLegacyRoutes.Destination.BONE_DOMINION;
            case JUDGMENT -> RangedLegacyRoutes.Destination.FINAL_VERDICT;
        };
    }
    private static UUID identity(UUID id) { AuthorityLedger.identity(id); return id; }
    private static void distinct(UUID... ids) { var seen = new HashSet<UUID>(); for (var id : ids) if (!seen.add(identity(id))) throw invalid("Reused original identity"); }
    private static void add(Set<UUID> events, UUID id) { if (!events.add(identity(id))) throw invalid("Replayed original ascension event"); }
    private static void id(String value) { if (value == null || !value.matches("[A-Za-z0-9_.:/-]{1,160}")) throw invalid("Invalid ascension identifier"); }
    private static void keys(CompoundTag t, Set<String> required, Set<String> optional) {
        if (t == null || !t.getAllKeys().containsAll(required) || t.getAllKeys().stream().anyMatch(k -> !required.contains(k) && !optional.contains(k)))
            throw invalid("Unknown or missing ascension field");
    }
    private static void require(CompoundTag t, String key, int type) { if (t == null || !t.contains(key, type)) throw invalid("Wrong ascension field type"); }
    private static CompoundTag compound(CompoundTag t, String key) { require(t, key, Tag.TAG_COMPOUND); return t.getCompound(key); }
    private static ListTag list(CompoundTag t, String key, int maximum) {
        require(t, key, Tag.TAG_LIST); var list = (ListTag) t.get(key);
        if (list.size() > maximum || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND) throw invalid("Invalid bounded ascension list");
        return list;
    }
    private static UUID uuid(CompoundTag t, String key) { if (!t.hasUUID(key)) throw invalid("Invalid ascension UUID"); return identity(t.getUUID(key)); }
    private static UUID optionalUuid(CompoundTag t, String key) { return t.contains(key) ? uuid(t, key) : null; }
    private static String string(CompoundTag t, String key) { require(t, key, Tag.TAG_STRING); var value = t.getString(key); id(value); return value; }
    private static int integer(CompoundTag t, String key) { require(t, key, Tag.TAG_INT); return t.getInt(key); }
    private static long number(CompoundTag t, String key) { require(t, key, Tag.TAG_LONG); return t.getLong(key); }
    private static double decimal(CompoundTag t, String key) { require(t, key, Tag.TAG_DOUBLE); return t.getDouble(key); }
    private static float floating(CompoundTag t, String key) { require(t, key, Tag.TAG_FLOAT); return t.getFloat(key); }
    private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }
}

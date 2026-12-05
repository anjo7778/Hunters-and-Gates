package com.huntersandgates.equipment;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Bounded observations retained by the original unique ledger; never custody authority. */
public final class UniqueAegisHistory {
    public static final int MAX_RECEIPTS = 256;
    /** The existing CommerceState.MAX_PRICE bound, with no provider linkage in this codec. */
    public static final long MAX_PAID = 1_000_000_000_000L;
    public static final String KEY = "history";
    public enum Kind { CORE_RECOVERED, RESTORED, PLAYER_HANDOFF, ESCROW_DEPOSITED,
        ESCROW_WITHDRAWN, AUCTION_SETTLED, ESTATE_SETTLED }
    public enum ActorKind { PLAYER, HUNTER }
    public enum Stage { EMPTY, CORE, RELIC }
    public enum GapKind { PAUSED, RESUMED, CAPACITY, SOURCE_UNAVAILABLE, CLOCK_CHANGED,
        CURRENT_OWNER_CHANGED, UNCONFIRMED_NATIVE_CHANGE, ARCHIVE_UNAVAILABLE, ARCHIVE_CONFLICT }
    public enum Append { ADDED, DUPLICATE, PAUSED, FULL, CONFLICT }
    public enum Status { ABSENT, RECORDING, PAUSED, QUARANTINED }

    public record Actor(ActorKind kind, UUID id) {
        public Actor { Objects.requireNonNull(kind); Objects.requireNonNull(id); }
    }
    public record Mark(UUID identity, UUID owner, UUID token, long revision, long readyAt) {
        public Mark {
            Objects.requireNonNull(identity); Objects.requireNonNull(owner); Objects.requireNonNull(token);
            if (identity.equals(token) || revision < 0 || readyAt < 0) throw invalid("claim mark");
        }
        public static Mark of(UniqueAegisLedger.Claim claim) {
            return claim == null ? null : new Mark(claim.identity(), claim.owner(), claim.token(), claim.revision(), claim.readyAt());
        }
    }
    /** The actual state at adoption/re-enable is a baseline, never an invented past event. */
    public record Baseline(Stage stage, UUID identity, UUID owner, UUID token, long revision,
                           long readyAt, UUID instance) {
        public Baseline {
            Objects.requireNonNull(stage);
            if (stage == Stage.EMPTY) {
                if (identity != null || owner != null || token != null || instance != null || revision != -1 || readyAt != -1)
                    throw invalid("empty baseline");
            } else {
                Objects.requireNonNull(identity); Objects.requireNonNull(owner); Objects.requireNonNull(token);
                if (identity.equals(token)) throw invalid("baseline identity");
                if (stage == Stage.CORE && (instance == null || revision != -1 || readyAt != -1)
                        || stage == Stage.RELIC && (revision < 0 || readyAt < 0)) throw invalid("baseline state");
            }
        }
        public static Baseline of(UniqueAegisLedger.Discovery discovery, UniqueAegisLedger.Claim claim) {
            if (claim != null) return new Baseline(Stage.RELIC, claim.identity(), claim.owner(), claim.token(),
                    claim.revision(), claim.readyAt(), discovery == null ? null : discovery.instance());
            if (discovery != null) return new Baseline(Stage.CORE, discovery.identity(), discovery.finder(),
                    discovery.token(), -1, -1, discovery.instance());
            return new Baseline(Stage.EMPTY, null, null, null, -1, -1, null);
        }
    }
    /** Original sources: drop; core/frame lots; lot; lot/payment; or lot/co-parent. */
    public record Observation(Kind kind, UUID identity, Actor from, Actor to, Mark before, Mark after,
                              List<UUID> originals, long paid, UUID instance,
                              long cycle, long tick, int country) {
        public Observation {
            Objects.requireNonNull(kind); Objects.requireNonNull(identity);
            Objects.requireNonNull(from); Objects.requireNonNull(to);
            originals = List.copyOf(originals);
            if (originals.size() > 2 || originals.stream().anyMatch(Objects::isNull)
                    || new HashSet<>(originals).size() != originals.size()
                    || cycle < 0 || tick < 0 || country < 0 || country >= 32 || paid < 0 || paid > MAX_PAID) throw invalid("observation bounds");
            if (identity.equals(from.id()) || identity.equals(to.id()) || originals.contains(identity)
                    || originals.contains(from.id()) || originals.contains(to.id())
                    || from.id().equals(to.id()) && from.kind() != to.kind()) throw invalid("ambiguous source identities");
            if (kind == Kind.CORE_RECOVERED) {
                if (before != null || after != null || !from.equals(to) || from.kind() != ActorKind.HUNTER
                        || originals.size() != 1 || instance == null || paid != 0) throw invalid("core recovery");
            } else if (kind == Kind.RESTORED) {
                if (before != null || after == null || !from.equals(to) || after.revision() != 0 || after.readyAt() != 0
                        || !after.identity().equals(identity) || !after.owner().equals(to.id()) || instance == null || paid != 0
                        || originals.size() != (to.kind() == ActorKind.PLAYER ? 0 : 2)) throw invalid("restoration");
            } else {
                if (before == null || after == null || !before.identity().equals(identity) || !after.identity().equals(identity)
                        || !before.owner().equals(from.id()) || !after.owner().equals(to.id())
                        || before.revision() == Long.MAX_VALUE || after.revision() != before.revision() + 1
                        || before.token().equals(after.token()) || before.readyAt() != after.readyAt()) throw invalid("custody transition");
                switch (kind) {
                    case PLAYER_HANDOFF -> {
                        if (from.kind() != ActorKind.PLAYER || to.kind() != ActorKind.PLAYER || from.equals(to)
                                || !originals.isEmpty() || paid != 0) throw invalid("player handoff");
                    }
                    case ESCROW_DEPOSITED, ESCROW_WITHDRAWN -> {
                        if (!from.equals(to) || from.kind() != ActorKind.PLAYER || originals.size() != 1 || paid != 0)
                            throw invalid("player escrow");
                    }
                    case AUCTION_SETTLED -> {
                        if (from.equals(to) || originals.size() != 2 || paid <= 0) throw invalid("funded auction");
                    }
                    case ESTATE_SETTLED -> {
                        if (from.kind() != ActorKind.HUNTER || to.kind() != ActorKind.HUNTER || from.equals(to)
                                || originals.size() != 2 || paid != 0 || originals.get(1).equals(from.id())
                                || originals.get(1).equals(to.id())) throw invalid("estate");
                    }
                    default -> throw invalid("unsupported custody kind");
                }
            }
        }
    }
    public record Receipt(int sequence, UUID event, Observation observation) {
        public Receipt {
            Objects.requireNonNull(event); Objects.requireNonNull(observation);
            if (sequence < 0 || sequence >= MAX_RECEIPTS) throw invalid("receipt sequence");
        }
    }
    public record Gap(GapKind kind, long cycle, long tick) {
        public Gap { Objects.requireNonNull(kind); if (cycle < 0 || tick < 0) throw invalid("gap clock"); }
    }
    public record Snapshot(State state, Tag quarantined) {
        public Snapshot {
            if (state != null && quarantined != null) throw invalid("ambiguous history");
            if (quarantined != null) quarantined = quarantined.copy();
        }
        public static Snapshot absent() { return new Snapshot(null, null); }
        @Override public Tag quarantined() { return quarantined == null ? null : quarantined.copy(); }
        public Status status() { return quarantined != null ? Status.QUARANTINED : state == null ? Status.ABSENT
                : state.enabled() ? Status.RECORDING : Status.PAUSED; }
    }

    public static final class State {
        private final UUID adoption;
        private final long seed, historyStart, adoptedCycle, adoptedTick;
        private final Baseline adoptionBaseline;
        private Baseline currentBaseline;
        private long revision, policyCycle, policyTick;
        private boolean enabled;
        private UUID lineage;
        private final List<Receipt> receipts = new ArrayList<>();
        private final EnumMap<GapKind, Gap> gaps = new EnumMap<>(GapKind.class);

        private State(UUID adoption, long seed, long historyStart, long cycle, long tick, Baseline baseline) {
            this.adoption = Objects.requireNonNull(adoption); this.seed = seed; this.historyStart = historyStart;
            if (historyStart < 0 || cycle < historyStart || tick < 0) throw invalid("adoption clock");
            adoptedCycle = cycle; adoptedTick = tick; policyCycle = cycle; policyTick = tick;
            adoptionBaseline = Objects.requireNonNull(baseline); currentBaseline = baseline;
            lineage = baseline.identity(); revision = 1; enabled = true;
        }
        public static State adopt(UUID adoption, long seed, long historyStart, long cycle, long tick, Baseline baseline) {
            return new State(adoption, seed, historyStart, cycle, tick, baseline);
        }
        public UUID adoption() { return adoption; }
        public long seed() { return seed; }
        public long historyStart() { return historyStart; }
        public long adoptedCycle() { return adoptedCycle; }
        public long adoptedTick() { return adoptedTick; }
        public long revision() { return revision; }
        public long policyCycle() { return policyCycle; }
        public long policyTick() { return policyTick; }
        public boolean enabled() { return enabled; }
        public UUID lineage() { return lineage; }
        public Baseline adoptionBaseline() { return adoptionBaseline; }
        public Baseline currentBaseline() { return currentBaseline; }
        public List<Receipt> receipts() { return List.copyOf(receipts); }
        public List<Gap> gaps() { return List.copyOf(gaps.values()); }
        public boolean incomplete() { return !gaps.isEmpty(); }

        /** A gap is one diagnostic per reason, never a tick-generated historical fact. */
        public boolean noteGap(GapKind kind, long cycle, long tick) {
            if (gaps.containsKey(kind)) return false;
            gaps.put(kind, new Gap(kind, cycle, tick)); return true;
        }
        public boolean configure(boolean value, long cycle, long tick, Baseline baseline) {
            Objects.requireNonNull(baseline);
            if (enabled == value) return false;
            if (cycle < policyCycle || tick < policyTick || cycle < adoptedCycle || tick < adoptedTick
                    || revision == Long.MAX_VALUE) throw invalid("policy clock or revision");
            if (!receipts.isEmpty() && (cycle < receipts.getLast().observation().cycle()
                    || tick < receipts.getLast().observation().tick())) throw invalid("policy precedes completed observation");
            if (!consistentWith(baseline)) throw invalid("policy owner checkpoint");
            if (lineage != null && !lineage.equals(baseline.identity())) throw invalid("changed baseline lineage");
            if (lineage == null) lineage = baseline.identity();
            enabled = value; revision++; policyCycle = cycle; policyTick = tick; currentBaseline = baseline;
            noteGap(value ? GapKind.RESUMED : GapKind.PAUSED, cycle, tick);
            return true;
        }
        public Append append(Observation observation) {
            Objects.requireNonNull(observation);
            if (!enabled) return Append.PAUSED;
            if (observation.cycle() < policyCycle || observation.tick() < policyTick
                    || lineage != null && !lineage.equals(observation.identity())) return Append.CONFLICT;
            if (currentBaseline.instance() != null && !currentBaseline.instance().equals(observation.instance())) return Append.CONFLICT;
            if (currentBaseline.stage() == Stage.RELIC) {
                if (observation.before() == null || observation.before().revision() < currentBaseline.revision()) return Append.CONFLICT;
                if (observation.before().revision() == currentBaseline.revision()
                        && (!observation.before().owner().equals(currentBaseline.owner())
                        || !observation.before().token().equals(currentBaseline.token())
                        || observation.before().readyAt() != currentBaseline.readyAt())) return Append.CONFLICT;
            }
            if (!receipts.isEmpty()) {
                var last = receipts.getLast().observation();
                if (observation.equals(last)) return Append.DUPLICATE;
                if (observation.cycle() < last.cycle() || observation.tick() < last.tick()) return Append.CONFLICT;
                for (var receipt : receipts) {
                    var old = receipt.observation();
                    if (old.equals(observation)) return Append.DUPLICATE;
                    if (!Objects.equals(old.instance(), observation.instance())) return Append.CONFLICT;
                    if (observation.after() != null && old.after() != null
                            && observation.after().revision() <= old.after().revision()) return Append.CONFLICT;
                    if (old.after() != null && (observation.before() == null || observation.before().revision() < old.after().revision()
                            || observation.before().revision() == old.after().revision() && !observation.before().equals(old.after()))) return Append.CONFLICT;
                    if (observation.kind() == Kind.CORE_RECOVERED && old.kind() == Kind.CORE_RECOVERED)
                        return Append.CONFLICT;
                }
            }
            if (receipts.size() == MAX_RECEIPTS) return Append.FULL;
            if (lineage == null) lineage = observation.identity();
            int sequence = receipts.size();
            receipts.add(new Receipt(sequence, eventId(adoption, sequence, observation), observation));
            return Append.ADDED;
        }
        public boolean consistentWith(Baseline actual) {
            Objects.requireNonNull(actual);
            if (lineage != null && !lineage.equals(actual.identity())) return false;
            if (adoptionBaseline.instance() != null && !adoptionBaseline.instance().equals(actual.instance())
                    || currentBaseline.instance() != null && !currentBaseline.instance().equals(actual.instance())) return false;
            if (currentBaseline.stage() == Stage.RELIC && (actual.stage() != Stage.RELIC
                    || actual.revision() < currentBaseline.revision())) return false;
            if (currentBaseline.stage() == Stage.RELIC && actual.revision() == currentBaseline.revision()
                    && (!actual.owner().equals(currentBaseline.owner()) || !actual.token().equals(currentBaseline.token())
                    || actual.readyAt() != currentBaseline.readyAt())) return false;
            for (var receipt : receipts) {
                if (!Objects.equals(receipt.observation().instance(), actual.instance())) return false;
                var after = receipt.observation().after();
                if (after != null && (actual.stage() != Stage.RELIC || after.revision() > actual.revision())) return false;
                if (after != null && after.revision() == actual.revision()
                        && (!after.owner().equals(actual.owner()) || !after.token().equals(actual.token())
                        || after.readyAt() != actual.readyAt())) return false;
            }
            return true;
        }
    }

    public static UUID eventId(UUID adoption, int sequence, Observation row) {
        String text = "huntersgates:aegis-history:v1:" + adoption + ':' + sequence + ':' + row.kind() + ':'
                + row.identity() + ':' + row.from().kind() + ':' + row.from().id() + ':' + row.to().kind() + ':'
                + row.to().id() + ':' + canonical(row.before()) + ':' + canonical(row.after()) + ':'
                + row.originals() + ':' + row.paid() + ':' + row.instance() + ':' + row.cycle() + ':' + row.tick() + ':' + row.country();
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8));
    }
    private static String canonical(Mark mark) {
        return mark == null ? "none" : mark.identity() + ":" + mark.owner() + ":" + mark.token()
                + ":" + mark.revision() + ":" + mark.readyAt();
    }

    public static Snapshot read(Tag original, Baseline actual) {
        if (original == null) return Snapshot.absent();
        try {
            if (!(original instanceof CompoundTag root)) throw invalid("history root");
            keys(root, Set.of("schema", "adoption", "seed", "history_start", "adopted_cycle", "adopted_tick",
                    "adoption_baseline", "baseline", "revision", "enabled", "policy_cycle", "policy_tick", "receipts", "gaps"), Set.of("lineage"));
            if (integer(root, "schema") != 1) throw invalid("history version");
            State state = new State(uuid(root, "adoption"), number(root, "seed"), number(root, "history_start"),
                    number(root, "adopted_cycle"), number(root, "adopted_tick"), baseline(compound(root, "adoption_baseline")));
            long revision = number(root, "revision"), policyCycle = number(root, "policy_cycle"), policyTick = number(root, "policy_tick");
            boolean enabled = flag(root, "enabled");
            Baseline baseline = baseline(compound(root, "baseline"));
            if (revision < 1 || enabled != (revision % 2 == 1) || policyCycle < state.adoptedCycle || policyTick < state.adoptedTick
                    || revision == 1 && (!enabled || policyCycle != state.adoptedCycle || policyTick != state.adoptedTick
                    || !baseline.equals(state.adoptionBaseline))) throw invalid("policy checkpoint");
            var receipts = list(root, "receipts", MAX_RECEIPTS);
            for (int i = 0; i < receipts.size(); i++) {
                var row = receipts.getCompound(i);
                keys(row, Set.of("sequence", "event", "observation"), Set.of());
                var observed = observation(compound(row, "observation"));
                if (integer(row, "sequence") != i || !uuid(row, "event").equals(eventId(state.adoption, i, observed))
                        || state.append(observed) != Append.ADDED) throw invalid("receipt history");
            }
            UUID lineage = root.contains("lineage") ? uuid(root, "lineage") : null;
            if (state.lineage != null && !state.lineage.equals(lineage) || lineage == null && baseline.identity() != null
                    || lineage != null && baseline.identity() != null && !lineage.equals(baseline.identity())) throw invalid("saved lineage");
            state.lineage = lineage; state.revision = revision; state.enabled = enabled;
            state.policyCycle = policyCycle; state.policyTick = policyTick; state.currentBaseline = baseline;
            var gaps = list(root, "gaps", GapKind.values().length);
            for (int i = 0; i < gaps.size(); i++) {
                var row = gaps.getCompound(i); keys(row, Set.of("kind", "cycle", "tick"), Set.of());
                var kind = GapKind.valueOf(text(row, "kind"));
                if (!state.noteGap(kind, number(row, "cycle"), number(row, "tick"))) throw invalid("duplicate gap");
            }
            if (!enabled && (!state.gaps.containsKey(GapKind.PAUSED) || !state.receipts.isEmpty()
                    && (state.receipts.getLast().observation().cycle() > policyCycle
                    || state.receipts.getLast().observation().tick() > policyTick))
                    || revision > 1 && !state.gaps.containsKey(GapKind.PAUSED)
                    || revision > 2 && !state.gaps.containsKey(GapKind.RESUMED)
                    || !state.consistentWith(actual)) throw invalid("history/owner mismatch");
            return new Snapshot(state, null);
        } catch (RuntimeException invalid) {
            return new Snapshot(null, original);
        }
    }

    public static Tag write(Snapshot snapshot) {
        if (snapshot.quarantined() != null) return snapshot.quarantined();
        State state = snapshot.state(); if (state == null) return null;
        var root = new CompoundTag(); root.putInt("schema", 1); root.putUUID("adoption", state.adoption);
        root.putLong("seed", state.seed); root.putLong("history_start", state.historyStart);
        root.putLong("adopted_cycle", state.adoptedCycle); root.putLong("adopted_tick", state.adoptedTick);
        root.put("adoption_baseline", baseline(state.adoptionBaseline)); root.put("baseline", baseline(state.currentBaseline));
        root.putLong("revision", state.revision); root.putBoolean("enabled", state.enabled);
        root.putLong("policy_cycle", state.policyCycle); root.putLong("policy_tick", state.policyTick);
        if (state.lineage != null) root.putUUID("lineage", state.lineage);
        var receipts = new ListTag();
        for (var receipt : state.receipts) {
            var row = new CompoundTag(); row.putInt("sequence", receipt.sequence()); row.putUUID("event", receipt.event());
            row.put("observation", observation(receipt.observation())); receipts.add(row);
        }
        root.put("receipts", receipts); var gaps = new ListTag();
        for (var gap : state.gaps.values()) {
            var row = new CompoundTag(); row.putString("kind", gap.kind().name());
            row.putLong("cycle", gap.cycle()); row.putLong("tick", gap.tick()); gaps.add(row);
        }
        root.put("gaps", gaps); return root;
    }

    private static CompoundTag baseline(Baseline value) {
        var tag = new CompoundTag(); tag.putString("stage", value.stage().name());
        if (value.stage() != Stage.EMPTY) {
            tag.putUUID("identity", value.identity()); tag.putUUID("owner", value.owner()); tag.putUUID("token", value.token());
            tag.putLong("revision", value.revision()); tag.putLong("ready_at", value.readyAt());
            if (value.instance() != null) tag.putUUID("instance", value.instance());
        }
        return tag;
    }
    private static Baseline baseline(CompoundTag tag) {
        Stage stage = Stage.valueOf(text(tag, "stage"));
        if (stage == Stage.EMPTY) { keys(tag, Set.of("stage"), Set.of()); return Baseline.of(null, null); }
        keys(tag, Set.of("stage", "identity", "owner", "token", "revision", "ready_at"), Set.of("instance"));
        return new Baseline(stage, uuid(tag, "identity"), uuid(tag, "owner"), uuid(tag, "token"),
                number(tag, "revision"), number(tag, "ready_at"), tag.contains("instance") ? uuid(tag, "instance") : null);
    }
    private static CompoundTag mark(Mark value) {
        var tag = new CompoundTag(); tag.putUUID("identity", value.identity()); tag.putUUID("owner", value.owner());
        tag.putUUID("token", value.token()); tag.putLong("revision", value.revision()); tag.putLong("ready_at", value.readyAt()); return tag;
    }
    private static Mark mark(CompoundTag tag) {
        keys(tag, Set.of("identity", "owner", "token", "revision", "ready_at"), Set.of());
        return new Mark(uuid(tag, "identity"), uuid(tag, "owner"), uuid(tag, "token"), number(tag, "revision"), number(tag, "ready_at"));
    }
    private static CompoundTag actor(Actor actor) {
        var tag = new CompoundTag(); tag.putString("kind", actor.kind().name()); tag.putUUID("id", actor.id()); return tag;
    }
    private static Actor actor(CompoundTag tag) {
        keys(tag, Set.of("kind", "id"), Set.of()); return new Actor(ActorKind.valueOf(text(tag, "kind")), uuid(tag, "id"));
    }
    private static CompoundTag observation(Observation value) {
        var tag = new CompoundTag(); tag.putString("kind", value.kind().name()); tag.putUUID("identity", value.identity());
        tag.put("from", actor(value.from())); tag.put("to", actor(value.to()));
        if (value.before() != null) tag.put("before", mark(value.before()));
        if (value.after() != null) tag.put("after", mark(value.after()));
        var originals = new ListTag(); for (UUID id : value.originals()) { var row = new CompoundTag(); row.putUUID("id", id); originals.add(row); }
        tag.put("originals", originals); tag.putLong("paid", value.paid());
        if (value.instance() != null) tag.putUUID("instance", value.instance());
        tag.putLong("cycle", value.cycle()); tag.putLong("tick", value.tick()); tag.putInt("country", value.country()); return tag;
    }
    private static Observation observation(CompoundTag tag) {
        keys(tag, Set.of("kind", "identity", "from", "to", "originals", "paid", "cycle", "tick", "country"), Set.of("before", "after", "instance"));
        var originals = new ArrayList<UUID>(); var list = list(tag, "originals", 2);
        for (int i = 0; i < list.size(); i++) { var row = list.getCompound(i); keys(row, Set.of("id"), Set.of()); originals.add(uuid(row, "id")); }
        return new Observation(Kind.valueOf(text(tag, "kind")), uuid(tag, "identity"), actor(compound(tag, "from")), actor(compound(tag, "to")),
                tag.contains("before") ? mark(compound(tag, "before")) : null, tag.contains("after") ? mark(compound(tag, "after")) : null,
                originals, number(tag, "paid"), tag.contains("instance") ? uuid(tag, "instance") : null,
                number(tag, "cycle"), number(tag, "tick"), integer(tag, "country"));
    }
    private static void keys(CompoundTag tag, Set<String> required, Set<String> optional) {
        if (!tag.getAllKeys().containsAll(required) || tag.getAllKeys().stream().anyMatch(key -> !required.contains(key) && !optional.contains(key))) throw invalid("keys");
    }
    private static CompoundTag compound(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_COMPOUND)) throw invalid(key); return tag.getCompound(key);
    }
    private static ListTag list(CompoundTag tag, String key, int maximum) {
        if (!tag.contains(key, Tag.TAG_LIST)) throw invalid(key);
        var list = (ListTag) tag.get(key);
        if (list.size() > maximum || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND) throw invalid(key);
        return list;
    }
    private static UUID uuid(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_INT_ARRAY) || !tag.hasUUID(key)) throw invalid(key); return tag.getUUID(key);
    }
    private static String text(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_STRING) || tag.getString(key).length() > 64) throw invalid(key); return tag.getString(key);
    }
    private static long number(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_LONG)) throw invalid(key); return tag.getLong(key);
    }
    private static int integer(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_INT)) throw invalid(key); return tag.getInt(key);
    }
    private static boolean flag(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_BYTE) || tag.getByte(key) != 0 && tag.getByte(key) != 1) throw invalid(key); return tag.getBoolean(key);
    }
    private static IllegalArgumentException invalid(String detail) { return new IllegalArgumentException("Invalid unique artifact history: " + detail); }
    private UniqueAegisHistory() {}
}

package com.huntersandgates.policy;

import com.huntersandgates.families.sans.ranged.RangedCompletionAchievements;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Bounded ordinary-combat achievements after one original returned Last Judge.
 * These immutable readouts are not submissions. Only the current private native
 * observer can advance this record; decoding never grants publication rights. */
public final class JudgmentCompletion {
    public static final int SCHEMA = 1, RULES = 1, CONTROL_FOLLOWUP_TICKS = 100;
    public enum Mechanic { SUSTAINED_MANIFESTATION, TERRITORIAL_CONTROL, GATE_COORDINATION }
    public enum Attack { GASTER, BONES }

    public record Hit(UUID event, UUID target, UUID cast, UUID source, Attack attack, String ability,
                      UUID instance, String dimension, String dungeon, String encounter, long at, double damage) {
        public Hit {
            identity(event); identity(target); identity(cast); identity(source); identity(instance);
            Objects.requireNonNull(attack); id(ability); location(dimension); location(dungeon); id(encounter);
            if (at < 0 || !Double.isFinite(damage) || damage <= 0) throw invalid("No original positive paid outcome");
            if (Set.of(event, target, cast, source, instance).size() != 5) throw invalid("Reused paid outcome identity");
        }
    }
    public record Support(UUID source, UUID cast, long renewedAt, int paidMana) {
        public Support {
            identity(source); identity(cast);
            if (source.equals(cast) || renewedAt < 0 || paidMana <= 0) throw invalid("No original funded continuation");
        }
    }
    public record Control(UUID event, UUID source, UUID cast, UUID target, long appliedAt, long movedAt, double distance) {
        public Control {
            identity(event); identity(source); identity(cast); identity(target);
            if (Set.of(event, source, cast, target).size() != 4 || appliedAt < 0 || movedAt <= appliedAt
                    || !Double.isFinite(distance) || distance <= 0) throw invalid("No original useful gravity motion");
        }
    }
    public record Achievement(Mechanic mechanic, List<Hit> hits, Support support, Control control) {
        public Achievement {
            Objects.requireNonNull(mechanic); Objects.requireNonNull(support); hits = List.copyOf(hits);
            int required = mechanic == Mechanic.TERRITORIAL_CONTROL ? 1 : 2;
            if (hits.size() != required || hits.stream().anyMatch(Objects::isNull)) throw invalid("Incomplete technique achievement");
            var first = hits.getFirst();
            if (hits.stream().anyMatch(h -> !h.instance().equals(first.instance()) || !h.dimension().equals(first.dimension())
                    || !h.dungeon().equals(first.dungeon()) || h.at() < support.renewedAt()
                    || h.source().equals(support.source()) || h.cast().equals(support.cast())))
                throw invalid("Foreign original technique/support context");
            if (required == 2) {
                var second = hits.get(1);
                if (first.attack() == second.attack() || first.event().equals(second.event()) || first.cast().equals(second.cast())
                        || mechanic == Mechanic.GATE_COORDINATION && first.target().equals(second.target()))
                    throw invalid("Distinct original Gaster and Bone work required");
            }
            if (mechanic == Mechanic.TERRITORIAL_CONTROL) {
                if (control == null || !control.target().equals(first.target()) || control.appliedAt() < support.renewedAt()
                        || first.at() < control.movedAt() || first.at() - control.movedAt() > CONTROL_FOLLOWUP_TICKS
                        || control.cast().equals(first.cast()) || control.source().equals(first.source()))
                    throw invalid("Missing same-body paid control follow-up");
            } else if (control != null) throw invalid("Unexpected control proof");
        }
        public long at() { return hits.stream().mapToLong(Hit::at).max().orElseThrow(); }
    }
    public record Victory(UUID death, Hit fatal, long diedAt, long confirmedAt, long clearedAt, UUID checkpoint) {
        public Victory {
            identity(death); identity(checkpoint); Objects.requireNonNull(fatal);
            if (death.equals(checkpoint) || death.equals(fatal.event()) || checkpoint.equals(fatal.event())
                    || diedAt != fatal.at() || confirmedAt <= diedAt || clearedAt < diedAt || clearedAt > confirmedAt)
                throw invalid("No original paid fatal sequence and native completed instance");
        }
    }
    public record Completion(UUID receipt, long at, long revision) {
        public Completion { identity(receipt); if (at < 0 || revision <= 0) throw invalid("Invalid native completion checkpoint"); }
    }

    private final UUID owner, identity, parentAttempt, parentReturn;
    private final long startedAt, revision;
    private final Map<Mechanic, Achievement> achievements;
    private final Victory victory;
    private final Completion completion;

    private JudgmentCompletion(UUID owner, UUID identity, UUID parentAttempt, UUID parentReturn, long startedAt, long revision,
                               Map<Mechanic, Achievement> achievements, Victory victory, Completion completion) {
        this.owner = identity(owner); this.identity = identity(identity); this.parentAttempt = identity(parentAttempt);
        this.parentReturn = identity(parentReturn); this.startedAt = startedAt; this.revision = revision;
        if (Set.of(owner, identity, parentAttempt, parentReturn).size() != 4 || startedAt < 0 || revision <= 0
                || achievements == null || achievements.isEmpty() || achievements.size() > 3) throw invalid("Invalid bounded completion lineage");
        this.achievements = Map.copyOf(achievements); this.victory = victory; this.completion = completion;
        var events = new HashSet<UUID>(Set.of(owner, identity, parentAttempt, parentReturn));
        for (var entry : achievements.entrySet()) {
            var a = entry.getValue();
            if (a == null || a.mechanic() != entry.getKey() || a.support().renewedAt() < startedAt
                    || a.control() != null && a.control().appliedAt() < startedAt) throw invalid("Premature or foreign achievement");
            for (var h : a.hits()) if (h.at() < startedAt || h.target().equals(owner) || !events.add(h.event()))
                throw invalid("Replayed or premature paid achievement");
            if (a.control() != null && !events.add(a.control().event())) throw invalid("Replayed control observation");
        }
        if (achievements.size() == 3 && !portfolioReady()) throw invalid("The completed portfolio lacks three original hostile bodies");
        if (victory != null && (!portfolioReady() || victory.fatal().at() < lastAchievementAt()
                || victory.fatal().target().equals(owner))) throw invalid("Boss victory predates the earned portfolio");
        if (victory != null) {
            var matching = achievements.values().stream().flatMap(a -> a.hits().stream())
                    .filter(h -> h.event().equals(victory.fatal().event())).toList();
            if (matching.isEmpty() ? !events.add(victory.fatal().event()) : !matching.getFirst().equals(victory.fatal()))
                throw invalid("Reused or changed fatal paid observation");
            if (!events.add(victory.death()) || !events.add(victory.checkpoint())) throw invalid("Replayed native victory checkpoint");
        }
        if (completion != null && (victory == null || completion.at() < victory.confirmedAt()
                || completion.revision() > revision || events.contains(completion.receipt())
                || completion.receipt().equals(victory.death()) || completion.receipt().equals(victory.checkpoint())))
            throw invalid("Completion lacks original earned victory and checkpoint");
    }
    public UUID owner() { return owner; }
    public UUID identity() { return identity; }
    public UUID parentAttempt() { return parentAttempt; }
    public UUID parentReturn() { return parentReturn; }
    public long startedAt() { return startedAt; }
    public long revision() { return revision; }
    public Map<Mechanic, Achievement> achievements() { return achievements; }
    public java.util.Optional<Victory> victory() { return java.util.Optional.ofNullable(victory); }
    public java.util.Optional<Completion> completion() { return java.util.Optional.ofNullable(completion); }
    public boolean completed() { return completion != null; }
    public boolean portfolioReady() {
        return achievements.size() == 3 && achievements.values().stream().flatMap(a -> a.hits().stream())
                .map(Hit::target).distinct().count() >= 3;
    }
    public long lastAchievementAt() { return achievements.values().stream().mapToLong(Achievement::at).max().orElse(startedAt); }
    public boolean matches(LastJudgmentInheritance parent) {
        return parent != null && parent.returnedVictory() && owner.equals(parent.owner()) && parentAttempt.equals(parent.attempt())
                && parent.returned().filter(r -> parentReturn.equals(r.receipt()) && startedAt > r.at()).isPresent();
    }
    Set<UUID> originalEvents() {
        var events = new HashSet<UUID>(); events.add(identity);
        for (var a : achievements.values()) {
            for (var h : a.hits()) events.add(h.event());
            if (a.control() != null) events.add(a.control().event());
        }
        if (victory != null) { events.add(victory.fatal().event()); events.add(victory.death()); events.add(victory.checkpoint()); }
        if (completion != null) events.add(completion.receipt());
        return Set.copyOf(events);
    }
    Set<UUID> nativeCasts() {
        var casts = new HashSet<UUID>();
        for (var a : achievements.values()) {
            casts.add(a.support().cast());
            if (a.control() != null) casts.add(a.control().cast());
            for (var h : a.hits()) casts.add(h.cast());
        }
        if (victory != null) casts.add(victory.fatal().cast());
        return Set.copyOf(casts);
    }
    static JudgmentCompletion advance(RangedCompletionAchievements.NativeChange change, JudgmentCompletion before, long revision) {
        if (change == null || change.parent() == null || !change.parent().returnedVictory()) throw invalid("Original returned parent required");
        if (before != null && (!before.matches(change.parent()) || !before.identity.equals(change.identity()) || before.completed()))
            throw invalid("Foreign or terminal completion history");
        var achievements = new EnumMap<Mechanic, Achievement>(Mechanic.class);
        if (before != null) achievements.putAll(before.achievements);
        long started = before == null ? change.startedAt() : before.startedAt;
        Victory victory = before == null ? null : before.victory; Completion complete = null;
        switch (change.operation()) {
            case ACHIEVEMENT -> {
                var a = Objects.requireNonNull(change.achievement());
                if (victory != null || achievements.putIfAbsent(a.mechanic(), a) != null) throw invalid("Achievement already retained");
            }
            case VICTORY -> {
                if (before == null || victory != null || !before.portfolioReady()) throw invalid("Portfolio is not ready for victory");
                victory = Objects.requireNonNull(change.victory());
            }
            case COMPLETE -> {
                if (before == null || victory == null) throw invalid("No retained native victory");
                complete = new Completion(change.completionReceipt(), change.now(), revision);
            }
        }
        var result = new JudgmentCompletion(change.owner(), change.identity(), change.parent().attempt(),
                change.parent().returned().orElseThrow().receipt(), started, revision, achievements, victory, complete);
        if (!result.matches(change.parent())) throw invalid("Completion predates returned Partial");
        return result;
    }

    CompoundTag write() {
        var tag = new CompoundTag(); tag.putInt("schema", SCHEMA); tag.putInt("rules", RULES);
        tag.putUUID("owner", owner); tag.putUUID("identity", identity); tag.putUUID("parent_attempt", parentAttempt);
        tag.putUUID("parent_return", parentReturn); tag.putLong("started_at", startedAt); tag.putLong("revision", revision);
        var rows = new ListTag();
        for (var mechanic : Mechanic.values()) {
            var a = achievements.get(mechanic); if (a == null) continue;
            var row = new CompoundTag(); row.putString("mechanic", mechanic.name()); var hits = new ListTag();
            for (var h : a.hits()) hits.add(writeHit(h)); row.put("hits", hits);
            var support = new CompoundTag(); support.putUUID("source", a.support().source()); support.putUUID("cast", a.support().cast());
            support.putLong("renewed_at", a.support().renewedAt()); support.putInt("paid_mana", a.support().paidMana()); row.put("support", support);
            if (a.control() != null) {
                var c = a.control(); var control = new CompoundTag(); control.putUUID("event", c.event()); control.putUUID("source", c.source());
                control.putUUID("cast", c.cast()); control.putUUID("target", c.target()); control.putLong("applied_at", c.appliedAt());
                control.putLong("moved_at", c.movedAt()); control.putDouble("distance", c.distance()); row.put("control", control);
            }
            rows.add(row);
        }
        tag.put("achievements", rows);
        if (victory != null) {
            var v = new CompoundTag(); v.putUUID("death", victory.death()); v.put("fatal", writeHit(victory.fatal()));
            v.putLong("died_at", victory.diedAt()); v.putLong("confirmed_at", victory.confirmedAt());
            v.putLong("cleared_at", victory.clearedAt()); v.putUUID("checkpoint", victory.checkpoint()); tag.put("victory", v);
        }
        if (completion != null) {
            var c = new CompoundTag(); c.putUUID("receipt", completion.receipt()); c.putLong("at", completion.at());
            c.putLong("revision", completion.revision()); tag.put("completion", c);
        }
        return tag;
    }
    static JudgmentCompletion read(CompoundTag tag) {
        keys(tag, Set.of("schema", "rules", "owner", "identity", "parent_attempt", "parent_return", "started_at", "revision", "achievements"), Set.of("victory", "completion"));
        if (integer(tag, "schema") != SCHEMA || integer(tag, "rules") != RULES) throw invalid("Unknown Complete Authority rules");
        var rows = list(tag, "achievements", 3); var achievements = new EnumMap<Mechanic, Achievement>(Mechanic.class);
        for (var raw : rows) {
            var row = (CompoundTag) raw; keys(row, Set.of("mechanic", "hits", "support"), Set.of("control"));
            var mechanic = Mechanic.valueOf(string(row, "mechanic")); var hits = new ArrayList<Hit>();
            for (var h : list(row, "hits", 2)) hits.add(readHit((CompoundTag) h));
            var s = compound(row, "support"); keys(s, Set.of("source", "cast", "renewed_at", "paid_mana"), Set.of());
            var support = new Support(uuid(s, "source"), uuid(s, "cast"), number(s, "renewed_at"), integer(s, "paid_mana"));
            Control control = null;
            if (row.contains("control")) {
                var c = compound(row, "control"); keys(c, Set.of("event", "source", "cast", "target", "applied_at", "moved_at", "distance"), Set.of());
                control = new Control(uuid(c, "event"), uuid(c, "source"), uuid(c, "cast"), uuid(c, "target"), number(c, "applied_at"), number(c, "moved_at"), decimal(c, "distance"));
            }
            if (achievements.putIfAbsent(mechanic, new Achievement(mechanic, hits, support, control)) != null) throw invalid("Repeated technique achievement");
        }
        Victory victory = null; Completion completion = null;
        if (tag.contains("victory")) {
            var v = compound(tag, "victory"); keys(v, Set.of("death", "fatal", "died_at", "confirmed_at", "cleared_at", "checkpoint"), Set.of());
            victory = new Victory(uuid(v, "death"), readHit(compound(v, "fatal")), number(v, "died_at"), number(v, "confirmed_at"), number(v, "cleared_at"), uuid(v, "checkpoint"));
        }
        if (tag.contains("completion")) {
            var c = compound(tag, "completion"); keys(c, Set.of("receipt", "at", "revision"), Set.of());
            completion = new Completion(uuid(c, "receipt"), number(c, "at"), number(c, "revision"));
        }
        return new JudgmentCompletion(uuid(tag, "owner"), uuid(tag, "identity"), uuid(tag, "parent_attempt"), uuid(tag, "parent_return"),
                number(tag, "started_at"), number(tag, "revision"), achievements, victory, completion);
    }
    private static CompoundTag writeHit(Hit h) {
        var t = new CompoundTag(); t.putUUID("event", h.event()); t.putUUID("target", h.target()); t.putUUID("cast", h.cast());
        t.putUUID("source", h.source()); t.putString("attack", h.attack().name()); t.putString("ability", h.ability());
        t.putUUID("instance", h.instance()); t.putString("dimension", h.dimension()); t.putString("dungeon", h.dungeon());
        t.putString("encounter", h.encounter()); t.putLong("at", h.at()); t.putDouble("damage", h.damage()); return t;
    }
    private static Hit readHit(CompoundTag t) {
        keys(t, Set.of("event", "target", "cast", "source", "attack", "ability", "instance", "dimension", "dungeon", "encounter", "at", "damage"), Set.of());
        return new Hit(uuid(t, "event"), uuid(t, "target"), uuid(t, "cast"), uuid(t, "source"), Attack.valueOf(string(t, "attack")), string(t, "ability"),
                uuid(t, "instance"), string(t, "dimension"), string(t, "dungeon"), string(t, "encounter"), number(t, "at"), decimal(t, "damage"));
    }
    private static UUID identity(UUID id) { if (id == null || id.equals(new UUID(0, 0))) throw invalid("Missing original identity"); return id; }
    private static void id(String value) { if (value == null || !value.matches("[A-Za-z0-9_.:/-]{1,160}")) throw invalid("Invalid native identifier"); }
    private static void location(String value) { id(value); if (net.minecraft.resources.ResourceLocation.tryParse(value) == null) throw invalid("Invalid native location"); }
    private static void keys(CompoundTag t, Set<String> required, Set<String> optional) {
        if (t == null || !t.getAllKeys().containsAll(required) || t.getAllKeys().stream().anyMatch(k -> !required.contains(k) && !optional.contains(k))) throw invalid("Unknown completion fields");
    }
    private static void require(CompoundTag t, String key, int type) { if (!t.contains(key, type)) throw invalid("Wrong completion field type"); }
    private static CompoundTag compound(CompoundTag t, String key) { require(t, key, Tag.TAG_COMPOUND); return t.getCompound(key); }
    private static ListTag list(CompoundTag t, String key, int maximum) {
        require(t, key, Tag.TAG_LIST); var values = t.getList(key, Tag.TAG_COMPOUND);
        if (t.get(key) instanceof ListTag raw && (raw.size() > maximum || !raw.isEmpty() && raw.getElementType() != Tag.TAG_COMPOUND)) throw invalid("Invalid bounded completion list");
        return values;
    }
    private static UUID uuid(CompoundTag t, String key) { if (!t.hasUUID(key)) throw invalid("Invalid completion identity"); return identity(t.getUUID(key)); }
    private static String string(CompoundTag t, String key) { require(t, key, Tag.TAG_STRING); var value = t.getString(key); id(value); return value; }
    private static int integer(CompoundTag t, String key) { require(t, key, Tag.TAG_INT); return t.getInt(key); }
    private static long number(CompoundTag t, String key) { require(t, key, Tag.TAG_LONG); return t.getLong(key); }
    private static double decimal(CompoundTag t, String key) { require(t, key, Tag.TAG_DOUBLE); return t.getDouble(key); }
    private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }
}

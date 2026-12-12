package com.huntersandgates.policy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import static com.huntersandgates.policy.AuthorityLedger.*;

/** Strict bounded inline extension. Its caller preserves the entire world save on any decode failure. */
public final class AuthorityLedgerCodec {
    public static final String TAG_KEY = "authority_v1";
    private AuthorityLedgerCodec() {}

    public static CompoundTag write(AuthorityLedger ledger) {
        var tag = new CompoundTag(); tag.putInt("schema", ledger.schema()); tag.putLong("revision", ledger.revision());
        tag.put("settings", settings(ledger.settings()));
        tag.put("discoveries", list(ledger.discoveries(), d -> {
            var t = new CompoundTag(); t.put("provenance", provenance(d.provenance()));
            optional(t, "fragment", d.fragment()); optional(t, "transaction", d.transaction()); return t;
        }));
        tag.put("fragments", list(ledger.fragments(), f -> {
            var t = new CompoundTag(); t.putUUID("id", f.id()); t.putString("monarch", f.monarch());
            t.put("provenance", provenance(f.provenance())); t.put("custody", custody(f.custody()));
            t.putLong("revision", f.revision()); optional(t, "reservation", f.reservation());
            t.putBoolean("issued", f.issued()); t.putBoolean("consumed", f.consumed()); return t;
        }));
        tag.put("transactions", list(ledger.transactions(), tx -> {
            var t = new CompoundTag(); t.putUUID("id", tx.id()); t.putString("kind", tx.kind().name()); t.putUUID("fragment", tx.fragment());
            if (tx.from() != null) t.put("from", custody(tx.from())); if (tx.to() != null) t.put("to", custody(tx.to()));
            t.putLong("expected_revision", tx.expectedRevision()); optional(t, "attempt", tx.attempt()); t.putString("status", tx.status().name());
            optional(t, "native_receipt", tx.nativeReceipt()); t.putLong("started_at", tx.startedAt()); t.putLong("ended_at", tx.endedAt()); return t;
        }));
        tag.put("attempts", list(ledger.attempts(), a -> {
            var t = new CompoundTag(); t.putUUID("id", a.id()); t.putString("holder", a.holder().key());
            t.putString("monarch", a.monarch()); t.putString("stage", a.stage().name()); t.putUUID("fragment", a.fragment());
            t.putLong("started_at", a.startedAt()); t.putString("status", a.status().name()); t.putLong("ended_at", a.endedAt());
            optional(t, "consumed_by", a.consumedBy());
            t.put("facts", list(a.facts(), f -> {
                var value = new CompoundTag(); value.putUUID("event", f.event()); value.putString("objective", f.objective());
                value.putUUID("encounter", f.encounter()); optional(value, "target", f.target()); optional(value, "native_cast", f.nativeCast());
                value.putLong("tick", f.tick()); return value;
            }));
            var qualifying = new ListTag(); a.qualifyingFacts().stream().sorted().forEach(id -> {
                var value = new CompoundTag(); value.putUUID("event", id); qualifying.add(value);
            }); t.put("qualifying", qualifying); return t;
        }));
        var progress = new ListTag(); ledger.progress().values().stream()
                .sorted(java.util.Comparator.comparing((Progress p) -> p.holder().key()).thenComparing(Progress::monarch)).forEach(p -> {
                    var t = new CompoundTag(); t.putString("holder", p.holder().key()); t.putString("monarch", p.monarch());
                    t.putUUID("fragment", p.fragment()); t.putUUID("attunement", p.attunement());
                    optional(t, "partial", p.partial()); optional(t, "complete", p.complete()); progress.add(t);
                });
        tag.put("progress", progress);
        if (ledger.schema() >= 2) tag.put("last_judgments", list(ledger.lastJudgments(), LastJudgmentInheritance::write));
        if (ledger.schema() >= 3) tag.put("judgment_completions", list(ledger.judgmentCompletions(), JudgmentCompletion::write));
        if (ledger.schema() >= 4) tag.put("judgment_ascensions", list(ledger.judgmentAscensions(), JudgmentAscension::write));
        if (ledger.schema() >= 5) tag.put("monarch_journeys", list(ledger.monarchJourneys(), MonarchAuthorityJourney::write));
        return tag;
    }

    public static AuthorityLedger read(CompoundTag tag) {
        require(tag, "schema", Tag.TAG_INT); int schema = tag.getInt("schema");
        if (schema < 1 || schema > 5) throw invalid("Unknown Authority extension schema");
        keys(tag, schema == 1
                ? Set.of("schema", "revision", "settings", "discoveries", "fragments", "transactions", "attempts", "progress")
                : schema == 2 ? Set.of("schema", "revision", "settings", "discoveries", "fragments", "transactions", "attempts", "progress", "last_judgments")
                : schema == 3 ? Set.of("schema", "revision", "settings", "discoveries", "fragments", "transactions", "attempts", "progress", "last_judgments", "judgment_completions")
                : schema == 4 ? Set.of("schema", "revision", "settings", "discoveries", "fragments", "transactions", "attempts", "progress", "last_judgments", "judgment_completions", "judgment_ascensions")
                : Set.of("schema", "revision", "settings", "discoveries", "fragments", "transactions", "attempts", "progress", "last_judgments", "judgment_completions", "judgment_ascensions", "monarch_journeys"), Set.of());
        require(tag, "revision", Tag.TAG_LONG);
        var discoveries = new LinkedHashMap<UUID, Discovery>();
        for (var t : entries(tag, "discoveries", MAX_DISCOVERIES)) {
            keys(t, Set.of("provenance"), Set.of("fragment", "transaction"));
            var d = new Discovery(provenance(compound(t, "provenance")), optionalUuid(t, "fragment"), optionalUuid(t, "transaction"));
            put(discoveries, d.provenance().event(), d);
        }
        var fragments = new LinkedHashMap<UUID, Fragment>();
        for (var t : entries(tag, "fragments", MAX_FRAGMENTS)) {
            keys(t, Set.of("id", "monarch", "provenance", "custody", "revision", "issued", "consumed"), Set.of("reservation"));
            var f = new Fragment(uuid(t, "id"), string(t, "monarch"), provenance(compound(t, "provenance")), custody(compound(t, "custody")),
                    number(t, "revision"), optionalUuid(t, "reservation"), bool(t, "issued"), bool(t, "consumed"));
            put(fragments, f.id(), f);
        }
        var transactions = new LinkedHashMap<UUID, Transaction>();
        for (var t : entries(tag, "transactions", MAX_TRANSACTIONS)) {
            keys(t, Set.of("id", "kind", "fragment", "expected_revision", "status", "started_at", "ended_at"), Set.of("from", "to", "attempt", "native_receipt"));
            var tx = new Transaction(uuid(t, "id"), TxKind.valueOf(string(t, "kind")), uuid(t, "fragment"),
                    t.contains("from") ? custody(compound(t, "from")) : null, t.contains("to") ? custody(compound(t, "to")) : null,
                    number(t, "expected_revision"), optionalUuid(t, "attempt"), TxStatus.valueOf(string(t, "status")),
                    optionalUuid(t, "native_receipt"), number(t, "started_at"), number(t, "ended_at"));
            put(transactions, tx.id(), tx);
        }
        var attempts = new LinkedHashMap<UUID, Attempt>(); int totalFacts = 0;
        for (var t : entries(tag, "attempts", MAX_ATTEMPTS)) {
            keys(t, Set.of("id", "holder", "monarch", "stage", "fragment", "started_at", "facts", "status", "ended_at", "qualifying"), Set.of("consumed_by"));
            var facts = new LinkedHashMap<UUID, Fact>();
            for (var value : entries(t, "facts", MAX_FACTS_PER_ATTEMPT)) {
                if (++totalFacts > MAX_FACTS) throw invalid("Authority fact history is full");
                keys(value, Set.of("event", "objective", "encounter", "tick"), Set.of("target", "native_cast"));
                var f = new Fact(uuid(value, "event"), string(value, "objective"), uuid(value, "encounter"),
                        optionalUuid(value, "target"), optionalUuid(value, "native_cast"), number(value, "tick"));
                put(facts, f.event(), f);
            }
            var qualifying = new LinkedHashSet<UUID>();
            for (var value : entries(t, "qualifying", MAX_FACTS_PER_ATTEMPT)) {
                keys(value, Set.of("event"), Set.of()); if (!qualifying.add(uuid(value, "event"))) throw invalid("Duplicate qualifying event");
            }
            var a = new Attempt(uuid(t, "id"), PowerHolder.parse(string(t, "holder")), string(t, "monarch"), Stage.valueOf(string(t, "stage")),
                    uuid(t, "fragment"), number(t, "started_at"), facts, AttemptStatus.valueOf(string(t, "status")), number(t, "ended_at"),
                    qualifying, optionalUuid(t, "consumed_by"));
            put(attempts, a.id(), a);
        }
        var progress = new LinkedHashMap<Key, Progress>();
        for (var t : entries(tag, "progress", MAX_ATTEMPTS)) {
            keys(t, Set.of("holder", "monarch", "fragment", "attunement"), Set.of("partial", "complete"));
            var p = new Progress(PowerHolder.parse(string(t, "holder")), string(t, "monarch"), uuid(t, "fragment"),
                    uuid(t, "attunement"), optionalUuid(t, "partial"), optionalUuid(t, "complete"));
            put(progress, new Key(p.holder(), p.monarch()), p);
        }
        var lastJudgments = new LinkedHashMap<UUID, LastJudgmentInheritance>();
        if (schema >= 2) for (var t : entries(tag, "last_judgments", MAX_LAST_JUDGMENTS)) {
            var history = LastJudgmentInheritance.read(t); put(lastJudgments, history.attempt(), history);
        }
        var completions = new LinkedHashMap<UUID, JudgmentCompletion>();
        if (schema >= 3) for (var t : entries(tag, "judgment_completions", MAX_JUDGMENT_COMPLETIONS)) {
            var completion = JudgmentCompletion.read(t); put(completions, completion.owner(), completion);
        }
        var ascensions = new LinkedHashMap<UUID, JudgmentAscension>();
        if (schema >= 4) for (var t : entries(tag, "judgment_ascensions", MAX_JUDGMENT_ASCENSIONS)) {
            var ascension = JudgmentAscension.read(t); put(ascensions, ascension.attempt(), ascension);
        }
        var monarchs = new LinkedHashMap<UUID, MonarchAuthorityJourney>();
        if (schema >= 5) for (var t : entries(tag,"monarch_journeys",MAX_MONARCH_JOURNEYS)) {
            var h = MonarchAuthorityJourney.read(t); put(monarchs,h.attempt(),h);
        }
        return new AuthorityLedger(tag.getLong("revision"), settings(compound(tag, "settings")), fragments, transactions,
                discoveries, attempts, progress, schema, lastJudgments, completions, ascensions, monarchs);
    }

    private static CompoundTag settings(AuthoritySettings settings) {
        var t = new CompoundTag(); t.putBoolean("npc_fragments", settings.npcFragmentOwnership()); t.putBoolean("npc_trading", settings.npcTrading());
        t.putBoolean("npc_partial", settings.npcPartial()); t.putBoolean("npc_complete", settings.npcComplete());
        t.putInt("discovery_per_million", settings.discoveryChancePerMillion());
        var rules = new ListTag(); settings.npcAccess().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            var r = new CompoundTag(); r.putString("monarch", e.getKey()); r.putBoolean("fragments", e.getValue().fragments());
            r.putBoolean("trading", e.getValue().trading()); r.putBoolean("partial", e.getValue().partial()); r.putBoolean("complete", e.getValue().complete()); rules.add(r);
        }); t.put("npc_access", rules); return t;
    }
    private static AuthoritySettings settings(CompoundTag t) {
        keys(t, Set.of("npc_fragments", "npc_trading", "npc_partial", "npc_complete", "discovery_per_million", "npc_access"), Set.of());
        require(t, "discovery_per_million", Tag.TAG_INT); var rules = new LinkedHashMap<String, AuthoritySettings.NpcRule>();
        for (var r : entries(t, "npc_access", 9)) {
            keys(r, Set.of("monarch", "fragments", "trading", "partial", "complete"), Set.of());
            put(rules, string(r, "monarch"), new AuthoritySettings.NpcRule(bool(r, "fragments"), bool(r, "trading"), bool(r, "partial"), bool(r, "complete")));
        }
        return new AuthoritySettings(bool(t, "npc_fragments"), bool(t, "npc_trading"), bool(t, "npc_partial"), bool(t, "npc_complete"),
                t.getInt("discovery_per_million"), rules);
    }
    private static CompoundTag custody(Custody c) {
        var t = new CompoundTag(); t.putString("kind", c.kind().name()); t.putUUID("owner", c.owner()); t.putUUID("container", c.container()); return t;
    }
    private static Custody custody(CompoundTag t) {
        keys(t, Set.of("kind", "owner", "container"), Set.of());
        return new Custody(CustodyKind.valueOf(string(t, "kind")), uuid(t, "owner"), uuid(t, "container"));
    }
    private static CompoundTag provenance(Provenance p) {
        var t = new CompoundTag(); t.putUUID("event", p.event()); t.putString("source", p.source()); t.putString("dimension", p.dimension());
        t.putUUID("encounter", p.encounter()); t.putLong("tick", p.tick()); return t;
    }
    private static Provenance provenance(CompoundTag t) {
        keys(t, Set.of("event", "source", "dimension", "encounter", "tick"), Set.of());
        return new Provenance(uuid(t, "event"), string(t, "source"), string(t, "dimension"), uuid(t, "encounter"), number(t, "tick"));
    }
    private static <T> ListTag list(Map<UUID, T> values, java.util.function.Function<T, CompoundTag> encode) {
        var list = new ListTag(); values.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> list.add(encode.apply(e.getValue()))); return list;
    }
    private static java.util.List<CompoundTag> entries(CompoundTag parent, String key, int maximum) {
        require(parent, key, Tag.TAG_LIST); var list = (ListTag) parent.get(key);
        if (list.size() > maximum || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND) throw invalid("Invalid bounded Authority list: " + key);
        var result = new ArrayList<CompoundTag>(list.size()); for (var entry : list) result.add((CompoundTag) entry); return result;
    }
    private static void keys(CompoundTag tag, Set<String> required, Set<String> optional) {
        if (tag == null || !tag.getAllKeys().containsAll(required) || tag.getAllKeys().stream().anyMatch(k -> !required.contains(k) && !optional.contains(k)))
            throw invalid("Unknown or missing Authority fields");
    }
    private static CompoundTag compound(CompoundTag tag, String key) { require(tag, key, Tag.TAG_COMPOUND); return tag.getCompound(key); }
    private static String string(CompoundTag tag, String key) { require(tag, key, Tag.TAG_STRING); var s = tag.getString(key); if (s.length() > 160) throw invalid("Oversized Authority field"); return s; }
    private static long number(CompoundTag tag, String key) { require(tag, key, Tag.TAG_LONG); return tag.getLong(key); }
    private static boolean bool(CompoundTag tag, String key) { require(tag, key, Tag.TAG_BYTE); byte b = tag.getByte(key); if (b != 0 && b != 1) throw invalid("Invalid Authority Boolean"); return b == 1; }
    private static UUID uuid(CompoundTag tag, String key) { if (!tag.hasUUID(key)) throw invalid("Invalid Authority UUID: " + key); var id = tag.getUUID(key); AuthorityLedger.identity(id); return id; }
    private static UUID optionalUuid(CompoundTag tag, String key) { return tag.contains(key) ? uuid(tag, key) : null; }
    private static void optional(CompoundTag tag, String key, UUID id) { if (id != null) tag.putUUID(key, id); }
    private static void require(CompoundTag tag, String key, int type) { if (tag == null || !tag.contains(key, type)) throw invalid("Wrong Authority field type: " + key); }
    private static <K,V> void put(Map<K,V> map, K key, V value) { if (map.putIfAbsent(key, value) != null) throw invalid("Duplicate Authority record"); }
    private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }
}

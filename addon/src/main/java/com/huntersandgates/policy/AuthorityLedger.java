package com.huntersandgates.policy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Immutable history inside the existing world-power save. This owns no inventory, money, job, rank,
 * or combat resource. Trusted native adapters authenticate every discovery, custody observation and
 * trial fact before calling it. A PREPARED transaction must be durably saved before physical mutation;
 * a native transaction marker must then be observed before commit. Missing proof never licenses retry.
 */
public final class AuthorityLedger {
    public static final int MAX_FRAGMENTS = 4096, MAX_DISCOVERIES = 16384, MAX_TRANSACTIONS = 16384;
    public static final int MAX_ATTEMPTS = 8192, MAX_FACTS_PER_ATTEMPT = 128, MAX_FACTS = 65536;
    public static final int MAX_LAST_JUDGMENTS = 8192;
    public static final int MAX_JUDGMENT_COMPLETIONS = 8192, MAX_COMPLETION_EVENTS = 65536;
    public enum Stage { ATTUNED, PARTIAL, COMPLETE }
    public enum CustodyKind { PLAYER_INVENTORY, PLAYER_LOT, HUNTER_LOT, GUILD_LOT }
    public enum TxKind { ISSUE, TRANSFER, CONSUME }
    public enum TxStatus { PREPARED, COMMITTED, CANCELLED }
    public enum AttemptStatus { ACTIVE, COMPLETED, ABANDONED }

    public record Custody(CustodyKind kind, UUID owner, UUID container) {
        public Custody {
            Objects.requireNonNull(kind); identity(owner); identity(container);
            if (kind == CustodyKind.PLAYER_INVENTORY && !owner.equals(container)) throw invalid("Player inventory uses its original native player identity");
        }
        public Optional<PowerHolder> holder() {
            return switch (kind) {
                case PLAYER_INVENTORY, PLAYER_LOT -> Optional.of(PowerHolder.player(owner));
                case HUNTER_LOT -> Optional.of(PowerHolder.nativeHunter(owner));
                case GUILD_LOT -> Optional.empty();
            };
        }
    }
    public record Provenance(UUID event, String source, String dimension, UUID encounter, long tick) {
        public Provenance { identity(event); id(source); location(dimension); identity(encounter); nonnegative(tick); }
    }
    public record Discovery(Provenance provenance, UUID fragment, UUID transaction) {
        public Discovery {
            Objects.requireNonNull(provenance);
            if ((fragment == null) != (transaction == null)) throw invalid("Incomplete discovery outcome");
            if (fragment != null) { identity(fragment); identity(transaction); }
        }
        public boolean found() { return fragment != null; }
    }
    public record Fragment(UUID id, String monarch, Provenance provenance, Custody custody, long revision,
                           UUID reservation, boolean issued, boolean consumed) {
        public Fragment {
            identity(id); AuthorityLedger.monarch(monarch); Objects.requireNonNull(provenance); Objects.requireNonNull(custody); nonnegative(revision);
            if (reservation != null) identity(reservation);
            if (consumed && (!issued || reservation != null)) throw invalid("Invalid consumed fragment");
        }
        public boolean available() { return issued && !consumed && reservation == null; }
    }
    public record Transaction(UUID id, TxKind kind, UUID fragment, Custody from, Custody to,
                              long expectedRevision, UUID attempt, TxStatus status, UUID nativeReceipt,
                              long startedAt, long endedAt) {
        public Transaction {
            identity(id); Objects.requireNonNull(kind); identity(fragment); Objects.requireNonNull(status);
            nonnegative(expectedRevision); nonnegative(startedAt);
            if (kind == TxKind.ISSUE ? from != null || to == null || attempt != null
                    : kind == TxKind.TRANSFER ? from == null || to == null || from.equals(to) || attempt != null
                    : from == null || to != null || attempt == null) throw invalid("Invalid native custody transaction");
            if (attempt != null) identity(attempt);
            if (status == TxStatus.PREPARED ? endedAt != -1 || nativeReceipt != null
                    : endedAt < startedAt || (status == TxStatus.COMMITTED) != (nativeReceipt != null))
                throw invalid("Invalid transaction completion");
            if (nativeReceipt != null) identity(nativeReceipt);
        }
        public Custody source() { return from; }
        public Custody destination() { return to; }
        public long expectedFragmentRevision() { return expectedRevision; }
        public TxStatus state() { return status; }
    }
    /** Facts are native event observations, not client declarations or a Boolean entitlement. */
    public record Fact(UUID event, String objective, UUID encounter, UUID target, UUID nativeCast, long tick) {
        public Fact {
            identity(event); id(objective); identity(encounter); nonnegative(tick);
            if (target != null) identity(target);
            if (nativeCast != null) identity(nativeCast);
        }
    }
    public record Attempt(UUID id, PowerHolder holder, String monarch, Stage stage, UUID fragment,
                          long startedAt, Map<UUID, Fact> facts, AttemptStatus status, long endedAt,
                          Set<UUID> qualifyingFacts, UUID consumedBy) {
        public Attempt {
            identity(id); AuthorityLedger.holder(holder); AuthorityLedger.monarch(monarch); Objects.requireNonNull(stage); identity(fragment);
            nonnegative(startedAt); Objects.requireNonNull(status);
            if (facts == null || facts.size() > MAX_FACTS_PER_ATTEMPT || qualifyingFacts == null
                    || !facts.keySet().containsAll(qualifyingFacts)) throw invalid("Invalid Authority attempt facts");
            facts.forEach((key, fact) -> {
                if (fact == null || !key.equals(fact.event()) || fact.tick() < startedAt) throw invalid("Foreign or premature attempt fact");
            });
            if (status == AttemptStatus.ACTIVE ? endedAt != -1 || !qualifyingFacts.isEmpty() || consumedBy != null
                    : endedAt < startedAt || (status == AttemptStatus.COMPLETED
                        ? qualifyingFacts.isEmpty() || consumedBy == null : !qualifyingFacts.isEmpty() || consumedBy != null))
                throw invalid("Invalid Authority attempt completion");
            if (consumedBy != null) identity(consumedBy);
            if (endedAt >= 0 && facts.values().stream().anyMatch(f -> f.tick() > endedAt)) throw invalid("Fact after attempt end");
            facts = Map.copyOf(facts); qualifyingFacts = Set.copyOf(qualifyingFacts);
        }
    }
    public record Key(PowerHolder holder, String monarch) {
        public Key { AuthorityLedger.holder(holder); AuthorityLedger.monarch(monarch); }
    }
    public record Progress(PowerHolder holder, String monarch, UUID fragment, UUID attunement, UUID partial, UUID complete) {
        public Progress {
            AuthorityLedger.holder(holder); AuthorityLedger.monarch(monarch); identity(fragment); identity(attunement);
            if (partial != null) identity(partial);
            if (complete != null) { identity(complete); if (partial == null) throw invalid("Complete requires Partial Authority"); }
        }
        public Stage stage() { return complete != null ? Stage.COMPLETE : partial != null ? Stage.PARTIAL : Stage.ATTUNED; }
    }

    private final long revision;
    private final AuthoritySettings settings;
    private final Map<UUID, Fragment> fragments;
    private final Map<UUID, Transaction> transactions;
    private final Map<UUID, Discovery> discoveries;
    private final Map<UUID, Attempt> attempts;
    private final Map<Key, Progress> progress;
    private final int schema;
    private final Map<UUID, LastJudgmentInheritance> lastJudgments;
    private final Map<UUID, JudgmentCompletion> judgmentCompletions;
    // Derived from this immutable snapshot only; not a saved or independent discovery owner.
    private volatile Map<PowerHolder, List<KnownDiscovery>> knownDiscoveryIndex;

    public static AuthorityLedger empty() { return new AuthorityLedger(0, AuthoritySettings.defaults(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of()); }
    AuthorityLedger(long revision, AuthoritySettings settings, Map<UUID, Fragment> fragments,
                    Map<UUID, Transaction> transactions, Map<UUID, Discovery> discoveries,
                    Map<UUID, Attempt> attempts, Map<Key, Progress> progress) {
        this(revision, settings, fragments, transactions, discoveries, attempts, progress, 1, Map.of());
    }
    AuthorityLedger(long revision, AuthoritySettings settings, Map<UUID, Fragment> fragments,
                    Map<UUID, Transaction> transactions, Map<UUID, Discovery> discoveries,
                    Map<UUID, Attempt> attempts, Map<Key, Progress> progress, int schema,
                    Map<UUID, LastJudgmentInheritance> lastJudgments) {
        this(revision, settings, fragments, transactions, discoveries, attempts, progress, schema, lastJudgments, Map.of());
    }
    AuthorityLedger(long revision, AuthoritySettings settings, Map<UUID, Fragment> fragments,
                    Map<UUID, Transaction> transactions, Map<UUID, Discovery> discoveries,
                    Map<UUID, Attempt> attempts, Map<Key, Progress> progress, int schema,
                    Map<UUID, LastJudgmentInheritance> lastJudgments, Map<UUID, JudgmentCompletion> judgmentCompletions) {
        nonnegative(revision); this.revision = revision; this.settings = Objects.requireNonNull(settings);
        this.fragments = bounded(fragments, MAX_FRAGMENTS); this.transactions = bounded(transactions, MAX_TRANSACTIONS);
        this.discoveries = bounded(discoveries, MAX_DISCOVERIES); this.attempts = bounded(attempts, MAX_ATTEMPTS);
        this.progress = bounded(progress, MAX_ATTEMPTS);
        this.lastJudgments = bounded(lastJudgments, MAX_LAST_JUDGMENTS);
        this.judgmentCompletions = bounded(judgmentCompletions, MAX_JUDGMENT_COMPLETIONS);
        if (schema < 1 || schema > 3 || schema == 1 && !this.lastJudgments.isEmpty()
                || schema < 3 && !this.judgmentCompletions.isEmpty()) throw invalid("Unknown encounter history schema");
        this.schema = schema;
        validate();
    }
    public long revision() { return revision; }
    public AuthoritySettings settings() { return settings; }
    public Map<UUID, Fragment> fragments() { return fragments; }
    public Map<UUID, Transaction> transactions() { return transactions; }
    public Map<UUID, Discovery> discoveries() { return discoveries; }
    public Map<UUID, Attempt> attempts() { return attempts; }
    public Map<Key, Progress> progress() { return progress; }
    int schema() { return schema; }
    /** Immutable history only. No public DTO creates or advances an encounter award. */
    public Map<UUID, LastJudgmentInheritance> lastJudgments() { return lastJudgments; }
    public Map<UUID, JudgmentCompletion> judgmentCompletions() { return judgmentCompletions; }
    public Optional<LastJudgmentInheritance> lastJudgmentInheritance(PowerHolder holder) {
        if (holder == null || holder.kind() != PowerHolder.Kind.PLAYER) return Optional.empty();
        return lastJudgments.values().stream().filter(h -> h.owner().equals(holder.id()) && h.returnedVictory()).findFirst();
    }
    public boolean lastJudgmentReturnPending(PowerHolder holder) {
        return holder != null && holder.kind() == PowerHolder.Kind.PLAYER
                && lastJudgments.values().stream().anyMatch(h -> h.owner().equals(holder.id()) && h.returnPending());
    }
    /** Generic fragment transactions may retain these exact original objects, never import a decoded copy. */
    boolean preservesLastJudgmentHistory(AuthorityLedger next) {
        return next != null && schema == next.schema && lastJudgments.equals(next.lastJudgments)
                && judgmentCompletions.equals(next.judgmentCompletions);
    }
    AuthorityLedger advanceLastJudgment(com.huntersandgates.families.sans.ranged.RangedLastJudgmentTrial.NativeChange change) {
        if (change == null || !change.authenticates(change.server(), this)) throw invalid("No original current native encounter writer");
        long nextRevision = increment(revision);
        var history = copy(lastJudgments);
        history.put(change.attempt(), LastJudgmentInheritance.advance(change, history.get(change.attempt()), nextRevision));
        return new AuthorityLedger(nextRevision, settings, fragments, transactions, discoveries, attempts, progress,
                Math.max(2, schema), history, judgmentCompletions);
    }
    AuthorityLedger advanceJudgmentCompletion(com.huntersandgates.families.sans.ranged.RangedCompletionAchievements.NativeChange change) {
        if (change == null || !change.authenticates(change.server(), this)) throw invalid("No original current completion observer");
        long nextRevision = increment(revision); var history = copy(judgmentCompletions);
        history.put(change.owner(), JudgmentCompletion.advance(change, history.get(change.owner()), nextRevision));
        return new AuthorityLedger(nextRevision, settings, fragments, transactions, discoveries, attempts, progress,
                3, lastJudgments, history);
    }
    public Optional<Fragment> fragment(UUID id) { return Optional.ofNullable(fragments.get(id)); }

    /** Private historical projection. Committed original issuance, not present ownership,
     * is the sole discovery witness. No-drop, prepared and cancelled decisions are not knowledge. */
    public record KnownDiscovery(UUID event, String monarch, long discoveredAt) {}

    public List<KnownDiscovery> knownDiscoveries(PowerHolder finder) {
        if (finder == null || finder.kind() == PowerHolder.Kind.ENTITY_HUNTER) return List.of();
        var index = knownDiscoveryIndex;
        if (index == null) index = indexKnownDiscoveries();
        return index.getOrDefault(finder, List.of());
    }

    private synchronized Map<PowerHolder, List<KnownDiscovery>> indexKnownDiscoveries() {
        if (knownDiscoveryIndex != null) return knownDiscoveryIndex;
        Map<PowerHolder, java.util.ArrayList<KnownDiscovery>> grouped = new LinkedHashMap<>();
        for (var discovery : discoveries.values()) {
            if (!discovery.found()) continue;
            var tx = transactions.get(discovery.transaction());
            var fragment = fragments.get(discovery.fragment());
            if (tx == null || tx.kind() != TxKind.ISSUE || tx.state() != TxStatus.COMMITTED
                    || tx.nativeReceipt() == null || !tx.fragment().equals(discovery.fragment())
                    || fragment == null || !fragment.issued()
                    || !fragment.provenance().equals(discovery.provenance())) continue;
            var finder = tx.destination().holder().orElse(null);
            if (finder == null) continue;
            grouped.computeIfAbsent(finder, ignored -> new java.util.ArrayList<>())
                    .add(new KnownDiscovery(discovery.provenance().event(), fragment.monarch(), discovery.provenance().tick()));
        }
        Map<PowerHolder, List<KnownDiscovery>> indexed = new LinkedHashMap<>();
        grouped.forEach((finder, entries) -> indexed.put(finder, entries.stream()
                .sorted(java.util.Comparator.comparingLong(KnownDiscovery::discoveredAt).reversed()
                        .thenComparing(KnownDiscovery::event)).toList()));
        knownDiscoveryIndex = Map.copyOf(indexed);
        return knownDiscoveryIndex;
    }
    public Optional<Progress> progress(PowerHolder holder, String monarch) { return Optional.ofNullable(progress.get(new Key(holder, monarch))); }

    public AuthorityLedger withSettings(AuthoritySettings next) {
        return settings.equals(next) ? this : next(next, fragments, transactions, discoveries, attempts, progress);
    }
    public AuthorityLedger discoverNone(Provenance proof) {
        Objects.requireNonNull(proof); var proposed = new Discovery(proof, null, null);
        var old = discovery(proof); if (old != null) { same(old, proposed); return this; }
        var changed = copy(discoveries); changed.put(proof.event(), proposed);
        return next(settings, fragments, transactions, changed, attempts, progress);
    }
    public AuthorityLedger prepareDiscovery(Provenance proof, UUID fragment, String monarch, Custody destination, UUID transaction) {
        Objects.requireNonNull(proof); identity(fragment); monarch(monarch); Objects.requireNonNull(destination); identity(transaction);
        var proposed = new Discovery(proof, fragment, transaction); var old = discovery(proof);
        if (old != null) {
            same(old, proposed); var issued = required(fragments, fragment);
            if (!issued.monarch().equals(monarch) || !required(transactions, transaction).to().equals(destination)) throw invalid("Changed discovery replay");
            return this;
        }
        if (fragments.containsKey(fragment) || transactions.containsKey(transaction)) throw invalid("Reused fragment or transaction identity");
        var fs = copy(fragments); fs.put(fragment, new Fragment(fragment, monarch, proof, destination, 0, transaction, false, false));
        var ts = copy(transactions); ts.put(transaction, new Transaction(transaction, TxKind.ISSUE, fragment, null, destination,
                0, null, TxStatus.PREPARED, null, proof.tick(), -1));
        var ds = copy(discoveries); ds.put(proof.event(), proposed);
        return next(settings, fs, ts, ds, attempts, progress);
    }
    public AuthorityLedger prepareTransfer(UUID transaction, UUID fragment, long expectedFragmentRevision,
                                            Custody expectedSource, Custody destination, long tick) {
        var proposed = new Transaction(transaction, TxKind.TRANSFER, fragment, expectedSource, destination,
                expectedFragmentRevision, null, TxStatus.PREPARED, null, tick, -1);
        if (transactions.containsKey(transaction)) { samePreparation(required(transactions, transaction), proposed); return this; }
        var record = available(fragment, expectedFragmentRevision);
        if (!record.custody().equals(expectedSource) || activeAttunement(fragment)) throw invalid("Custody changed or attunement owns the fragment");
        if (tick < record.provenance().tick()) throw invalid("Transfer predates fragment");
        return reserve(record, proposed);
    }
    public AuthorityLedger prepareConsumption(UUID transaction, UUID fragment, long expectedFragmentRevision,
                                               UUID attunementAttempt, long tick) {
        var attempt = required(attempts, attunementAttempt); var record = required(fragments, fragment);
        var proposed = new Transaction(transaction, TxKind.CONSUME, fragment, record.custody(), null,
                expectedFragmentRevision, attunementAttempt, TxStatus.PREPARED, null, tick, -1);
        if (transactions.containsKey(transaction)) { samePreparation(required(transactions, transaction), proposed); return this; }
        record = available(fragment, expectedFragmentRevision);
        if (attempt.status() != AttemptStatus.ACTIVE || attempt.stage() != Stage.ATTUNED || !attempt.fragment().equals(fragment)
                || attempt.facts().isEmpty() || tick < attempt.startedAt() || attempt.facts().values().stream().anyMatch(f -> f.tick() > tick)
                || !record.custody().holder().filter(attempt.holder()::equals).isPresent()
                || !settings.permits(attempt.holder(), attempt.monarch(), Stage.ATTUNED)) throw invalid("No owned earned attunement ready for consumption");
        return reserve(record, proposed);
    }
    private AuthorityLedger reserve(Fragment record, Transaction transaction) {
        var fs = copy(fragments); fs.put(record.id(), new Fragment(record.id(), record.monarch(), record.provenance(), record.custody(),
                record.revision(), transaction.id(), record.issued(), false));
        var ts = copy(transactions); ts.put(transaction.id(), transaction);
        return next(settings, fs, ts, discoveries, attempts, progress);
    }
    public AuthorityLedger commit(UUID transaction, UUID nativeReceipt, long tick) {
        identity(nativeReceipt); var tx = required(transactions, transaction);
        if (tx.status() == TxStatus.COMMITTED) {
            if (!nativeReceipt.equals(tx.nativeReceipt()) || tick != tx.endedAt()) throw invalid("Changed committed receipt replay");
            return this;
        }
        if (tx.status() != TxStatus.PREPARED || tick < tx.startedAt()
                || transactions.values().stream().anyMatch(t -> nativeReceipt.equals(t.nativeReceipt()))) throw invalid("Invalid or replayed native transaction receipt");
        var record = required(fragments, tx.fragment());
        if (!transaction.equals(record.reservation()) || record.revision() != tx.expectedRevision()) throw invalid("Fragment reservation changed");
        var fs = copy(fragments); fs.put(record.id(), new Fragment(record.id(), record.monarch(), record.provenance(),
                tx.to() == null ? record.custody() : tx.to(), increment(record.revision()), null, true, tx.kind() == TxKind.CONSUME));
        var ts = copy(transactions); ts.put(transaction, terminal(tx, TxStatus.COMMITTED, nativeReceipt, tick));
        return next(settings, fs, ts, discoveries, attempts, progress);
    }
    /** Only after native recovery proves no movement/debit occurred; never a refund or retry instruction. */
    public AuthorityLedger cancel(UUID transaction, long tick) {
        var tx = required(transactions, transaction);
        if (tx.status() == TxStatus.CANCELLED) { if (tick != tx.endedAt()) throw invalid("Changed cancellation replay"); return this; }
        if (tx.status() != TxStatus.PREPARED || tick < tx.startedAt()) throw invalid("Cannot cancel a completed native transaction");
        var record = required(fragments, tx.fragment());
        if (!transaction.equals(record.reservation()) || record.revision() != tx.expectedRevision()) throw invalid("Fragment reservation changed");
        var fs = copy(fragments); fs.put(record.id(), new Fragment(record.id(), record.monarch(), record.provenance(), record.custody(),
                record.revision(), null, record.issued(), record.consumed()));
        var ts = copy(transactions); ts.put(transaction, terminal(tx, TxStatus.CANCELLED, null, tick));
        return next(settings, fs, ts, discoveries, attempts, progress);
    }
    public AuthorityLedger beginAttempt(UUID attempt, PowerHolder holder, String monarch, Stage stage, UUID fragment, long tick) {
        var proposed = new Attempt(attempt, holder, monarch, stage, fragment, tick, Map.of(), AttemptStatus.ACTIVE, -1, Set.of(), null);
        if (attempts.containsKey(attempt)) {
            var old = required(attempts, attempt);
            if (!old.holder().equals(holder) || !old.monarch().equals(monarch) || old.stage() != stage
                    || !old.fragment().equals(fragment) || old.startedAt() != tick) throw invalid("Changed attempt replay");
            return this;
        }
        var record = required(fragments, fragment); var key = new Key(holder, monarch); var previous = progress.get(key);
        if (!record.monarch().equals(monarch) || !settings.permits(holder, monarch, stage)
                || attempts.values().stream().anyMatch(a -> a.status() == AttemptStatus.ACTIVE
                    && (a.holder().equals(holder) && a.monarch().equals(monarch) || a.fragment().equals(fragment))))
            throw invalid("Authority identity, policy or active attempt conflict");
        if (stage == Stage.ATTUNED) {
            if (previous != null || !record.available() || !record.custody().holder().filter(holder::equals).isPresent()
                    || tick < record.provenance().tick()) throw invalid("Attunement requires the actual owned fragment");
        } else if (previous == null || !previous.fragment().equals(fragment) || !record.consumed()
                || previous.stage().ordinal() + 1 != stage.ordinal()
                || tick < required(attempts, previous.stage() == Stage.ATTUNED ? previous.attunement() : previous.partial()).endedAt())
            throw invalid("Authority stage requires the preceding distinct completed trial");
        var as = copy(attempts); as.put(attempt, proposed);
        return next(settings, fragments, transactions, discoveries, as, progress);
    }
    public AuthorityLedger recordFact(UUID attempt, Fact fact) {
        return recordFacts(attempt, List.of(Objects.requireNonNull(fact)));
    }
    /** One original observation may carry its exact payment and outcome together, under one durable CAS. */
    public AuthorityLedger recordFacts(UUID attempt, List<Fact> facts) {
        if (facts == null || facts.isEmpty() || facts.size() > 3) throw invalid("Invalid bounded native observation");
        var current = required(attempts, attempt); var fs = copy(current.facts());
        var supplied = new java.util.HashSet<UUID>(); boolean changed = false;
        for (var fact : facts) {
            if (fact == null || !supplied.add(fact.event())) throw invalid("Duplicate native observation batch");
            var old = fs.get(fact.event());
            if (old != null) { same(old, fact); continue; }
            if (fact.tick() < current.startedAt() || attempts.values().stream().anyMatch(a -> a.facts().containsKey(fact.event())))
                throw invalid("Premature or replayed Authority observation");
            fs.put(fact.event(), fact); changed = true;
        }
        if (!changed) return this;
        var fragment = required(fragments, current.fragment());
        if (current.status() != AttemptStatus.ACTIVE || !settings.permits(current.holder(), current.monarch(), current.stage())
                || current.stage() == Stage.ATTUNED && (fragment.reservation() != null || fragment.consumed()))
            throw invalid("Inactive, ineligible or replayed Authority observation");
        var as = copy(attempts); as.put(attempt, new Attempt(current.id(), current.holder(), current.monarch(), current.stage(), current.fragment(),
                current.startedAt(), fs, current.status(), -1, Set.of(), null));
        return next(settings, fragments, transactions, discoveries, as, progress);
    }
    /** Authored objective validation belongs to the trusted trial adapter, before this atomic historical award. */
    public AuthorityLedger completeAttempt(UUID attempt, Set<UUID> qualifyingFactEvents, UUID consumedByTransaction, long tick) {
        var current = required(attempts, attempt); Objects.requireNonNull(qualifyingFactEvents);
        if (current.status() == AttemptStatus.COMPLETED) {
            if (!current.qualifyingFacts().equals(qualifyingFactEvents) || !Objects.equals(current.consumedBy(), consumedByTransaction)
                    || current.endedAt() != tick) throw invalid("Changed Authority award replay");
            return this;
        }
        var consumed = required(transactions, consumedByTransaction); var record = required(fragments, current.fragment());
        if (current.status() != AttemptStatus.ACTIVE || !settings.permits(current.holder(), current.monarch(), current.stage())
                || qualifyingFactEvents.isEmpty() || !current.facts().keySet().containsAll(qualifyingFactEvents)
                || tick < current.startedAt() || current.facts().values().stream().anyMatch(f -> f.tick() > tick)
                || consumed.kind() != TxKind.CONSUME || consumed.status() != TxStatus.COMMITTED
                || !consumed.fragment().equals(current.fragment()) || consumed.endedAt() > tick || !record.consumed()
                || !consumed.from().holder().filter(current.holder()::equals).isPresent()) throw invalid("No matching consumed fragment and completed native facts");
        var key = new Key(current.holder(), current.monarch()); var before = progress.get(key); Progress next;
        if (current.stage() == Stage.ATTUNED) {
            if (before != null || !attempt.equals(consumed.attempt())) throw invalid("Attunement consumption belongs to another attempt");
            next = new Progress(current.holder(), current.monarch(), current.fragment(), attempt, null, null);
        } else {
            if (before == null || before.stage().ordinal() + 1 != current.stage().ordinal()
                    || !before.fragment().equals(current.fragment()) || !before.attunement().equals(consumed.attempt()))
                throw invalid("Missing prior Authority stage");
            next = new Progress(before.holder(), before.monarch(), before.fragment(), before.attunement(),
                    current.stage() == Stage.PARTIAL ? attempt : before.partial(), current.stage() == Stage.COMPLETE ? attempt : null);
        }
        var as = copy(attempts); as.put(attempt, new Attempt(current.id(), current.holder(), current.monarch(), current.stage(), current.fragment(),
                current.startedAt(), current.facts(), AttemptStatus.COMPLETED, tick, qualifyingFactEvents, consumedByTransaction));
        var ps = copy(progress); ps.put(key, next);
        return next(settings, fragments, transactions, discoveries, as, ps);
    }
    public AuthorityLedger abandonAttempt(UUID attempt, long tick) {
        var current = required(attempts, attempt);
        if (current.status() == AttemptStatus.ABANDONED) { if (tick != current.endedAt()) throw invalid("Changed abandonment replay"); return this; }
        if (current.status() != AttemptStatus.ACTIVE || tick < current.startedAt()
                || required(fragments, current.fragment()).reservation() != null) throw invalid("Attempt is terminal or has unsettled custody");
        var as = copy(attempts); as.put(attempt, new Attempt(current.id(), current.holder(), current.monarch(), current.stage(), current.fragment(),
                current.startedAt(), current.facts(), AttemptStatus.ABANDONED, tick, Set.of(), null));
        return next(settings, fragments, transactions, discoveries, as, progress);
    }

    private Discovery discovery(Provenance proof) {
        var sameEvent = discoveries.get(proof.event());
        if (sameEvent != null) { same(sameEvent.provenance(), proof); return sameEvent; }
        if (discoveries.values().stream().anyMatch(d -> d.provenance().source().equals(proof.source())
                && d.provenance().dimension().equals(proof.dimension()) && d.provenance().encounter().equals(proof.encounter())))
            throw invalid("The native encounter already has a durable discovery decision");
        return null;
    }
    private Fragment available(UUID id, long expected) {
        var record = required(fragments, id);
        if (!record.available() || record.revision() != expected || record.revision() == Long.MAX_VALUE) throw invalid("Fragment is unavailable or its custody changed");
        return record;
    }
    private boolean activeAttunement(UUID fragment) {
        return attempts.values().stream().anyMatch(a -> a.fragment().equals(fragment) && a.stage() == Stage.ATTUNED && a.status() == AttemptStatus.ACTIVE);
    }
    private static Transaction terminal(Transaction tx, TxStatus status, UUID receipt, long tick) {
        return new Transaction(tx.id(), tx.kind(), tx.fragment(), tx.from(), tx.to(), tx.expectedRevision(), tx.attempt(), status, receipt, tx.startedAt(), tick);
    }
    private static void samePreparation(Transaction old, Transaction proposed) {
        same(new Transaction(old.id(), old.kind(), old.fragment(), old.from(), old.to(), old.expectedRevision(), old.attempt(),
                TxStatus.PREPARED, null, old.startedAt(), -1), proposed);
    }
    private AuthorityLedger next(AuthoritySettings settings, Map<UUID, Fragment> fs, Map<UUID, Transaction> ts,
                                  Map<UUID, Discovery> ds, Map<UUID, Attempt> as, Map<Key, Progress> ps) {
        return new AuthorityLedger(increment(revision), settings, fs, ts, ds, as, ps, schema, lastJudgments, judgmentCompletions);
    }

    private void validate() {
        var nativeReceipts = new java.util.HashSet<UUID>(); var factEvents = new java.util.HashSet<UUID>();
        var discoverySources = new java.util.HashSet<List<Object>>();
        var custodyHistory = new LinkedHashMap<UUID, java.util.List<Transaction>>();
        for (var tx : transactions.values()) custodyHistory.computeIfAbsent(tx.fragment(), ignored -> new java.util.ArrayList<>()).add(tx);
        for (var entry : discoveries.entrySet()) {
            var d = entry.getValue(); if (!entry.getKey().equals(d.provenance().event())) throw invalid("Discovery key mismatch");
            if (!discoverySources.add(List.of(d.provenance().source(), d.provenance().dimension(), d.provenance().encounter()))) throw invalid("Repeated discovery encounter");
            if (d.found()) {
                var f = required(fragments, d.fragment()); var tx = required(transactions, d.transaction());
                if (!f.provenance().equals(d.provenance()) || tx.kind() != TxKind.ISSUE || !tx.fragment().equals(f.id())) throw invalid("Discovery has foreign issuance");
            }
        }
        for (var entry : fragments.entrySet()) {
            var f = entry.getValue(); if (!entry.getKey().equals(f.id())) throw invalid("Fragment key mismatch");
            var d = required(discoveries, f.provenance().event());
            if (!f.id().equals(d.fragment()) || !f.provenance().equals(d.provenance())) throw invalid("Unproven fragment");
            var issue = required(transactions, d.transaction());
            validateCustody(f, issue, required(custodyHistory, f.id()));
            if (f.reservation() != null) {
                var tx = required(transactions, f.reservation());
                if (tx.status() != TxStatus.PREPARED || !tx.fragment().equals(f.id()) || tx.expectedRevision() != f.revision()) throw invalid("Foreign fragment reservation");
            }
        }
        for (var entry : transactions.entrySet()) {
            var tx = entry.getValue(); var f = required(fragments, tx.fragment());
            if (!entry.getKey().equals(tx.id())) throw invalid("Transaction key mismatch");
            if (tx.status() == TxStatus.PREPARED && !tx.id().equals(f.reservation())) throw invalid("Unbound transaction reservation");
            if (tx.nativeReceipt() != null && !nativeReceipts.add(tx.nativeReceipt())) throw invalid("Repeated native receipt");
            if (tx.kind() == TxKind.CONSUME) {
                var a = required(attempts, tx.attempt());
                if (a.stage() != Stage.ATTUNED || !a.fragment().equals(tx.fragment()) || !tx.from().holder().filter(a.holder()::equals).isPresent()
                        || tx.startedAt() < a.startedAt() || a.facts().values().stream().noneMatch(fact -> fact.tick() <= tx.startedAt())
                        || tx.status() != TxStatus.CANCELLED && a.facts().values().stream().anyMatch(fact -> fact.tick() > tx.startedAt())
                        || tx.status() == TxStatus.PREPARED && a.status() != AttemptStatus.ACTIVE
                        || a.endedAt() >= 0 && tx.endedAt() > a.endedAt())
                    throw invalid("Consumption has foreign attunement");
            }
        }
        var active = new java.util.HashSet<Key>(); var activeFragments = new java.util.HashSet<UUID>();
        for (var entry : attempts.entrySet()) {
            var a = entry.getValue(); var f = required(fragments, a.fragment());
            if (!entry.getKey().equals(a.id()) || !f.monarch().equals(a.monarch())) throw invalid("Attempt identity mismatch");
            var issue = required(transactions, required(discoveries, f.provenance().event()).transaction());
            if (!f.issued() || a.startedAt() < issue.endedAt()) throw invalid("Attempt predates actual fragment materialization");
            if (a.status() == AttemptStatus.ACTIVE && (!active.add(new Key(a.holder(), a.monarch())) || !activeFragments.add(a.fragment())))
                throw invalid("Overlapping Authority attempts");
            var preceding = progress.get(new Key(a.holder(), a.monarch()));
            if (a.stage() == Stage.ATTUNED) {
                if (!ownedDuringAttunement(a, required(custodyHistory, f.id()), issue)) throw invalid("Attunement lacks historical native custody");
                if (a.status() == AttemptStatus.ACTIVE && (preceding != null || !f.custody().holder().filter(a.holder()::equals).isPresent()
                        || f.reservation() != null && (required(transactions, f.reservation()).kind() != TxKind.CONSUME
                            || !a.id().equals(required(transactions, f.reservation()).attempt()))
                        || f.consumed() && custodyHistory.get(f.id()).stream().noneMatch(tx -> tx.kind() == TxKind.CONSUME
                            && tx.status() == TxStatus.COMMITTED && a.id().equals(tx.attempt()))))
                    throw invalid("Active attunement no longer owns its fragment");
            } else {
                UUID before = preceding == null ? null : a.stage() == Stage.PARTIAL ? preceding.attunement() : preceding.partial();
                if (before == null || !preceding.fragment().equals(a.fragment()) || required(attempts, before).endedAt() > a.startedAt()
                        || a.status() == AttemptStatus.ACTIVE && preceding.stage().ordinal() + 1 != a.stage().ordinal())
                    throw invalid("Authority attempt lacks its preceding completed stage");
            }
            for (UUID event : a.facts().keySet()) if (!factEvents.add(event)) throw invalid("Replayed native trial fact");
            if (a.status() == AttemptStatus.COMPLETED) {
                var tx = required(transactions, a.consumedBy());
                if (tx.status() != TxStatus.COMMITTED || tx.kind() != TxKind.CONSUME || !tx.fragment().equals(a.fragment())
                        || !tx.from().holder().filter(a.holder()::equals).isPresent() || tx.endedAt() > a.endedAt()) throw invalid("Unfunded completed Authority attempt");
            }
        }
        if (factEvents.size() > MAX_FACTS) throw invalid("Authority fact history is full");
        for (var entry : progress.entrySet()) {
            var p = entry.getValue(); if (!entry.getKey().equals(new Key(p.holder(), p.monarch()))) throw invalid("Progress key mismatch");
            verifyStage(p, p.attunement(), Stage.ATTUNED);
            if (p.partial() != null) verifyStage(p, p.partial(), Stage.PARTIAL);
            if (p.complete() != null) verifyStage(p, p.complete(), Stage.COMPLETE);
        }
        for (var a : attempts.values()) if (a.status() == AttemptStatus.COMPLETED) {
            var p = required(progress, new Key(a.holder(), a.monarch()));
            if (!(a.id().equals(p.attunement()) || a.id().equals(p.partial()) || a.id().equals(p.complete()))) throw invalid("Unreferenced Authority award");
        }
        validateLastJudgments(nativeReceipts, factEvents);
    }
    private void validateLastJudgments(Set<UUID> nativeReceipts, Set<UUID> factEvents) {
        var originalEvents = new java.util.HashSet<UUID>(nativeReceipts);
        originalEvents.addAll(factEvents); originalEvents.addAll(discoveries.keySet());
        originalEvents.addAll(transactions.keySet()); originalEvents.addAll(attempts.keySet());
        for (var attempt : attempts.values()) for (var fact : attempt.facts().values())
            if (fact.nativeCast() != null) originalEvents.add(fact.nativeCast());
        var pending = new java.util.HashSet<UUID>(); var awarded = new java.util.HashSet<UUID>();
        var sessionOwners = new java.util.HashMap<UUID, UUID>();
        var histories = new java.util.HashMap<UUID, java.util.List<LastJudgmentInheritance>>();
        for (var entry : lastJudgments.entrySet()) {
            var h = entry.getValue();
            if (h == null || !entry.getKey().equals(h.attempt()) || h.reservedRevision() > revision
                    || h.returned().filter(r -> r.revision() > revision).isPresent()) throw invalid("Foreign encounter checkpoint revision");
            for (var event : h.originalEvents()) if (!originalEvents.add(event)) throw invalid("Replayed Last Judgment original event");
            var sessionOwner = sessionOwners.putIfAbsent(h.session(), h.owner());
            if (sessionOwner != null && !sessionOwner.equals(h.owner())) throw invalid("Foreign Last Judgment native session");
            if (h.returnPending() && !pending.add(h.owner()) || h.returnedVictory() && !awarded.add(h.owner()))
                throw invalid("Repeated active encounter or Last Judgment inheritance");
            histories.computeIfAbsent(h.owner(), ignored -> new java.util.ArrayList<>()).add(h);
        }
        if (sessionOwners.keySet().stream().anyMatch(originalEvents::contains)) throw invalid("Native session reused as a Last Judgment event");
        for (var history : histories.values()) {
            history.sort(java.util.Comparator.comparingLong(LastJudgmentInheritance::reservedRevision));
            LastJudgmentInheritance previous = null;
            for (var h : history) {
                if (previous != null && (previous.returnPending() || previous.returnedVictory()
                        || h.reservedRevision() <= previous.returned().orElseThrow().revision()
                        || h.admittedAt() < previous.returned().orElseThrow().at()))
                    throw invalid("Overlapping or repeated Last Judgment encounter");
                previous = h;
            }
        }
        int completionEvents = 0; var castOwners = new java.util.HashMap<UUID, UUID>();
        for (var entry : judgmentCompletions.entrySet()) {
            var completion = entry.getValue();
            if (completion == null || !entry.getKey().equals(completion.owner()) || completion.revision() > revision
                    || !completion.matches(lastJudgments.get(completion.parentAttempt())))
                throw invalid("Complete Authority has no exact original returned parent");
            for (var event : completion.originalEvents()) {
                if (!originalEvents.add(event)) throw invalid("Replayed Complete Authority native event");
                if (++completionEvents > MAX_COMPLETION_EVENTS) throw invalid("Complete Authority history is full");
            }
            for (var cast : completion.nativeCasts()) {
                var previousOwner = castOwners.putIfAbsent(cast, completion.owner());
                if (previousOwner != null && !previousOwner.equals(completion.owner())) throw invalid("Foreign paid completion source");
            }
        }
        if (castOwners.keySet().stream().anyMatch(originalEvents::contains)) throw invalid("Native cast reused as an earned event");
    }
    private void verifyStage(Progress p, UUID id, Stage stage) {
        var a = required(attempts, id); var tx = required(transactions, a.consumedBy());
        if (a.status() != AttemptStatus.COMPLETED || a.stage() != stage || !a.holder().equals(p.holder()) || !a.monarch().equals(p.monarch())
                || !a.fragment().equals(p.fragment()) || !tx.attempt().equals(p.attunement())) throw invalid("Invalid Authority stage provenance");
    }
    /** Every physical revision has one ordered native receipt; forged custody cannot be repaired by a plausible final tag. */
    private static void validateCustody(Fragment fragment, Transaction issue, java.util.List<Transaction> history) {
        if (issue.kind() != TxKind.ISSUE || issue.expectedRevision() != 0 || issue.startedAt() != fragment.provenance().tick()
                || history.stream().filter(tx -> tx.kind() == TxKind.ISSUE).count() != 1)
            throw invalid("Fragment has no single original issuance");
        if (issue.status() != TxStatus.COMMITTED) {
            if (history.size() != 1 || fragment.issued() || fragment.consumed() || fragment.revision() != 0
                    || !fragment.custody().equals(issue.to())
                    || !Objects.equals(fragment.reservation(), issue.status() == TxStatus.PREPARED ? issue.id() : null))
                throw invalid("Unmaterialized fragment has impossible custody");
            return;
        }
        var byRevision = new java.util.TreeMap<Long, java.util.List<Transaction>>();
        for (var tx : history) if (tx != issue)
            byRevision.computeIfAbsent(tx.expectedRevision(), ignored -> new java.util.ArrayList<>()).add(tx);
        long revision = 1, arrivedAt = issue.endedAt(); Custody custody = issue.to(); boolean consumed = false; UUID pending = null;
        for (var entry : byRevision.entrySet()) {
            if (entry.getKey() != revision || consumed || pending != null) throw invalid("Discontinuous fragment custody history");
            var cancelled = new java.util.ArrayList<Transaction>(); Transaction terminal = null;
            for (var tx : entry.getValue()) {
                if (tx.kind() == TxKind.ISSUE || !custody.equals(tx.from()) || tx.startedAt() < arrivedAt)
                    throw invalid("Foreign or premature native custody transaction");
                if (tx.status() == TxStatus.CANCELLED) cancelled.add(tx);
                else { if (terminal != null) throw invalid("Two transactions spend the same fragment revision"); terminal = tx; }
            }
            cancelled.sort(java.util.Comparator.comparingLong(Transaction::startedAt).thenComparingLong(Transaction::endedAt));
            for (var tx : cancelled) {
                if (tx.startedAt() < arrivedAt) throw invalid("Overlapping native custody reservations");
                arrivedAt = tx.endedAt();
            }
            if (terminal != null) {
                if (terminal.startedAt() < arrivedAt) throw invalid("Native custody reservation predates cancellation");
                if (terminal.status() == TxStatus.PREPARED) pending = terminal.id();
                else {
                    revision = increment(revision); arrivedAt = terminal.endedAt(); consumed = terminal.kind() == TxKind.CONSUME;
                    if (terminal.to() != null) custody = terminal.to();
                }
            }
        }
        if (!fragment.issued() || fragment.revision() != revision || !fragment.custody().equals(custody)
                || fragment.consumed() != consumed || !Objects.equals(fragment.reservation(), pending))
            throw invalid("Fragment state disagrees with original native custody receipts");
    }
    private static boolean ownedDuringAttunement(Attempt attempt, java.util.List<Transaction> history, Transaction issue) {
        long lastFact = attempt.facts().values().stream().mapToLong(Fact::tick).max().orElse(attempt.startedAt());
        long arrivedAt = issue.endedAt(); Custody custody = issue.to();
        var commits = history.stream().filter(tx -> tx.kind() != TxKind.ISSUE && tx.status() == TxStatus.COMMITTED)
                .sorted(java.util.Comparator.comparingLong(Transaction::expectedRevision)).toList();
        for (var tx : commits) {
            if (attempt.startedAt() >= arrivedAt && lastFact <= tx.startedAt()
                    && custody.holder().filter(attempt.holder()::equals).isPresent()) return true;
            if (tx.kind() == TxKind.CONSUME) return false;
            custody = tx.to(); arrivedAt = tx.endedAt();
        }
        return attempt.startedAt() >= arrivedAt && custody.holder().filter(attempt.holder()::equals).isPresent();
    }
    static void identity(UUID id) { if (id == null || id.equals(new UUID(0, 0))) throw invalid("A stable nonzero identity is required"); }
    static void holder(PowerHolder holder) { if (holder == null || holder.kind() == PowerHolder.Kind.ENTITY_HUNTER) throw invalid("A durable player or native Hunter is required"); identity(holder.id()); }
    static void monarch(String id) { if (id == null || !AuthoritySettings.IDENTITIES.contains(id)) throw invalid("Unknown Monarch Authority"); }
    static void id(String id) { if (id == null || !id.matches("[a-z][a-z0-9_.:/-]{0,127}")) throw invalid("Invalid Authority source or objective"); }
    static void location(String id) { if (id == null || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || id.length() > 128) throw invalid("Invalid native dimension"); }
    private static void nonnegative(long n) { if (n < 0) throw invalid("Negative Authority history"); }
    private static long increment(long n) { if (n == Long.MAX_VALUE) throw new IllegalStateException("Authority revision is exhausted and preserved"); return n + 1; }
    private static <K,V> Map<K,V> bounded(Map<K,V> map, int maximum) { if (map == null || map.size() > maximum) throw invalid("Authority history is full"); return Map.copyOf(map); }
    private static <K,V> LinkedHashMap<K,V> copy(Map<K,V> map) { return new LinkedHashMap<>(map); }
    private static <K,V> V required(Map<K,V> map, K key) { var value = map.get(key); if (value == null) throw invalid("Missing Authority history record"); return value; }
    private static void same(Object old, Object next) { if (!Objects.equals(old, next)) throw invalid("Conflicting Authority history replay"); }
    private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }
}

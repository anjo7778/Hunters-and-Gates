package com.huntersandgates.destruction;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Pure, bounded journal for actual block mutations. It never creates money, loads chunks,
 * declares a threat cleared or edits a world. The runtime records before writing, then
 * confirms the write. External edits permanently invalidate that entry's repair claim.
 * Minecraft chunk storage and SavedData are not a cross-file crash transaction.
 */
public final class DestructionLedger {
    public static final int SCHEMA = 1;
    public static final int MAX_ENTRIES = 8192, MAX_FRACTURES = 4096, MAX_ATTACKS = 8192;
    public static final int MAX_JOBS = 256, MAX_STRING_BYTES = 2048;
    public static final int MAX_RECEIPTS = 2 * MAX_ENTRIES + 2 * MAX_JOBS;
    public static final int MAX_BYTES = 16 * 1024 * 1024;
    public static final long ATTACK_MEMORY_TICKS = 1200, FRACTURE_MEMORY_TICKS = 2400;
    public static final long MAX_MONEY = 1_000_000_000_000L;
    private static final int MAGIC = 0x4847444a;

    public enum Status { STAGED, DAMAGED, RESTORED, CONFLICT }
    public record Key(String dimension, long position) implements Comparable<Key> {
        public Key {
            Objects.requireNonNull(dimension, "dimension");
            if (dimension.length() > 256 || !dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
                throw new IllegalArgumentException("Invalid destruction dimension");
        }
        @Override public int compareTo(Key other) {
            int dimensionOrder = dimension.compareTo(other.dimension);
            return dimensionOrder != 0 ? dimensionOrder : Long.compare(position, other.position);
        }
    }
    public record Entry(long id, UUID incident, UUID actor, Key key, String original, String damaged,
                        long createdTick, long lastDamageTick, Status status) {
        public Entry {
            Objects.requireNonNull(incident, "incident"); Objects.requireNonNull(actor, "actor");
            Objects.requireNonNull(key, "key"); Objects.requireNonNull(status, "status");
            stateString(original); stateString(damaged);
            if (id <= 0 || createdTick < 0 || lastDamageTick < createdTick || original.equals(damaged))
                throw new IllegalArgumentException("Invalid destruction entry");
        }
        public boolean active() { return status == Status.STAGED || status == Status.DAMAGED; }
        /** Alias useful for the last observed change without exposing mutable records. */
        public long tick() { return lastDamageTick; }
    }
    public record Fracture(Key key, String original, double damage, double resistance, long tick) {
        public Fracture {
            Objects.requireNonNull(key, "key"); stateString(original);
            if (!Double.isFinite(damage) || !Double.isFinite(resistance) || damage <= 0
                    || resistance <= 0 || damage >= resistance || tick < 0)
                throw new IllegalArgumentException("Invalid partial block damage");
        }
    }
    public record Progress(int staged, int damaged, int restored, int conflicts) {
        public int pending() { return staged + damaged; }
        public int total() { return staged + damaged + restored + conflicts; }
    }
    /** Credits are receipts of native transfers, not a separate spendable player currency. */
    public record RepairJob(UUID id, UUID incident, UUID funder, long credited, long spent,
                            long refunded, long cursor, boolean closed) {
        public RepairJob {
            Objects.requireNonNull(id, "id"); Objects.requireNonNull(incident, "incident");
            Objects.requireNonNull(funder, "funder");
            if (credited < 0 || credited > MAX_MONEY || spent < 0 || spent > credited
                    || refunded < 0 || refunded > credited - spent || cursor < 0)
                throw new IllegalArgumentException("Invalid reconstruction funding");
        }
        public long available() { return credited - spent - refunded; }
    }
    public record FractureExpiry(int inspected, List<Fracture> expired) {
        public FractureExpiry {
            expired = List.copyOf(expired);
            if (inspected < 0 || expired.size() > inspected) throw new IllegalArgumentException("Invalid fracture expiry result");
        }
    }
    private record Attack(UUID id, long tick) {}
    private record Receipt(UUID job, long amount, boolean refund) {}

    private DestructionPolicy policy;
    private long nextId = 1, changes, attackClock;
    private Key fractureCursor;
    private final TreeMap<Long, Entry> entries = new TreeMap<>();
    private final Map<Key, Long> latest = new HashMap<>();
    private final TreeMap<Key, Fracture> fractures = new TreeMap<>();
    private final TreeMap<UUID, Long> attacks = new TreeMap<>();
    private final ArrayDeque<Attack> attackExpiry = new ArrayDeque<>();
    private final TreeMap<UUID, RepairJob> jobs = new TreeMap<>();
    private final TreeMap<UUID, Receipt> receipts = new TreeMap<>();
    // Conservative codec accounting avoids admitting state which cannot later be saved.
    private long estimatedBytes = 256;

    public DestructionLedger() { this(DestructionPolicy.defaults()); }
    public DestructionLedger(DestructionPolicy policy) { this.policy = Objects.requireNonNull(policy); }
    public DestructionPolicy policy() { return policy; }
    public void policy(DestructionPolicy next) {
        Objects.requireNonNull(next);
        if (!policy.equals(next)) { policy = next; changed(); }
    }
    public long changes() { return changes; }
    public List<Entry> entries() { return List.copyOf(entries.values()); }
    /** Ordered, non-wrapping observation batch; it cannot advance any journal work. */
    public List<Entry> entriesAfter(long cursor, int limit) {
        if (cursor < 0 || limit < 0 || limit > 32) throw new IllegalArgumentException("Invalid journal observation bound");
        var result = new ArrayList<Entry>();
        var next = entries.higherEntry(cursor);
        while (next != null && result.size() < limit) {
            result.add(next.getValue()); next = entries.higherEntry(next.getKey());
        }
        return List.copyOf(result);
    }
    public long lastEntryId() { return entries.isEmpty() ? 0 : entries.lastKey(); }
    public Optional<Entry> entry(long id) { return Optional.ofNullable(entries.get(id)); }
    public Optional<Entry> entry(Key key) {
        Long id = latest.get(Objects.requireNonNull(key));
        return id == null ? Optional.empty() : Optional.ofNullable(entries.get(id));
    }
    public Optional<Entry> activeEntry(Key key) { return entry(key).filter(Entry::active); }
    public List<Fracture> fractures() { return List.copyOf(fractures.values()); }
    public Optional<Fracture> fracture(Key key) { return Optional.ofNullable(fractures.get(key)); }
    public List<RepairJob> jobs() { return List.copyOf(jobs.values()); }
    public Optional<RepairJob> job(UUID id) { return Optional.ofNullable(jobs.get(id)); }
    public List<UUID> incidents() {
        var result = new TreeSet<UUID>();
        for (Entry entry : entries.values()) result.add(entry.incident());
        return List.copyOf(result);
    }

    /** Empty means capacity or an already-owned cell; no original snapshot is overwritten. */
    public Optional<Entry> stageDamage(UUID incident, UUID actor, Key key, String original, String damaged, long tick) {
        if (tick < 0) throw new IllegalArgumentException("Negative destruction tick");
        Objects.requireNonNull(key);
        if (activeEntry(key).isPresent() || entries.size() >= MAX_ENTRIES || nextId == Long.MAX_VALUE)
            return Optional.empty();
        Entry candidate = new Entry(nextId, incident, actor, key, original, damaged, tick, tick, Status.STAGED);
        long weight = weight(candidate);
        if (!roomForNonRepair(weight)) return Optional.empty();
        entries.put(nextId, candidate); latest.put(key, nextId); nextId++;
        estimatedBytes += weight; removeFracture(key); changed();
        return Optional.of(candidate);
    }
    public boolean confirmDamage(long id) {
        Entry entry = entries.get(id);
        if (entry == null || entry.status() != Status.STAGED) return false;
        replace(entry, Status.DAMAGED, entry.lastDamageTick()); changed(); return true;
    }
    /** Only an uncommitted mutation may be canceled; confirmed damage retains its history. */
    public boolean cancelDamage(long id) {
        Entry entry = entries.get(id);
        if (entry == null || entry.status() != Status.STAGED) return false;
        entries.remove(id); estimatedBytes -= weight(entry); repairLatest(entry.key()); changed(); return true;
    }
    public boolean markRestored(long id) {
        Entry entry = entries.get(id);
        if (entry == null || entry.status() != Status.DAMAGED) return false;
        replace(entry, Status.RESTORED, entry.lastDamageTick()); removeFracture(entry.key()); changed(); return true;
    }
    public boolean markConflict(long id, long tick) {
        if (tick < 0) throw new IllegalArgumentException("Negative edit tick");
        Entry entry = entries.get(id);
        if (entry == null || !entry.active()) return false;
        replace(entry, Status.CONFLICT, Math.max(tick, entry.lastDamageTick()));
        removeFracture(entry.key()); changed(); return true;
    }
    /** Must also be called for place-then-remove: matching air later never revives ownership. */
    public boolean externalEdit(Key key, long tick) {
        Objects.requireNonNull(key);
        if (tick < 0) throw new IllegalArgumentException("Negative edit tick");
        boolean fractureChanged = removeFracture(key);
        Entry entry = activeEntry(key).orElse(null);
        if (entry != null) { markConflict(entry.id(), tick); return true; }
        if (fractureChanged) changed();
        return fractureChanged;
    }
    public Progress progress(UUID incident) {
        Objects.requireNonNull(incident);
        int staged = 0, damaged = 0, restored = 0, conflicts = 0;
        for (Entry entry : entries.values()) if (entry.incident().equals(incident)) switch (entry.status()) {
            case STAGED -> staged++; case DAMAGED -> damaged++; case RESTORED -> restored++; case CONFLICT -> conflicts++;
        }
        return new Progress(staged, damaged, restored, conflicts);
    }

    /**
     * Returns true only when this hit reaches resistance. The exact block state is the
     * identity of partial damage; a replacement block never inherits old fractures.
     */
    public boolean accumulate(Key key, String original, double amount, double resistance, long tick) {
        Objects.requireNonNull(key); stateString(original);
        if (!Double.isFinite(amount) || !Double.isFinite(resistance) || amount <= 0 || resistance <= 0 || tick < 0)
            throw new IllegalArgumentException("Invalid material impact");
        if (activeEntry(key).isPresent()) return false;
        Fracture old = fractures.get(key);
        if (old != null && tick < old.tick()) return false;
        double prior = old != null && old.original().equals(original) && tick - old.tick() < FRACTURE_MEMORY_TICKS
                ? old.damage() : 0;
        // Subtraction avoids overflow when a caller supplies a very large finite impact.
        if (amount >= resistance - prior) {
            if (removeFracture(key)) changed();
            return true;
        }
        Fracture next = new Fracture(key, original, prior + amount, resistance, tick);
        long extra = weight(next) - (old == null ? 0 : weight(old));
        if ((old == null && fractures.size() >= MAX_FRACTURES) || !roomForNonRepair(extra)) return false;
        fractures.put(key, next); estimatedBytes += extra; changed(); return false;
    }
    /** Optional bounded maintenance; no unseen block is interpreted as repaired. */
    public int expireFractures(long tick, int limit) {
        if (tick < 0 || limit < 0 || limit > MAX_FRACTURES) throw new IllegalArgumentException("Invalid fracture maintenance");
        int removed = 0;
        var iterator = fractures.entrySet().iterator();
        while (iterator.hasNext() && removed < limit) {
            Fracture fracture = iterator.next().getValue();
            if (tick >= fracture.tick() && tick - fracture.tick() >= FRACTURE_MEMORY_TICKS) {
                estimatedBytes -= weight(fracture); iterator.remove(); removed++;
            }
        }
        if (removed > 0) changed();
        return removed;
    }
    /** Inspects at most the requested number of records and rotates fairly, without loading any world cells. */
    public FractureExpiry expireFracturesBounded(long tick, int inspections) {
        if (tick < 0 || inspections < 0 || inspections > MAX_FRACTURES)
            throw new IllegalArgumentException("Invalid fracture maintenance");
        int count = Math.min(inspections, fractures.size());
        var expired = new ArrayList<Fracture>();
        for (int i = 0; i < count; i++) {
            var next = fractureCursor == null ? fractures.firstEntry() : fractures.higherEntry(fractureCursor);
            if (next == null) next = fractures.firstEntry();
            fractureCursor = next.getKey();
            Fracture fracture = next.getValue();
            if (tick >= fracture.tick() && tick - fracture.tick() >= FRACTURE_MEMORY_TICKS) {
                fractures.remove(fracture.key()); estimatedBytes -= weight(fracture); expired.add(fracture);
            }
        }
        if (!expired.isEmpty()) changed();
        return new FractureExpiry(count, expired);
    }
    /** A full, unexpired dedup window rejects admission instead of discarding old identities. */
    public boolean acceptAttack(UUID attack, long tick) {
        Objects.requireNonNull(attack);
        if (tick < 0) throw new IllegalArgumentException("Negative attack tick");
        if (tick < attackClock) return false;
        boolean expired = false;
        while (!attackExpiry.isEmpty() && tick - attackExpiry.peekFirst().tick() >= ATTACK_MEMORY_TICKS) {
            Attack old = attackExpiry.removeFirst();
            if (Objects.equals(attacks.get(old.id()), old.tick())) { attacks.remove(old.id()); estimatedBytes -= 32; expired = true; }
        }
        if (expired) changed();
        if (attacks.containsKey(attack) || attacks.size() >= MAX_ATTACKS || !roomForNonRepair(32)) return false;
        attacks.put(attack, tick); attackExpiry.addLast(new Attack(attack, tick));
        attackClock = tick; estimatedBytes += 32; changed(); return true;
    }

    /** One active request per incident and actual funder; later calls return its same identity. */
    public Optional<RepairJob> createRepairJob(UUID incident, UUID funder) {
        Objects.requireNonNull(incident); Objects.requireNonNull(funder);
        for (RepairJob job : jobs.values()) if (!job.closed() && job.incident().equals(incident) && job.funder().equals(funder))
            return Optional.of(job);
        if (progress(incident).damaged() == 0 || jobs.size() >= MAX_JOBS || estimatedBytes + 128 > MAX_BYTES)
            return Optional.empty();
        UUID id; int generation = 0;
        do { id = UUID.nameUUIDFromBytes(("hg-reconstruction-1/" + incident + "/" + funder + "/" + generation++)
                .getBytes(StandardCharsets.UTF_8)); } while (jobs.containsKey(id));
        RepairJob job = new RepairJob(id, incident, funder, 0, 0, 0, 0, false);
        jobs.put(id, job); estimatedBytes += 128; changed(); return Optional.of(job);
    }
    /** Record only AFTER the native owner acknowledged the exact transfer. */
    public boolean recordCredit(UUID jobId, UUID paymentId, long amount) {
        Objects.requireNonNull(paymentId);
        RepairJob job = jobs.get(jobId);
        if (amount <= 0 || amount > MAX_MONEY) throw new IllegalArgumentException("Invalid reconstruction payment");
        if (!canRecordCredit(jobId, paymentId, amount)) return false;
        jobs.put(jobId, new RepairJob(job.id(), job.incident(), job.funder(), job.credited() + amount,
                job.spent(), job.refunded(), job.cursor(), false));
        receipts.put(paymentId, new Receipt(jobId, amount, false)); estimatedBytes += 64; changed(); return true;
    }
    public boolean canRecordCredit(UUID jobId, UUID paymentId, long amount) {
        RepairJob job = jobs.get(jobId);
        return paymentId != null && amount > 0 && amount <= MAX_MONEY && job != null && !job.closed()
                && !receipts.containsKey(paymentId) && receipts.size() < MAX_RECEIPTS
                && amount <= MAX_MONEY - job.credited() && estimatedBytes + 64 <= MAX_BYTES
                && receipts.size() + 1 + refundReservations(jobId, job.available() + amount) <= MAX_RECEIPTS;
    }
    public boolean canSpendRepair(UUID jobId, long entryId, long cost) {
        RepairJob job = jobs.get(jobId); Entry entry = entries.get(entryId);
        return cost > 0 && cost <= MAX_MONEY && job != null && !job.closed() && job.available() >= cost
                && entry != null && entry.status() == Status.DAMAGED && entry.incident().equals(job.incident());
    }
    /** Called after the recorded block was really restored; one entry consumes credits once. */
    public boolean spendRepair(UUID jobId, long entryId, long cost) {
        if (!canSpendRepair(jobId, entryId, cost)) return false;
        RepairJob job = jobs.get(jobId); Entry entry = entries.get(entryId);
        jobs.put(jobId, new RepairJob(job.id(), job.incident(), job.funder(), job.credited(), job.spent() + cost,
                job.refunded(), entryId, false));
        replace(entry, Status.RESTORED, entry.lastDamageTick()); removeFracture(entry.key()); changed(); return true;
    }
    public boolean advanceRepairCursor(UUID jobId, long entryId) {
        if (entryId < 0) throw new IllegalArgumentException("Invalid reconstruction cursor");
        RepairJob job = jobs.get(jobId);
        if (job == null || job.closed() || job.cursor() == entryId) return false;
        if (entryId != 0 && (!entries.containsKey(entryId) || !entries.get(entryId).incident().equals(job.incident()))) return false;
        jobs.put(jobId, new RepairJob(job.id(), job.incident(), job.funder(), job.credited(), job.spent(),
                job.refunded(), entryId, false)); changed(); return true;
    }
    /** Closing pauses work and makes its remaining already-paid credit refundable. */
    public boolean closeRepair(UUID jobId) {
        RepairJob job = jobs.get(jobId);
        if (job == null || job.closed()) return false;
        jobs.put(jobId, new RepairJob(job.id(), job.incident(), job.funder(), job.credited(), job.spent(),
                job.refunded(), job.cursor(), true)); changed(); return true;
    }
    /** Record only AFTER native funds accepted the refund; retries cannot refund twice. */
    public boolean recordRefund(UUID jobId, UUID refundId, long amount) {
        Objects.requireNonNull(refundId);
        if (amount <= 0 || amount > MAX_MONEY) throw new IllegalArgumentException("Invalid reconstruction refund");
        RepairJob job = jobs.get(jobId);
        if (!canRecordRefund(jobId, refundId, amount)) return false;
        jobs.put(jobId, new RepairJob(job.id(), job.incident(), job.funder(), job.credited(), job.spent(),
                job.refunded() + amount, job.cursor(), true));
        receipts.put(refundId, new Receipt(jobId, amount, true)); estimatedBytes += 64; changed(); return true;
    }
    public boolean canRecordRefund(UUID jobId, UUID refundId, long amount) {
        RepairJob job = jobs.get(jobId);
        return refundId != null && amount > 0 && amount <= MAX_MONEY && job != null && job.closed()
                && amount <= job.available() && !receipts.containsKey(refundId) && receipts.size() < MAX_RECEIPTS
                && estimatedBytes + 64 <= MAX_BYTES
                && receipts.size() + 1 + refundReservations(jobId, job.available() - amount) <= MAX_RECEIPTS;
    }
    public boolean hasReceipt(UUID receiptId) { return receipts.containsKey(receiptId); }

    /** The existing runtime's exact one-block native transfer identity. */
    public static UUID repairReceipt(UUID job, long entry) {
        Objects.requireNonNull(job);
        if (entry <= 0) throw new IllegalArgumentException("Invalid repair entry");
        return UUID.nameUUIDFromBytes(("hg-repair:" + job + ":" + entry).getBytes(StandardCharsets.UTF_8));
    }
    /** Read-through evidence only: a status, credit, refund or exhausted cursor alone is insufficient. */
    public Optional<RepairJob> paidRestoration(long entryId) {
        var entry = entries.get(entryId);
        if (entry == null || entry.status() != Status.RESTORED) return Optional.empty();
        for (var job : jobs.values()) if (job.incident().equals(entry.incident()) && job.spent() > 0) {
            var receipt = receipts.get(repairReceipt(job.id(), entryId));
            if (receipt != null && !receipt.refund() && receipt.amount() == 1 && receipt.job().equals(job.id()))
                return Optional.of(job);
        }
        return Optional.empty();
    }

    /** Explicit retirement only after conflicts are reported and every paid credit is settled. */
    public boolean acknowledgeIncident(UUID incident) {
        Objects.requireNonNull(incident);
        if (progress(incident).pending() != 0 || jobs.values().stream().anyMatch(j -> j.incident().equals(incident)
                && (!j.closed() || j.available() != 0))) return false;
        boolean removed = false;
        var entryIterator = entries.entrySet().iterator();
        var affected = new TreeSet<Key>();
        while (entryIterator.hasNext()) {
            Entry entry = entryIterator.next().getValue();
            if (entry.incident().equals(incident)) { affected.add(entry.key()); estimatedBytes -= weight(entry); entryIterator.remove(); removed = true; }
        }
        for (Key key : affected) repairLatest(key);
        var jobIds = new TreeSet<UUID>();
        for (RepairJob job : jobs.values()) if (job.incident().equals(incident)) jobIds.add(job.id());
        for (UUID id : jobIds) { jobs.remove(id); estimatedBytes -= 128; removed = true; }
        var receiptIterator = receipts.entrySet().iterator();
        while (receiptIterator.hasNext()) if (jobIds.contains(receiptIterator.next().getValue().job())) {
            receiptIterator.remove(); estimatedBytes -= 64;
        }
        if (removed) changed(); return removed;
    }

    public byte[] encode() {
        try {
            var bytes = new ByteArrayOutputStream(); var out = new DataOutputStream(bytes);
            out.writeInt(MAGIC); out.writeInt(SCHEMA); out.writeLong(nextId); out.writeLong(changes); out.writeLong(attackClock);
            writePolicy(out, policy);
            out.writeInt(entries.size());
            for (Entry entry : entries.values()) {
                out.writeLong(entry.id()); uuid(out, entry.incident()); uuid(out, entry.actor()); key(out, entry.key());
                string(out, entry.original()); string(out, entry.damaged());
                out.writeLong(entry.createdTick()); out.writeLong(entry.lastDamageTick()); out.writeByte(entry.status().ordinal());
            }
            out.writeInt(fractures.size());
            for (Fracture fracture : fractures.values()) {
                key(out, fracture.key()); string(out, fracture.original());
                out.writeDouble(fracture.damage()); out.writeDouble(fracture.resistance()); out.writeLong(fracture.tick());
            }
            out.writeInt(attacks.size());
            for (var attack : attacks.entrySet()) { uuid(out, attack.getKey()); out.writeLong(attack.getValue()); }
            out.writeInt(jobs.size());
            for (RepairJob job : jobs.values()) {
                uuid(out, job.id()); uuid(out, job.incident()); uuid(out, job.funder());
                out.writeLong(job.credited()); out.writeLong(job.spent()); out.writeLong(job.refunded());
                out.writeLong(job.cursor()); out.writeBoolean(job.closed());
            }
            out.writeInt(receipts.size());
            for (var receipt : receipts.entrySet()) {
                uuid(out, receipt.getKey()); uuid(out, receipt.getValue().job());
                out.writeLong(receipt.getValue().amount()); out.writeBoolean(receipt.getValue().refund());
            }
            out.flush();
            if (bytes.size() > MAX_BYTES) throw new IllegalStateException("Destruction journal exceeds persistence limit");
            return bytes.toByteArray();
        } catch (IOException impossible) { throw new IllegalStateException(impossible); }
    }
    public static DestructionLedger decode(byte[] bytes) {
        Objects.requireNonNull(bytes);
        if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("Oversized destruction journal");
        try {
            var in = new DataInputStream(new ByteArrayInputStream(bytes));
            if (in.readInt() != MAGIC || in.readInt() != SCHEMA) throw new IllegalArgumentException("Unknown destruction journal schema");
            long nextId = in.readLong(), changes = in.readLong(), clock = in.readLong();
            if (nextId < 1 || changes < 0 || clock < 0) throw new IllegalArgumentException("Invalid journal counters");
            var ledger = new DestructionLedger(readPolicy(in));
            ledger.nextId = nextId; ledger.changes = changes; ledger.attackClock = clock;
            int count = count(in, MAX_ENTRIES);
            for (int i = 0; i < count; i++) {
                long id = in.readLong(); UUID incident = uuid(in), actor = uuid(in); Key key = key(in);
                String original = string(in), damaged = string(in); long created = in.readLong(), last = in.readLong();
                Status status = value(Status.values(), in.readUnsignedByte());
                Entry entry = new Entry(id, incident, actor, key, original, damaged, created, last, status);
                if (id >= nextId || ledger.entries.putIfAbsent(id, entry) != null)
                    throw new IllegalArgumentException("Duplicate or future destruction entry");
                if (entry.active() && ledger.activeEntry(key).isPresent()) throw new IllegalArgumentException("Multiple owners for a damaged cell");
                Long previous = ledger.latest.get(key);
                if (previous == null || previous < id) ledger.latest.put(key, id);
                ledger.estimatedBytes += weight(entry);
            }
            // Active ownership must be the newest entry even if a hostile input reordered records.
            for (Entry entry : ledger.entries.values()) if (entry.active() && !Objects.equals(ledger.latest.get(entry.key()), entry.id()))
                throw new IllegalArgumentException("Obsolete active destruction owner");
            count = count(in, MAX_FRACTURES);
            for (int i = 0; i < count; i++) {
                Fracture fracture = new Fracture(key(in), string(in), in.readDouble(), in.readDouble(), in.readLong());
                if (ledger.activeEntry(fracture.key()).isPresent() || ledger.fractures.putIfAbsent(fracture.key(), fracture) != null)
                    throw new IllegalArgumentException("Duplicate or already-destroyed fracture");
                ledger.estimatedBytes += weight(fracture);
            }
            count = count(in, MAX_ATTACKS);
            var expiry = new ArrayList<Attack>();
            for (int i = 0; i < count; i++) {
                UUID id = uuid(in); long tick = in.readLong();
                if (tick < 0 || tick > clock || ledger.attacks.putIfAbsent(id, tick) != null)
                    throw new IllegalArgumentException("Invalid recent attack identity");
                expiry.add(new Attack(id, tick)); ledger.estimatedBytes += 32;
            }
            expiry.sort(Comparator.comparingLong(Attack::tick).thenComparing(Attack::id)); ledger.attackExpiry.addAll(expiry);
            count = count(in, MAX_JOBS);
            for (int i = 0; i < count; i++) {
                RepairJob job = new RepairJob(uuid(in), uuid(in), uuid(in), in.readLong(), in.readLong(), in.readLong(),
                        in.readLong(), bool(in));
                if (ledger.jobs.putIfAbsent(job.id(), job) != null || ledger.progress(job.incident()).total() == 0)
                    throw new IllegalArgumentException("Unknown or duplicate repair job");
                if (job.cursor() != 0 && (!ledger.entries.containsKey(job.cursor())
                        || !ledger.entries.get(job.cursor()).incident().equals(job.incident())))
                    throw new IllegalArgumentException("Foreign reconstruction cursor");
                ledger.estimatedBytes += 128;
            }
            var activeJobs = new TreeSet<String>();
            for (RepairJob job : ledger.jobs.values()) if (!job.closed()
                    && !activeJobs.add(job.incident() + "/" + job.funder())) throw new IllegalArgumentException("Duplicate active repair funder");
            count = count(in, MAX_RECEIPTS);
            Map<UUID, Long> credits = new HashMap<>(), refunds = new HashMap<>();
            for (int i = 0; i < count; i++) {
                UUID id = uuid(in), job = uuid(in); long amount = in.readLong(); boolean refund = bool(in);
                if (!ledger.jobs.containsKey(job) || amount <= 0 || amount > MAX_MONEY
                        || ledger.receipts.putIfAbsent(id, new Receipt(job, amount, refund)) != null)
                    throw new IllegalArgumentException("Invalid reconstruction receipt");
                var totals = refund ? refunds : credits;
                long previous = totals.getOrDefault(job, 0L);
                if (amount > MAX_MONEY - previous) throw new IllegalArgumentException("Reconstruction receipts overflow");
                totals.put(job, previous + amount); ledger.estimatedBytes += 64;
            }
            for (RepairJob job : ledger.jobs.values()) if (job.credited() != credits.getOrDefault(job.id(), 0L)
                    || job.refunded() != refunds.getOrDefault(job.id(), 0L))
                throw new IllegalArgumentException("Reconstruction funds lack committed receipts");
            if (in.read() != -1 || !ledger.roomForNonRepair(0)
                    || ledger.receipts.size() + ledger.refundReservations(null, 0) > MAX_RECEIPTS)
                throw new IllegalArgumentException("Invalid destruction journal tail or capacity");
            return ledger;
        } catch (IOException invalid) { throw new IllegalArgumentException("Invalid destruction journal encoding", invalid); }
    }

    private void replace(Entry entry, Status status, long tick) {
        entries.put(entry.id(), new Entry(entry.id(), entry.incident(), entry.actor(), entry.key(), entry.original(),
                entry.damaged(), entry.createdTick(), tick, status));
    }
    private void repairLatest(Key key) {
        Long newest = null;
        for (Entry entry : entries.descendingMap().values()) if (entry.key().equals(key)) { newest = entry.id(); break; }
        if (newest == null) latest.remove(key); else latest.put(key, newest);
    }
    private boolean removeFracture(Key key) {
        Fracture removed = fractures.remove(key);
        if (removed == null) return false;
        estimatedBytes -= weight(removed); return true;
    }
    /** Every outstanding native balance keeps one slot for a complete refund, even when credits fill the journal. */
    private int refundReservations(UUID changedJob, long changedBalance) {
        int reserved = 0;
        for (RepairJob job : jobs.values()) {
            long balance = job.id().equals(changedJob) ? changedBalance : job.available();
            if (balance > 0) reserved++;
        }
        return reserved;
    }
    /** Damage, fractures and dedup history cannot consume the space needed to settle their repairs. */
    private boolean roomForNonRepair(long extra) {
        long futureFunding = (long)(MAX_RECEIPTS - receipts.size()) * 64 + (long)(MAX_JOBS - jobs.size()) * 128;
        return estimatedBytes + extra + futureFunding <= MAX_BYTES;
    }
    private void changed() {
        if (changes != Long.MAX_VALUE) changes++;
    }
    private static int size(String text) { return text.getBytes(StandardCharsets.UTF_8).length; }
    private static long weight(Entry entry) { return 160L + size(entry.key().dimension()) + size(entry.original()) + size(entry.damaged()); }
    private static long weight(Fracture fracture) { return 80L + size(fracture.key().dimension()) + size(fracture.original()); }
    private static void stateString(String value) {
        Objects.requireNonNull(value, "block state");
        if (value.isBlank() || size(value) > MAX_STRING_BYTES || value.indexOf('\0') >= 0)
            throw new IllegalArgumentException("Invalid block-state snapshot");
        try {
            StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).encode(java.nio.CharBuffer.wrap(value));
        } catch (java.nio.charset.CharacterCodingException invalid) {
            throw new IllegalArgumentException("Invalid block-state text encoding", invalid);
        }
    }
    private static void string(DataOutputStream out, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8); out.writeInt(bytes.length); out.write(bytes);
    }
    private static String string(DataInputStream in) throws IOException {
        int length = count(in, MAX_STRING_BYTES);
        if (length == 0) throw new IllegalArgumentException("Empty journal string");
        byte[] bytes = in.readNBytes(length);
        if (bytes.length != length) throw new EOFException("Truncated journal string");
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(bytes)).toString();
    }
    private static void key(DataOutputStream out, Key key) throws IOException { string(out, key.dimension()); out.writeLong(key.position()); }
    private static Key key(DataInputStream in) throws IOException { return new Key(string(in), in.readLong()); }
    private static void uuid(DataOutputStream out, UUID value) throws IOException { out.writeLong(value.getMostSignificantBits()); out.writeLong(value.getLeastSignificantBits()); }
    private static UUID uuid(DataInputStream in) throws IOException { return new UUID(in.readLong(), in.readLong()); }
    private static int count(DataInputStream in, int maximum) throws IOException {
        int value = in.readInt(); if (value < 0 || value > maximum) throw new IllegalArgumentException("Invalid destruction journal count"); return value;
    }
    private static boolean bool(DataInputStream in) throws IOException {
        int value = in.readUnsignedByte(); if (value > 1) throw new IllegalArgumentException("Invalid journal boolean"); return value == 1;
    }
    private static <T> T value(T[] values, int index) {
        if (index < 0 || index >= values.length) throw new IllegalArgumentException("Invalid destruction enum"); return values[index];
    }
    private static void writePolicy(DataOutputStream out, DestructionPolicy policy) throws IOException {
        out.writeByte(policy.mode().ordinal()); out.writeBoolean(policy.players()); out.writeBoolean(policy.npcs()); out.writeBoolean(policy.monsters());
        out.writeBoolean(policy.playerProperty()); out.writeBoolean(policy.automaticPublicRepairs());
        out.writeInt(policy.perTickMutations()); out.writeInt(policy.perTickInspections()); out.writeLong(policy.repairDelayTicks());
    }
    private static DestructionPolicy readPolicy(DataInputStream in) throws IOException {
        return new DestructionPolicy(value(DestructionPolicy.Mode.values(), in.readUnsignedByte()), bool(in), bool(in), bool(in), bool(in), bool(in),
                in.readInt(), in.readInt(), in.readLong());
    }
}

package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Observes original entity-promotion calls. Never requests, awaits or completes native work. */
public final class NativeEntityPromotionObservation {
    public static final String PROPERTY = "huntersgates.nativeEntityPromotionObservation";
    private static final int MAX_SCOPES = 2, MAX_KEYS = 64, MAX_FRAMES = 2, MAX_INPUTS = 25;
    private static final int MAX_STATES = 30, MAX_BYTES = 32768, MAX_TEXT = 160;
    private static final Object REGISTRY = new Object();
    private static final AtomicLong HOOK_ERRORS = new AtomicLong(), UNBOUND_ASSIGNMENTS = new AtomicLong();
    private static volatile Scope[] active = new Scope[0];
    private static final ThreadLocal<Construction> CONSTRUCTION = new ThreadLocal<>();
    private static final ThreadLocal<Frame> CALL = new ThreadLocal<>();
    private NativeEntityPromotionObservation() {}

    public static final class Scope {
        final Object lock = new Object();
        final String fixture;
        final List<Integer> origin;
        final long armedNano = System.nanoTime(), errorBase = HOOK_ERRORS.get(), unboundBase = UNBOUND_ASSIGNMENTS.get();
        final LinkedHashMap<Long, Key> keys = new LinkedHashMap<>();
        final Chain[] candidates = new Chain[MAX_FRAMES];
        GameTestHelper helper;
        GameTestInfo info;
        ServerLevel level;
        Thread thread;
        Object map;
        volatile boolean open = true;
        int ownedFrames;
        long errors, omittedKeys, ambiguousScopes, frameRefusals, maskedCalls, predicateCalls, sequence;
        long unassignedReplacements, snapshotAttempts, snapshotRefusals, updatingBridges, visibleBridges;
        Long firstFalse;
        Boolean failedLoaded, failedTicking;
        boolean tickingInvoked, predicateObserved;
        Map<String, Object> terminal = Map.of();
        String terminalCoverage = "current_visible_holder_bridge_unobserved";
        Scope(GameTestHelper helper, String fixture, ServerLevel level, BlockPos origin) {
            this.helper = helper; this.info = helper.testInfo; this.fixture = fixture; this.level = level;
            this.origin = List.of(origin.getX(), origin.getY(), origin.getZ()); this.thread = Thread.currentThread();
        }
    }
    private static final class Key {
        final long key;
        long factories, factoryReturns, factoryAbrupt, assignments, unmatchedAssignments, replacements;
        Chain current;
        Key(long key) { this.key = key; }
    }
    private static final class Child {
        final long key;
        final int holderIdentity;
        Object holder;
        Integer distance;
        Boolean full;
        Child(long key, Object holder) {
            this.key = key; this.holder = holder; this.holderIdentity = identity(holder);
        }
    }
    private static final class Chain {
        final Scope scope;
        final Key key;
        final long ordinal, enteredNano = System.nanoTime();
        final int mapIdentity, holderIdentity;
        Object map;
        ChunkHolder holder;
        CompletableFuture<?> entity, range, sequenceFuture, confirmation, delivery;
        final List<Child> children = new ArrayList<>(MAX_INPUTS);
        final List<CompletableFuture<?>> inputs = new ArrayList<>(MAX_INPUTS);
        long returnedNano, assignedNano, rangeEntries, rangeReturns, rangeAbrupt, lookups, statuses;
        long lookupAbrupt, statusAbrupt, sequenceEntries, sequenceReturns, sequenceAbrupt;
        long promotionEntries, promotionReturns, promotionAbrupt, confirmationReturns, confirmationAbrupt;
        int suppliedInputs = -1, pendingChild = -1, slot = -1;
        boolean factoryReturned, assigned, earlyNull, orderExact = true, inputAssociation, cleared;
        Chain(Scope scope, Key key, Object map, ChunkHolder holder, long ordinal) {
            this.scope = scope; this.key = key; this.map = map; this.holder = holder; this.ordinal = ordinal;
            this.mapIdentity = identity(map); this.holderIdentity = identity(holder);
        }
        void clear() {
            cleared = true; map = null; holder = null; entity = null; range = null; sequenceFuture = null;
            confirmation = null; delivery = null; inputs.clear();
            for (Child child : children) child.holder = null;
        }
    }
    public static final class Construction {
        Construction previous;
        Scope scope;
        Construction(Construction previous, Scope scope) { this.previous = previous; this.scope = scope; }
    }
    public static final class Frame {
        Frame previous;
        Chain chain;
        final int kind;
        boolean counted;
        Frame(Frame previous, Chain chain, int kind) { this.previous = previous; this.chain = chain; this.kind = kind; }
    }

    private static int identity(Object value) { return value == null ? 0 : System.identityHashCode(value); }
    private static String bounded(String value) {
        if (value == null) return "";
        return value.length() <= MAX_TEXT ? value : value.substring(0, MAX_TEXT);
    }
    private static boolean live(Scope scope) {
        return scope != null && scope.open && scope.thread == Thread.currentThread();
    }
    private static void error(Scope scope) {
        try {
            HOOK_ERRORS.incrementAndGet();
            if (scope != null) synchronized (scope.lock) { scope.errors++; }
        } catch (Throwable ignored) {}
    }
    private static long positionKey(ChunkHolder holder) {
        // GenerationChunkHolder.getPos returns its original final position; no chunk lookup.
        return holder.getPos().toLong();
    }
    public static Scope arm(GameTestHelper helper, String fixture) {
        Scope scope = null;
        try {
            if (!Boolean.getBoolean(PROPERTY)) return null;
            synchronized (REGISTRY) {
                if (active.length >= MAX_SCOPES) { error(null); return null; }
                scope = new Scope(helper, bounded(fixture), helper.getLevel(), helper.absolutePos(BlockPos.ZERO));
                Scope[] next = new Scope[active.length + 1];
                System.arraycopy(active, 0, next, 0, active.length); next[active.length] = scope; active = next;
            }
            return scope;
        } catch (Throwable failure) { error(scope); finish(scope, "arm_capture_error"); return null; }
    }
    public static Construction beginConstruction(Scope scope) {
        Construction token = null;
        try {
            Construction previous = CONSTRUCTION.get();
            if (!live(scope) && previous == null) return null;
            token = new Construction(previous, live(scope) ? scope : null); CONSTRUCTION.set(token); return token;
        } catch (Throwable failure) { error(scope); return null; }
    }
    public static void endConstruction(Construction token) {
        if (token == null) return;
        try {
            if (token.previous == null) CONSTRUCTION.remove(); else CONSTRUCTION.set(token.previous);
        } catch (Throwable failure) { error(token.scope); }
        finally { token.scope = null; token.previous = null; }
    }
    public static Scope constructionWatched(ServerLevel level, Collection<Long> keys) {
        try {
            Construction token = CONSTRUCTION.get();
            Scope scope = token == null ? null : token.scope;
            if (!live(scope) || scope.level != level) return null;
            for (long key : keys) watch(scope, level, key);
            return scope;
        } catch (Throwable failure) { error(null); return null; }
    }
    public static void watch(Scope scope, ServerLevel level, long key) {
        if (scope == null) return;
        try {
            synchronized (scope.lock) {
                if (!live(scope) || scope.level != level || scope.keys.containsKey(key)) return;
                if (scope.keys.size() >= MAX_KEYS) { scope.omittedKeys++; return; }
                scope.keys.put(key, new Key(key));
            }
        } catch (Throwable failure) { error(scope); }
    }
    public static void beginPredicate(Scope scope) {
        if (scope == null) return;
        try {
            synchronized (scope.lock) {
                if (!live(scope)) return;
                scope.predicateCalls++; scope.predicateObserved = true; scope.firstFalse = null;
                scope.failedLoaded = null; scope.failedTicking = null; scope.tickingInvoked = false;
            }
        } catch (Throwable failure) { error(scope); }
    }
    public static void loaded(Scope scope, long key, boolean value) {
        if (scope == null) return;
        try {
            synchronized (scope.lock) {
                if (live(scope) && !value && scope.firstFalse == null) {
                    scope.firstFalse = key; scope.failedLoaded = false;
                    scope.failedTicking = null; scope.tickingInvoked = false;
                }
            }
        } catch (Throwable failure) { error(scope); }
    }
    public static void ticking(Scope scope, long key, boolean value) {
        if (scope == null) return;
        try {
            synchronized (scope.lock) {
                if (live(scope) && !value && scope.firstFalse == null) {
                    scope.firstFalse = key; scope.failedLoaded = true;
                    scope.failedTicking = false; scope.tickingInvoked = true;
                }
            }
        } catch (Throwable failure) { error(scope); }
    }
    private static Scope ownedScope(Object map, ServerLevel level, long key) {
        Scope found = null;
        for (Scope scope : active) {
            if (!live(scope) || scope.level != level || !scope.keys.containsKey(key)) continue;
            if (found != null) {
                found.ambiguousScopes++; scope.ambiguousScopes++; return null;
            }
            found = scope;
        }
        if (found != null && found.map != null && found.map != map) { found.ambiguousScopes++; return null; }
        return found;
    }
    private static Frame frame(Chain chain, int kind) {
        Frame previous = CALL.get();
        if (chain == null && previous == null && active.length == 0) return null;
        Frame frame = new Frame(previous, chain, kind);
        if (chain != null) {
            Scope scope = chain.scope;
            if (!live(scope) || scope.ownedFrames >= MAX_FRAMES) {
                scope.frameRefusals++; frame.chain = null;
            } else { scope.ownedFrames++; frame.counted = true; }
        } else if (previous != null && previous.chain != null) previous.chain.scope.maskedCalls++;
        CALL.set(frame); return frame;
    }
    public static Frame beginPrepare(Object map, ServerLevel level, ChunkHolder holder) {
        Frame token = null;
        try {
            if (active.length == 0 && CALL.get() == null) return null;
            long keyValue = positionKey(holder);
            Scope scope = ownedScope(map, level, keyValue);
            if (scope == null) return frame(null, 1);
            synchronized (scope.lock) {
                if (!live(scope)) return frame(null, 1);
                scope.map = map; Key key = scope.keys.get(keyValue); key.factories++;
                for (int i = 0; i < scope.candidates.length; i++) {
                    Chain old = scope.candidates[i];
                    if (old != null && old.factoryReturned && old.holder == holder && old.map == map) {
                        old.clear(); scope.candidates[i] = null; scope.unassignedReplacements++;
                    }
                }
                int slot = -1;
                for (int i = 0; i < scope.candidates.length; i++) if (scope.candidates[i] == null) { slot = i; break; }
                if (slot < 0 || scope.ownedFrames >= MAX_FRAMES) {
                    scope.frameRefusals++; return frame(null, 1);
                }
                Chain chain = new Chain(scope, key, map, holder, ++scope.sequence); chain.slot = slot;
                scope.candidates[slot] = chain;
                token = frame(chain, 1);
                return token;
            }
        } catch (Throwable failure) {
            error(token == null || token.chain == null ? null : token.chain.scope);
            return maskAfterError(1, token);
        }
    }
    public static Frame beginRange(Object map, ChunkHolder holder, int radius) {
        try {
            Frame parent = CALL.get(); Chain chain = parent == null ? null : parent.chain;
            if (parent == null || parent.kind != 1 || chain == null || !live(chain.scope)
                    || chain.map != map || chain.holder != holder || radius != 2) return frame(null, 2);
            synchronized (chain.scope.lock) {
                Frame token = frame(chain, 2);
                if (token.chain != null) chain.rangeEntries++;
                return token;
            }
        } catch (Throwable failure) { error(null); return maskAfterError(2, null); }
    }
    public static void lookupReturned(Object map, long key, ChunkHolder holder, boolean returned) {
        try {
            Frame frame = CALL.get(); Chain chain = frame == null ? null : frame.chain;
            if (frame == null || frame.kind != 2 || chain == null || chain.map != map) return;
            synchronized (chain.scope.lock) {
                if (!live(chain.scope) || chain.cleared) return;
                chain.lookups++;
                if (!returned) { chain.lookupAbrupt++; chain.orderExact = false; return; }
                if (chain.pendingChild != -1) chain.orderExact = false;
                if (chain.children.size() >= MAX_INPUTS) { chain.orderExact = false; return; }
                chain.children.add(new Child(key, holder)); chain.pendingChild = chain.children.size() - 1;
                if (holder == null) { chain.earlyNull = true; chain.pendingChild = -1; }
            }
        } catch (Throwable failure) { error(null); }
    }
    public static void statusReturned(int distance, Object status, boolean returned) {
        try {
            Frame frame = CALL.get(); Chain chain = frame == null ? null : frame.chain;
            if (frame == null || frame.kind != 2 || chain == null) return;
            synchronized (chain.scope.lock) {
                if (!live(chain.scope) || chain.cleared) return;
                chain.statuses++;
                if (!returned) { chain.statusAbrupt++; chain.orderExact = false; return; }
                if (chain.pendingChild < 0 || chain.pendingChild >= chain.children.size()) {
                    chain.orderExact = false; return;
                }
                Child child = chain.children.get(chain.pendingChild);
                child.distance = distance; child.full = status == ChunkStatus.FULL;
                if (child.holder == null || !child.full || distance < 0 || distance > 2) chain.orderExact = false;
                chain.pendingChild = -1;
            }
        } catch (Throwable failure) { error(null); }
    }
    public static Frame sequenceArguments(List<?> values) {
        Frame frame = null;
        try {
            frame = CALL.get(); Chain chain = frame == null ? null : frame.chain;
            if (frame == null || frame.kind != 2 || chain == null) return null;
            synchronized (chain.scope.lock) {
                if (!live(chain.scope) || chain.cleared) return null;
                chain.sequenceEntries++; chain.suppliedInputs = values.size();
                if (chain.sequenceEntries != 1 || values.size() > MAX_INPUTS) {
                    chain.orderExact = false; return frame;
                }
                for (Object value : values) {
                    if (!(value instanceof CompletableFuture<?> future)) { chain.orderExact = false; break; }
                    chain.inputs.add(future);
                }
                chain.inputAssociation = chain.orderExact && !chain.earlyNull && chain.pendingChild == -1
                        && chain.lookups == MAX_INPUTS && chain.statuses == MAX_INPUTS
                        && chain.children.size() == MAX_INPUTS && chain.inputs.size() == MAX_INPUTS
                        && chain.suppliedInputs == MAX_INPUTS;
                return frame;
            }
        } catch (Throwable failure) { error(frame == null || frame.chain == null ? null : frame.chain.scope); return frame; }
    }
    public static void sequenceReturned(Frame frame, CompletableFuture<?> value, boolean returned) {
        if (frame == null) return;
        try {
            Chain chain = frame.chain;
            if (chain == null) return;
            synchronized (chain.scope.lock) {
                if (!live(chain.scope) || chain.cleared) return;
                if (returned) { chain.sequenceReturns++; chain.sequenceFuture = value; }
                else chain.sequenceAbrupt++;
            }
        } catch (Throwable failure) { error(null); }
    }
    public static void endPrepare(Frame frame, CompletableFuture<?> value, boolean returned) {
        if (frame == null) return;
        try {
            Chain chain = frame.chain;
            if (chain != null) synchronized (chain.scope.lock) {
                if (live(chain.scope) && !chain.cleared) {
                    if (returned) {
                        chain.key.factoryReturns++; chain.factoryReturned = true;
                        chain.entity = value; chain.returnedNano = System.nanoTime();
                    } else {
                        chain.key.factoryAbrupt++;
                        if (chain.slot >= 0 && chain.scope.candidates[chain.slot] == chain) chain.scope.candidates[chain.slot] = null;
                        chain.clear();
                    }
                }
            }
        } catch (Throwable failure) { error(null); }
        finally { restore(frame); }
    }
    public static void endRange(Frame frame, CompletableFuture<?> value, boolean returned) {
        if (frame == null) return;
        try {
            Chain chain = frame.chain;
            if (chain != null) synchronized (chain.scope.lock) {
                if (live(chain.scope) && !chain.cleared) {
                    if (returned) { chain.rangeReturns++; chain.range = value; } else chain.rangeAbrupt++;
                }
                for (Child child : chain.children) child.holder = null;
            }
        } catch (Throwable failure) { error(null); }
        finally { restore(frame); }
    }
    public static void assigned(Object map, ChunkHolder holder, CompletableFuture<?> value) {
        try {
            if (active.length == 0) return;
            long key = positionKey(holder); Scope found = null;
            for (Scope scope : active) {
                if (!live(scope) || scope.map != map || !scope.keys.containsKey(key)) continue;
                if (found != null) { found.ambiguousScopes++; scope.ambiguousScopes++; return; }
                found = scope;
            }
            if (found == null) { UNBOUND_ASSIGNMENTS.incrementAndGet(); return; }
            synchronized (found.lock) {
                if (!live(found)) return;
                Key row = found.keys.get(key); row.assignments++;
                Chain candidate = null;
                for (Chain test : found.candidates)
                    if (test != null && test.factoryReturned && test.map == map && test.holder == holder && test.entity == value && value != null) {
                        if (candidate != null) { found.ambiguousScopes++; candidate = null; break; }
                        candidate = test;
                    }
                if (row.current != null && row.current != candidate) { row.current.clear(); row.current = null; row.replacements++; }
                if (candidate == null) { row.unmatchedAssignments++; return; }
                candidate.assigned = true; candidate.assignedNano = System.nanoTime(); row.current = candidate;
                found.candidates[candidate.slot] = null; candidate.slot = -1;
            }
        } catch (Throwable failure) { error(null); }
    }
    public static Frame beginPromotion(Object map, ChunkHolder holder, CompletableFuture<?> future, FullChunkStatus status) {
        try {
            if (active.length == 0 && CALL.get() == null) return null;
            Chain found = null;
            if (status == FullChunkStatus.ENTITY_TICKING) {
                for (Scope scope : active) {
                    if (!live(scope) || scope.map != map) continue;
                    for (Key row : scope.keys.values()) {
                        Chain chain = row.current;
                        if (chain == null || chain.holder != holder || chain.entity != future || !chain.assigned) continue;
                        if (found != null) { found.scope.ambiguousScopes++; scope.ambiguousScopes++; return frame(null, 3); }
                        found = chain;
                    }
                }
            }
            if (found == null) return frame(null, 3);
            synchronized (found.scope.lock) {
                Frame token = frame(found, 3);
                if (token.chain != null) found.promotionEntries++;
                return token;
            }
        } catch (Throwable failure) { error(null); return maskAfterError(3, null); }
    }
    public static void confirmationReturned(CompletableFuture<?> receiver, CompletableFuture<?> value, boolean returned) {
        try {
            Frame frame = CALL.get(); Chain chain = frame == null ? null : frame.chain;
            if (frame == null || frame.kind != 3 || chain == null) return;
            synchronized (chain.scope.lock) {
                if (!live(chain.scope) || chain.cleared) return;
                chain.confirmation = receiver;
                if (returned) { chain.confirmationReturns++; chain.delivery = value; }
                else chain.confirmationAbrupt++;
            }
        } catch (Throwable failure) { error(null); }
    }
    public static void endPromotion(Frame frame, boolean returned) {
        if (frame == null) return;
        try {
            Chain chain = frame.chain;
            if (chain != null) synchronized (chain.scope.lock) {
                if (live(chain.scope) && !chain.cleared) {
                    if (returned) chain.promotionReturns++; else chain.promotionAbrupt++;
                }
            }
        } catch (Throwable failure) { error(null); }
        finally { restore(frame); }
    }
    private static Frame maskAfterError(int kind, Frame token) {
        if (token != null) return token;
        try { return frame(null, kind); }
        catch (Throwable failure) { error(null); return null; }
    }
    private static void restore(Frame frame) {
        try {
            Chain chain = frame.chain;
            if (frame.counted && chain != null) synchronized (chain.scope.lock) {
                chain.scope.ownedFrames = Math.max(0, chain.scope.ownedFrames - 1);
            }
        } catch (Throwable failure) { error(null); }
        finally {
            try { if (frame.previous == null) CALL.remove(); else CALL.set(frame.previous); }
            catch (Throwable failure) { error(null); }
            finally { frame.chain = null; frame.previous = null; frame.counted = false; }
        }
    }
    public static void visibleHolder(GameTestHelper helper, long key, boolean visible, ChunkHolder holder,
            CompletableFuture<?> future, String originalLabel) {
        try {
            Scope found = null;
            for (Scope scope : active) {
                if (!live(scope) || scope.helper != helper || scope.info != helper.testInfo) continue;
                if (found != null) { found.ambiguousScopes++; scope.ambiguousScopes++; return; }
                found = scope;
            }
            if (found == null) return;
            synchronized (found.lock) {
                if (!live(found)) return;
                if (!visible) { found.updatingBridges++; return; }
                found.visibleBridges++;
                if (found.firstFalse == null || found.firstFalse.longValue() != key) return;
                found.snapshotAttempts++;
                if (found.snapshotAttempts != 1) { found.snapshotRefusals++; return; }
                Key row = found.keys.get(key); Chain chain = row == null ? null : row.current;
                String unavailable = holder == null ? "actual_visible_holder_absent"
                        : row == null ? "original_first_false_key_not_watched_or_omitted"
                        : chain == null ? "assigned_chain_unobserved_or_replaced"
                        : chain.holder != holder ? "current_visible_holder_reference_mismatch"
                        : chain.entity != future ? "current_entity_future_reference_mismatch"
                        : chain.map != found.map || !chain.assigned ? "assignment_provenance_unavailable" : null;
                Map<String, Object> snapshot = new LinkedHashMap<>();
                snapshot.put("key", keyText(key)); snapshot.put("existing_future_label", bounded(originalLabel));
                snapshot.put("actual_visible_holder_identity_label", identity(holder));
                snapshot.put("actual_entity_future_identity_label", identity(future));
                snapshot.put("same_observed_assigned_holder_and_future", unavailable == null);
                if (unavailable != null) {
                    found.terminalCoverage = unavailable; snapshot.put("coverage", unavailable); found.terminal = snapshot; return;
                }
                snapshot.put("chain", snapshot(chain));
                found.terminalCoverage = "exact_current_visible_holder_and_assigned_entity_future";
                snapshot.put("coverage", found.terminalCoverage); found.terminal = snapshot;
            }
        } catch (Throwable failure) { error(null); }
    }
    private static String keyText(long key) { return (int)key + "," + (int)(key >> 32); }
    private static String state(CompletableFuture<?> future) {
        if (!future.isDone()) return "pending_at_read";
        if (future.isCancelled()) return "cancelled_at_read";
        if (future.isCompletedExceptionally()) return "exceptional_at_read";
        return "completed_normally_at_read";
    }
    private static Integer futureId(CompletableFuture<?> future, IdentityHashMap<CompletableFuture<?>, Integer> ids,
            List<Map<String, Object>> values, Scope scope) {
        if (future == null) return null;
        Integer prior = ids.get(future);
        if (prior != null) return prior;
        if (ids.size() >= MAX_STATES) { scope.snapshotRefusals++; return null; }
        int id = ids.size() + 1; ids.put(future, id);
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id); row.put("identity_label", identity(future)); row.put("read_started_nano", Long.toString(System.nanoTime()));
        try { row.put("state", state(future)); }
        catch (Throwable failure) { error(scope); row.put("state", "capture_error"); row.put("error", bounded(failure.getClass().getName())); }
        row.put("read_finished_nano", Long.toString(System.nanoTime())); values.add(row); return id;
    }
    private static Map<String, Object> snapshot(Chain chain) {
        Scope scope = chain.scope; Map<String, Object> row = new LinkedHashMap<>();
        row.put("ordinal", chain.ordinal); row.put("map_identity_label", chain.mapIdentity); row.put("holder_identity_label", chain.holderIdentity);
        row.put("factory_entered_nano", Long.toString(chain.enteredNano)); row.put("factory_returned_nano", Long.toString(chain.returnedNano));
        row.put("field_assigned_nano", Long.toString(chain.assignedNano)); row.put("snapshot_started_nano", Long.toString(System.nanoTime()));
        row.put("original_factory_returned", chain.factoryReturned); row.put("actual_assignment_matched", chain.assigned);
        row.put("range_entries_returns_abrupt", List.of(chain.rangeEntries, chain.rangeReturns, chain.rangeAbrupt));
        row.put("lookup_returns_or_abrupt_count", chain.lookups); row.put("lookup_abrupt", chain.lookupAbrupt);
        row.put("status_returns_or_abrupt_count", chain.statuses); row.put("status_abrupt", chain.statusAbrupt);
        row.put("early_null_holder_observed", chain.earlyNull); row.put("source_order_capture_exact", chain.orderExact);
        row.put("actual_sequence_list_size", chain.suppliedInputs); row.put("input_holder_status_association_complete", chain.inputAssociation);
        row.put("sequence_entries_returns_abrupt", List.of(chain.sequenceEntries, chain.sequenceReturns, chain.sequenceAbrupt));
        row.put("promotion_entries_returns_abrupt", List.of(chain.promotionEntries, chain.promotionReturns, chain.promotionAbrupt));
        row.put("thenRunAsync_returns_abrupt", List.of(chain.confirmationReturns, chain.confirmationAbrupt));
        IdentityHashMap<CompletableFuture<?>, Integer> ids = new IdentityHashMap<>();
        List<Map<String, Object>> values = new ArrayList<>(), inputs = new ArrayList<>(), prefix = new ArrayList<>();
        for (Child child : chain.children) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", keyText(child.key)); item.put("holder_identity_label", child.holderIdentity);
            item.put("original_distance", child.distance); item.put("original_status_was_full", child.full); prefix.add(item);
        }
        for (int i = 0; i < chain.inputs.size(); i++) {
            Map<String, Object> item = new LinkedHashMap<>(); item.put("index", i);
            item.put("future_id", futureId(chain.inputs.get(i), ids, values, scope));
            item.put("same_source_order_child_index", chain.inputAssociation ? i : null); inputs.add(item);
        }
        row.put("actual_lookup_status_prefix", prefix); row.put("actual_sequence_inputs", inputs);
        row.put("sequence_future_id", futureId(chain.sequenceFuture, ids, values, scope));
        row.put("range_future_id", futureId(chain.range, ids, values, scope));
        row.put("assigned_entity_future_id", futureId(chain.entity, ids, values, scope));
        row.put("confirmation_bridge_id", futureId(chain.confirmation, ids, values, scope));
        row.put("registered_delivery_future_id", futureId(chain.delivery, ids, values, scope));
        row.put("unique_future_states", values); row.put("snapshot_finished_nano", Long.toString(System.nanoTime()));
        return row;
    }
    public static void finish(Scope scope, String reason) {
        if (scope == null) return;
        Map<String, Object> report = null; String fixture = scope.fixture; List<Integer> origin = scope.origin;
        try {
            synchronized (scope.lock) {
                if (!scope.open) return;
                scope.open = false;
                try {
                    report = new LinkedHashMap<>();
                    report.put("kind", "original_native_entity_promotion_v1");
                    report.put("source_commit", bounded(System.getenv("GITHUB_SHA")));
                    report.put("fixture", scope.fixture); report.put("fixture_origin", scope.origin); report.put("close_reason", bounded(reason));
                    report.put("armed_nano", Long.toString(scope.armedNano)); report.put("closed_nano", Long.toString(System.nanoTime()));
                    report.put("limits", Map.of("active_scopes", MAX_SCOPES, "authored_keys", MAX_KEYS, "owned_frames", MAX_FRAMES,
                            "sequence_inputs", MAX_INPUTS, "unique_terminal_future_states", MAX_STATES, "output_bytes", MAX_BYTES, "text_chars", MAX_TEXT));
                    report.put("predicate_starts", scope.predicateCalls); report.put("predicate_observed", scope.predicateObserved);
                    report.put("first_false_key", scope.firstFalse == null ? null : keyText(scope.firstFalse));
                    report.put("first_false_entities_loaded", scope.failedLoaded); report.put("first_false_ticking_operand_invoked", scope.tickingInvoked);
                    report.put("first_false_position_entity_ticking", scope.failedTicking);
                    report.put("terminal_coverage", scope.terminalCoverage); report.put("current_chain_snapshot", scope.terminal);
                    report.put("visible_holder_bridges", scope.visibleBridges); report.put("updating_holder_bridges", scope.updatingBridges);
                    report.put("snapshot_attempts", scope.snapshotAttempts); report.put("snapshot_refusals", scope.snapshotRefusals);
                    report.put("omitted_authored_keys", scope.omittedKeys); report.put("ambiguous_scope_refusals", scope.ambiguousScopes);
                    report.put("owned_frame_refusals", scope.frameRefusals); report.put("nested_unowned_masks", scope.maskedCalls);
                    report.put("unassigned_candidate_replacements", scope.unassignedReplacements); report.put("capture_errors", scope.errors);
                    report.put("shared_hook_errors_since_arm", HOOK_ERRORS.get() - scope.errorBase);
                    report.put("shared_unbound_assignments_since_arm", UNBOUND_ASSIGNMENTS.get() - scope.unboundBase);
                    report.put("shared_counters_are_not_per_fixture_causality", true);
                    report.put("future_state_scope", "Later non-atomic flags only; normal future completion does not prove a successful ChunkResult.");
                    report.put("identity_scope", "Reference equality gates ownership; numeric identity labels may collide and are not the equality proof.");
                    report.put("coverage_scope", "Pre-arm, replaced, unmatched, capped or ambiguous chains remain unavailable; no queue or eventual-completion inference.");
                    report.put("key_counter_columns", "x,z|factories,returns,abrupt,assignments,unmatched,replacements|current_assignment");
                    List<String> coverage = new ArrayList<>();
                    for (Key key : scope.keys.values()) coverage.add(keyText(key.key) + "|" + key.factories + "," + key.factoryReturns + ","
                            + key.factoryAbrupt + "," + key.assignments + "," + key.unmatchedAssignments + "," + key.replacements + "|" + (key.current != null));
                    report.put("authored_key_coverage", coverage);
                    int pending = 0; for (Chain chain : scope.candidates) if (chain != null) pending++;
                    report.put("unassigned_candidates_at_close", pending); report.put("owned_frames_at_close", scope.ownedFrames);
                } finally {
                    for (Key key : scope.keys.values()) { if (key.current != null) key.current.clear(); key.current = null; }
                    for (int i = 0; i < scope.candidates.length; i++) { if (scope.candidates[i] != null) scope.candidates[i].clear(); scope.candidates[i] = null; }
                    scope.keys.clear(); scope.terminal = Map.of(); scope.helper = null; scope.info = null;
                    scope.level = null; scope.map = null; scope.thread = null;
                }
            }
        } catch (Throwable failure) { error(scope); }
        finally {
            try {
                synchronized (REGISTRY) {
                    List<Scope> next = new ArrayList<>(MAX_SCOPES);
                    for (Scope held : active) if (held != scope) next.add(held);
                    active = next.toArray(Scope[]::new);
                }
            } catch (Throwable failure) { error(null); }
        }
        if (report != null) write(report, fixture, origin);
    }
    public static void finishing(GameTestInfo info) {
        try {
            for (Scope scope : active) if (scope.info == info) finish(scope, "test_info_finish_cleanup_only");
        } catch (Throwable failure) { error(null); }
    }
    private static void write(Map<String, Object> report, String fixture, List<Integer> origin) {
        try {
            byte[] bytes = (new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().serializeNulls().create().toJson(report) + "\n")
                    .getBytes(StandardCharsets.UTF_8);
            if (bytes.length > MAX_BYTES) { System.out.println("HG_NATIVE_ENTITY_PROMOTION_UNAVAILABLE byte_bound fixture=" + fixture); return; }
            Path cwd = Path.of("").toAbsolutePath().normalize();
            String profile = switch (cwd.getFileName().toString()) {
                case "gametest-world" -> "full";
                case "gametest-without-society" -> "without-society";
                default -> null;
            };
            if (profile == null) { System.out.println("HG_NATIVE_ENTITY_PROMOTION_UNAVAILABLE unexpected_working_directory fixture=" + fixture); return; }
            Path output = cwd.getParent().resolve("modern-native-evidence"); Files.createDirectories(output);
            String name = profile + "-" + fixture + "-" + origin.get(0) + "_" + origin.get(1) + "_" + origin.get(2) + "-entity-promotion.json";
            Files.write(output.resolve(name), bytes);
            System.out.println("HG_NATIVE_ENTITY_PROMOTION_FILE fixture=" + fixture + " bytes=" + bytes.length + " file=" + name);
        } catch (Throwable failure) {
            try { System.out.println("HG_NATIVE_ENTITY_PROMOTION_UNAVAILABLE " + bounded(failure.getClass().getName())); }
            catch (Throwable ignored) {}
        }
    }
}

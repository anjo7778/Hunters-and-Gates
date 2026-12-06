package com.huntersandgates.test;

import com.google.gson.Gson;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.server.MinecraftServer;

/** Passive whole-method boundaries; no optional Society type, worker call or queue write. */
public final class NativeCountryWorkObservation {
    private static final int BUDGET = 16, MAX_ROWS = 12_000, MAX_FAULTS = 16, ROWS_PER_LINE = 64;
    private static final Gson GSON = new Gson();
    private static final AtomicReference<Session> ACTIVE = new AtomicReference<>();

    public static Session open(MinecraftServer server, CountryState countries) {
        if (server == null || countries == null || !server.isSameThread()
                || CountryServer.data(server).state() != countries)
            throw new IllegalStateException("Country observation requires the existing canonical server-thread ledger");
        var session = new Session(server, countries);
        var previous = ACTIVE.compareAndExchange(null, session);
        if (previous != null) {
            previous.fault("overlapping_fixture");
            throw new IllegalStateException("A native country work observer is already active");
        }
        return session;
    }

    public static void before(MinecraftServer server, List<UUID> pending, int cursor, long nextSweep) {
        var session = ACTIVE.get();
        if (session != null) session.observe(server, pending, cursor, nextSweep, true);
    }

    public static void after(MinecraftServer server, List<UUID> pending, int cursor, long nextSweep) {
        var session = ACTIVE.get();
        if (session != null) session.observe(server, pending, cursor, nextSweep, false);
    }

    private record Frame(int tick, long gameTime, List<UUID> queue, int queueSize, int cursor, long nextSweep, int citizens) {}
    private record Row(int beforeTick, int afterTick, long beforeGameTime, long afterGameTime,
                       int beforeCursor, int afterCursor, int beforeQueueSize, int afterQueueSize,
                       long beforeNextSweep, long afterNextSweep, boolean sameQueue, boolean newSweep,
                       int beforeCitizens, int afterCitizens,
                       int processedIdentities, int newCitizens) {}

    public static final class Session implements AutoCloseable {
        private final MinecraftServer server;
        private final CountryState countries;
        private final int activationTick;
        private final List<Row> rows = new ArrayList<>();
        private final List<String> faults = new ArrayList<>();
        private Frame head, lastReturn;
        private int nextTick, observedTicks, processed, newCitizens, maxProcessed;
        private int sumTick = Integer.MIN_VALUE, tickProcessed, tickInvocations, omittedFaults;
        private boolean closed;

        private Session(MinecraftServer server, CountryState countries) {
            this.server = server;
            this.countries = countries;
            activationTick = nextTick = server.getTickCount();
        }

        private synchronized void fault(String reason) {
            if (faults.size() < MAX_FAULTS) faults.add(reason);
            else omittedFaults++;
        }

        private boolean context(MinecraftServer actual) {
            if (actual != server || !server.isSameThread()) {
                fault("wrong_server_or_thread");
                return false;
            }
            var saved = CountryServer.data(server);
            if (!saved.healthy() || saved.state() != countries) {
                fault("superseded_or_unhealthy_country_ledger");
                return false;
            }
            return true;
        }

        private synchronized void observe(MinecraftServer actual, List<UUID> queue,
                                          int cursor, long nextSweep, boolean beginning) {
            try {
                if (closed || !context(actual)) return;
                if (queue == null || cursor < 0 || cursor > queue.size()) {
                    fault("invalid_queue_cursor");
                    return;
                }
                var current = new Frame(server.getTickCount(), server.overworld().getGameTime(),
                        queue, queue.size(), cursor, nextSweep, countries.citizenCount());
                if (beginning) {
                    if (head != null) { fault("head_without_prior_return"); return; }
                    if (current.tick() != nextTick) fault("missing_or_duplicate_worker_tick:" + current.tick());
                    if (lastReturn != null && (current.queue() != lastReturn.queue()
                            || current.queueSize() != lastReturn.queueSize() || current.cursor() != lastReturn.cursor()
                            || current.nextSweep() != lastReturn.nextSweep()))
                        fault("queue_state_changed_outside_worker");
                    head = current;
                    return;
                }
                if (head == null) { fault("return_without_head"); return; }
                var before = head;
                head = null;
                boolean sweep = before.nextSweep() != current.nextSweep();
                int work = sweep ? current.cursor() : current.cursor() - before.cursor();
                int added = current.citizens() - before.citizens();
                if (rows.size() == MAX_ROWS) fault("invocation_row_capacity_exceeded");
                else rows.add(new Row(before.tick(), current.tick(), before.gameTime(), current.gameTime(),
                        before.cursor(), current.cursor(), before.queueSize(), current.queueSize(),
                        before.nextSweep(), current.nextSweep(), before.queue() == current.queue(), sweep,
                        before.citizens(), current.citizens(), work, added));
                if (before.tick() != current.tick() || before.gameTime() != current.gameTime()) {
                    fault("boundary_tick_or_game_time_changed");
                    return;
                }
                if (sweep) {
                    if (before.cursor() != before.queueSize() || before.gameTime() < before.nextSweep()
                            || current.nextSweep() != Math.addExact(before.gameTime(), 200L)
                            || (before.queue() == current.queue() && current.queueSize() != 0)) {
                        fault("invalid_native_sweep_reset");
                        return;
                    }
                } else {
                    if (before.queue() != current.queue() || before.queueSize() != current.queueSize()) {
                        fault("queue_changed_without_native_sweep"); return;
                    }
                }
                if (work < 0 || work > BUDGET) fault("regional_invocation_budget:" + work);
                if (added < 0 || added > work) fault("regional_citizen_delta_exceeds_processed:" + added);
                if (sumTick != current.tick()) {
                    sumTick = current.tick(); tickProcessed = 0; tickInvocations = 0;
                }
                tickProcessed = Math.addExact(tickProcessed, work);
                tickInvocations++;
                if (tickInvocations != 1) fault("multiple_regional_invocations_in_tick:" + current.tick());
                if (tickProcessed > BUDGET) fault("regional_tick_budget:" + tickProcessed);
                maxProcessed = Math.max(maxProcessed, tickProcessed);
                processed = Math.addExact(processed, work);
                newCitizens = Math.addExact(newCitizens, added);
                observedTicks++;
                nextTick = Math.addExact(current.tick(), 1);
                lastReturn = current;
            } catch (RuntimeException | LinkageError failure) {
                fault("boundary_observation_failure:" + failure.getClass().getSimpleName());
            }
        }

        /** GameTest callbacks precede Post: require completed ticks strictly before this boundary. */
        public synchronized void assertThrough(int serverTickExclusive) {
            try {
                if (!context(server)) return;
                if (closed) fault("checkpoint_after_close");
                if (head != null) fault("checkpoint_with_unpaired_head");
                if (serverTickExclusive < activationTick || serverTickExclusive != server.getTickCount()
                        || nextTick != serverTickExclusive)
                    fault("incomplete_native_tick_window:" + nextTick + ":" + serverTickExclusive);
            } catch (RuntimeException | LinkageError failure) {
                fault("checkpoint_failure:" + failure.getClass().getSimpleName());
            }
        }

        public synchronized List<String> faults() { return List.copyOf(faults); }
        public synchronized int observedTicks() { return observedTicks; }
        public synchronized int processedIdentities() { return processed; }
        public synchronized int maxProcessedPerTick() { return maxProcessed; }

        public synchronized Map<String, Object> snapshot() {
            var result = new LinkedHashMap<String, Object>();
            result.put("scope", "original_regional_worker_boundaries_not_global_citizen_growth");
            result.put("activation_server_tick", activationTick);
            result.put("next_expected_server_tick", nextTick);
            result.put("observed_ticks", observedTicks);
            result.put("processed_identities_including_tombstones", processed);
            result.put("regional_new_citizens", newCitizens);
            result.put("max_processed_per_tick", maxProcessed);
            result.put("per_tick_budget", BUDGET);
            result.put("row_capacity", MAX_ROWS);
            result.put("rows", List.copyOf(rows));
            result.put("faults", List.copyOf(faults));
            result.put("omitted_faults", omittedFaults);
            result.put("unpaired_head", head != null);
            result.put("closed", closed);
            return Map.copyOf(result);
        }

        @Override public synchronized void close() {
            if (closed) return;
            if (head != null) fault("closed_with_unpaired_head");
            if (nextTick < server.getTickCount()) fault("closed_with_missing_native_ticks");
            closed = true;
            if (!ACTIVE.compareAndSet(this, null)) fault("active_observer_replaced");
            try {
                var summary = new LinkedHashMap<>(snapshot());
                summary.remove("rows");
                summary.put("row_count", rows.size());
                summary.put("row_chunks", (rows.size() + ROWS_PER_LINE - 1) / ROWS_PER_LINE);
                for (int first = 0; first < rows.size(); first += ROWS_PER_LINE) {
                    var chunk = Map.of("activation_tick", activationTick, "chunk_index", first / ROWS_PER_LINE,
                            "first_row_index", first, "rows", List.copyOf(rows.subList(first,
                                    Math.min(rows.size(), first + ROWS_PER_LINE))));
                    com.mojang.logging.LogUtils.getLogger().info("HG_POPULATION_COUNTRY_WORK_ROWS {}", GSON.toJson(chunk));
                }
                com.mojang.logging.LogUtils.getLogger().info("HG_POPULATION_COUNTRY_WORK {}", GSON.toJson(summary));
            } catch (RuntimeException | LinkageError failure) {
                fault("close_evidence_failure:" + failure.getClass().getSimpleName());
            }
        }
    }

    private NativeCountryWorkObservation() {}
}

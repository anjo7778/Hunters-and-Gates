package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.concurrent.locks.LockSupport;

/** Independent deadline for this disposable profile, including a blocked render/server shutdown. */
final class StoryFixtureWatchdog {
    static final long TOTAL_NANOS = 900_000_000_000L;
    private static final long STEP_NANOS = 180_000_000_000L;
    private final CityFixtureWatchdog.Deadlines deadlines;
    private final Path output;
    private final Thread monitor;
    private final Object reportLock = new Object();
    private String latest = "{}";

    StoryFixtureWatchdog(Path output, long now) {
        if (!Boolean.getBoolean("huntersgates.storySmoke")) throw new IllegalStateException("Isolated story fixture required");
        this.output = output;
        // Reuse the existing atomically tested deadline state machine, never its city profile or reports.
        deadlines = new CityFixtureWatchdog.Deadlines(now, TOTAL_NANOS, STEP_NANOS);
        monitor = new Thread(this::monitor, "HuntersGates-story-fixture-watchdog");
        monitor.setDaemon(true); monitor.start();
    }

    long begin(String name) { return deadlines.beginStep(name, System.nanoTime()); }
    boolean complete(long sequence) { return deadlines.completeStep(sequence, System.nanoTime()); }
    boolean active() { return deadlines.snapshot().phase() == CityFixtureWatchdog.Phase.ACTIVE; }
    boolean finish() {
        boolean complete = deadlines.finish(System.nanoTime()); monitor.interrupt(); return complete;
    }
    void publish(String json) throws IOException {
        synchronized (reportLock) {
            if (deadlines.snapshot().phase() == CityFixtureWatchdog.Phase.TIMED_OUT) return;
            write(output.resolve("result.json"), json); latest = json;
        }
    }
    private void monitor() {
        while (true) {
            var state = deadlines.snapshot();
            if (state.phase() == CityFixtureWatchdog.Phase.FINISHED) return;
            var timeout = state.phase() == CityFixtureWatchdog.Phase.TIMED_OUT ? state.timeout()
                    : deadlines.expire(state, System.nanoTime());
            if (timeout != null) { expired(timeout); return; }
            LockSupport.parkNanos(100_000_000L); Thread.interrupted();
        }
    }
    private void expired(CityFixtureWatchdog.Timeout timeout) {
        Thread terminator = new Thread(() -> {
            long until = System.nanoTime() + 10_000_000_000L;
            while (System.nanoTime() - until < 0) LockSupport.parkNanos(until - System.nanoTime());
            halt();
        }, "HuntersGates-story-fixture-timeout-exit");
        terminator.setDaemon(true); terminator.start();
        try {
            synchronized (reportLock) {
                var report = JsonParser.parseString(latest).getAsJsonObject();
                report.addProperty("schema", 1); report.addProperty("status", "failed");
                report.addProperty("recorded_at", Instant.now().toString());
                report.addProperty("current_step", timeout.step());
                report.addProperty("error", "Story fixture " + timeout.reason() + " deadline exceeded");
                report.addProperty("elapsed_ms", timeout.totalElapsed() / 1_000_000);
                report.addProperty("watchdog_limit_ms", TOTAL_NANOS / 1_000_000);
                write(output.resolve("result.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report));
            }
        } catch (Throwable failure) {
            System.err.println("HUNTERS_GATES_STORY_WATCHDOG_REPORT_FAILED: " + failure.getClass().getName());
        }
        System.err.println("HUNTERS_GATES_STORY_WATCHDOG_FAILED: " + timeout.reason() + "; step=" + timeout.step());
        halt();
    }
    private static void halt() { if (Boolean.getBoolean("huntersgates.storySmoke")) Runtime.getRuntime().halt(124); }
    private static void write(Path path, String json) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(temporary, json);
        try { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
        catch (AtomicMoveNotSupportedException unsupported) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
    }
}

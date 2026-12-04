package com.huntersandgates.worldgen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** Standalone Java 21 smoke for the real filesystem protocol, no game stubs. */
public final class LivingLocalWriteJournalSmoke {
    private static final String GEOMETRY = "ab".repeat(32);
    private LivingLocalWriteJournalSmoke() {}

    public static void main(String[] args) throws IOException {
        Path root = Files.createTempDirectory("hg-living-write-test-");
        try {
            run(root);
            System.out.println("LivingLocalWriteJournal filesystem smoke passed");
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private static void run(Path root) throws IOException {
        Path clean = Files.createDirectory(root.resolve("clean"));
        Path marker = clean.resolve(LivingLocalWriteJournal.FILE_NAME);
        LivingLocalWriteJournal.requireClean(clean);
        var flushed = new AtomicBoolean();
        try (var permit = LivingLocalWriteJournal.begin(clean, GEOMETRY, -9, 12)) {
            check(Files.size(marker) == 96, "Bounded marker");
            reject(() -> LivingLocalWriteJournal.requireClean(clean));
            reject(() -> LivingLocalWriteJournal.begin(clean, GEOMETRY, 0, 0));
            permit.complete((x, z) -> {
                check(x == -9 && z == 12, "Exact origin identity");
                check(Files.exists(marker), "Marker retained until persistence callback");
                flushed.set(true);
            });
        }
        check(flushed.get() && Files.notExists(marker), "Successful completion clears marker");
        LivingLocalWriteJournal.requireClean(clean);

        Path handed = Files.createDirectory(root.resolve("handoff"));
        Thread recipient = Thread.currentThread();
        var task = new FutureTask<LivingLocalWriteJournal.Permit>(() -> {
            var permit = LivingLocalWriteJournal.begin(handed, GEOMETRY, -3, 7);
            permit.transferTo(recipient);
            rejectState(() -> permit.complete((x, z) -> { throw new AssertionError("Old owner wrote"); }));
            rejectState(permit::close);
            return permit;
        });
        Thread worker = new Thread(task, "living-journal-worker");
        worker.start();
        LivingLocalWriteJournal.Permit transferred;
        try {
            transferred = task.get(15, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted worker handoff", interrupted);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException failedHandoff) {
            throw new IOException("Worker handoff failed", failedHandoff);
        }
        try (transferred) {
            rejectState(() -> transferred.transferTo(worker));
            transferred.complete((x, z) -> {
                check(x == -3 && z == 7, "Transferred permit keeps origin identity");
                rejectState(transferred::close);
                rejectState(() -> transferred.complete((a, b) -> {
                    throw new AssertionError("Recursive commit ran");
                }));
                check(Files.exists(handed.resolve(LivingLocalWriteJournal.FILE_NAME)),
                        "Worker marker stays until recipient finishes");
            });
        }
        LivingLocalWriteJournal.requireClean(handed);

        Path interrupted = Files.createDirectory(root.resolve("interrupted"));
        try (var ignored = LivingLocalWriteJournal.begin(interrupted, GEOMETRY, 1, 2)) {
            // Simulate abandonment with no successful flush.
        }
        reject(() -> LivingLocalWriteJournal.requireClean(interrupted));
        reject(() -> LivingLocalWriteJournal.begin(interrupted, GEOMETRY, 1, 2));

        Path failed = Files.createDirectory(root.resolve("failed"));
        try (var permit = LivingLocalWriteJournal.begin(failed, GEOMETRY, 3, 4)) {
            reject(() -> permit.complete((x, z) -> { throw new IOException("Simulated failed flush"); }));
        }
        reject(() -> LivingLocalWriteJournal.requireClean(failed));

        Path changed = Files.createDirectory(root.resolve("changed"));
        Path changedMarker = changed.resolve(LivingLocalWriteJournal.FILE_NAME);
        try (var permit = LivingLocalWriteJournal.begin(changed, GEOMETRY, 5, 6)) {
            reject(() -> permit.complete((x, z) -> Files.writeString(changedMarker, "foreign marker")));
        }
        check(Files.readString(changedMarker).equals("foreign marker"), "Changed marker is preserved");
        reject(() -> LivingLocalWriteJournal.requireClean(changed));

        Path malformed = Files.createDirectory(root.resolve("malformed"));
        Files.createFile(malformed.resolve(LivingLocalWriteJournal.FILE_NAME));
        reject(() -> LivingLocalWriteJournal.requireClean(malformed));
        reject(() -> LivingLocalWriteJournal.begin(malformed, GEOMETRY, 7, 8));
    }

    @FunctionalInterface private interface Operation { void run() throws IOException; }
    private static void reject(Operation operation) throws IOException {
        try { operation.run(); }
        catch (IOException expected) { return; }
        throw new AssertionError("Unresolved write must fail closed");
    }
    private static void rejectState(Operation operation) throws IOException {
        try { operation.run(); }
        catch (IllegalStateException expected) { return; }
        throw new AssertionError("Foreign or recursive write permit use must fail closed");
    }

    private static void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
    }
}

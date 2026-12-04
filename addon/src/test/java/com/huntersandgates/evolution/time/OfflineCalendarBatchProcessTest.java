package com.huntersandgates.evolution.time;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class OfflineCalendarBatchProcessTest {
    @TempDir Path folder;

    @Test void realJvmHaltsAtEveryDurableBoundaryRecoverSameOriginalFilesExactlyOnce() throws Exception {
        String classpath = System.getProperty("huntersgates.offlineBatchTestClasspath");
        assertNotNull(classpath, "Use the exact prepared Gradle test runtime; do not substitute an invented classpath");
        assertFalse(classpath.isBlank());
        var args = folder.resolve("classpath.args");
        Files.writeString(args, "-cp\n\"" + classpath.replace("\\", "\\\\").replace("\"", "\\\"") + "\"\n");
        for (var cut : List.of("prepared_intent", "after_source_write", "source_acknowledged", "after_target_write", "committed_cursor")) {
            var directory = folder.resolve(cut); Files.createDirectory(directory);
            long faultPid = launch(cut, directory, args, 91);
            var store = new OfflineCalendarBatchStore(directory.resolve("work.nbt"), OfflineCalendarBatchTest.SEED);
            var interrupted = store.read(); assertNotNull(interrupted);
            if (!cut.equals("committed_cursor")) assertEquals(0, interrupted.committedNativeTicks());
            long resumePid = launch("resume", directory, args, 0); assertNotEquals(faultPid, resumePid);
            assertEquals(OfflineCalendarBatch.Disposition.COMPLETED, store.read().disposition());
            byte[] journal = Files.readAllBytes(directory.resolve("work.nbt"));
            byte[] source = Files.readAllBytes(directory.resolve("source.nbt"));
            byte[] target = Files.readAllBytes(directory.resolve("target.nbt"));
            long repeatPid = launch("resume", directory, args, 0); assertNotEquals(resumePid, repeatPid);
            assertArrayEquals(journal, Files.readAllBytes(directory.resolve("work.nbt")));
            assertArrayEquals(source, Files.readAllBytes(directory.resolve("source.nbt")));
            assertArrayEquals(target, Files.readAllBytes(directory.resolve("target.nbt")));
        }
    }

    private long launch(String stage, Path directory, Path classpath, int expected) throws Exception {
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        var java = Path.of(System.getProperty("java.home"), "bin", executable);
        var log = directory.resolve(stage + "-" + System.nanoTime() + ".log");
        var process = new ProcessBuilder(java.toString(), "-Xmx256m", "-XX:ActiveProcessorCount=1", "@" + classpath,
                OfflineCalendarBatchProcessProbe.class.getName(), stage, directory.toString())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        boolean finished = process.waitFor(45, TimeUnit.SECONDS);
        if (!finished) { process.destroyForcibly(); process.waitFor(15, TimeUnit.SECONDS); }
        assertTrue(finished, "Offline process probe timed out: " + stage);
        assertEquals(expected, process.exitValue(), () -> "Offline process " + stage + " failed; log " + log);
        if (expected == 0) assertTrue(Files.readString(log).contains("VERIFIED process=" + process.pid() + " cursor=20 source=7 target=1"));
        return process.pid();
    }
}

package com.huntersandgates.citylife;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Saved codec bytes and custody across JVMs; these are not native work receipts. */
final class RepairCodecProcessTest {
    private static final UUID JOB = UUID.fromString("4a7bba94-5771-48bd-8ad1-c1172c95aa45");
    private static final String SOURCE = "f/0/0/workshop/0";
    private static final String DESTINATION = "f/0/0/shop/0";
    private static final String LOWER = "{\"facing\":\"north\",\"half\":\"lower\",\"hinge\":\"left\",\"open\":\"true\",\"powered\":\"false\"}";
    private static final String UPPER = "{\"facing\":\"north\",\"half\":\"upper\",\"hinge\":\"left\",\"open\":\"true\",\"powered\":\"false\"}";
    @TempDir Path directory;

    @Test void unpaidFutureSupportCargoHasIdenticalBytesAcrossTwoFreshJvms() throws Exception {
        roundTripAcrossProcesses(false);
    }

    @Test void paidSupportReceiptHasIdenticalBytesAcrossTwoFreshJvms() throws Exception {
        roundTripAcrossProcesses(true);
    }

    private static RepairBlock door(String half) {
        return new RepairBlock(new Position(4, half.equals("lower") ? 81 : 82, 4),
                "minecraft:iron_door", Map.of("powered", "false", "open", "true", "hinge", "left",
                        "half", half, "facing", "north"));
    }

    private static CityLifeState savedState(boolean paid) {
        var state = new CityLifeState();
        assertTrue(state.bind("a".repeat(64)));
        state.registerFacility("f/0/0/house/1", "HOUSE", 0, 0, "Home");
        state.registerFacility(DESTINATION, "SHOP", 0, 0, "Shop");
        state.registerFacility(SOURCE, "WORKSHOP", 0, 0, "Workshop");
        var worker = state.civilians().iterator().next();
        var job = new RepairJob(JOB, DESTINATION, List.of(door("lower"), door("upper"),
                new RepairBlock(new Position(4, 80, 4), "minecraft:smooth_quartz", Map.of())), 7);
        job.repairWorker = worker.id();
        job.supportIndex = 2;
        if (paid) job.completedRecord(2);
        else job.repairCargo = new RepairCargo(SOURCE, worker.id(), "minecraft:smooth_quartz", 2);
        state.repairs.put(JOB, job);
        return state;
    }

    private void roundTripAcrossProcesses(boolean paid) throws Exception {
        var original = savedState(paid);
        var expectedJob = original.repairs.get(JOB);
        long money = original.totalGold();
        // The expected five-property byte order is explicit and independent of
        // whichever immutable-map iteration order this parent JVM received.
        JsonObject expected = JsonParser.parseString(CityLifeCodec.encode(original)).getAsJsonObject();
        var blocks = expected.getAsJsonArray("repairs").get(0).getAsJsonObject().getAsJsonArray("blocks");
        blocks.get(0).getAsJsonObject().add("properties", JsonParser.parseString(LOWER));
        blocks.get(1).getAsJsonObject().add("properties", JsonParser.parseString(UPPER));
        byte[] expectedBytes = expected.toString().getBytes(StandardCharsets.UTF_8);
        Path input = directory.resolve("saved.json");
        Files.write(input, expectedBytes);
        var outputs = List.of(directory.resolve("first.json"), directory.resolve("second.json"));
        var processes = new LinkedHashSet<Long>();
        for (Path output : outputs) {
            processes.add(runWorker(input, output));
            input = output;
        }
        assertEquals(2, processes.size(), "Both reopens must use separate fresh JVMs");
        for (Path output : outputs) {
            var loaded = CityLifeCodec.decode(Files.readString(output, StandardCharsets.UTF_8));
            var job = loaded.repairs.get(JOB);
            assertNotNull(job);
            assertEquals(expectedJob.blocks, job.blocks, "Original record order and every block property survive");
            assertEquals(expectedJob.repairWorker, job.repairWorker);
            assertEquals(expectedJob.repairCargo, job.repairCargo, "One unpaid future-index item is neither lost nor copied");
            assertEquals(paid ? Set.of(2) : Set.of(), job.paidAhead, "The original support receipt is retained once");
            assertEquals(paid ? -1 : 2, job.supportIndex);
            assertEquals(0, job.cursor);
            assertEquals(0, job.restored);
            assertEquals(7, job.observedCycle);
            assertEquals(money, loaded.totalGold(), "A pure reopen cannot transfer or create money");
            assertArrayEquals(expectedBytes, Files.readAllBytes(output),
                    "Native service byte-array equality must survive each separate JVM");
        }
    }

    private long runWorker(Path input, Path output) throws Exception {
        var classpath = new LinkedHashSet<String>();
        // Only compiled test/main output and the pinned Gson JAR are needed;
        // Gradle's bootstrap-only java.class.path is not the test classpath.
        for (Class<?> type : List.of(RepairCodecProcessTest.class, CityLifeCodec.class, Gson.class))
            classpath.add(Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toString());
        Path executable = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java");
        Path log = directory.resolve(output.getFileName() + ".log");
        var builder = new ProcessBuilder(executable.toString(), "-Xmx128m", "-Xms32m", "-XX:ActiveProcessorCount=2",
                "-cp", String.join(File.pathSeparator, classpath), ReencodeWorker.class.getName(),
                input.toAbsolutePath().toString(), output.toAbsolutePath().toString())
                .redirectErrorStream(true).redirectOutput(log.toFile());
        for (String inherited : List.of("JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS"))
            builder.environment().remove(inherited);
        var process = builder.start();
        try {
            assertTrue(process.waitFor(20, TimeUnit.SECONDS), "Bounded codec child JVM timed out");
            assertTrue(Files.size(log) <= 64 * 1024, "Unexpected codec child diagnostics");
            assertEquals(0, process.exitValue(), Files.readString(log, StandardCharsets.UTF_8));
            assertNotEquals(ProcessHandle.current().pid(), process.pid());
            assertTrue(Files.size(output) > 0 && Files.size(output) <= CityLifeCodec.MAX_BYTES);
            return process.pid();
        } finally {
            if (process.isAlive()) process.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
        }
    }

    public static final class ReencodeWorker {
        public static void main(String[] args) throws Exception {
            if (args.length != 2) throw new IllegalArgumentException("Exact saved input and new output are required");
            var state = CityLifeCodec.decode(Files.readString(Path.of(args[0]), StandardCharsets.UTF_8));
            Files.writeString(Path.of(args[1]), CityLifeCodec.encode(state), StandardCharsets.UTF_8);
        }
    }
}

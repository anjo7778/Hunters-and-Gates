package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.HuntersGates;
import com.huntersandgates.release.Alpha1Profile;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;

/** Read-only evidence for original legacy tests. Never owns test outcomes or gameplay state. */
@EventBusSubscriber(modid = HuntersGatesTestMod.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class OptionalSocietyAbsenceProof {
    private static final String ENABLE = "huntersgates.optionalSocietyAbsence";
    private static final String INVENTORY = "/optional-society-absence-inventory.json";
    private static final String REPORT = "optional-society-runtime.json";
    private static final int MAX_JSON = 1_048_576;
    private static Observation active;

    private OptionalSocietyAbsenceProof() {}

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean(ENABLE)) return;
        require(active == null, "The absence witness cannot replace a previous native process observation");
        try {
            var observed = new Observation(event.getServer());
            observed.start();
            active = observed;
        } catch (Exception failure) {
            com.mojang.logging.LogUtils.getLogger().error("HG_OPTIONAL_SOCIETY_ABSENCE_FAILED", failure);
            throw new IllegalStateException("Original optional-Society absence could not be established", failure);
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        if (!Boolean.getBoolean(ENABLE) || active == null) return;
        try {
            require(active.server == event.getServer(), "A different server cannot complete this absence observation");
            active.stop();
        } catch (Exception failure) {
            com.mojang.logging.LogUtils.getLogger().error("HG_OPTIONAL_SOCIETY_ABSENCE_FAILED", failure);
            throw new IllegalStateException("Original optional-Society observation did not close", failure);
        }
    }

    private static final class Observation {
        final MinecraftServer server;
        final Path directory = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
        final Map<String, Object> report = new LinkedHashMap<>();
        JsonObject inventory;
        Map<String, String> versions;
        String source, run, hostHash;

        Observation(MinecraftServer server) { this.server = server; }

        void start() throws Exception {
            require(server instanceof GameTestServer && server.isSameThread(), "Original GameTestServer is required");
            require(directory.getFileName().toString().equals("gametest-without-society"),
                    "Only the explicitly prepared fresh absent-Society directory is admitted");
            require(!Files.exists(directory.resolve(REPORT)) && !Files.exists(directory.resolve("gametest-results.xml")),
                    "Existing runtime proof and original outcomes must be preserved");
            source = System.getProperty("huntersgates.optionalSocietySource", "");
            run = System.getProperty("huntersgates.optionalSocietyRun", "");
            require(source.matches("[a-f0-9]{40}") && UUID.fromString(run).toString().equals(run),
                    "Exact source commit and native run UUID are required");
            require(new String(read(directory.resolve("optional-society.marker")), StandardCharsets.UTF_8).strip().equals(run),
                    "Original fresh-directory marker differs from this native process");
            byte[] hostBytes = read(directory.resolve("optional-society-host.json"));
            hostHash = hash(hostBytes);
            JsonObject host = JsonParser.parseString(new String(hostBytes, StandardCharsets.UTF_8)).getAsJsonObject();
            require(host.get("schema").getAsInt() == 1 && host.get("source_commit").getAsString().equals(source)
                            && host.get("run_id").getAsString().equals(run) && host.get("profile").getAsString().equals("legacy"),
                    "Original host identity differs from this native process");
            byte[] inventoryBytes;
            try (var input = OptionalSocietyAbsenceProof.class.getResourceAsStream(INVENTORY)) {
                require(input != null, "Versioned absence inventory is missing from the original test mod");
                inventoryBytes = input.readNBytes(MAX_JSON + 1);
            }
            require(inventoryBytes.length > 0 && inventoryBytes.length <= MAX_JSON, "Unbounded original absence inventory");
            inventory = JsonParser.parseString(new String(inventoryBytes, StandardCharsets.UTF_8)).getAsJsonObject();
            require(inventory.get("schema").getAsInt() == 1 && inventory.get("kind").getAsString().equals("optional_society_absence_v1")
                            && inventory.get("profile").getAsString().equals("legacy") && inventory.get("component_only").getAsBoolean()
                            && inventory.get("expected_count").getAsInt() == 10 && inventory.getAsJsonArray("cases").size() == 10
                            && host.get("inventory_sha256").getAsString().equals(hash(inventoryBytes)),
                    "The original ten-case absence inventory must be retained exactly");
            versions = observeRuntime();
            var selected = new ArrayList<Map<String, Object>>();
            var names = new java.util.TreeSet<String>();
            var actual = List.copyOf(GameTestRegistry.getAllTestFunctions());
            for (var element : inventory.getAsJsonArray("cases")) {
                var row = element.getAsJsonObject();
                String holder = row.get("holder").getAsString(), methodName = row.get("method").getAsString();
                var method = Class.forName(holder).getDeclaredMethod(methodName, GameTestHelper.class);
                var annotation = method.getAnnotation(GameTest.class);
                String name = methodName.toLowerCase(Locale.ROOT);
                require(annotation != null && Modifier.isPublic(method.getModifiers()) && Modifier.isStatic(method.getModifiers())
                                && !GameTestHooks.prefixGameTestTemplate(method) && name.equals(row.get("name").getAsString())
                                && names.add(name), "Original unprefixed native method changed or was duplicated");
                var matches = actual.stream().filter(test -> test.testName().equals(name)).toList();
                require(matches.size() == 1, "Each original native case must be selected once: " + name);
                var test = matches.getFirst();
                require(test.required() && !test.manualOnly() && !test.isFlaky() && test.maxAttempts() == 1 && test.requiredSuccesses() == 1
                                && test.structureName().equals(row.get("template").getAsString())
                                && test.batchName().equals(row.get("batch").getAsString())
                                && test.maxTicks() == row.get("timeout_ticks").getAsInt() && test.maxTicks() == annotation.timeoutTicks()
                                && test.setupTicks() == row.get("setup_ticks").getAsLong() && test.setupTicks() == annotation.setupTicks(),
                        "Original native case cannot change metadata, skip or retry: " + name);
                selected.add(Map.of("holder", holder, "method", methodName, "name", name, "template", test.structureName(),
                        "batch", test.batchName(), "timeout_ticks", test.maxTicks(), "setup_ticks", test.setupTicks()));
            }
            String filter = "^(?:" + String.join("|", names) + ")$";
            require(actual.size() == 10 && System.getProperty("huntersgates.gameTestFilter", "").equals(filter)
                            && host.get("filter").getAsString().equals(filter),
                    "The unchanged ten-case native inventory is the whole selected run");
            report.put("schema", 1); report.put("kind", "optional_society_runtime_v1");
            report.put("status", "started"); report.put("profile", "legacy"); report.put("component_only", true);
            report.put("source_commit", source); report.put("run_id", run); report.put("pid", ProcessHandle.current().pid());
            report.put("started_utc", Instant.now().toString()); report.put("host_sha256", hostHash);
            report.put("inventory_sha256", hash(inventoryBytes)); report.put("loaded_mods", versions);
            report.put("unavailable_classes", classAbsence()); report.put("selected", List.copyOf(selected));
            report.put("runtime_profile", inventory.get("runtime_profile").getAsString());
            report.put("game_test_server", true); report.put("native_profile_loaded", true);
            report.put("scope", "Original legacy component tests with optional Society absent; no Alpha, natural-survival or release acceptance");
            write(false);
            com.mojang.logging.LogUtils.getLogger().info("HG_OPTIONAL_SOCIETY_ABSENCE_STARTED run={} source={} original_cases=10", run, source);
        }

        Map<String, String> observeRuntime() {
            require(server.isSameThread() && Alpha1Profile.SPEC.isLoaded() && !Alpha1Profile.enabled(),
                    "The actual loaded production release profile must be legacy, not Alpha");
            require(Boolean.getBoolean("huntersgates.fullPackRuntime") && !Boolean.getBoolean("huntersgates.foodRuntime")
                            && !Boolean.getBoolean("huntersgates.currencyRuntime") && !Boolean.getBoolean("huntersgates.foodTestsOnly")
                            && !Boolean.getBoolean("huntersgates.currencyTestsOnly"), "The original loaded-core runtime is required");
            var mods = new TreeMap<String, String>();
            ModList.get().getMods().forEach(mod -> mods.put(mod.getModId(), mod.getVersion().toString()));
            for (var id : inventory.getAsJsonArray("required_mods"))
                require(mods.containsKey(id.getAsString()), "Original required core mod is missing: " + id.getAsString());
            for (var id : inventory.getAsJsonArray("absent_mods"))
                require(!mods.containsKey(id.getAsString()), "An excluded optional provider is actually loaded: " + id.getAsString());
            return Map.copyOf(mods);
        }

        Map<String, List<String>> classAbsence() throws ClassNotFoundException {
            var observed = new LinkedHashMap<String, List<String>>();
            var loaders = Map.of("production", HuntersGates.class.getClassLoader(), "test", OptionalSocietyAbsenceProof.class.getClassLoader(),
                    "context", Thread.currentThread().getContextClassLoader());
            for (var loader : loaders.entrySet()) {
                var absent = new ArrayList<String>();
                for (var type : inventory.getAsJsonArray("absent_classes")) {
                    String name = type.getAsString();
                    try {
                        Class.forName(name, false, loader.getValue());
                    } catch (ClassNotFoundException expected) {
                        absent.add(name);
                        continue;
                    }
                    throw new IllegalStateException("Society classes remain on the actual " + loader.getKey() + " runtime: " + name);
                }
                observed.put(loader.getKey(), List.copyOf(absent));
            }
            return Map.copyOf(observed);
        }

        void stop() throws Exception {
            require(versions.equals(observeRuntime()) && report.get("unavailable_classes").equals(classAbsence())
                            && hostHash.equals(hash(read(directory.resolve("optional-society-host.json")))),
                    "Native owner availability or original host identity changed during the original tests");
            report.put("status", "stopped"); report.put("stopped_utc", Instant.now().toString());
            report.put("absence_rechecked_after_tests", true);
            write(true);
            com.mojang.logging.LogUtils.getLogger().info("HG_OPTIONAL_SOCIETY_ABSENCE_STOPPED run={} source={} original_cases=10", run, source);
        }

        void write(boolean replace) throws Exception {
            Path path = directory.resolve(REPORT);
            String text = new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n";
            if (!replace) Files.writeString(path, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            else {
                Path pending = directory.resolve(REPORT + ".tmp");
                Files.writeString(pending, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                Files.move(pending, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static byte[] read(Path path) throws Exception {
        require(Files.isRegularFile(path) && !Files.isSymbolicLink(path) && Files.size(path) > 0 && Files.size(path) <= MAX_JSON,
                "Missing, redirected or unbounded original absence evidence: " + path.getFileName());
        return Files.readAllBytes(path);
    }

    private static String hash(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}

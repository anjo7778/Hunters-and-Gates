package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.neoforged.fml.loading.FMLPaths;

/** Retains the first original fixture failure; no observation supplies acceptance. */
public final class NativeFixtureFailureObservation {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final Set<String> FIXTURES = Set.of("arsenal_mastery", "native_redgate");
    private static final Map<String, String> CAPTURED = new LinkedHashMap<>();
    private static final int MAX_BYTES = 128 * 1024, MAX_MANIFEST_BYTES = 16 * 1024;

    /** Invoked only after an original assertion predicate or timeout has failed. */
    public static synchronized String capture(String fixture, String trigger, Supplier<Map<String, ?>> facts) {
        if (!FIXTURES.contains(fixture)) return "";
        if (CAPTURED.containsKey(fixture)) return CAPTURED.get(fixture);
        CAPTURED.put(fixture, ""); // A reentrant failure must not repeat world reads or overwrite evidence.
        var rows = new ArrayList<String>();
        try {
            new NativeFailureObservation(fixture, rows::add).capture(facts);
        } catch (RuntimeException | LinkageError | AssertionError failure) {
            observationFault(rows, fixture, "snapshot", failure);
        }
        var record = new LinkedHashMap<String, Object>();
        record.put("schema", 1);
        record.put("kind", "native_fixture_failure_observation_v1");
        record.put("scope", "OBSERVATION_ONLY_NO_ACCEPTANCE");
        record.put("fixture", fixture);
        record.put("trigger", bounded(trigger, 160));
        record.put("terminal_outcome_authority", "The unchanged original GameTest assertion or timeout and XML");
        record.put("limits", Map.of("fields", NativeFailureObservation.MAX_FIELDS,
                "field_payload_bytes", NativeFailureObservation.MAX_PAYLOAD_BYTES,
                "extra_observation_fault_rows", 2, "file_bytes", MAX_BYTES, "files_per_process", FIXTURES.size()));
        try {
            sourceStamp(record);
        } catch (IOException | RuntimeException | LinkageError | AssertionError failure) {
            record.put("source_stamp_unavailable", fault("source_stamp", failure));
        }
        record.put("rows", List.copyOf(rows));
        record.put("recorded_fields", rows.size());
        try {
            byte[] data = (new Gson().toJson(record) + "\n").getBytes(StandardCharsets.UTF_8);
            if (data.length > MAX_BYTES) throw new IOException("sidecar_byte_bound");
            Path game = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            Path directory = game.getParent().resolve("modern-native-evidence");
            if (Files.isSymbolicLink(directory)) throw new IOException("linked_sidecar_directory");
            Files.createDirectories(directory);
            String profile = switch (game.getFileName().toString()) {
                case "gametest-world" -> "full";
                case "gametest-without-society" -> "without-society";
                case "city-test-world" -> "city";
                case "modern-test-world" -> "modern";
                default -> "other";
            };
            Path target = directory.resolve(profile + "-native-fixture-" + fixture + "-failure.json");
            Files.write(target, data, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException | RuntimeException | LinkageError | AssertionError failure) {
            observationFault(rows, fixture, "sidecar", failure);
        }
        for (String row : rows) {
            try { LOGGER.warn("{}", row); }
            catch (RuntimeException | LinkageError ignored) { /* Preserve the original failure. */ }
        }
        String text = String.join("\n", rows);
        CAPTURED.put(fixture, text);
        return text;
    }

    private static void sourceStamp(Map<String, Object> record) throws IOException {
        String environment = System.getenv().getOrDefault("EXACT_SOURCE", System.getenv().getOrDefault("GITHUB_SHA", "local"));
        record.put("source_commit", bounded(environment, 160));
        record.put("source_stamp_kind", "environment_only");
        Path manifest = FMLPaths.GAMEDIR.get().resolve("native-weapon-contract-run.json");
        if (!Files.exists(manifest, LinkOption.NOFOLLOW_LINKS)) return;
        if (Files.isSymbolicLink(manifest) || !Files.isRegularFile(manifest, LinkOption.NOFOLLOW_LINKS)
                || Files.size(manifest) > MAX_MANIFEST_BYTES) throw new IOException("invalid_existing_run_manifest");
        byte[] data;
        try (var stream = Files.newInputStream(manifest)) { data = stream.readNBytes(MAX_MANIFEST_BYTES + 1); }
        if (data.length > MAX_MANIFEST_BYTES) throw new IOException("manifest_byte_bound");
        var run = JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
        if (run.get("schema").getAsInt() != 1 || !run.get("kind").getAsString().equals("native_weapon_contract_run_v1"))
            throw new IOException("invalid_existing_run_manifest_schema");
        String source = run.get("source_commit").getAsString();
        String nonce = run.get("run_nonce").getAsString();
        String runtime = run.get("runtime_profile").getAsString();
        if (!source.equals("local") && !source.matches("[0-9a-f]{40}")) throw new IOException("invalid_manifest_source");
        UUID.fromString(nonce);
        if (!runtime.matches("[a-z0-9_-]{1,160}")) throw new IOException("invalid_manifest_profile");
        record.put("source_commit", source);
        record.put("environment_source_commit", bounded(environment, 160));
        record.put("source_matches_environment", environment.equals("local") || environment.equals(source));
        record.put("source_stamp_kind", "existing_native_weapon_run_manifest");
        record.put("runtime_profile", runtime);
        record.put("run_nonce", nonce);
        try { record.put("run_manifest_sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data))); }
        catch (java.security.NoSuchAlgorithmException unavailable) { throw new IOException(unavailable); }
    }

    private static void observationFault(List<String> rows, String fixture, String where, Throwable failure) {
        try {
            new NativeFailureObservation(fixture, rows::add).capture(() -> Map.of("observation_failure", fault(where, failure)));
        } catch (RuntimeException | LinkageError | AssertionError ignored) { /* Preserve the original failure. */ }
    }
    private static String fault(String where, Throwable failure) { return bounded(where + ":" + failure.getClass().getName(), 256); }
    private static String bounded(String value, int limit) { return value == null ? "unavailable" : value.substring(0, Math.min(value.length(), limit)); }
    private NativeFixtureFailureObservation() {}
}

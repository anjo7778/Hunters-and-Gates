package com.huntersandgates.story.voice;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Opt-in local process renderer. Paths are exclusively local configuration, never server payloads. */
public final class LocalPiperSpeech implements AutoCloseable {
    public static final int MAX_JOBS = 3, MAX_CACHE_FILES = 32, MAX_SECONDS = 30;
    public static final long MAX_CACHE_BYTES = 64L * 1024 * 1024;
    private static final String RECIPE = "piper-1.3.0-pcm-v1";
    public record Clip(String key, PcmWave wave, boolean cached) {}
    private final Path python, pythonPath, cache;
    private final String locale;
    private final Map<String, Path> models;
    private final ThreadPoolExecutor worker;
    private final Map<String, CompletableFuture<Clip>> jobs = new HashMap<>();
    private volatile Process process;
    private volatile long epoch;

    private LocalPiperSpeech(Path python, Path pythonPath, Path cache, String locale, Map<String, Path> models) {
        this.python = python; this.pythonPath = pythonPath; this.cache = cache; this.locale = locale; this.models = Map.copyOf(models);
        worker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(MAX_JOBS - 1), task -> {
            var thread = new Thread(task, "huntersgates-local-voice"); thread.setDaemon(true); return thread;
        });
    }

    /** Missing/disabled config does nothing. Models and interpreter are never installed automatically. */
    public static Optional<LocalPiperSpeech> configured(Path settings, Path cache) throws IOException {
        if (!Files.isRegularFile(settings)) return Optional.empty();
        if (Files.size(settings) > 16_384) throw new IOException("Local voice settings too large");
        var values = new Properties();
        try (var input = Files.newInputStream(settings)) { values.load(input); }
        if (!values.getProperty("enabled", "false").equalsIgnoreCase("true")) return Optional.empty();
        Path python = localFile(values.getProperty("python", ""));
        if (!Files.isExecutable(python)) throw new IOException("Configured local Python is not executable");
        Path pythonPath = values.getProperty("pythonPath", "").isBlank() ? null
                : Path.of(values.getProperty("pythonPath")).toAbsolutePath().normalize();
        if (pythonPath != null && !Files.isDirectory(pythonPath)) throw new IOException("Missing local Python package directory");
        String language = VoiceProfile.languageTag(values.getProperty("locale", "en-US"));
        var models = new HashMap<String, Path>();
        for (String profile : VoiceCatalog.storyDefaults().profileIds()) {
            String value = values.getProperty("model." + profile.split(":", 2)[1], values.getProperty("model", ""));
            if (!value.isBlank()) {
                Path model = localFile(value); localFile(model + ".json");
                models.put(profile, model);
            }
        }
        if (models.isEmpty()) throw new IOException("No local voice model configured");
        return Optional.of(new LocalPiperSpeech(python, pythonPath, cache.toAbsolutePath().normalize(), language, models));
    }

    public synchronized CompletableFuture<Clip> request(String profile, String language, String text) {
        if (!models.containsKey(profile) || !locale.equals(VoiceProfile.languageTag(language)))
            return CompletableFuture.failedFuture(new IOException("Local voice profile/language unavailable"));
        String normalized = Normalizer.normalize(VoiceProfile.text(text.replace("\r\n", "\n"), 2048, false), Normalizer.Form.NFC);
        String job = profile + "/" + VoiceAssetIndex.textHash(normalized);
        var existing = jobs.get(job); if (existing != null) return existing;
        if (worker.isShutdown() || jobs.size() >= MAX_JOBS) return CompletableFuture.failedFuture(new IOException("Local voice queue full"));
        var future = new CompletableFuture<Clip>(); long acceptedEpoch = epoch; jobs.put(job, future);
        try { worker.execute(() -> {
            Clip rendered = null; Exception error = null;
            try { rendered = render(profile, normalized, acceptedEpoch); }
            catch (Exception failure) { error = failure; }
            synchronized (this) {
                jobs.remove(job, future);
                if (acceptedEpoch != epoch) future.cancel(false);
                else if (error != null) future.completeExceptionally(error);
                else future.complete(rendered);
            }
        }); } catch (java.util.concurrent.RejectedExecutionException unavailable) {
            jobs.remove(job, future);
            future.completeExceptionally(new IOException("Local voice worker unavailable", unavailable));
        }
        return future;
    }

    private Clip render(String profile, String text, long acceptedEpoch) throws Exception {
        if (acceptedEpoch != epoch) throw new IOException("Local speech cancelled");
        Path model = models.get(profile), config = Path.of(model + ".json");
        byte[] script;
        // Trusted classpath resource, deliberately NOT supplied by a server/resource pack.
        try (var source = LocalPiperSpeech.class.getResourceAsStream("/huntersgates/local_piper.py")) {
            if (source == null) throw new IOException("Missing local speech renderer");
            script = source.readNBytes(65_537);
        }
        if (script.length > 65_536) throw new IOException("Oversized local renderer");
        String modelIdentity = hex(hash((digest(model) + digest(config) + hex(hash(script))).getBytes(StandardCharsets.US_ASCII)));
        var identity = new VoiceProfile(profile, locale, "local_piper", modelIdentity, RECIPE);
        String key = VoiceCacheKey.of(identity, locale, text);
        Files.createDirectories(cache);
        Path target = cache.resolve(key + ".wav");
        if (Files.isRegularFile(target)) {
            try { return new Clip(key, PcmWave.read(target), true); }
            catch (IOException corrupt) { Files.deleteIfExists(target); }
        }
        Path wrapper = cache.resolve("local_piper.py");
        if (!Files.isRegularFile(wrapper) || Files.size(wrapper) != script.length
                || !java.util.Arrays.equals(script, Files.readAllBytes(wrapper))) Files.write(wrapper, script);
        Path temporary = Files.createTempFile(cache, "voice-", ".wav.tmp");
        try {
            var builder = new ProcessBuilder(python.toString(), wrapper.toString(), "--model", model.toString(),
                    "--config", config.toString(), "--output", temporary.toString());
            builder.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD);
            var env = builder.environment(); env.clear();
            env.put("ORT_DISABLE_TELEMETRY", "1"); env.put("PYTHONNOUSERSITE", "1"); env.put("PYTHONDONTWRITEBYTECODE", "1");
            env.put("OMP_NUM_THREADS", "2"); env.put("OPENBLAS_NUM_THREADS", "2"); env.put("MKL_NUM_THREADS", "2");
            env.put("LANG", "C.UTF-8");
            if (pythonPath != null) env.put("PYTHONPATH", pythonPath.toString());
            synchronized (this) {
                if (acceptedEpoch != epoch) throw new IOException("Local speech cancelled");
                process = builder.start();
            }
            Process running = process;
            try (var input = running.getOutputStream()) { input.write(text.getBytes(StandardCharsets.UTF_8)); }
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(MAX_SECONDS);
            while (!running.waitFor(100, TimeUnit.MILLISECONDS)) {
                if (acceptedEpoch != epoch || System.nanoTime() >= deadline || Files.size(temporary) > PcmWave.MAX_BYTES)
                    throw new IOException("Local speech cancelled, overlong, or timed out");
            }
            if (acceptedEpoch != epoch || running.exitValue() != 0) throw new IOException("Local speech renderer did not complete");
            PcmWave wave = PcmWave.read(temporary);
            trimCache(Files.size(temporary));
            try { Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (java.nio.file.AtomicMoveNotSupportedException unavailable) { Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING); }
            return new Clip(key, wave, false);
        } finally {
            Process running = process; process = null;
            if (running != null && running.isAlive()) running.destroyForcibly();
            Files.deleteIfExists(temporary);
        }
    }

    private void trimCache(long incoming) throws IOException {
        var files = new ArrayList<Path>();
        try (var values = Files.list(cache)) { values.filter(p -> p.getFileName().toString().matches("[a-f0-9]{64}\\.wav")).forEach(files::add); }
        files.sort(Comparator.comparingLong(path -> { try { return Files.getLastModifiedTime(path).toMillis(); } catch (IOException e) { return 0L; } }));
        long size = 0; for (var path : files) size += Files.size(path);
        while (!files.isEmpty() && (files.size() >= MAX_CACHE_FILES || size + incoming > MAX_CACHE_BYTES)) {
            Path oldest = files.removeFirst(); size -= Files.size(oldest); Files.deleteIfExists(oldest);
        }
    }

    public synchronized void cancelAll() {
        jobs.values().forEach(future -> future.cancel(false)); epoch++; jobs.clear(); worker.getQueue().clear();
        Process running = process; if (running != null && running.isAlive()) running.destroyForcibly();
    }
    @Override public void close() { cancelAll(); worker.shutdownNow(); }
    private static Path localFile(String value) throws IOException {
        if (value.isBlank()) throw new IOException("Missing configured local voice path");
        Path path = Path.of(value);
        if (!path.isAbsolute() || !Files.isRegularFile(path) || !Files.isReadable(path)) throw new IOException("Unavailable absolute local voice path");
        return path.normalize();
    }
    private static String digest(Path file) throws IOException {
        MessageDigest hash = digest();
        try (var input = Files.newInputStream(file)) {
            byte[] block = new byte[65_536]; int length;
            while ((length = input.read(block)) >= 0) hash.update(block, 0, length);
        }
        return hex(hash.digest());
    }
    private static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static byte[] hash(byte[] bytes) { return digest().digest(bytes); }
    private static String hex(byte[] bytes) { return HexFormat.of().formatHex(bytes); }
}

package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.evolution.time.LivingTimeSavedData;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.huntersandgates.evolution.time.OfflineCalendarAuditServer;
import com.huntersandgates.evolution.time.OfflineCalendarAuditStore;
import com.huntersandgates.evolution.time.OfflineCalendarJournal;
import com.huntersandgates.evolution.time.OfflineProgressionPolicy;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** Test-only observations around the real production lifecycle; never invokes its hooks itself. */
@EventBusSubscriber(modid = HuntersGatesTestMod.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class OfflineCalendarRestartServer {
    private static final List<String> STAGES = List.of("capture", "seal-crash", "resume", "disable", "blocked");
    private static Scenario active;
    private OfflineCalendarRestartServer() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeStartup(ServerStartedEvent event) {
        if (!Boolean.getBoolean("huntersgates.offlineCalendarRestart")) return;
        try {
            check(active == null, "One native restart observation per JVM");
            active = new Scenario(event.getServer());
        } catch (Throwable failure) { fail(failure); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterStartup(ServerStartedEvent event) {
        if (!Boolean.getBoolean("huntersgates.offlineCalendarRestart")) return;
        try { check(active != null, "Startup observations were registered"); active.opened(); }
        catch (Throwable failure) { fail(failure); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterStopping(ServerStoppingEvent event) {
        if (active == null) return;
        try { active.stopping(); } catch (Throwable failure) { fail(failure); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterStopped(ServerStoppedEvent event) {
        if (active == null) return;
        try { active.stopped(); } catch (Throwable failure) { fail(failure); }
    }

    private static final class Scenario {
        final MinecraftServer server;
        final Path directory, world, audit;
        final String stage, run;
        final long seed;
        final Map<String, Object> report = new LinkedHashMap<>();
        final Map<String, Object> startupWorld;
        final OfflineCalendarAuditStore.Checkpoint before;
        OfflineCalendarAuditStore.Checkpoint ready, stopped;
        String beforeHash, readyHash, stopHash;
        boolean observedStop;

        Scenario(MinecraftServer server) throws Exception {
            this.server = server;
            check(server.isSameThread() && server.isDedicatedServer() && !(server instanceof GameTestServer),
                    "Normal dedicated loader with the original level.dat is required");
            directory = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            audit = world.resolve("data").resolve(OfflineCalendarAuditStore.FILE_NAME);
            stage = System.getProperty("huntersgates.offlineCalendarRestartStage", "");
            run = System.getProperty("huntersgates.offlineCalendarRestartRun", "");
            UUID.fromString(run);
            check(STAGES.contains(stage) && Files.readString(directory.resolve("offline-calendar-run.marker")).trim().equals(run),
                    "Exact host-selected native process stage and run marker required");
            check(world.startsWith(directory) && world.getFileName().toString().equals("native-world"),
                    "Only the host's disposable native world may be tested");
            check(!Files.exists(directory.resolve(stage + "-result.json")), "A native verdict may not be reused");
            seed = server.overworld().getSeed();
            startupWorld = worldSnapshot();
            report.put("schema", 1); report.put("stage", stage); report.put("run", run);
            report.put("pid", ProcessHandle.current().pid());
            report.put("process_started", ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("observation_started", Instant.now().toString());
            report.put("os", System.getProperty("os.name")); report.put("java", System.getProperty("java.version"));
            report.put("provider", world.getFileSystem().provider().getClass().getName());
            report.put("file_store", Files.getFileStore(world).type()); report.put("world", world.toString());
            report.put("seed", seed); report.put("startup_world", startupWorld);
            report.put("loaded_level_sha256", hash(world.resolve("level.dat")));
            verifyNativeLevel();
            beforeHash = retain("before-start"); report.put("before_start_sha256", beforeHash);
            before = stage.equals("blocked") ? null : OfflineCalendarAuditStore.read(audit, seed);
        }

        void verifyNativeLevel() throws Exception {
            Path loadedPath = world.resolve("level.dat");
            check(Files.isRegularFile(loadedPath), "Normal dedicated startup saved native level.dat");
            Files.copy(loadedPath, directory.resolve(stage + "-loaded-level.dat"));
            if (stage.equals("capture")) return;
            Path originalPath = directory.resolve("host-before-" + stage + "-level.dat");
            var original = NbtIo.readCompressed(originalPath, NbtAccounter.create(16L * 1024 * 1024));
            var loaded = NbtIo.readCompressed(loadedPath, NbtAccounter.create(16L * 1024 * 1024));
            var originalData = original.getCompound("Data"); var loadedData = loaded.getCompound("Data");
            check(originalData.contains("LastPlayed", Tag.TAG_LONG) && loadedData.contains("LastPlayed", Tag.TAG_LONG),
                    "Original and loaded level.dat contain native last-played timestamps");
            long previous = originalData.getLong("LastPlayed"), next = loadedData.getLong("LastPlayed");
            check(previous > 0 && next >= previous, "Native LastPlayed can only advance at startup");
            originalData.remove("LastPlayed"); loadedData.remove("LastPlayed");
            check(original.equals(loaded), "Normal startup retains every level.dat field except Data.LastPlayed");
            check(originalData.getLong("Time") == server.overworld().getGameTime()
                            && originalData.getLong("DayTime") == server.overworld().getDayTime(),
                    "Actual world clock was loaded from the original native level.dat");
            report.put("original_level_sha256", hash(originalPath));
            report.put("original_last_played", previous); report.put("loaded_last_played", next);
            report.put("native_level_unchanged", true);
        }

        void opened() throws Exception {
            check(startupWorld.equals(worldSnapshot()), "Production audit startup cannot advance native gameplay clocks");
            var clock = LivingTimeServer.status(server);
            check(clock.healthy() && !clock.enabled() && !clock.paused() && clock.epoch() == null
                            && clock.settings().equals(LivingTimeSettings.defaults()),
                    "The untouched disabled clock and selected 60/35/5/5 durations remain intact");
            check(!Files.exists(world.resolve("data").resolve(LivingTimeSavedData.NAME + ".dat")),
                    "Audit capture must not adopt the solar clock");
            if (stage.equals("blocked")) {
                check(beforeHash != null && !OfflineCalendarAuditServer.status(server.createCommandSourceStack()).accepted(),
                        "A corrupt native checkpoint blocks the live audit session");
                check(command("hunterclock offline audit enable") == 0
                                && command("hunterclock offline audit disable") == 0,
                        "Owner commands cannot overwrite the corrupt checkpoint");
                check(beforeHash.equals(hash(audit)), "Invalid original bytes survive blocked owner commands");
                readyHash = retain("ready"); report.put("ready_sha256", readyHash);
                report.put("blocked", true); server.halt(false); return;
            }
            ready = OfflineCalendarAuditStore.read(audit, seed);
            switch (stage) {
                case "capture" -> {
                    check(before == null && ready == null && beforeHash == null,
                            "Untouched native startup creates no audit file");
                    check(command("hunterclock offline status") == 1 && command("hunterclock offline audit disable") == 1
                                    && !Files.exists(audit), "Read-only status and disabling an untouched world create no file");
                    check(command("hunterclock offline audit enable") == 1, "Real owner command enables future capture");
                    ready = OfflineCalendarAuditStore.read(audit, seed);
                    check(ready != null && ready.capturing() && ready.journal().status() == OfflineCalendarJournal.Status.EMPTY,
                            "First enable creates only an empty journal, never an invented departure");
                }
                case "seal-crash", "disable" -> {
                    long sequence = stage.equals("seal-crash") ? 1 : 2;
                    check(before != null && before.capturing() && before.journal().sequence() == sequence
                                    && before.journal().status() == OfflineCalendarJournal.Status.STOPPED,
                            "The original prior process wrote a genuine departure");
                    check(ready != null && ready.journal().status() == OfflineCalendarJournal.Status.EXCLUDED
                                    && ready.equals(before.opened(ready.journal().firstReturn())),
                            "Production startup sealed exactly the persisted first return");
                    check(ready.journal().proposal().admittedNativeTicks() == 0
                                    && ready.journal().proposal().observedNativeTicks() > 0
                                    && ready.journal().proposal().excludedNativeTicks() == ready.journal().proposal().observedNativeTicks()
                                    && ready.journal().proposal().proposedEnd().equals(before.journal().departure().position()),
                            "All actual absent time is excluded, with no proposed calendar movement");
                    if (stage.equals("disable")) {
                        check(command("hunterclock offline audit disable") == 1, "Real owner command stops future capture");
                        ready = OfflineCalendarAuditStore.read(audit, seed);
                        check(!ready.capturing() && ready.journal().sequence() == 2, "Disabling retains the original receipt");
                    }
                }
                case "resume" -> {
                    check(before != null && before.equals(ready) && ready.capturing()
                                    && ready.journal().status() == OfflineCalendarJournal.Status.EXCLUDED
                                    && ready.journal().sequence() == 1 && beforeHash.equals(hash(audit)),
                            "Abrupt restart reuses the original sealed receipt byte-for-byte without a new departure");
                }
                default -> throw new AssertionError("Unsupported native stage");
            }
            check(!OfflineCalendarAuditServer.capture(server.createCommandSourceStack().withPermission(0), false).accepted(),
                    "A low-permission source cannot change capture");
            check(!OfflineCalendarAuditServer.status(server.createCommandSourceStack().withPermission(0)).accepted(),
                    "A low-permission source cannot inspect private absence receipts");
            check(command("hunterclock offline status") == 1 && command("hunterclock offline status") == 1,
                    "Repeated actual owner status requests succeed");
            check(ready.equals(OfflineCalendarAuditStore.read(audit, seed)), "Status and unauthorized requests cannot mutate the receipt");
            readyHash = retain("ready"); report.put("ready_sha256", readyHash);
            report.put("startup_world_after", worldSnapshot());
            check(startupWorld.equals(worldSnapshot()), "Audit commands and sealing cannot advance native time");
            report.put("unauthorized_rejected", true); report.put("repeated_status_unchanged", true);
            if (stage.equals("seal-crash")) {
                report.put("status", "interrupted_after_verified_seal"); report.put("stopping_observed", false);
                writeReport(); Runtime.getRuntime().halt(86);
            }
            server.halt(false);
        }

        void stopping() throws Exception {
            check(!observedStop && !stage.equals("seal-crash"), "One clean shutdown observation, absent from the abrupt process");
            observedStop = true;
            if (stage.equals("blocked")) {
                check(readyHash.equals(hash(audit)), "Shutdown cannot replace a corrupt checkpoint");
            } else {
                stopped = OfflineCalendarAuditStore.read(audit, seed);
                if (ready.capturing()) {
                    check(stopped != null && stopped.capturing()
                                    && stopped.journal().status() == OfflineCalendarJournal.Status.STOPPED
                                    && stopped.journal().sequence() == ready.journal().sequence() + 1
                                    && stopped.journal().journalId().equals(ready.journal().journalId())
                                    && stopped.journal().departure().policy().mode() == OfflineProgressionPolicy.Mode.DISABLED,
                            "Actual production shutdown wrote one new disabled-policy departure");
                } else check(ready.equals(stopped) && readyHash.equals(hash(audit)),
                        "Disabled capture preserves the exact prior receipt during native shutdown");
            }
            stopHash = retain("after-stopping"); report.put("after_stopping_sha256", stopHash);
            report.put("stopping_world", worldSnapshot());
        }

        void stopped() throws Exception {
            check(observedStop && stopHash.equals(hash(audit)), "Final native world save preserves the verified audit file");
            report.put("after_stop_sha256", retain("after-stop"));
            report.put("saved_level_sha256", hash(world.resolve("level.dat")));
            check(report.get("saved_level_sha256") != null, "Normal dedicated shutdown saved native level.dat");
            check(!Files.exists(world.resolve("data").resolve(LivingTimeSavedData.NAME + ".dat")),
                    "The entire audit lifecycle leaves the default clock unadopted");
            report.put("stopping_observed", true); report.put("status", "passed"); writeReport();
        }

        int command(String text) throws Exception {
            return server.getCommands().getDispatcher().execute(text, server.createCommandSourceStack().withPermission(4).withSuppressedOutput());
        }

        Map<String, Object> worldSnapshot() {
            var level = server.overworld();
            return Map.of("game_time", level.getGameTime(), "day_time", level.getDayTime(),
                    "day_rate_bits", Float.floatToIntBits(level.getDayTimePerTick()),
                    "day_fraction_bits", Float.floatToIntBits(level.getDayTimeFraction()),
                    "players", server.getPlayerList().getPlayerCount());
        }

        String retain(String moment) throws Exception {
            if (!Files.exists(audit)) return null;
            Path copy = directory.resolve(stage + "-" + moment + ".nbt");
            Files.copy(audit, copy);
            check(hash(copy).equals(hash(audit)), "Retained checkpoint bytes match the actual native audit file");
            return hash(copy);
        }

        void writeReport() throws Exception {
            report.put("finished", Instant.now().toString());
            Path path = directory.resolve(stage + "-result.json");
            Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n");
            try (var channel = FileChannel.open(path, StandardOpenOption.WRITE)) { channel.force(true); }
        }
    }

    private static String hash(Path path) throws Exception {
        return Files.isRegularFile(path) ? HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))) : null;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void fail(Throwable failure) {
        failure.printStackTrace();
        try {
            if (active != null) {
                active.report.put("status", "failed"); active.report.put("failure", failure.toString()); active.writeReport();
            } else {
                Files.writeString(FMLPaths.GAMEDIR.get().resolve("offline-calendar-startup-failure.json"),
                        new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("status", "failed", "failure", failure.toString())) + "\n");
            }
        } catch (Throwable writing) { failure.addSuppressed(writing); }
        Runtime.getRuntime().halt(87);
    }
}

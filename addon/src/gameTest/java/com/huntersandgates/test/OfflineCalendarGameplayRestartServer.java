package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.evolution.EvolutionPolicyData;
import com.huntersandgates.evolution.time.LivingTimeSavedData;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.huntersandgates.evolution.time.LivingTimeState;
import com.huntersandgates.evolution.time.OfflineCalendarAuditStore;
import com.huntersandgates.evolution.time.OfflineCalendarBatch;
import com.huntersandgates.evolution.time.OfflineCalendarBatchCoordinator;
import com.huntersandgates.evolution.time.OfflineCalendarGameplayStore;
import com.huntersandgates.evolution.time.OfflineCalendarJournal;
import com.huntersandgates.evolution.time.OfflineProgressionPolicy;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.MonsterDifficultyPolicy;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Actual dedicated-server enabled-gameplay qualification. All test mutation is
 * confined to one declared historical capture fixture. Later processes only
 * observe production recovery, execute owner commands, and stop or halt the JVM.
 */
@EventBusSubscriber(modid = HuntersGatesTestMod.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class OfflineCalendarGameplayRestartServer {
    public static final List<String> STAGES = List.of("capture", "install-crash", "resume", "reopen", "disable");
    private static final MonsterSocietyState.Region HOME = new MonsterSocietyState.Region(400, 400);
    private static final BigDecimal CAP = new BigDecimal("0.001");
    private static final Set<String> PARTICIPANT_FILES = Set.of(
            LivingTimeSavedData.NAME + ".dat", MonsterSocietySavedData.NAME + ".dat",
            OfflineCalendarGameplayStore.FILE_NAME, OfflineCalendarGameplayStore.BATCH_FILE_NAME,
            OfflineCalendarAuditStore.FILE_NAME);
    private static Scenario active;

    public static void beforeRecovery(MinecraftServer server) {
        if (!Boolean.getBoolean("huntersgates.offlineCalendarGameplayRestart")) return;
        try { check(active == null, "One original startup per JVM"); active = new Scenario(server); }
        catch (Throwable failure) { fail(failure); }
    }

    public static void afterRecovery(MinecraftServer server) {
        if (active == null) return;
        try { check(active.server == server, "Original startup server identity"); active.recovered(); }
        catch (Throwable failure) { fail(failure); }
    }

    public static void afterOwnerInstall(OfflineCalendarBatch state, OfflineCalendarBatchCoordinator.Slice slice) {
        if (active == null || !active.stage.equals("install-crash")) return;
        try { active.interruptInstalled(state, slice); } catch (Throwable failure) { fail(failure); }
    }

    public static void afterFinalSave(MinecraftServer server) {
        if (active == null) return;
        try { check(active.server == server, "Original shutdown server identity"); active.finalSaved(); }
        catch (Throwable failure) { fail(failure); }
    }

    public static void beforeTerminalRetirement(OfflineCalendarGameplayStore.Checkpoint expected) {
        if (active == null) return;
        try { active.terminalRetiring(expected); } catch (Throwable failure) { fail(failure); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean("huntersgates.offlineCalendarGameplayRestart")) return;
        try { check(active != null, "Production pre-level recovery hook was observed"); active.started(); }
        catch (Throwable failure) { fail(failure); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void stopping(ServerStoppingEvent event) {
        if (active == null) return;
        try {
            check(active.server == event.getServer() && !active.observedStopping
                            && !List.of("install-crash", "resume").contains(active.stage),
                    "Only an actual clean process records shutdown");
            active.observedStopping = true;
        } catch (Throwable failure) { fail(failure); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void stopped(ServerStoppedEvent event) {
        if (active == null) return;
        try { active.stopped(); } catch (Throwable failure) { fail(failure); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(ServerTickEvent.Post event) {
        if (active == null || !active.awaitingCapture) return;
        try { active.captureWhenInitialized(); } catch (Throwable failure) { fail(failure); }
    }

    private static final class Scenario {
        final MinecraftServer server;
        final Path directory, world;
        final String stage, run;
        final long seed;
        final OfflineCalendarGameplayStore store;
        final OfflineCalendarGameplayStore.Checkpoint before;
        final Map<String, Object> report = new LinkedHashMap<>();
        final Map<String, Object> startup;
        final CompoundTag originalLevel;
        final Map<String, String> beforeHashes;
        OfflineCalendarGameplayStore.Checkpoint ready;
        Map<String, String> readyHashes, finalHashes;
        Map<String, Object> recoveredClock;
        boolean observedRecovery, observedStopping, observedFinalSave, observedTerminal, awaitingCapture;
        int warmupTicks;

        Scenario(MinecraftServer server) throws Exception {
            this.server = server;
            check(server.isSameThread() && server.isDedicatedServer() && !(server instanceof GameTestServer)
                            && server.overworld() == null && server.getPlayerList().getPlayerCount() == 0,
                    "Normal dedicated startup barrier precedes every native level and player");
            directory = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            stage = System.getProperty("huntersgates.offlineCalendarGameplayStage", "");
            run = System.getProperty("huntersgates.offlineCalendarGameplayRun", ""); UUID.fromString(run);
            check(STAGES.contains(stage) && Files.readString(directory.resolve("offline-gameplay-run.marker")).trim().equals(run),
                    "Exact host-selected native process and run marker required");
            check(world.startsWith(directory) && world.getFileName().toString().equals("native-world")
                            && !Files.exists(directory.resolve(stage + "-result.json")),
                    "Only a new verdict in the host's disposable original world is permitted");
            seed = server.getWorldData().worldGenOptions().seed(); check(seed == 606, "Pinned disposable native seed");
            store = new OfflineCalendarGameplayStore(world.resolve("data").resolve(OfflineCalendarGameplayStore.FILE_NAME), seed);
            startup = clockSnapshot(); originalLevel = read(world.resolve("level.dat"));
            beforeHashes = retain("before"); before = store.read();
            report.put("schema", 1); report.put("stage", stage); report.put("run", run);
            report.put("pid", ProcessHandle.current().pid());
            report.put("process_started", ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("observation_started", Instant.now().toString());
            report.put("os", System.getProperty("os.name")); report.put("java", System.getProperty("java.version"));
            report.put("provider", world.getFileSystem().provider().getClass().getName());
            report.put("file_store", Files.getFileStore(world).type()); report.put("world", world.toString());
            report.put("seed", seed); report.put("startup_clock", startup); report.put("before", beforeHashes);
            report.put("pre_level_barrier", true); verifyNativeReload();
        }

        void verifyNativeReload() throws Exception {
            var data = originalLevel.getCompound("Data");
            check(data.getLong("Time") == server.getWorldData().overworldData().getGameTime()
                            && data.getLong("DayTime") == server.getWorldData().overworldData().getDayTime(),
                    "Original native metadata owns the loaded world clock");
            if (stage.equals("capture")) return;
            var prior = read(directory.resolve("host-before-" + stage + "-level.dat"));
            var loaded = originalLevel.copy();
            check(prior.getCompound("Data").getLong("LastPlayed") <= loaded.getCompound("Data").getLong("LastPlayed"),
                    "Normal native startup only advances its last-played timestamp");
            prior.getCompound("Data").remove("LastPlayed"); loaded.getCompound("Data").remove("LastPlayed");
            check(prior.equals(loaded), "Actual native startup retained every original level field except LastPlayed");
            report.put("native_reload_preserved", true);
        }

        void recovered() throws Exception {
            check(!observedRecovery && server.overworld() == null && server.getPlayerList().getPlayerCount() == 0,
                    "Recovery completed before levels, entity callbacks, gameplay ticks, or player admission");
            check(!stage.equals("install-crash"), "The exact test-only native persistence barrier must interrupt this process");
            observedRecovery = true; ready = store.read(); readyHashes = retain("ready"); recoveredClock = clockSnapshot();
            report.put("ready", readyHashes); report.put("recovered_clock", recoveredClock);
            if (stage.equals("capture")) {
                check(before == null && ready == null && beforeHashes.get("gameplay") == null
                                && beforeHashes.get("clock") == null,
                        "Untouched startup creates no gameplay configuration, clock, or invented departure");
                check(startup.equals(recoveredClock), "Disabled startup leaves original native clocks unchanged"); return;
            }
            check(ready != null && ready.journal().status() == OfflineCalendarJournal.Status.APPLIED,
                    "Production startup retained a genuine successfully applied terminal receipt");
            long expectedSequence = stage.equals("disable") ? 2 : 1;
            check(ready.journal().sequence() == expectedSequence, "Only a genuine stop can create another absence");
            var terminal = ready.journal().resolution();
            check(terminal != null && terminal.disposition() == OfflineCalendarBatch.Disposition.COMPLETED
                            && terminal.committedNativeTicks() == ready.journal().proposal().admittedNativeTicks()
                            && terminal.cancelledNativeTicks() == 0 && store.batches().read() == null,
                    "Every required native owner completed before the journal consumed the sealed interval");
            check(terminal.requiredOwners().size() == 3, "Native level date, Living Time, and original ecology all participate");
            if (!stage.equals("reopen")) check(observedTerminal, "Original durable terminal batch was observed before its native retirement");
            check(ready.journal().departure().policy().mode() == OfflineProgressionPolicy.Mode.LIMITED
                            && ready.journal().departure().policy().maximumCalendarDays().compareTo(CAP) == 0
                            && ready.journal().proposal().admittedNativeTicks() == 100
                            && ready.journal().proposal().excludedNativeTicks() > 0,
                    "Explicit 0.001-calendar-day cap freezes exactly 100 actual nominal ticks in this night phase");
            check(ready.journal().departure().settings().equals(LivingTimeSettings.defaults().withEnabled(true)),
                    "Original 60/35/5/5 durations remain frozen through recovery");
            if (stage.equals("resume")) {
                check(before != null && before.journal().status() == OfflineCalendarJournal.Status.PENDING
                                && before.journal().firstReturn().equals(ready.journal().firstReturn())
                                && before.journal().proposal().equals(ready.journal().proposal()),
                        "Interrupted recovery reuses the exact original first-return observation and excluded tail");
            } else if (stage.equals("reopen")) {
                check(before.equals(ready) && beforeHashes.equals(readyHashes),
                        "Repeated completed reopen neither reapplies resources nor rewrites original terminal records");
            }
            verifyEffects(); verifyRecoveryLevelFields();
            report.put("operation", ready.journal().departure().operationId().toString());
            report.put("sequence", ready.journal().sequence());
            report.put("first_return", ready.journal().firstReturn().toString());
            report.put("admitted_ticks", ready.journal().proposal().admittedNativeTicks());
            report.put("excluded_ticks", ready.journal().proposal().excludedNativeTicks());
            report.put("committed_ticks", terminal.committedNativeTicks());
            report.put("owner_count", terminal.requiredOwners().size()); report.put("terminal_batch_retired", true);
        }

        void terminalRetiring(OfflineCalendarGameplayStore.Checkpoint expected) throws Exception {
            var batch = store.batches().read();
            if (batch == null) return;
            check(!observedTerminal && expected.equals(store.read()) && expected.journal().resolution() != null
                            && batch.disposition() == OfflineCalendarBatch.Disposition.COMPLETED
                            && expected.journal().resolution().batch(batch.journal()).equals(batch),
                    "The original durable terminal batch proves the entire consumed journal before retirement");
            observedTerminal = true; report.put("terminal", retain("terminal"));
            report.put("terminal_revision", batch.revision());
        }

        void interruptInstalled(OfflineCalendarBatch supplied, OfflineCalendarBatchCoordinator.Slice slice) throws Exception {
            check(server.overworld() == null && !observedRecovery && !observedStopping,
                    "A test-only process interruption happens exclusively inside pre-level production recovery");
            // Wait until all changed native owners are durable. The final one
            // has returned, but the coordinator has not acknowledged it yet.
            var clock = durableClock(); var ecology = durableEcology(); var level = read(world.resolve("level.dat")).getCompound("Data");
            if (!clock.position().equals(slice.through()) || level.getLong("DayTime") != slice.through().nativeDayTime()
                    || ecology.completedDay() != 64) return;
            var checkpoint = store.read(); var batch = store.batches().read();
            check(checkpoint.journal().status() == OfflineCalendarJournal.Status.PENDING
                            && batch != null && batch.disposition() == OfflineCalendarBatch.Disposition.RUNNING
                            && batch.intent() != null && batch.intent().applying()
                            && batch.committedNativeTicks() == 0
                            && batch.intent().owners().stream().anyMatch(image -> !image.installed())
                            && batch.requiredOwners().size() == 3
                            && batch.operationId().equals(supplied.operationId()),
                    "Real native effects precede their last durable acknowledgement and committed cursor");
            check(batch.intent().owners().stream().filter(OfflineCalendarBatch.OwnerImage::installed).count() >= 1,
                    "Earlier native owner acknowledgements really committed before the late-owner interruption");
            ready = checkpoint; readyHashes = retain("cut");
            report.put("cut", readyHashes); report.put("cut_clock", clockSnapshot());
            report.put("operation", checkpoint.journal().departure().operationId().toString());
            report.put("first_return", checkpoint.journal().firstReturn().toString());
            report.put("committed_ticks", 0); report.put("owner_count", 3);
            report.put("acknowledged_owners", batch.intent().owners().stream().filter(OfflineCalendarBatch.OwnerImage::installed).count());
            report.put("status", "interrupted_after_native_install"); report.put("stopping_observed", false);
            report.put("final_save_observed", false); writeReport(); Runtime.getRuntime().halt(88);
        }

        void started() throws Exception {
            check(observedRecovery && server.overworld() != null && server.getPlayerList().getPlayerCount() == 0,
                    "Normal native lifecycle admits no players before completed recovery");
            check(recoveredClock.equals(clockSnapshot()), "Level creation and native startup did not tick the world after recovery");
            if (stage.equals("capture")) {
                server.overworld().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                server.getWorldData().overworldData().setGameTime(63 * 24_000L);
                awaitingCapture = true; return;
            }
            var clock = LivingTimeServer.status(server);
            check(clock.healthy() && clock.enabled() && !clock.paused()
                            && clock.position().equals(ready.journal().proposal().proposedEnd()),
                    "Ordinary live clock loads the recovered SavedData and native date coherently");
            var nativeEcology = MonsterSocietyServer.existingData(server);
            check(nativeEcology != null && Arrays.equals(nativeEcology.state().encode(), durableEcology().encode()),
                    "The original live ecology cache sees the exact persisted recovery result");
            check(command("hunterclock offline status") == 1 && command("hunterclock offline status") == 1,
                    "Actual owner status can inspect the completed operation repeatedly");
            check(!unauthorized("hunterclock offline disable"), "Permission-zero command cannot edit private offline policy");
            check(ready.equals(store.read()), "Repeated read-only and denied commands preserve the original receipt");
            report.put("live_owner_coherence", true); report.put("unauthorized_rejected", true);
            if (stage.equals("resume")) {
                report.put("status", "interrupted_after_completed_recovery"); report.put("stopping_observed", false);
                report.put("final_save_observed", false); writeReport(); Runtime.getRuntime().halt(89);
            }
            if (stage.equals("disable")) {
                check(command("hunterclock offline disable") == 1, "Actual owner command disables future gameplay departures");
                var disabled = store.read();
                check(disabled.configuration().policy().mode() == OfflineProgressionPolicy.Mode.DISABLED
                                && disabled.journal().equals(ready.journal()),
                        "Disabling future capture preserves the original applied receipt and finite rewards");
                ready = disabled; readyHashes = retain("disabled"); report.put("disabled", readyHashes);
            }
            server.halt(false);
        }

        @SuppressWarnings("unchecked")
        void capture() throws Exception {
            check(command("hunterclock offline status") == 1 && command("hunterclock offline disable") == 1
                            && store.read() == null, "Inspecting/disabling untouched gameplay creates no departure");
            var level = server.overworld();
            var fixture = OfflineCalendarGameplayFixture.create(seed, HOME);
            var selectedMode = MonsterDifficultyPolicy.Mode.valueOf(System.getProperty(
                    "huntersgates.offlineCalendarGameplayMonsterMode", "NATURAL_DYNAMIC"));
            check(selectedMode == MonsterDifficultyPolicy.Mode.NATURAL_DYNAMIC || selectedMode == MonsterDifficultyPolicy.Mode.CATACLYSMIC_V1,
                    "Only the explicitly requested paid-growth profile is supported by this disclosed fixture");
            check(fixture.state().selectDifficulty(0, selectedMode, 63),
                    "The disclosed historical native owner explicitly adopts its selected profile before departure");
            var saved = new MonsterSocietySavedData(fixture.state());
            level.getDataStorage().set(MonsterSocietySavedData.NAME, saved);
            // Explicit historical fixture installs the original native owner in
            // both of its caches, exactly as the existing native tests do.
            Field field = MonsterSocietyServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            ((Map<MinecraftServer, MonsterSocietySavedData>) field.get(null)).put(server, saved);
            check(command("time set 17999") != 0 && command("hunterclock enable") == 1
                            && command("hunterevolution monsters enable") == 1,
                    "Actual owner commands adopt the selected clock and existing monster growth policy");
            check(command("hunterclock offline limited ecology 0.001") == 1,
                    "Actual owner explicitly selects finite ecology-only limited progression");
            ready = store.read();
            check(ready != null && ready.journal().status() == OfflineCalendarJournal.Status.EMPTY
                            && ready.configuration().policy().mode() == OfflineProgressionPolicy.Mode.LIMITED,
                    "Enabling future work does not invent a prior stopped interval");
            var clock = LivingTimeServer.status(server);
            check(clock.position().nativeDayTime() == 17_999 && clock.settings().equals(LivingTimeSettings.defaults().withEnabled(true))
                            && LivingTimeServer.ecologyDay(server).orElseThrow() == 63,
                    "Declared historical ecology and genuine native solar midnight have matching anchors");
            report.put("fixture", "Existing schema-four historical champion, native settled identity, 63 completed ecology days, 500 original stock before native prehistory; original ecology adopts " + selectedMode.label() + " revision one after day 63");
            report.put("individual", fixture.individual().toString()); report.put("fixture_ecology", metrics(fixture.state(), fixture.individual()));
            report.put("capture_clock", clockSnapshot()); report.put("explicit_cap_days", CAP.toPlainString());
        }

        void captureWhenInitialized() throws Exception {
            check(stage.equals("capture") && warmupTicks++ < 400, "Original native Society initialization has a finite 400-tick wait");
            var type = Class.forName("com.nexshey.huntersociety.data.HunterSocietySavedData");
            Object society = type.getMethod("get", net.minecraft.server.level.ServerLevel.class).invoke(null, server.overworld());
            if (!(boolean) type.getMethod("isWorldAgeInitialized").invoke(society)) return;
            check((long) type.getMethod("getInitialWorldDay").invoke(society) == -1,
                    "Actual native Society initialization completed its original initial-world-day handoff");
            awaitingCapture = false; report.put("native_initialization_ticks", warmupTicks);
            report.put("native_society_initialized", true); capture(); server.halt(false);
        }

        void finalSaved() throws Exception {
            check(observedStopping && !observedFinalSave && !List.of("install-crash", "resume").contains(stage),
                    "Departure observes one complete native save before the world lock is released");
            observedFinalSave = true;
            var after = store.read();
            if (stage.equals("disable")) {
                check(ready.equals(after), "Disabled normal shutdown retains the exact consumed operation");
            } else {
                long sequence = stage.equals("capture") ? 1 : 2;
                check(after != null && after.journal().status() == OfflineCalendarJournal.Status.STOPPED
                                && after.journal().sequence() == sequence
                                && after.journal().departure().policy().mode() == OfflineProgressionPolicy.Mode.LIMITED,
                        "Only the verified final native save produces a new finite-policy departure");
                if (sequence == 2) check(!after.journal().departure().operationId().equals(ready.journal().departure().operationId())
                                && after.journal().journalId().equals(ready.journal().journalId()),
                        "Terminal consumption rolls over to a distinct operation within the same monotonic journal");
            }
            check(Arrays.equals(MonsterSocietyServer.offlineDepartureSnapshot(server).getByteArray("state"), durableEcology().encode()),
                    "Final original ecology cache and actual native SavedData bytes agree");
            var clock = durableClock(); var level = read(world.resolve("level.dat")).getCompound("Data");
            check(clock.lastGameTime() == level.getLong("Time") && clock.lastDayTime() == level.getLong("DayTime")
                            && Float.floatToIntBits(clock.position().nativeFraction()) == Float.floatToIntBits(level.getFloat("neoDayTimeFraction"))
                            && Float.floatToIntBits(clock.position().nativeRate(clock.settings())) == Float.floatToIntBits(level.getFloat("neoDayTimePerTick")),
                    "Final native metadata and original clock save agree before departure admission");
            finalHashes = retain("final-save"); report.put("final_save", finalHashes);
            report.put("final_clock", clockSnapshot()); report.put("final_sequence", after.journal().sequence());
        }

        void stopped() throws Exception {
            check(observedStopping && observedFinalSave && finalHashes.equals(hashes()),
                    "Actual native unload and lock release preserve every verified final saved owner");
            report.put("stopping_observed", true); report.put("final_save_observed", true);
            report.put("status", "passed"); writeReport();
        }

        void verifyEffects() throws Exception {
            var original = nativeEcology(directory.resolve("capture-final-save-monster.nbt"));
            var originalClock = nativeClock(directory.resolve("capture-final-save-clock.nbt"));
            var current = durableEcology(); var clock = durableClock();
            long target = original.completedDay() + clock.position().civilDay() - originalClock.position().civilDay();
            check(target == 64 && current.completedDay() == target, "Exactly one actual civil-midnight crossing advances ecology");
            int visits = 0;
            var expected = MonsterSocietyState.decode(original.encode());
            var unpaid = MonsterSocietyState.decode(original.encode());
            while (expected.completedDay() < target && visits < 32) visits += expected.advance(target, 1, true);
            for (int n = 0; unpaid.completedDay() < target && n < 32; n++) unpaid.advance(target, 1, false);
            check(expected.completedDay() == target && Arrays.equals(expected.encode(), current.encode()),
                    "Actual original native owner equals its unchanged finite-resource kernel, including every identity and receipt");
            UUID individual = original.presenceVitals(HOME).orElseThrow().individualId();
            var growth = current.evolution().individual(individual).orElseThrow();
            check(growth.practices() == 1 && growth.victories() == 0 && growth.progress().xp().equals(BigInteger.valueOf(30))
                            && unpaid.colony(HOME).orElseThrow().stock() - current.colony(HOME).orElseThrow().stock() == 1,
                    "Exactly one 30-XP practice pays one real surplus supply; no native kill or second reopen reward is fabricated");
            check(clock.lastGameTime() == originalClock.lastGameTime()
                            && server.getWorldData().overworldData().getGameTime() == originalClock.lastGameTime()
                            && clock.epoch().equals(originalClock.epoch())
                            && clock.settingsRevision() == originalClock.settingsRevision()
                            && clock.settings().equals(originalClock.settings()),
                    "Offline calendar progression preserves elapsed gameplay time, clock epoch, revision, and selected durations");
            var nativeData = server.getWorldData().overworldData();
            check(clock.position().equals(ready.journal().proposal().proposedEnd())
                            && nativeData.getDayTime() == clock.lastDayTime()
                            && Float.floatToIntBits(nativeData.getDayTimeFraction()) == Float.floatToIntBits(clock.position().nativeFraction())
                            && Float.floatToIntBits(nativeData.getDayTimePerTick()) == Float.floatToIntBits(clock.position().nativeRate(clock.settings())),
                    "Already-loaded native WorldData and recovered original clock agree before level creation");
            report.put("individual", individual.toString()); report.put("ecology_before", metrics(original, individual));
            report.put("ecology_after", metrics(current, individual)); report.put("native_kernel_visits", visits);
            report.put("original_native_state_sha256", hash(original.encode()));
            report.put("expected_native_state_sha256", hash(expected.encode()));
            report.put("actual_native_state_sha256", hash(current.encode()));
            report.put("paid_supplies", 1); report.put("awarded_practice_xp", 30); report.put("calendar_only_elapsed_time", true);
        }

        void verifyRecoveryLevelFields() throws Exception {
            var after = read(world.resolve("level.dat")); var prior = originalLevel.copy();
            for (String field : List.of("DayTime", "neoDayTimePerTick", "neoDayTimeFraction")) {
                check(prior.getCompound("Data").contains(field) && after.getCompound("Data").contains(field),
                        "Original native clock field is present: " + field);
                prior.getCompound("Data").remove(field); after.getCompound("Data").remove(field);
            }
            check(prior.equals(after), "Offline owner changes only its original native solar fields, preserving all unrelated world metadata");
            report.put("unrelated_metadata_preserved", true);
        }

        Map<String, Object> clockSnapshot() {
            var data = server.getWorldData().overworldData();
            return Map.of("game_time", data.getGameTime(), "day_time", data.getDayTime(),
                    "day_rate_bits", Float.floatToIntBits(data.getDayTimePerTick()),
                    "day_fraction_bits", Float.floatToIntBits(data.getDayTimeFraction()),
                    "players", server.getPlayerList().getPlayerCount());
        }

        Map<String, Path> files() {
            var files = new LinkedHashMap<String, Path>();
            files.put("level", world.resolve("level.dat")); files.put("gameplay", world.resolve("data").resolve(OfflineCalendarGameplayStore.FILE_NAME));
            files.put("batch", store.batchPath()); files.put("clock", world.resolve("data").resolve(LivingTimeSavedData.NAME + ".dat"));
            files.put("monster", world.resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat"));
            files.put("growth", world.resolve("data").resolve(EvolutionPolicyData.NAME + ".dat"));
            files.put("society", world.resolve("data").resolve("hunter_society.dat")); return files;
        }

        Map<String, String> hashes() throws Exception {
            var hashes = new LinkedHashMap<String, String>();
            for (var entry : files().entrySet()) hashes.put(entry.getKey(), hash(entry.getValue())); return hashes;
        }

        Map<String, String> retain(String moment) throws Exception {
            var hashes = new LinkedHashMap<String, String>();
            for (var entry : files().entrySet()) {
                String checksum = hash(entry.getValue()); hashes.put(entry.getKey(), checksum);
                if (checksum == null) continue;
                Path copy = directory.resolve(stage + "-" + moment + "-" + entry.getKey() + (entry.getKey().equals("level") ? ".dat" : ".nbt"));
                Files.copy(entry.getValue(), copy);
                try (var channel = FileChannel.open(copy, StandardOpenOption.WRITE)) { channel.force(true); }
                check(checksum.equals(hash(copy)), "Retained original native bytes match " + entry.getKey());
            }
            retainProtection(moment);
            return hashes;
        }

        void retainProtection(String moment) throws Exception {
            var protectedFiles = new TreeMap<String, String>();
            Path data = world.resolve("data"), players = world.resolve("playerdata");
            boolean playerDirectory = Files.exists(players);
            if (playerDirectory) {
                check(Files.isDirectory(players) && !Files.isSymbolicLink(players), "Original saved-player directory is ordinary");
                try (var entries = Files.list(players)) {
                    check(entries.findAny().isEmpty(), "The disclosed dedicated fixture has no invented saved players");
                }
            }
            if (Files.isDirectory(data)) {
                List<Path> paths;
                try (var entries = Files.list(data)) {
                    paths = entries.filter(path -> {
                        String name = path.getFileName().toString();
                        return !PARTICIPANT_FILES.contains(name)
                                && (name.endsWith(".dat") || name.endsWith(".dat_old") || name.endsWith(".nbt"));
                    }).sorted(Comparator.comparing(path -> path.getFileName().toString())).toList();
                }
                check(paths.size() <= 32, "Protected native fixture inventory stays within its disclosed bound");
                long bytes = 0;
                for (Path path : paths) {
                    String name = path.getFileName().toString();
                    check(name.matches("[a-z0-9_]+\\.(dat(_old)?|nbt)") && Files.isRegularFile(path)
                                    && !Files.isSymbolicLink(path) && (bytes += Files.size(path)) <= 16L * 1024 * 1024,
                            "Only bounded original native protection files are retained");
                    String checksum = hash(path);
                    Path copy = directory.resolve(stage + "-" + moment + "-protected-" + name + ".nbt");
                    Files.copy(path, copy);
                    try (var channel = FileChannel.open(copy, StandardOpenOption.WRITE)) { channel.force(true); }
                    check(checksum.equals(hash(copy)) && checksum.equals(hash(path)),
                            "Original protected native owner remains unchanged while retaining its proof");
                    protectedFiles.put(name, checksum);
                }
            }
            report.put("protected_" + moment.replace('-', '_'),
                    Map.of("player_directory", playerDirectory, "files", protectedFiles));
        }

        LivingTimeState durableClock() throws Exception { return nativeClock(files().get("clock")); }
        MonsterSocietyState durableEcology() throws Exception { return nativeEcology(files().get("monster")); }
        int command(String command) throws Exception {
            return server.getCommands().getDispatcher().execute(command, server.createCommandSourceStack().withPermission(4).withSuppressedOutput());
        }
        boolean unauthorized(String command) {
            try { return server.getCommands().getDispatcher().execute(command, server.createCommandSourceStack().withPermission(0).withSuppressedOutput()) != 0; }
            catch (com.mojang.brigadier.exceptions.CommandSyntaxException denied) { return false; }
        }
        void writeReport() throws Exception {
            report.put("finished", Instant.now().toString()); Path file = directory.resolve(stage + "-result.json");
            Files.writeString(file, new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(report) + "\n");
            try (var channel = FileChannel.open(file, StandardOpenOption.WRITE)) { channel.force(true); }
        }
    }

    private static Map<String, Object> metrics(MonsterSocietyState state, UUID individual) {
        var colony = state.colony(HOME).orElseThrow(); var person = state.evolution().individual(individual).orElseThrow();
        var result = new LinkedHashMap<String, Object>(); result.put("completed_day", state.completedDay());
        result.put("population", state.summary().population()); result.put("stock", colony.stock());
        result.put("individual", individual.toString()); result.put("level", person.progress().level().toString());
        result.put("xp", person.progress().xp().toString()); result.put("practices", person.practices());
        result.put("victories", person.victories()); result.put("objective_sequence", person.objectiveSequence());
        result.put("physical_leases", state.physicalGuards()); result.put("pending", state.summary().pending());
        var difficulty = state.difficulty();
        if (difficulty.adopted()) result.put("difficulty", Map.of("revision", difficulty.revision(),
                "mode", difficulty.mode().name(), "selected_after_day", difficulty.selectedAfterDay()));
        return result;
    }
    private static CompoundTag read(Path path) throws Exception {
        check(Files.isRegularFile(path) && !Files.isSymbolicLink(path), "Original native file required: " + path.getFileName());
        return NbtIo.readCompressed(path, NbtAccounter.create(40L * 1024 * 1024));
    }
    private static LivingTimeState nativeClock(Path path) throws Exception {
        return LivingTimeSavedData.load(read(path).getCompound("data"), null).state();
    }
    private static MonsterSocietyState nativeEcology(Path path) throws Exception {
        var root = read(path); check(root.contains("data", Tag.TAG_COMPOUND), "Native SavedData envelope");
        return MonsterSocietySavedData.load(root.getCompound("data"), null).state();
    }
    private static String hash(Path path) throws Exception { return Files.isRegularFile(path) ? hash(Files.readAllBytes(path)) : null; }
    private static String hash(byte[] bytes) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void fail(Throwable failure) {
        failure.printStackTrace();
        try {
            if (active != null) { active.report.put("status", "failed"); active.report.put("failure", failure.toString()); active.writeReport(); }
            else Files.writeString(FMLPaths.GAMEDIR.get().resolve("offline-gameplay-startup-failure.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("status", "failed", "failure", failure.toString())) + "\n");
        } catch (Throwable writing) { failure.addSuppressed(writing); }
        Runtime.getRuntime().halt(87);
    }
    private OfflineCalendarGameplayRestartServer() {}
}

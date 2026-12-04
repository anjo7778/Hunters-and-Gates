package com.huntersandgates.test;

import com.huntersandgates.evolution.time.LivingTimeSavedData;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.huntersandgates.evolution.time.LivingTimeState;
import com.huntersandgates.transport.service.TransportService;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Native disk persistence plus actual server-level tick/owner-command checks.
 * The clock fixture has a dedicated batch and restores settings/provider/rule
 * on success, failure and timeout. Disk fixtures use private directories.
 * These do not claim rendered-client or process-restart acceptance.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LivingTimeGameTests {
    private static final String FILE = "living_time_native_fixture";

    @GameTest(template = "empty", batch = "huntersgates_living_time_native", timeoutTicks = 80)
    public static void ownerCommandsDriveRealSlowNativeTicksAndRestoreThePriorProvider(GameTestHelper helper) {
        var server = helper.getLevel().getServer(); var level = server.overworld();
        var original = LivingTimeServer.status(server);
        helper.assertTrue(original.healthy() && !original.enabled(), "The isolated clock fixture starts from a healthy disabled world");
        boolean originalDaylight = level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
        float originalRate = level.getDayTimePerTick(), originalFraction = level.getDayTimeFraction();
        var player = TestHunters.unawakened(helper);
        afterTest(helper, () -> {
            var previousOwner = server.getSingleplayerProfile();
            server.setSingleplayerProfile(player.player.getGameProfile());
            try {
                var current = LivingTimeServer.status(server);
                var restored = LivingTimeServer.apply(player.player, current.settingsRevision(), original.settings());
                if (!restored.code().equals("applied") && !restored.code().equals("unchanged"))
                    throw new IllegalStateException("Could not restore the isolated clock fixture: " + restored.message());
            } finally {
                level.setDayTimePerTick(originalRate);
                level.setDayTimeFraction(originalFraction);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(originalDaylight, server);
                server.setSingleplayerProfile(previousOwner); player.close();
            }
        });
        // A GameTestServer is non-dedicated. Its level-four console must not
        // masquerade as an integrated world owner; a DedicatedServer smoke
        // test is separately required for positive dedicated-console evidence.
        helper.assertTrue(!server.isDedicatedServer(), "Fixture uses the real non-dedicated GameTestServer");
        var console = server.createCommandSourceStack().withPermission(4);
        helper.assertTrue(!LivingTimeServer.canEdit(console)
                && LivingTimeServer.apply(console, original.settingsRevision(), original.settings().withEnabled(true)).code().equals("denied"),
                "Console permission alone cannot replace an integrated-world owner");
        var previousOwner = server.getSingleplayerProfile();
        server.setSingleplayerProfile(player.player.getGameProfile());
        try {
            var source = player.player.createCommandSourceStack();
            helper.assertTrue(server.getCommands().getDispatcher().execute("hunterclock durations 60 35 5 5", source) == 1,
                    "The actual owner timing command accepts the selected phase durations");
            helper.assertTrue(server.getCommands().getDispatcher().execute("hunterclock enable", source) == 1,
                    "The actual owner enable command activates only this disposable test world");
        } catch (CommandSyntaxException failure) {
            throw new IllegalStateException("Native clock command registration or authorization failed", failure);
        } finally { server.setSingleplayerProfile(previousOwner); }
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, server);
        var started = LivingTimeServer.status(server); long gameTime = level.getGameTime();
        helper.assertTrue(started.enabled() && !started.paused()
                && started.settings().equals(LivingTimeSettings.defaults().withEnabled(true)), "Selected 105-minute clock is live");
        helper.runAfterDelay(8, () -> {
            var actual = LivingTimeServer.status(server);
            helper.assertTrue(level.getGameTime() == gameTime + 8, "Eight real native ticks remain eight elapsed gameplay ticks");
            helper.assertTrue(!actual.paused() && actual.position().equals(started.position().advance(8, started.settings()))
                    && actual.epoch().equals(started.epoch()), "Actual level event hooks advance the exact selected calendar without resetting its epoch");
            helper.assertTrue(level.getDayTime() == actual.position().nativeDayTime()
                    && Float.floatToIntBits(level.getDayTimePerTick()) == Float.floatToIntBits(actual.position().nativeRate(actual.settings()))
                    && Float.floatToIntBits(level.getDayTimeFraction()) == Float.floatToIntBits(actual.position().nativeFraction()),
                    "Native day, rate and fraction agree with the exact calendar after real ticks");
            var owner = server.getSingleplayerProfile(); server.setSingleplayerProfile(player.player.getGameProfile());
            try {
                helper.assertTrue(server.getCommands().getDispatcher().execute("hunterclock disable", player.player.createCommandSourceStack()) == 1,
                        "The actual disable command relinquishes the solar clock");
                helper.assertTrue(Float.floatToIntBits(originalRate) == Float.floatToIntBits(level.getDayTimePerTick()),
                        "Disabling restores the provider rate captured before activation");
            } catch (CommandSyntaxException failure) { throw new IllegalStateException("Native clock disable command failed", failure); }
            finally { server.setSingleplayerProfile(owner); }
            verifyFrozenDaylightAndExternalRateOwnership(helper, player.player);
        });
    }

    private static void verifyFrozenDaylightAndExternalRateOwnership(GameTestHelper helper, ServerPlayer player) {
        var server = helper.getLevel().getServer(); var level = server.overworld();
        // Enable from a genuine non-vanilla native provider. The clock must
        // preserve its fractional starting point and relinquish external edits.
        level.setDayTimePerTick(0.5f); level.setDayTimeFraction(0.75f);
        helper.assertTrue(ownerCommand(server, player, "hunterclock enable") == 1, "The owner can establish a new calendar epoch");
        var started = LivingTimeServer.status(server);
        helper.assertTrue(Float.floatToIntBits(started.position().nativeFraction()) == Float.floatToIntBits(0.75f),
                "Activation preserves the existing native fraction exactly");
        long gameTime = level.getGameTime(), transport = TransportService.clock(server);
        long ecology = LivingTimeServer.ecologyDay(server).orElseThrow();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        helper.runAfterDelay(24, () -> {
            var frozen = LivingTimeServer.status(server);
            helper.assertTrue(!frozen.paused() && frozen.position().equals(started.position())
                    && frozen.epoch().equals(started.epoch()), "Disabling daylight freezes the exact calendar without losing its owner");
            helper.assertTrue(level.getGameTime() == gameTime + 24
                    && TransportService.clock(server) == (gameTime + 24) / 20
                    && TransportService.clock(server) > transport,
                    "Actual elapsed gameplay and the existing transport-seconds owner continue through a frozen sun");
            helper.assertTrue(LivingTimeServer.ecologyDay(server).orElseThrow() == ecology,
                    "Frozen calendar time does not award ecology days");
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, server);
            helper.runAfterDelay(4, () -> {
                var resumed = LivingTimeServer.status(server);
                helper.assertTrue(!resumed.paused() && resumed.position().equals(started.position().advance(4, started.settings())),
                        "Only the four completed daylight ticks advance the resumed calendar");
                long beforeConflictDay = LivingTimeServer.ecologyDay(server).orElseThrow();
                level.setDayTimePerTick(1.5f);
                helper.runAfterDelay(2, () -> {
                    var stopped = LivingTimeServer.status(server);
                    helper.assertTrue(stopped.paused()
                            && stopped.pauseReason() == LivingTimeState.PauseReason.EXTERNAL_CLOCK_SPEED_CHANGE
                            && stopped.position().equals(resumed.position()), "An external rate edit pauses ownership without catching up absent calendar time");
                    helper.assertTrue(Float.floatToIntBits(level.getDayTimePerTick()) == Float.floatToIntBits(1.5f)
                            && LivingTimeServer.clocks(server).calendar().isEmpty(), "The new native provider retains its rate and no calendar schedule sample is published");
                    helper.assertTrue(LivingTimeServer.ecologyDay(server).orElseThrow() == beforeConflictDay
                            && level.getGameTime() == gameTime + 30
                            && TransportService.clock(server) == (gameTime + 30) / 20,
                            "Calendar recovery neither advances ecology nor rewrites elapsed transport units");
                    helper.assertTrue(ownerCommand(server, player, "hunterclock disable") == 1
                            && Float.floatToIntBits(level.getDayTimePerTick()) == Float.floatToIntBits(1.5f),
                            "Disabling a paused calendar does not overwrite the external provider's rate");
                    helper.succeed();
                });
            });
        });
    }

    private static int ownerCommand(MinecraftServer server, ServerPlayer player, String command) {
        var previousOwner = server.getSingleplayerProfile(); server.setSingleplayerProfile(player.getGameProfile());
        try { return server.getCommands().getDispatcher().execute(command, player.createCommandSourceStack()); }
        catch (CommandSyntaxException failure) { throw new IllegalStateException("Native owner clock command failed", failure); }
        finally { server.setSingleplayerProfile(previousOwner); }
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void clockCheckpointRetainsFractionEpochAndEcologyAcrossNativeDiskReopen(GameTestHelper helper) {
        Path directory = null;
        try {
            directory = Files.createTempDirectory("hg-living-time-");
            var registries = helper.getLevel().registryAccess();
            var original = snapshot(helper.getLevel().getSeed());
            var storage = storage(directory, registries);
            storage.set(FILE, LivingTimeSavedData.create(original)); storage.save();
            IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(Files.isRegularFile(directory.resolve(FILE + ".dat")), "Native storage writes the private clock checkpoint");
            var reopened = storage(directory, registries).get(factory(), FILE);
            helper.assertTrue(reopened != null && reopened.healthy(original.worldSeed()), "Fresh native storage loads the same clock owner");
            helper.assertTrue(original.equals(reopened.state()), "Fraction, epoch, settings, native anchors and ecology mapping survive native disk reopen exactly");
            var next = reopened.state().tick(original.lastGameTime(), original.lastDayTime(), true,
                    original.lastGameTime() + 1, original.lastDayTime() + 1, true);
            helper.assertTrue(next.state().settingsRevision() == original.settingsRevision()
                    && next.state().epoch().equals(original.epoch())
                    && next.state().position().equals(original.position().advance(1, original.settings())),
                    "The reopened checkpoint advances one actual supplied simulation quantum without rerolling its epoch");
        } catch (IOException failure) {
            throw new IllegalStateException("Could not exercise native clock checkpoint storage", failure);
        } finally { clean(directory); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void futureClockPayloadIsPreservedThroughNativeDiskStorage(GameTestHelper helper) {
        Path directory = null;
        try {
            directory = Files.createTempDirectory("hg-living-time-future-");
            var registries = helper.getLevel().registryAccess();
            CompoundTag future = LivingTimeSavedData.create(snapshot(helper.getLevel().getSeed())).save(new CompoundTag(), registries);
            future.putInt("schema", 99); future.putString("future_owned_field", "preserve-original");
            var originalPayload = future.copy();
            var writer = storage(directory, registries);
            SavedData unknown = new SavedData() {
                @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) { return originalPayload.copy(); }
            };
            unknown.setDirty(); writer.set(FILE, unknown); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
            var reader = storage(directory, registries); var quarantined = reader.get(factory(), FILE);
            helper.assertTrue(quarantined != null && !quarantined.healthy(), "Unknown native clock schema is read-only, never enrolled as a fresh clock");
            quarantined.setDirty(); reader.save(); IOUtilities.waitUntilIOWorkerComplete();
            var disk = storage(directory, registries).readTagFromDisk(FILE, null,
                    SharedConstants.getCurrentVersion().getDataVersion().getVersion());
            helper.assertTrue(originalPayload.equals(disk.getCompound("data")), "Even an explicit native save preserves the whole unknown payload");
        } catch (IOException failure) {
            throw new IllegalStateException("Could not exercise native clock quarantine storage", failure);
        } finally { clean(directory); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void recoveryOnlyAndCorruptClockFilesNeverBecomeFreshCalendarOwners(GameTestHelper helper) {
        Path directory = null;
        try {
            directory = Files.createTempDirectory("hg-living-time-recovery-");
            var registries = helper.getLevel().registryAccess();
            helper.assertTrue(LivingTimeSavedData.readExisting(storage(directory, registries), directory) == null,
                    "Only established absence of both clock checkpoints permits an unconfigured owner");
            var writer = storage(directory, registries);
            writer.set(LivingTimeSavedData.NAME, LivingTimeSavedData.create(snapshot(helper.getLevel().getSeed())));
            writer.save(); IOUtilities.waitUntilIOWorkerComplete();
            Path primary = directory.resolve(LivingTimeSavedData.NAME + ".dat");
            Path recovery = directory.resolve(LivingTimeSavedData.NAME + ".dat_old");
            Files.move(primary, recovery);
            byte[] original = Files.readAllBytes(recovery);
            var reader = storage(directory, registries);
            var recoveryOnly = LivingTimeSavedData.readExisting(reader, directory);
            helper.assertTrue(recoveryOnly != null && !recoveryOnly.healthy() && !recoveryOnly.isDirty(),
                    "The actual owner loader quarantines a recovery-only native clock checkpoint");
            boolean refused = false;
            try { recoveryOnly.save(new CompoundTag(), registries); }
            catch (IllegalStateException expected) { refused = true; }
            helper.assertTrue(refused, "An unreadable clock cannot serialize a fresh epoch");
            reader.save(); IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(!Files.exists(primary) && java.util.Arrays.equals(original, Files.readAllBytes(recovery)),
                    "A normal native save preserves the recovery checkpoint and does not manufacture a primary");

            byte[] corrupt = new byte[]{0x13, 0x37, 0x42}; Files.write(primary, corrupt);
            var corruptReader = storage(directory, registries);
            var quarantined = LivingTimeSavedData.readExisting(corruptReader, directory);
            helper.assertTrue(quarantined != null && !quarantined.healthy(), "An unreadable primary remains quarantined beside its recovery evidence");
            corruptReader.save(); IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(java.util.Arrays.equals(corrupt, Files.readAllBytes(primary))
                    && java.util.Arrays.equals(original, Files.readAllBytes(recovery)),
                    "Native save leaves both unreadable primary and original recovery bytes intact");
        } catch (IOException failure) {
            throw new IllegalStateException("Could not exercise native clock recovery protection", failure);
        } finally { clean(directory); }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template = "empty", timeoutTicks = 80, batch = "huntersgates_living_time_observation")
    public static void publishedClockObservationCannotInitializeOrReconcileItsOwner(GameTestHelper helper) throws Exception {
        var server = helper.getLevel().getServer(); var level = server.overworld();
        var activeField = LivingTimeServer.class.getDeclaredField("ACTIVE"); activeField.setAccessible(true);
        var active = (Map<MinecraftServer, LivingTimeSavedData>) activeField.get(null);
        var cacheField = DimensionDataStorage.class.getDeclaredField("cache"); cacheField.setAccessible(true);
        var cache = (Map<String, SavedData>) cacheField.get(level.getDataStorage());
        boolean wasPublished = active.containsKey(server), wasCached = cache.containsKey(LivingTimeSavedData.NAME);
        var previousPublication = active.get(server); var previousCache = cache.get(LivingTimeSavedData.NAME);
        float rate = level.getDayTimePerTick(), fraction = level.getDayTimeFraction();
        long gameTime = level.getGameTime(), dayTime = level.getDayTime();
        try {
            // An unpublished native checkpoint with a mismatched elapsed anchor
            // would be paused and release its rate if a diagnostic called data().
            var initial = LivingTimeState.create(level.getSeed(), Math.addExact(gameTime, 1), dayTime, UUID.randomUUID());
            var state = initial.configure(0, initial.settings().withEnabled(true), initial.lastGameTime(), dayTime, UUID.randomUUID());
            var unpublished = LivingTimeSavedData.create(state); unpublished.setDirty(false);
            cache.put(LivingTimeSavedData.NAME, unpublished); active.remove(server);
            level.setDayTimePerTick(state.position().nativeRate(state.settings())); level.setDayTimeFraction(0);
            float ownedRate = level.getDayTimePerTick();
            var cacheBefore = new HashMap<>(cache);
            var dirtyBefore = new HashMap<String, Boolean>();
            cacheBefore.forEach((key, saved) -> { if (saved != null) dirtyBefore.put(key, saved.isDirty()); });
            Runnable unchanged = () -> {
                helper.assertTrue(cacheBefore.equals(cache)
                        && dirtyBefore.entrySet().stream().allMatch(entry -> cache.get(entry.getKey()).isDirty() == entry.getValue()),
                        "Published clock observation preserves every native saved owner, cached null and dirty flag");
                helper.assertTrue(unpublished.state() == state
                        && Float.floatToIntBits(level.getDayTimePerTick()) == Float.floatToIntBits(ownedRate)
                        && Float.floatToIntBits(level.getDayTimeFraction()) == Float.floatToIntBits(0)
                        && level.getGameTime() == gameTime && level.getDayTime() == dayTime,
                        "Read-only observation neither reconciles a mismatched checkpoint nor changes native time/rate/fraction");
            };
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(LivingTimeServer.publishedObservation(server).isEmpty() && !active.containsKey(server),
                        "An unpublished clock remains unobserved even when native storage already contains a checkpoint");
                unchanged.run();
            }
            helper.assertTrue(server.getCommands().getDispatcher().execute("hgintegration clock", server.createCommandSourceStack().withPermission(4)) == 1
                    && !active.containsKey(server), "The actual integration clock command also leaves the owner unpublished");
            unchanged.run();

            active.put(server, null);
            var absent = LivingTimeServer.publishedObservation(server).orElseThrow();
            helper.assertTrue(absent.status().healthy() && !absent.status().enabled() && absent.clocks().calendar().isEmpty()
                    && absent.clocks().ecology().orElseThrow().day() == gameTime / 24_000
                    && active.containsKey(server) && active.get(server) == null,
                    "Confirmed owner absence is distinguishable from an unobserved clock without loading the cached checkpoint");
            unchanged.run();

            active.put(server, unpublished);
            var published = LivingTimeServer.publishedObservation(server).orElseThrow();
            helper.assertTrue(published.status().enabled() && !published.status().paused()
                    && published.status().epoch().equals(state.epoch()) && published.clocks().calendar().isEmpty()
                    && active.get(server) == unpublished,
                    "An existing publication is projected exactly; current anchor mismatch withholds schedule authority without mutating its owner");
            unchanged.run();

            var future = unpublished.save(new CompoundTag(), level.registryAccess()); future.putInt("schema", 99);
            var quarantine = LivingTimeSavedData.load(future, level.registryAccess()); active.put(server, quarantine);
            var quarantined = LivingTimeServer.publishedObservation(server).orElseThrow();
            helper.assertTrue(!quarantined.status().healthy() && quarantined.clocks().calendar().isEmpty()
                    && quarantined.clocks().ecology().isEmpty() && !quarantine.isDirty()
                    && quarantine.save(new CompoundTag(), level.registryAccess()).equals(future)
                    && active.get(server) == quarantine, "A published future checkpoint stays read-only without a fallback clock");
            unchanged.run();
        } finally {
            if (wasPublished) active.put(server, previousPublication); else active.remove(server);
            if (wasCached) cache.put(LivingTimeSavedData.NAME, previousCache); else cache.remove(LivingTimeSavedData.NAME);
            level.setDayTimePerTick(rate); level.setDayTimeFraction(fraction);
        }
        System.out.println("HG_LIVING_TIME_PUBLISHED_OBSERVATION_PASSED unobserved_distinct=true cache_unchanged=true rate_unchanged=true quarantine_preserved=true");
        helper.succeed();
    }

    private static LivingTimeState snapshot(long seed) {
        var initial = LivingTimeState.create(seed, 59_000, 17_999, UUID.fromString("7c29def7-4253-4596-8ea7-bcbb9f8e6889"));
        var enabled = initial.configure(0, initial.settings().withEnabled(true), 59_000, 17_999,
                UUID.fromString("91968a8e-8a70-4f3f-ab06-b8a70fed08e7"));
        return enabled.tick(59_000, 17_999, true, 59_001, 18_000, true).state();
    }
    private static SavedData.Factory<LivingTimeSavedData> factory() {
        return new SavedData.Factory<>(LivingTimeSavedData::unreadableFile, LivingTimeSavedData::load, null);
    }
    private static DimensionDataStorage storage(Path directory, HolderLookup.Provider registries) {
        return new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
    }
    private static void afterTest(GameTestHelper helper, Runnable cleanup) {
        helper.testInfo.addListener(new GameTestListener() {
            private boolean closed;
            private void close() { if (!closed) { closed = true; cleanup.run(); } }
            @Override public void testStructureLoaded(GameTestInfo test) {}
            @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { close(); }
            @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { close(); }
            @Override public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) { close(); }
        });
    }
    private static void clean(Path directory) {
        if (directory == null) return;
        IOUtilities.waitUntilIOWorkerComplete();
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        } catch (IOException failure) { throw new IllegalStateException("Could not clean private native clock fixture", failure); }
    }
}

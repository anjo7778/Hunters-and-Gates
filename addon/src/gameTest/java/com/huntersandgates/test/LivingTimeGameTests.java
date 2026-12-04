package com.huntersandgates.test;

import com.huntersandgates.evolution.time.LivingTimeSavedData;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.huntersandgates.evolution.time.LivingTimeState;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
            var messages = new ArrayList<String>();
            // Preserve the actual actor and permissions while retaining the
            // original command feedback if a provider or save prerequisite fails.
            var source = player.player.createCommandSourceStack().withSource(new CommandSource() {
                @Override public void sendSystemMessage(Component message) {
                    messages.add(message.getString()); player.player.sendSystemMessage(message);
                }
                @Override public boolean acceptsSuccess() { return player.player.acceptsSuccess(); }
                @Override public boolean acceptsFailure() { return player.player.acceptsFailure(); }
                @Override public boolean shouldInformAdmins() { return player.player.shouldInformAdmins(); }
                @Override public boolean alwaysAccepts() { return player.player.alwaysAccepts(); }
            });
            helper.assertTrue(server.getCommands().getDispatcher().execute("hunterclock durations 60 35 5 5", source) == 1,
                    "The actual owner timing command accepts the selected phase durations");
            helper.assertTrue(server.getCommands().getDispatcher().execute("hunterclock enable", source) == 1,
                    "The actual owner enable command activates only this disposable test world; feedback=" + messages
                            + ", nativeGameTime=" + level.getGameTime() + ", nativeDayTime=" + level.getDayTime()
                            + ", nativeRate=" + level.getDayTimePerTick() + ", nativeFraction=" + level.getDayTimeFraction());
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
            helper.succeed();
        });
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

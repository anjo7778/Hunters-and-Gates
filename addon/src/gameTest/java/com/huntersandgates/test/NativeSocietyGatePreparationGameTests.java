package com.huntersandgates.test;

import com.huntersandgates.integration.NativeGatePreparation;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.procedures.IsInDungeonBiomeProcedure;
import net.solocraft.util.PlayerEntryGenerationGuard;

/** Actual native admission deliberately spans the regular Overworld biome poll.
 * It does not alter the world clock, scheduler, native token predicate or delay. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGatePreparationGameTests {
    private static final String ACCEPTED = "native_gate_preparation_poll";
    private static final String CANCELLED = "native_gate_preparation_cancelled";

    @BeforeBatch(batch = ACCEPTED) public static void acceptedRegion(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch = ACCEPTED) public static void acceptedCleanup(ServerLevel level) {
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }
    @BeforeBatch(batch = CANCELLED) public static void cancelledRegion(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch = CANCELLED) public static void cancelledCleanup(ServerLevel level) {
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }

    @GameTest(template = "empty", batch = ACCEPTED, timeoutTicks = 12_000)
    public static void nativePreparedGateEntrySurvivesActualOverworldBiomePoll(GameTestHelper helper) {
        run(helper, false);
    }

    @GameTest(template = "empty", batch = CANCELLED, timeoutTicks = 12_000)
    public static void invalidatedNativeEntryTokenCannotRetainPreparedDungeonState(GameTestHelper helper) {
        run(helper, true);
    }

    private static void run(GameTestHelper helper, boolean invalidateToken) {
        var level = helper.getLevel();
        NativeSocietyGateLifecycleGameTests.Fixture[] fixture = {null};
        TestHunters[] copied = {null};
        List<Connection> connections = new ArrayList<>();
        boolean[] closed = {false};
        boolean[] originalPolled = {false}, originalRetained = {false}, copiedPolled = {false}, copiedCleared = {false};
        long[] scheduled = {-1}, token = {0};
        long wallStarted = System.nanoTime();
        Consumer<PlayerTickEvent.Post> observe = event -> {
            var f = fixture[0];
            if (closed[0] || f == null || scheduled[0] < 0 || level.getGameTime() % 10 != 0
                    || level.getGameTime() <= scheduled[0] || event.getEntity().level() != level) return;
            if (event.getEntity() == f.hunter.player) {
                originalPolled[0] = true;
                originalRetained[0] = f.hunter.state().dungeoning;
            }
            if (copied[0] != null && event.getEntity() == copied[0].player) {
                copiedPolled[0] = true;
                copiedCleared[0] = !copied[0].state().dungeoning;
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayerTickEvent.Post.class, observe);
        Runnable close = () -> {
            if (closed[0]) return;
            closed[0] = true;
            NeoForge.EVENT_BUS.unregister(observe);
            level.getServer().getConnection().getConnections().removeAll(connections);
            if (fixture[0] != null) fixture[0].close();
        };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                helper.assertTrue(System.nanoTime() - wallStarted < TimeUnit.SECONDS.toNanos(120),
                        "Native entry preparation finishes within its wall-clock bound");
                if (fixture[0] == null) {
                    // Deliberately select the failing clock phase, not a phase
                    // that evades the observer. All subsequent ticks are real.
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(level) || level.getGameTime() % 10 != 7) return;
                    var f = new NativeSocietyGateLifecycleGameTests.Fixture(helper);
                    fixture[0] = f;
                    f.startDungeon(invalidateToken ? NativeSocietyGateLifecycleGameTests.DungeonSite.INVALIDATED_ENTRY
                            : NativeSocietyGateLifecycleGameTests.DungeonSite.PREPARED_ENTRY);
                    connections.add(registerNativeConnection(helper, f.hunter.player));
                    scheduled[0] = level.getGameTime();
                    token[0] = PlayerEntryGenerationGuard.capture(f.hunter.player);
                    helper.assertTrue(scheduled[0] % 10 == 7 && f.hunter.player.serverLevel() == level
                                    && f.hunter.state().dungeoning
                                    && f.gate.getPersistentData().getBoolean("slr_datapack_gate_generating")
                                    && !DatapackDungeonGateHandler.isGenerated((DatapackGateEntity) f.gate)
                                    && NativeGatePreparation.retainsPreparedState(f.hunter.player),
                            "The actual accepted native action queues its original preparation before generation");
                    helper.assertTrue(!IsInDungeonBiomeProcedure.execute(level, f.hunter.player.getX(),
                                    f.hunter.player.getY(), f.hunter.player.getZ()),
                            "The source Overworld biome would normally clear native dungeoning");

                    // A separate real registered player has matching-looking
                    // persistent flags, but never entered the actual scheduler.
                    copied[0] = f.civic.player(true);
                    var outsider = copied[0].player;
                    f.civic.online(outsider);
                    f.civic.near(outsider, f.gate);
                    level.addNewPlayer(outsider);
                    var original = f.hunter.player.getPersistentData();
                    for (String key : List.of("dungeon_tag", "slr_procedural_dungeon", "slr_player_entry_generation"))
                        outsider.getPersistentData().put(key, original.get(key).copy());
                    copied[0].state().dungeoning = true;
                    connections.add(registerNativeConnection(helper, outsider));
                    helper.assertTrue(!NativeGatePreparation.retainsPreparedState(outsider),
                            "Copied native flags and a real online identity do not invent a pending entry");
                    if (invalidateToken) {
                        PlayerEntryGenerationGuard.invalidate(f.hunter.player);
                        helper.assertTrue(PlayerEntryGenerationGuard.capture(f.hunter.player) != token[0]
                                        && !NativeGatePreparation.retainsPreparedState(f.hunter.player),
                                "The native public token invalidation immediately revokes the old preparation witness");
                    }
                    return;
                }
                var f = fixture[0];
                if (level.getGameTime() - scheduled[0] < 8) return;
                String binding = f.hunter.player.getPersistentData().getString("slr_dungeon_instance");
                if (!binding.isBlank()) f.instanceId = UUID.fromString(binding); // cleanup only, never creates an instance
                helper.assertTrue(originalPolled[0] && copiedPolled[0] && copiedCleared[0],
                        "Actual native tenth-tick player observers ran and cleared the unscheduled copied flags"
                                + " originalPolled=" + originalPolled[0] + " copiedPolled=" + copiedPolled[0]
                                + " copiedCleared=" + copiedCleared[0] + " originalTick=" + f.hunter.player.tickCount
                                + " copiedTick=" + copied[0].player.tickCount);
                if (invalidateToken) {
                    helper.assertTrue(!originalRetained[0] && !f.hunter.state().dungeoning
                                    && f.hunter.player.serverLevel() == level && binding.isBlank()
                                    && !DatapackDungeonGateHandler.isGenerated((DatapackGateEntity) f.gate)
                                    && !f.gate.getPersistentData().getBoolean("slr_datapack_gate_generating")
                                    && DungeonInstanceSavedData.get(f.dungeon).listInstances().stream()
                                        .allMatch(instance -> f.previousInstances.contains(instance.id())),
                            "The original native callback rejects the invalidated request without generation or retained state");
                } else {
                    helper.assertTrue(originalRetained[0],
                            "The real Overworld biome poll must not erase an accepted pending native entry");
                    helper.assertTrue(f.hunter.player.serverLevel() == f.dungeon && !binding.isBlank()
                                    && DatapackDungeonGateHandler.isGenerated((DatapackGateEntity) f.gate),
                            "The unchanged deferred native callback generates and admits the actual entrant across the poll");
                    var instance = DungeonInstanceSavedData.get(f.dungeon).getInstance(f.instanceId).orElseThrow();
                    f.verifySite(instance);
                    helper.assertTrue(instance.participants().contains(f.hunter.player.getUUID())
                                    && !f.previousInstances.contains(instance.id()) && !instance.completed()
                                    && binding.equals(f.gate.getPersistentData().getString("slr_datapack_gate_instance"))
                                    && DungeonInstanceSavedData.get(f.dungeon).listInstances().stream()
                                        .filter(value -> !f.previousInstances.contains(value.id())).count() == 1,
                            "One authentic incomplete native instance owns the unchanged gate and participant identities");
                }
                helper.assertTrue(!NativeGatePreparation.retainsPreparedState(f.hunter.player),
                        "Native completion or cancellation retires its temporary preparation witness");
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_NATIVE_ENTRY_BIOME_POLL accepted={} startModulo10={} originalPolled={} preparedStateRetained={} copiedStateCleared={} generated={}",
                        !invalidateToken, scheduled[0] % 10, originalPolled[0], originalRetained[0], copiedCleared[0],
                        DatapackDungeonGateHandler.isGenerated((DatapackGateEntity) f.gate));
                close.run();
                helper.succeed();
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanupFailure) { failure.addSuppressed(cleanupFailure); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Native pending-entry biome regression", failure);
            }
        });
    }

    /** Vanilla's network loop calls ServerGamePacketListenerImpl.tick and then
     * ServerPlayer.doTick. Adding a player to a level alone only calls its
     * narrower ServerPlayer.tick, which does not emit PlayerTickEvent.Post.
     * Use the public protocol/connection APIs so the server itself drives the
     * complete player tick; never call the observer or player tick manually. */
    private static Connection registerNativeConnection(GameTestHelper helper, ServerPlayer player) {
        var server = helper.getLevel().getServer();
        var connection = player.connection.getConnection();
        connection.setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                RegistryFriendlyByteBuf.decorator(server.registryAccess(), player.connection.getConnectionType())),
                player.connection);
        helper.assertTrue(connection.isConnected() && connection.getPacketListener() == player.connection,
                "The real player has a live game protocol listener on its in-memory transport");
        server.getConnection().getConnections().add(connection);
        return connection;
    }

    private NativeSocietyGatePreparationGameTests() {}
}

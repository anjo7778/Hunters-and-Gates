package com.huntersandgates.test;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real native keepalive protocol, including its unchanged unanswered-client timeout. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeClientProtocolGameTests {
    private NativeClientProtocolGameTests() {}

    @GameTest(template = "empty", batch = "native_client_protocol", timeoutTicks = 800)
    public static void exactNativeKeepaliveRepliesRetainOriginalPlayerWhilePassiveClientTimesOut(GameTestHelper helper) {
        var scope = new Scope(helper);
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { scope.close(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { scope.close(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { scope.close(); }
        });
        scope.guarded(scope::begin);
    }

    private static final class Scope implements AutoCloseable {
        private static final long ORDINARY_TICK_NANOS = 50_000_000L;
        private static final long OBSERVATION_NANOS = 31_000_000_000L;
        private static final long WALL_WATCHDOG_NANOS = 800L * ORDINARY_TICK_NANOS;
        final GameTestHelper helper;
        final LinkedHashMap<BlockPos, BlockState> originalPad = new LinkedHashMap<>();
        TestHunters answered, passive;
        long beganNanos;
        int observations, passiveChallenges, passiveDisconnects;
        int answeredTickAtPassiveDisconnect = -1;
        String passiveDisconnectKey = "none";
        boolean closed;

        Scope(GameTestHelper helper) { this.helper = helper; }

        void begin() {
            answered = TestHunters.opposing(helper);
            passive = TestHunters.opposing(helper);
            answered.observeNativePresences(); passive.observeNativePresences();
            park(answered, new BlockPos(2, 1, 2));
            park(passive, new BlockPos(4, 1, 2));
            answered.acknowledgeNativeTeleports(); observePassivePackets();
            helper.assertTrue(answered.player.isAlive() && passive.player.isAlive()
                            && answered.nativeProtocolObservation().originalPlayerRegistered()
                            && passive.nativeProtocolObservation().originalPlayerRegistered(),
                    "Both original Survival players begin with genuine native logins");
            beganNanos = System.nanoTime();
            next();
        }

        void park(TestHunters fixture, BlockPos relative) {
            var feet = helper.absolutePos(relative); var level = helper.getLevel();
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                var at = feet.offset(dx, 0, dz);
                putPad(at.below(), Blocks.STONE.defaultBlockState());
                for (int dy = 0; dy <= 2; dy++) putPad(at.above(dy), Blocks.AIR.defaultBlockState());
            }
            fixture.player.teleportTo(level, feet.getX() + .5, feet.getY(), feet.getZ() + .5, 0, 0);
            fixture.player.setDeltaMovement(Vec3.ZERO);
        }

        void putPad(BlockPos position, BlockState state) {
            originalPad.putIfAbsent(position, helper.getLevel().getBlockState(position));
            helper.getLevel().setBlockAndUpdate(position, state);
        }

        void next() { helper.runAfterDelay(1, () -> guarded(this::observe)); }

        void observe() {
            if (closed) return;
            helper.assertTrue(++observations <= 760, "Native protocol control has a finite 760-observation limit");
            helper.assertTrue(System.nanoTime() - beganNanos < WALL_WATCHDOG_NANOS,
                    "Native protocol control remains within 40 real seconds");
            // The native timeout uses elapsed real time. Only this separate
            // temporal protocol test receives the remaining ordinary tick budget;
            // the wait never depends on a response, readiness, or test success.
            long scheduledElapsed = observations * ORDINARY_TICK_NANOS;
            helper.getLevel().getServer().managedBlock(() -> System.nanoTime() - beganNanos >= scheduledElapsed);
            helper.assertTrue(System.nanoTime() - beganNanos < WALL_WATCHDOG_NANOS,
                    "Native protocol observation remains within 40 real seconds");
            answered.acknowledgeNativeTeleports();
            observePassivePackets();
            var live = answered.nativeProtocolObservation();
            var silent = passive.nativeProtocolObservation();
            helper.assertTrue(answered.player.isAlive() && !answered.player.isRemoved()
                            && !answered.player.isCreative() && !answered.player.isSpectator()
                            && live.connected() && live.originalPlayerRegistered() && live.originalListenerPlayer(),
                    "Only real exact-ID client replies retain the original live Survival player: " + live);
            if (!silent.connected() && answeredTickAtPassiveDisconnect < 0)
                answeredTickAtPassiveDisconnect = answered.player.tickCount;
            if (System.nanoTime() - beganNanos < OBSERVATION_NANOS) { next(); return; }

            // Assert once at the fixed 31-second boundary. Do not keep waiting
            // for these protocol outcomes to become true.
            helper.assertTrue(live.loginMillis() >= 31_000 && live.challengesObserved() >= 2
                            && live.challengesObserved() == live.responsesSubmitted(),
                    "The original connected player answered at least two actual native challenges after 31 seconds: " + live);
            helper.assertTrue(passiveChallenges == 1 && silent.responsesSubmitted() == 0
                            && passiveDisconnects == 1 && passiveDisconnectKey.equals("disconnect.timeout")
                            && !silent.connected() && !silent.originalPlayerRegistered()
                            && passive.player.getRemovalReason() == Entity.RemovalReason.UNLOADED_WITH_PLAYER,
                    "The passive original client naturally times out and logs out after its unanswered real challenge: "
                            + silent + ",challenges=" + passiveChallenges + ",reason=" + passiveDisconnectKey);
            helper.assertTrue(live.nativePlayerTickDelta() > 0 && answeredTickAtPassiveDisconnect >= 0
                            && answered.player.tickCount > answeredTickAtPassiveDisconnect,
                    "Native player ticks continue on the same answered connection after the passive client disconnects");
            var row = new LinkedHashMap<String, Object>();
            row.put("scope", "NATIVE_CLIENT_PROTOCOL_ONLY"); row.put("observations", observations);
            row.put("wall_millis", (System.nanoTime() - beganNanos) / 1_000_000L);
            row.put("answered_player", answered.player.getUUID().toString()); row.put("answered", live);
            row.put("passive_player", passive.player.getUUID().toString()); row.put("passive", silent);
            row.put("passive_challenges_observed", passiveChallenges);
            row.put("passive_disconnects_observed", passiveDisconnects);
            row.put("passive_disconnect_key", passiveDisconnectKey);
            row.put("answered_native_ticks_after_passive_disconnect", answered.player.tickCount - answeredTickAtPassiveDisconnect);
            LogUtils.getLogger().info("HG_NATIVE_CLIENT_PROTOCOL_PROOF {}", new Gson().toJson(row));
            close(); helper.succeed();
        }

        void observePassivePackets() {
            // Observe the original outbound stream without answering keepalive.
            // Teleport acknowledgement is independent and retains native transfer rules.
            for (var packet : passive.drainOutboundPackets()) {
                if (packet instanceof ClientboundPlayerPositionPacket move)
                    passive.player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(move.getId()));
                else if (packet instanceof ClientboundKeepAlivePacket) passiveChallenges++;
                else if (packet instanceof ClientboundDisconnectPacket disconnect) {
                    passiveDisconnects++;
                    passiveDisconnectKey = disconnect.reason().getContents() instanceof TranslatableContents translated
                            ? translated.getKey() : "non_translatable";
                }
            }
        }

        void guarded(Runnable work) {
            try { work.run(); }
            catch (RuntimeException | AssertionError failure) {
                try { close(); } catch (RuntimeException | AssertionError cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                var reported = new GameTestAssertException("Native protocol callback failed: " + failure.getMessage());
                reported.initCause(failure); throw reported;
            }
        }

        @Override public void close() {
            if (closed) return; closed = true;
            try { if (answered != null) answered.close(); }
            finally {
                try { if (passive != null) passive.close(); }
                finally {
                    originalPad.forEach((position, state) -> helper.getLevel().setBlockAndUpdate(position, state));
                    originalPad.clear();
                }
            }
        }
    }
}

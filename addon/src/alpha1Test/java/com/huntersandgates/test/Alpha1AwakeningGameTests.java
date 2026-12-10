package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.release.Alpha1Profile;
import java.util.EnumSet;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.block.HunterRankEvaluatorBlock;
import net.solocraft.init.SololevelingModBlocks;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.item.HunterIDItem;
import net.solocraft.procedures.JobChangeQuestEntryProcedure;
import net.solocraft.util.CartenonProgressSavedData;
import net.solocraft.util.HunterEvaluationManager;
import net.solocraft.util.HunterEvaluationRules;
import net.solocraft.util.HunterEvaluationRules.Action;
import net.solocraft.util.HunterEvaluationRules.Phase;
import net.solocraft.util.JobChangeQuestManager;

/** Original evaluator interaction and real native elapsed ticks, without character grants.
 * The station, player connection and position are controlled component setup. These
 * cases do not claim a generated-settlement, natural Gate/Cartenon/Igris journey,
 * client rendering, physical input, death/recovery or whole-process reopen. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class Alpha1AwakeningGameTests {
    private Alpha1AwakeningGameTests() {}

    @GameTest(template = "formation_arena", batch = "alpha1_native_evaluation", timeoutTicks = 1_200)
    public static void nativeEvaluatorCommitsOneInitialClassWithoutGrantingSystemOrProgression(GameTestHelper helper) {
        evaluate(helper, false);
    }

    @GameTest(template = "formation_arena", batch = "alpha1_native_evaluation_guards", timeoutTicks = 1_200)
    public static void nativeEvaluatorRejectsForgedOutOfRangeAndMissingStationActionsAtCommit(GameTestHelper helper) {
        evaluate(helper, true);
    }

    private static void evaluate(GameTestHelper helper, boolean exerciseGuards) {
        helper.assertTrue(Alpha1Profile.enabled(), "The actual Alpha 1 policy is required, not a skipped legacy run");
        helper.assertTrue(!helper.getLevel().getGameRules().getBoolean(SololevelingModGameRules.SOLO_LEVELING_STORY_MODE),
                "This component qualifies default ordinary onboarding; the separate optional story introduction is not substituted");
        var fixture = new Evaluation(helper);
        fixture.open();
        helper.onEachTick(() -> {
            if (fixture.closed) return;
            fixture.hunter.acknowledgeNativeKeepAlives();
            var player = fixture.hunter.player;
            var phase = phase(player);
            fixture.phases.add(phase);
            if (phase == Phase.CONTACT && !fixture.contacted) {
                // Native mouse-press payload, held until the original timer advances.
                HunterEvaluationManager.handleAction(player, sessionId(player), Action.BEGIN_CONTACT);
                fixture.contacted = true;
            }
            if (phase != Phase.DECISION) return;
            helper.assertTrue(fixture.playerTicks > 0 && fixture.phases.containsAll(
                            EnumSet.of(Phase.BOOT, Phase.CONTACT, Phase.SCAN, Phase.CLASS_REVEAL, Phase.RANK_REVEAL)),
                    "The real connection drives every required initial phase; no deadline, clock or phase was supplied");
            var session = session(player);
            int selectedClass = session.getInt("Class"), selectedRank = session.getInt("Rank");
            UUID token = sessionId(player);
            fixture.assertNoUnearnedProgression();
            helper.assertTrue(!evaluation(player).getBoolean("InitialComplete")
                            && !evaluation(player).getBoolean("RewardsApplied") && HunterClassAccess.role(player).isEmpty(),
                    "Reaching the result screen does not commit an unaccepted native class or rewards");
            if (exerciseGuards) fixture.rejectInvalidCommitActions(token);
            HunterEvaluationManager.handleAction(player, token, Action.ACCEPT_RESULT);
            helper.assertTrue(phase(player) == Phase.COMPLETE && evaluation(player).getBoolean("InitialComplete")
                            && evaluation(player).getBoolean("RewardsApplied") && NativeHunterAccess.isAwakened(player)
                            && HunterClassAccess.role(player).isPresent() && fixture.hunter.state().Classes == selectedClass
                            && fixture.hunter.state().HunterRank == selectedRank && selectedRank > 0,
                    "Only the actual native acceptance commits its selected ordinary class, rank and original rewards");
            helper.assertTrue(player.getInventory().items.stream().filter(stack -> stack.getItem() instanceof HunterIDItem)
                            .mapToInt(stack -> stack.getCount()).sum() == 1,
                    "The original reward service issues exactly one native Hunter ID");
            fixture.assertNoUnearnedProgression();
            var committed = PlayerProof.capture(fixture.hunter);
            HunterEvaluationManager.handleAction(player, token, Action.ACCEPT_RESULT);
            committed.assertUnchanged(helper, fixture.hunter, "Repeated native acceptance");
            HunterEvaluationManager.handleAction(player, token, Action.ACKNOWLEDGE);
            helper.assertTrue(!evaluation(player).contains("Session"), "The original close-record action retires its live session");
            fixture.assertNoUnearnedProgression();
            var beforeEntry = PlayerProof.capture(fixture.hunter);
            helper.assertTrue(!JobChangeQuestEntryProcedure.execute(player.serverLevel(), player)
                            && JobChangeQuestManager.activeAttemptId(player) == null
                            && !JobChangeQuestManager.isSelectionPending(player) && VesselRegistry.of(player).isEmpty(),
                    "A real evaluated ordinary Hunter still cannot bypass Cartenon, earned level 40 or the actual first trial");
            beforeEntry.assertUnchanged(helper, fixture.hunter, "Unearned first Job Change through its actual player entry action");

            // Exact native player serialization proves only this persistence component,
            // never a client disconnect or a whole-process reopen.
            try (var restored = TestHunters.reopenIdentity(helper, player.getGameProfile())) {
                var saved = player.saveWithoutId(new CompoundTag());
                restored.player.load(saved);
                var restoredProof = PlayerProof.capture(restored);
                helper.assertTrue(restored.player != player && restored.player.getUUID().equals(player.getUUID())
                                && restored.player.getGameProfile().equals(player.getGameProfile()),
                        "Native save/load restores a distinct player object with the original authenticated identity");
                helper.assertTrue(evaluation(restored.player).equals(evaluation(player)),
                        "Native player save/load retains the exact evaluator record and reward marker");
                helper.assertTrue(restoredProof.inventory().equals(PlayerProof.capture(fixture.hunter).inventory()),
                        "Native player save/load retains every original item, count and data component");
                helper.assertTrue(restored.state().Classes == selectedClass && restored.state().HunterRank == selectedRank,
                        "Native player save/load retains the actual native evaluated class and rank");
                HunterEvaluationManager.handleAction(restored.player, token, Action.ACCEPT_RESULT);
                restoredProof.assertUnchanged(helper, restored, "Stale acceptance after native player save/load");
            }
            fixture.open();
            helper.assertTrue(!sessionId(player).equals(token)
                            && session(player).getInt("Mode") != HunterEvaluationRules.Mode.INITIAL.ordinal(),
                    "Opening the real station again creates reevaluation, never a second initial-reward session");
            var reopened = PlayerProof.capture(fixture.hunter);
            HunterEvaluationManager.handleAction(player, token, Action.ACCEPT_RESULT);
            reopened.assertUnchanged(helper, fixture.hunter, "Old session token after genuine reevaluation open");
            fixture.assertNoUnearnedProgression();
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_ALPHA1_NATIVE_EVALUATION guardCase={} class={} rank={} phases={} nativePlayerTicks={} characterGrants=none scope=controlled_component_not_full_survival",
                    exerciseGuards, selectedClass, selectedRank, fixture.phases, fixture.playerTicks);
            fixture.close();
            helper.succeed();
        });
    }

    private static CompoundTag evaluation(ServerPlayer player) {
        return player.getPersistentData().getCompound("PlayerPersisted").getCompound("slr_evaluation");
    }
    private static CompoundTag session(ServerPlayer player) { return evaluation(player).getCompound("Session"); }
    private static UUID sessionId(ServerPlayer player) { return session(player).getUUID("Id"); }
    private static Phase phase(ServerPlayer player) { return Phase.values()[session(player).getInt("Phase")]; }

    private static final class Evaluation implements AutoCloseable {
        private final GameTestHelper helper;
        private final TestHunters hunter;
        private final BlockPos station;
        private final Connection connection;
        private final Consumer<PlayerTickEvent.Post> tickObserver;
        private final double initialLevel, initialXp, initialGold;
        private final EnumSet<Phase> phases = EnumSet.noneOf(Phase.class);
        private boolean closed, contacted;
        private int playerTicks;

        Evaluation(GameTestHelper helper) {
            this.helper = helper;
            hunter = TestHunters.unawakened(helper);
            connection = hunter.player.connection.getConnection();
            station = helper.absolutePos(new BlockPos(16, 1, 16));
            tickObserver = event -> { if (!closed && event.getEntity() == hunter.player) playerTicks++; };
            helper.testInfo.addListener(new GameTestListener() {
                public void testStructureLoaded(GameTestInfo info) {}
                public void testPassed(GameTestInfo info, GameTestRunner runner) { close(); }
                public void testFailed(GameTestInfo info, GameTestRunner runner) { close(); }
                public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close(); }
            });
            var state = hunter.state();
            initialLevel = state.Level; initialXp = state.Xp; initialGold = state.golds;
            helper.assertTrue(!state.Player && state.JOB == 0 && !NativeHunterAccess.isAwakened(hunter.player)
                            && HunterClassAccess.role(hunter.player).isEmpty() && evaluation(hunter.player).isEmpty(),
                    "The real native capability begins unevaluated; the fixture does not write a class, rank or quest history");
            helper.getLevel().setBlockAndUpdate(station, SololevelingModBlocks.HUNTER_RANK_EVALUATOR.get()
                    .defaultBlockState().setValue(HunterRankEvaluatorBlock.FACING, Direction.SOUTH));
            helper.assertTrue(helper.getLevel().getBlockEntity(station) != null, "The actual evaluator block entity is present");
            hunter.observeNativePresences();
            hunter.player.setGameMode(GameType.SURVIVAL);
            // Position in controlled geometry, not a natural walk or a reward.
            hunter.player.connection.teleport(station.getX() + 0.5, station.getY(), station.getZ() + 3.5, 180, 0);
            hunter.acknowledgeNativeTeleports();
            // Reuse the existing native preparation regression's real connection
            // lifecycle: the server drives doTick and its genuine PlayerTickEvent.
            if (connection.getPacketListener() != hunter.player.connection) {
                connection.setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                        RegistryFriendlyByteBuf.decorator(hunter.player.server.registryAccess(),
                                hunter.player.connection.getConnectionType())), hunter.player.connection);
            }
            helper.assertTrue(connection.isConnected() && connection.getPacketListener() == hunter.player.connection,
                    "The original game protocol has a live native player listener");
            hunter.player.server.getConnection().getConnections().add(connection);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayerTickEvent.Post.class, tickObserver);
            assertNoUnearnedProgression();
        }

        void open() {
            var player = hunter.player;
            var hit = new BlockHitResult(Vec3.atCenterOf(station).add(0, 0, 0.5), Direction.SOUTH, station, false);
            var result = player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(result.consumesAction() && session(player).hasUUID("Id"),
                    "The native survival block-use path opens the real evaluator and its own authenticated session");
            phases.add(phase(player));
        }

        void rejectInvalidCommitActions(UUID token) {
            var player = hunter.player;
            var proof = PlayerProof.capture(hunter);
            HunterEvaluationManager.handleAction(player, UUID.randomUUID(), Action.ACCEPT_RESULT);
            proof.assertUnchanged(helper, hunter, "Forged native session token at the actual decision phase");
            var position = player.position();
            player.setPos(position.add(32, 0, 0));
            HunterEvaluationManager.handleAction(player, token, Action.ACCEPT_RESULT);
            proof.assertUnchanged(helper, hunter, "Authentic decision token used out of station range");
            player.setPos(position);
            var originalStation = helper.getLevel().getBlockState(station);
            helper.getLevel().setBlockAndUpdate(station, Blocks.AIR.defaultBlockState());
            HunterEvaluationManager.handleAction(player, token, Action.ACCEPT_RESULT);
            proof.assertUnchanged(helper, hunter, "Authentic decision token after the real station is removed");
            helper.getLevel().setBlockAndUpdate(station, originalStation);
            try (var other = TestHunters.unawakened(helper)) {
                other.player.setPos(position);
                HunterEvaluationManager.openEvaluator(other.player, station);
                var otherProof = PlayerProof.capture(other);
                HunterEvaluationManager.handleAction(other.player, token, Action.ACCEPT_RESULT);
                otherProof.assertUnchanged(helper, other, "Another native player's token at the same physical station");
                proof.assertUnchanged(helper, hunter, "Foreign player request cannot mutate the real decision owner");
            }
        }

        void assertNoUnearnedProgression() {
            var state = hunter.state(); var player = hunter.player;
            helper.assertTrue(!player.isCreative() && !player.isSpectator() && !state.Player && state.JOB == 0
                            && state.Level == initialLevel && state.Xp == initialXp && state.golds == initialGold
                            && !CartenonProgressSavedData.get(player.server.overworld()).isResolved(player.getUUID())
                            && !CartenonProgressSavedData.get(player.server.overworld()).accepted(player.getUUID())
                            && VesselRegistry.of(player).isEmpty(),
                    "Native evaluation cannot grant System, job, level, XP, money, Cartenon completion or a vessel");
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            NeoForge.EVENT_BUS.unregister(tickObserver);
            hunter.player.server.getConnection().getConnections().remove(connection);
            hunter.close();
        }
    }

    private record PlayerProof(CompoundTag nativeState, CompoundTag evaluation, ListTag inventory,
            boolean familyPresent, String family, boolean researchPresent, CompoundTag research) {
        static PlayerProof capture(TestHunters hunter) {
            var player = hunter.player;
            return new PlayerProof(hunter.state().serializeNBT(player.registryAccess()).copy(), Alpha1AwakeningGameTests.evaluation(player).copy(),
                    player.getInventory().save(new ListTag()), player.hasData(PowerProfiles.FAMILY),
                    player.hasData(PowerProfiles.FAMILY) ? player.getData(PowerProfiles.FAMILY) : "",
                    player.hasData(PowerProfiles.PROGRESSION),
                    player.hasData(PowerProfiles.PROGRESSION) ? player.getData(PowerProfiles.PROGRESSION).copy() : new CompoundTag());
        }
        void assertUnchanged(GameTestHelper helper, TestHunters hunter, String operation) {
            helper.assertTrue(equals(capture(hunter)), operation + " preserves actual native state, session, inventory and legacy research");
        }
    }
}
